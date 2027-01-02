package net.hordeslop.studio.data.repository

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import net.hordeslop.studio.domain.HordeJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.ActiveJobDao
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AssetFavoriteDao
import net.hordeslop.studio.data.local.AssetFavoriteEntity
import net.hordeslop.studio.data.local.DatabaseBackupBundle
import net.hordeslop.studio.data.local.DatabaseBackupCache
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.storage.AndroidImageDirectoryProvider
import net.hordeslop.studio.data.storage.AndroidImageMetadataReader
import net.hordeslop.studio.data.storage.AndroidImageReadabilityChecker
import net.hordeslop.studio.data.storage.ImageRelinkCoordinator
import net.hordeslop.studio.data.storage.ImageRelinkOptions
import net.hordeslop.studio.data.storage.ImageRelinkOutcome
import net.hordeslop.studio.data.storage.ImageRelinkProgress
import net.hordeslop.studio.data.storage.RoomRelinkImageStore
import net.hordeslop.studio.data.storage.ScanTarget
import net.hordeslop.studio.data.local.DatabaseSyncCounts
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.ModelDefaultsDao
import net.hordeslop.studio.data.local.ModelDefaultsEntity
import net.hordeslop.studio.data.local.PromptHistoryDao
import net.hordeslop.studio.data.local.PromptHistoryEntity
import net.hordeslop.studio.data.local.SavedImageDao
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.data.local.StoredWebpResult
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.local.toDomain
import net.hordeslop.studio.data.local.toEntity
import net.hordeslop.studio.data.remote.*
import net.hordeslop.studio.domain.*
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import java.io.File
import java.util.UUID

class HordecraftRepository(
    private val context: Context,
    private val database: HordecraftDatabase,
    val settingsStore: SettingsDataStore,
    private val promptHistoryDao: PromptHistoryDao,
    private val modelDefaultsDao: ModelDefaultsDao,
    private val savedImageDao: SavedImageDao,
    private val activeJobDao: ActiveJobDao,
    private val hordeApi: HordeApiService,
    private val civitaiApi: CivitaiApiService,
    private val modelRefRepo: ModelReferenceRepository,
    val storageManager: WebpStorageManager,
    private val downloadOkHttpClient: OkHttpClient,
    private val json: Json,
    val styleCacheManager: net.hordeslop.studio.data.local.StyleCacheManager =
        net.hordeslop.studio.data.local.StyleCacheManager(context, json),
    private val assetFavoriteDao: AssetFavoriteDao = database.assetFavoriteDao(),
    private val conditionalStylesApi: ConditionalHordeStylesService? = null,
    private val onInvalidateCacheCategory: ((String) -> Unit)? = null,
    val pollingScheduler: WeightedPollingScheduler = WeightedPollingScheduler(),
    private val monoClockMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val modelStatusService: HordeModelStatusService? = null,
    val modelCacheManager: net.hordeslop.studio.data.local.ModelCacheManager =
        net.hordeslop.studio.data.local.ModelCacheManager(context, json),
    private val sharedKeyManager: SharedKeyManager? = null,
) {
    private val prettyJson = HordeJson.pretty
    val persistenceCoordinator: GenerationPersistenceCoordinator = GenerationPersistenceCoordinator()
    private val dispatchMutex = Mutex()
    private val imageRelinkCoordinator: ImageRelinkCoordinator by lazy {
        ImageRelinkCoordinator(
            directoryProvider = AndroidImageDirectoryProvider(context),
            metadataReader = AndroidImageMetadataReader(context),
            readabilityChecker = AndroidImageReadabilityChecker(context),
            imageStore = RoomRelinkImageStore(savedImageDao),
        )
    }

    suspend fun relinkMissingImages(
        targets: List<ScanTarget>,
        options: ImageRelinkOptions = ImageRelinkOptions(),
        onProgress: (ImageRelinkProgress) -> Unit = {},
    ): ImageRelinkOutcome = imageRelinkCoordinator.scanAndRelink(
        targets = targets,
        options = options,
        onProgress = onProgress,
    )

    suspend fun relinkDefaultStorage(
        options: ImageRelinkOptions = ImageRelinkOptions(),
        onProgress: (ImageRelinkProgress) -> Unit = {},
    ): ImageRelinkOutcome {
        val settings = settingsStore.settings.first()
        val targets = ImageRelinkCoordinator.buildDefaultScanTargets(context, settings)
        return relinkMissingImages(targets = targets, options = options, onProgress = onProgress)
    }
    private val requestParametersCache = object : java.util.LinkedHashMap<String, JsonObject>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, JsonObject>?): Boolean = size > 128
    }

    private fun getCachedRequestParameters(requestId: String): JsonObject? =
        synchronized(requestParametersCache) { requestParametersCache[requestId] }

    private fun cacheRequestParameters(requestId: String, obj: JsonObject?) {
        if (requestId.isBlank() || obj == null || !LiveGenerationParser.hasMeaningfulRequestJson(obj)) return
        synchronized(requestParametersCache) {
            requestParametersCache[requestId] = obj
        }
    }

    val settingsFlow: Flow<AppSettings> = settingsStore.settings

    val assetFavoritesFlow: Flow<List<AssetFavorite>> = assetFavoriteDao.observeAll().map { list ->
        AssetFavoritePolicy.deduplicate(list.map { it.toDomain() })
    }

    val historyFlow: Flow<List<PromptRecord>> = promptHistoryDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val modelDefaultsFlow: Flow<Map<String, ModelDefaultsEntity>> =
        modelDefaultsDao.observeAll().map { list -> list.associateBy { it.modelName } }

    val savedImagesFlow: Flow<List<SavedImage>> = savedImageDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val activeJobsFlow: Flow<List<HordeJob>> = activeJobDao.observeVisible().map { list ->
        list.map { it.toDomain(json) }
    }

    val studioJobsFlow: Flow<List<HordeJob>> = activeJobDao.observeStudioVisible().map { list ->
        list.map { it.toDomain(json) }
    }

    data class ModelsFetchOutcome(
        val models: List<HordeModel>,
        val fromLiveStatus: Boolean,
        val fromLiveWorkers: Boolean,
        val fromLiveStats: Boolean = false,
        val savedDefaults: Map<String, ModelDefaultsEntity> = emptyMap(),
        val errorMessage: String? = null,
    ) {
        val hasLiveAvailability: Boolean get() = fromLiveStatus || fromLiveWorkers || fromLiveStats
    }

    suspend fun loadCachedModelsSnapshot(): List<HordeModel>? = withContext(Dispatchers.IO) {
        val savedDefaults = modelDefaultsFlow.first()
        val cachedCatalog = runCatchingCancellable {
            modelCacheManager.getCachedModels(savedDefaults)
        }.getOrNull()
        if (!cachedCatalog.isNullOrEmpty()) {
            val cachedKeys = cachedCatalog.mapTo(HashSet()) { HordeModelAvailability.normalizeModelKey(it.name) }
            val extras = buildSavedDefaultsExtraModels(savedDefaults, cachedKeys)
            return@withContext cachedCatalog + extras
        }
        val diskRefMap = runCatchingCancellable { modelRefRepo.loadCachedReferenceFromDisk() }.getOrNull().orEmpty()
        if (savedDefaults.isEmpty() && diskRefMap.isEmpty()) return@withContext null
        val base = modelRefRepo.mergeModels(
            activeModels = emptyList(),
            referenceMap = diskRefMap,
            savedDefaults = savedDefaults,
            availabilityKnown = false,
        )
        val existingKeys = base.mapTo(HashSet()) { HordeModelAvailability.normalizeModelKey(it.name) }
        val extras = buildSavedDefaultsExtraModels(savedDefaults, existingKeys)
        base + extras
    }

    private fun buildSavedDefaultsExtraModels(
        savedDefaults: Map<String, ModelDefaultsEntity>,
        existingNormKeys: Set<String>,
    ): List<HordeModel> = savedDefaults.values
        .filter {
            it.modelName.isNotBlank() &&
                HordeModelAvailability.normalizeModelKey(it.modelName) !in existingNormKeys
        }
        .map { saved ->
            val baselineKind = ModelBaselines.classifyKind(name = saved.modelName)
            val isDistilled = ModelBaselines.isDistilledFastModel(saved.modelName)
            val defDim = baselineKind.defaultDimension
            HordeModel(
                name = saved.modelName,
                baseline = baselineKind.displayLabel,
                workers = 0,
                queued = 0,
                etaSeconds = 0,
                defaultSteps = saved.steps,
                defaultSampler = saved.sampler,
                defaultScheduler = saved.scheduler,
                defaultClipSkip = saved.clipSkip,
                suggestedMinSteps = if (isDistilled) 4 else 18,
                suggestedMaxSteps = if (isDistilled) 10 else 45,
                suggestedMinCfg = if (isDistilled) 1f else 3.5f,
                suggestedMaxCfg = if (isDistilled) 4f else 9.5f,
                suggestedWidth = defDim,
                suggestedHeight = defDim,
                availabilityKnown = false,
            )
        }

    suspend fun loadCachedStylesSnapshot(): List<HordeStyle>? = withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        val cachedApiBundle = styleCacheManager.getCachedApiBundle()
        val apiStyles = cachedApiBundle?.styles?.map { it.toHordeStyle() }.orEmpty()
        val repoStyles = settings.stylesRepoUrls
            .map { ModelReferenceRepository.normalizeStylesRepoUrl(it) }
            .filter { it.isNotBlank() }
            .flatMap { url ->
                styleCacheManager.getCachedRepoBundle(url)?.let { bundle ->
                    bundle.styles.map { it.toHordeStyle(defaultRepositoryUrl = bundle.sourceUrl?.takeIf { s -> s.isNotBlank() } ?: url) }
                }.orEmpty()
            }
        if (apiStyles.isEmpty() && repoStyles.isEmpty()) return@withContext null
        val rawStyle = HordeStyle(id = "none", name = "Raw Prompt", source = "None")
        val merged = mergeAndSortStyles(rawStyle = rawStyle, repoStyles = repoStyles, apiStyles = apiStyles)
        merged
    }

    suspend fun fetchModels(): List<HordeModel> = fetchModelsOutcome().models

    suspend fun fetchModelsOutcome(): ModelsFetchOutcome {
        val savedDefaults = modelDefaultsFlow.first()
        val (primaryRefMap, pendingRefMap, baselines, statsResult) = coroutineScope {
            val refDef = async { modelRefRepo.loadModelReference() }
            val pendingDef = async { modelRefRepo.loadPendingModels() }
            val baselinesDef = async { modelRefRepo.loadBaselines() }
            val statsDef = async { modelRefRepo.fetchModelStatsResult() }
            ModelFetchSources(
                refMap = refDef.await(),
                pendingMap = pendingDef.await(),
                baselines = baselinesDef.await(),
                statsResult = statsDef.await(),
            )
        }
        val refMap = ModelReferenceRepository.mergeReferenceAndPending(primaryRefMap, pendingRefMap)
        val statsByNorm = statsResult.getOrNull().orEmpty()
        val statusResult = runCatchingCancellable {
            if (modelStatusService != null) {
                runCatchingCancellable {
                    modelStatusService.getModels(type = "image", modelState = "all")
                }.getOrElse { err ->
                    val http = (err.cause as? HttpException) ?: (err as? HttpException)
                    if (http != null && http.code() in 400..499) {
                        hordeApi.getModels("image")
                    } else {
                        throw err
                    }
                }
            } else {
                hordeApi.getModels("image")
            }
        }
        val statusModels = statusResult.getOrNull().orEmpty()
        val workerCounts = fetchActiveImageWorkerModelCounts()

        val hasStatusSuccess = statusResult.isSuccess
        val hasStatsSuccess = statsResult.isSuccess && statsByNorm.isNotEmpty()
        val hasWorkerCounts = workerCounts.isNotEmpty()

        if (!hasStatusSuccess && !hasWorkerCounts && !hasStatsSuccess) {
            val cached = runCatchingCancellable { loadCachedModelsSnapshot() }.getOrNull()
            val errorMsg = statusResult.exceptionOrNull()?.let { classifyApiFailure("fetch models", it).userMessage }
            val fallbackList = if (!cached.isNullOrEmpty()) {
                cached
            } else {
                modelRefRepo.mergeModels(
                    activeModels = emptyList(),
                    referenceMap = refMap,
                    savedDefaults = savedDefaults,
                    availabilityKnown = false,
                    baselines = baselines,
                )
            }
            return ModelsFetchOutcome(
                models = fallbackList,
                fromLiveStatus = false,
                fromLiveWorkers = false,
                fromLiveStats = false,
                savedDefaults = savedDefaults,
                errorMessage = errorMsg,
            )
        }

        val combinedByNorm = LinkedHashMap<String, ActiveModelDto>()
        for (dto in statusModels) {
            val isImageType = dto.type.isBlank() || dto.type.trim().equals("image", ignoreCase = true)
            val cleanName = dto.name.trim()
            if (!isImageType || cleanName.isEmpty()) continue
            val norm = HordeModelAvailability.normalizeModelKey(cleanName)
            val workerEntry = workerCounts[norm]
            val statEntry = statsByNorm[norm]
            val mergedCount = maxOf(
                dto.count.coerceAtLeast(0),
                workerEntry?.count ?: 0,
                statEntry?.workerCount ?: 0,
            )
            val mergedQueued = maxOf(dto.queued, statEntry?.queued ?: 0.0)
            val mergedEta = when {
                dto.eta > 0 && (statEntry?.etaSeconds ?: 0) > 0 -> minOf(dto.eta, statEntry!!.etaSeconds)
                else -> maxOf(dto.eta, statEntry?.etaSeconds ?: 0)
            }
            val mergedPerf = maxOf(dto.performance, statEntry?.performance ?: 0.0)
            val existing = combinedByNorm[norm]
            if (existing == null) {
                combinedByNorm[norm] = dto.copy(
                    name = cleanName,
                    count = mergedCount,
                    queued = mergedQueued,
                    eta = mergedEta,
                    performance = mergedPerf,
                )
            } else {
                combinedByNorm[norm] = existing.copy(
                    count = maxOf(existing.count, mergedCount),
                    queued = maxOf(existing.queued, mergedQueued),
                    eta = if (existing.eta > 0 && mergedEta > 0) minOf(existing.eta, mergedEta) else maxOf(existing.eta, mergedEta),
                    performance = maxOf(existing.performance, mergedPerf),
                )
            }
        }
        for ((norm, statEntry) in statsByNorm) {
            if (norm !in combinedByNorm) {
                val workerEntry = workerCounts[norm]
                combinedByNorm[norm] = ActiveModelDto(
                    name = statEntry.name,
                    count = maxOf(statEntry.workerCount, workerEntry?.count ?: 0),
                    queued = statEntry.queued,
                    eta = statEntry.etaSeconds,
                    performance = statEntry.performance,
                    type = "image",
                )
            }
        }
        for ((norm, workerEntry) in workerCounts) {
            if (workerEntry.count > 0 && norm !in combinedByNorm) {
                combinedByNorm[norm] = ActiveModelDto(
                    name = workerEntry.canonicalName,
                    count = workerEntry.count,
                    queued = 0.0,
                    eta = 0,
                    performance = 0.0,
                    type = "image",
                )
            }
        }

        val hasFullAvailability = hasStatusSuccess || hasStatsSuccess
        val mergedModels = if (hasFullAvailability) {
            val availabilityKnownForList = combinedByNorm.isNotEmpty() || refMap.isNotEmpty()
            modelRefRepo.mergeModels(
                activeModels = combinedByNorm.values.toList(),
                referenceMap = refMap,
                savedDefaults = savedDefaults,
                availabilityKnown = availabilityKnownForList,
                baselines = baselines,
            )
        } else {
            val workerMerged = modelRefRepo.mergeModels(
                activeModels = combinedByNorm.values.toList(),
                referenceMap = refMap,
                savedDefaults = savedDefaults,
                availabilityKnown = true,
                baselines = baselines,
            ).map { model ->
                if (HordeModelAvailability.normalizeModelKey(model.name) in workerCounts) {
                    model
                } else {
                    model.copy(availabilityKnown = false)
                }
            }
            val cached = runCatchingCancellable { modelCacheManager.getCachedModels(savedDefaults) }.getOrNull().orEmpty()
            val workerMergedKeys = workerMerged.mapTo(HashSet()) { HordeModelAvailability.normalizeModelKey(it.name) }
            val extraCached = cached.filter {
                HordeModelAvailability.normalizeModelKey(it.name) !in workerMergedKeys
            }
            (workerMerged + extraCached)
                .sortedWith(compareByDescending<HordeModel> { it.workers }.thenBy { it.name.lowercase() })
        }

        if (mergedModels.isNotEmpty() && (combinedByNorm.isNotEmpty() || refMap.isNotEmpty())) {
            modelCacheManager.saveCachedModels(mergedModels)
        }

        val errorMsg = if (!hasFullAvailability) {
            statusResult.exceptionOrNull()?.let { classifyApiFailure("fetch models", it).userMessage }
        } else {
            null
        }
        return ModelsFetchOutcome(
            models = mergedModels,
            fromLiveStatus = hasStatusSuccess,
            fromLiveWorkers = hasWorkerCounts,
            fromLiveStats = hasStatsSuccess,
            savedDefaults = savedDefaults,
            errorMessage = errorMsg,
        )
    }

    private data class ModelFetchSources(
        val refMap: Map<String, net.hordeslop.studio.data.remote.ModelRefEntry>,
        val pendingMap: Map<String, net.hordeslop.studio.data.remote.ModelRefEntry>,
        val baselines: Map<String, net.hordeslop.studio.data.remote.ModelBaselineInfo>,
        val statsResult: Result<Map<String, net.hordeslop.studio.data.remote.ModelStatsEntry>>,
    )

    private data class WorkerModelCount(
        val canonicalName: String,
        val count: Int,
    )

    private suspend fun fetchActiveImageWorkerModelCounts(): Map<String, WorkerModelCount> {
        val workersResult = runCatchingCancellable {
            val collected = mutableListOf<WorkerDetailsDto>()
            var cursor: String? = null
            val seenCursors = HashSet<String>()
            var pages = 0
            try {
                do {
                    val page = hordeApi.getWorkersPage(
                        limit = 100,
                        cursor = cursor,
                        type = "image",
                        online = true,
                    )
                    collected += page.workers
                    val next = page.nextCursor?.trim()?.takeIf { it.isNotEmpty() && seenCursors.add(it) }
                    cursor = next
                    pages++
                } while (cursor != null && pages < 3)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                val http = (t.cause as? HttpException) ?: (t as? HttpException)
                if (http?.code() == 404 && collected.isEmpty()) {
                    collected += hordeApi.getWorkers(type = "image", name = null)
                } else {
                    throw t
                }
            }
            collected
        }
        val workers = workersResult.getOrNull().orEmpty()
        if (workers.isEmpty()) return emptyMap()

        val counts = LinkedHashMap<String, Int>()
        val canonicalNames = LinkedHashMap<String, String>()
        val dedupedWorkers = workers.distinctBy { w -> w.id.ifBlank { "${w.name}#${w.owner}" } }
        for (worker in dedupedWorkers) {
            val isImageWorker = worker.type.isBlank() || worker.type.trim().equals("image", ignoreCase = true)
            if (!isImageWorker || !worker.online || worker.maintenanceMode || worker.paused) continue
            val uniqueModels = worker.models
                .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                .distinctBy { HordeModelAvailability.normalizeModelKey(it) }
            for (modelName in uniqueModels) {
                val norm = HordeModelAvailability.normalizeModelKey(modelName)
                canonicalNames.putIfAbsent(norm, modelName)
                counts[norm] = (counts[norm] ?: 0) + 1
            }
        }
        return counts.mapValues { (norm, count) ->
            WorkerModelCount(
                canonicalName = canonicalNames[norm] ?: norm,
                count = count,
            )
        }
    }

    suspend fun clearStylesCache(): Boolean = withContext(Dispatchers.IO) {
        val cleared = styleCacheManager.clearCache()
        if (cleared) {
            modelRefRepo.clearStylePreviewsCache()
        }
        onInvalidateCacheCategory?.invoke("styles")
        cleared
    }

    suspend fun fetchStyles(
        knownUsername: String? = null,
        forceRefresh: Boolean = false,
    ): List<HordeStyle> = coroutineScope {
        if (forceRefresh) {
            onInvalidateCacheCategory?.invoke("styles")
        }
        val rawStyle = HordeStyle(id = "none", name = "Raw Prompt", source = "None")
        val settings = settingsStore.settings.first()
        val resolvedUsername = knownUsername ?: if (AuthMode.inferFromKey(settings.hordeApiKey) == AuthMode.USER_KEY) {
            runCatchingCancellable { hordeApi.findUser().username }.getOrNull()
        } else {
            null
        }

        val normalizedRepoUrls = settings.stylesRepoUrls
            .map { ModelReferenceRepository.normalizeStylesRepoUrl(it) }
            .filter { it.isNotBlank() }
        val hasPrimaryOfficialRepo = normalizedRepoUrls.firstOrNull()
            ?.let { ModelReferenceRepository.isOfficialStylesRepoUrl(it) } == true
        val previewsDeferred = async {
            if (hasPrimaryOfficialRepo) {
                runCatchingCancellable {
                    modelRefRepo.loadStylePreviews(forceRefresh = forceRefresh)
                }.getOrDefault(emptyMap())
            } else {
                emptyMap()
            }
        }

        val cachedApiBundle = styleCacheManager.getCachedApiBundle()
        val isApiCacheValid = cachedApiBundle != null && !cachedApiBundle.isExpired() && !forceRefresh

        val apiDeferred = async {
            if (isApiCacheValid) {
                ApiStylesFetchOutcome.UseCached
            } else {
                fetchApiStylesOutcome(
                    cachedEtag = cachedApiBundle?.etag,
                    canReuseCachedOn304 = cachedApiBundle != null,
                )
            }
        }

        val previewsMap = previewsDeferred.await()
        val (repoStyles, _) = runCatchingCancellable {
            modelRefRepo.loadRepoStylesFromUrls(
                repoUrls = settings.stylesRepoUrls,
                previewsMap = previewsMap,
                styleCacheManager = styleCacheManager,
                forceRefresh = forceRefresh,
            )
        }.getOrDefault(emptyList<HordeStyle>() to emptyMap())

        val cachedStyles = cachedApiBundle?.styles?.map { it.toHordeStyle(resolvedUsername) }.orEmpty()
        val apiStyles: List<HordeStyle> = when (val apiOutcome = apiDeferred.await()) {
            is ApiStylesFetchOutcome.Success -> {
                val liveMapped = apiOutcome.items.map {
                    modelRefRepo.mapApiStyle(
                        dto = it,
                        currentUsername = resolvedUsername,
                    )
                }
                val merged = ModelReferenceRepository.mergeLiveAndCachedStyles(liveMapped, cachedStyles)
                styleCacheManager.saveCachedApiBundle(merged, etag = apiOutcome.etag)
                merged
            }
            is ApiStylesFetchOutcome.NotModified -> {
                styleCacheManager.saveCachedApiBundle(cachedStyles, etag = apiOutcome.etag)
                cachedStyles
            }
            ApiStylesFetchOutcome.UseCached, ApiStylesFetchOutcome.Failure -> cachedStyles
        }

        val merged = mergeAndSortStyles(rawStyle = rawStyle, repoStyles = repoStyles, apiStyles = apiStyles)
        merged
    }

    private sealed interface ApiStylesFetchOutcome {
        data object UseCached : ApiStylesFetchOutcome
        data class NotModified(val etag: String?) : ApiStylesFetchOutcome
        data class Success(val items: List<HordeStyleDto>, val etag: String?) : ApiStylesFetchOutcome
        data object Failure : ApiStylesFetchOutcome
    }

    private suspend fun fetchApiStylesOutcome(
        cachedEtag: String?,
        canReuseCachedOn304: Boolean,
    ): ApiStylesFetchOutcome {
        val collected = mutableListOf<HordeStyleDto>()
        try {
            val page1Items: List<HordeStyleDto>
            val page1Etag: String?
            if (conditionalStylesApi != null) {
                val resp1 = conditionalStylesApi.getImageStylesWithResponse(
                    page = 1,
                    ifNoneMatch = if (canReuseCachedOn304) cachedEtag else null,
                )
                if (resp1.code() == 304 && canReuseCachedOn304) {
                    return ApiStylesFetchOutcome.NotModified(
                        etag = resp1.headers()["ETag"] ?: cachedEtag,
                    )
                }
                if (!resp1.isSuccessful) {
                    throw HttpException(resp1)
                }
                page1Items = resp1.body().orEmpty()
                page1Etag = resp1.headers()["ETag"]
            } else {
                page1Items = hordeApi.getImageStyles(page = 1)
                page1Etag = null
            }

            if (page1Items.isEmpty()) {
                return ApiStylesFetchOutcome.Success(collected, page1Etag)
            }
            collected += page1Items
            if (page1Items.size < STYLE_API_PAGE_SIZE) {
                return ApiStylesFetchOutcome.Success(collected, page1Etag)
            }

            for (chunk in (2..MAX_STYLE_API_PAGES).chunked(MAX_STYLE_PAGE_CONCURRENCY)) {
                val chunkBatches = coroutineScope {
                    chunk.map { page ->
                        async {
                            if (conditionalStylesApi != null) {
                                val resp = conditionalStylesApi.getImageStylesWithResponse(page = page)
                                if (!resp.isSuccessful) throw HttpException(resp)
                                resp.body().orEmpty()
                            } else {
                                hordeApi.getImageStyles(page = page)
                            }
                        }
                    }.awaitAll()
                }
                var reachedEnd = false
                for (batch in chunkBatches) {
                    if (batch.isEmpty()) {
                        reachedEnd = true
                        break
                    }
                    collected += batch
                    if (batch.size < STYLE_API_PAGE_SIZE) {
                        reachedEnd = true
                        break
                    }
                }
                if (reachedEnd) break
            }
            return ApiStylesFetchOutcome.Success(collected, page1Etag)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            return ApiStylesFetchOutcome.Failure
        }
    }

    suspend fun fetchSamplers(): Pair<List<String>, List<String>> {
        val doc = runCatchingCancellable { hordeApi.getSamplerConstraints() }.getOrNull()
        val samplersObj = doc?.get("samplers")?.let { runCatching { it.jsonObject }.getOrNull() }
        if (samplersObj.isNullOrEmpty()) {
            return HordeConstants.RECOMMENDED_SAMPLERS to
                (HordeConstants.RECOMMENDED_SAMPLERS + HordeConstants.ADVANCED_SAMPLERS).distinct()
        }
        val recommended = mutableListOf<String>()
        val advanced = mutableListOf<String>()
        for ((name, elem) in samplersObj) {
            val tier = runCatching {
                elem.jsonObject["presentation_tier"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            if (tier == "recommended") {
                recommended += name
            } else {
                advanced += name
            }
        }
        val orderedRecommended = (
            HordeConstants.RECOMMENDED_SAMPLERS.filter { it in recommended } +
                recommended.filterNot { it in HordeConstants.RECOMMENDED_SAMPLERS }.sorted()
            ).ifEmpty { HordeConstants.RECOMMENDED_SAMPLERS }
        val all = (orderedRecommended + advanced.sorted()).distinct()
        return orderedRecommended to all
    }

    suspend fun fetchPerformance(): HordePerformanceSummary {
        val dto = hordeApi.getPerformance()
        return HordePerformanceSummary(
            workerCount = dto.workerCount,
            threadCount = dto.threadCount,
            queuedRequests = dto.queuedRequests,
            queuedMegapixelsteps = dto.queuedMegapixelsteps,
            pastMinuteMegapixelsteps = dto.pastMinuteMegapixelsteps,
            textWorkerCount = dto.textWorkerCount,
            textThreadCount = dto.textThreadCount,
            queuedTextRequests = dto.queuedTextRequests,
            queuedTokens = dto.queuedTokens,
            pastMinuteTokens = dto.pastMinuteTokens,
        )
    }

    suspend fun fetchUserStats(): UserStatsSummary {
        val currentSettings = settingsStore.settings.first()
        val key = currentSettings.hordeApiKey
        return when (AuthMode.inferFromKey(key)) {
            AuthMode.ANONYMOUS -> UserStatsSummary(authMode = AuthMode.ANONYMOUS)
            AuthMode.SHARED_KEY -> {
                val dto = hordeApi.getSharedKey(key)
                UserStatsSummary(
                    authMode = AuthMode.SHARED_KEY,
                    username = dto.username.ifBlank { null },
                    sharedKeyName = dto.name,
                    sharedKeyRemainingKudos = if (dto.kudos < 0L) -1L else (dto.kudos - dto.utilized).coerceAtLeast(0L),
                    sharedKeyMaxPixels = dto.maxImagePixels,
                    sharedKeyMaxSteps = dto.maxImageSteps,
                    sharedKeyMaxTextTokens = dto.maxTextTokens,
                    sharedKeyExpiry = dto.expiry,
                )
            }
            AuthMode.USER_KEY -> {
                val dto = hordeApi.findUser()
                val publicWorkerIds = if ((dto.workerCount ?: 0) > 0 && dto.id > 0L) {
                    try {
                        hordeApi.getPublicUser(dto.id).workerIds
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        null
                    }
                } else {
                    null
                }
                val resolvedPublicWorkers = when {
                    publicWorkerIds != null -> {
                        val enabled = publicWorkerIds.isNotEmpty()
                        if (currentSettings.publicWorkersUserId != dto.id ||
                            currentSettings.publicWorkersEnabled != enabled
                        ) {
                            settingsStore.setPublicWorkersStatus(dto.id, enabled)
                        }
                        enabled
                    }
                    currentSettings.publicWorkersUserId == dto.id -> currentSettings.publicWorkersEnabled
                    else -> false
                }
                mapUserDtoToSummary(
                    dto = dto,
                    authMode = AuthMode.USER_KEY,
                    publicWorkersResolved = resolvedPublicWorkers,
                    isOwnProfile = true,
                )
            }
        }
    }

    suspend fun lookupUserProfile(
        userId: Long,
        viewerAuthMode: AuthMode,
        ownUserId: Long = 0L,
    ): UserStatsSummary = withContext(Dispatchers.IO) {
        require(userId > 0L) { "Enter a valid numeric user ID" }
        val dto = executeWithAdbLogging("lookup user profile #$userId") {
            hordeApi.getUser(userId)
        }
        val isOwn = ownUserId > 0L && dto.id == ownUserId
        mapUserDtoToSummary(
            dto = dto,
            authMode = viewerAuthMode,
            publicWorkersResolved = dto.publicWorkers ?: !dto.workerIds.isNullOrEmpty(),
            isOwnProfile = isOwn,
        )
    }

    internal fun mapUserDtoToSummary(
        dto: HordeUserDto,
        authMode: AuthMode,
        publicWorkersResolved: Boolean,
        isOwnProfile: Boolean,
    ): UserStatsSummary {
        val activeCount = (dto.activeGenerations?.image?.size ?: 0) +
            (dto.activeGenerations?.text?.size ?: 0) +
            (dto.activeGenerations?.alchemy?.size ?: 0)
        val safeWorkerIds = dto.workerIds.orEmpty()
        val safeStyles = dto.styles.orEmpty()
        val safeSharedKeys = dto.sharedkeyIds.orEmpty()
        val safeWorkerCount = dto.workerCount ?: safeWorkerIds.size
        val workersVisible = when {
            isOwnProfile -> true
            safeWorkerIds.isNotEmpty() -> true
            dto.publicWorkers != null -> dto.publicWorkers
            safeWorkerCount > 0 && dto.workerIds == null -> false
            safeWorkerCount > 0 && safeWorkerIds.isEmpty() -> false
            else -> true
        }
        return UserStatsSummary(
            authMode = authMode,
            username = dto.username.ifBlank { null },
            trusted = dto.trusted ?: false,
            kudos = dto.kudos ?: 0.0,
            recordsRequests = dto.usage?.requests ?: dto.records?.request?.image ?: dto.records?.usage?.requests ?: 0L,
            recordsMegapixelsteps = dto.usage?.megapixelsteps ?: dto.records?.usage?.megapixelsteps ?: 0.0,
            workerCount = safeWorkerCount,
            contributedMegapixelsteps = dto.contributions?.megapixelsteps ?: dto.records?.contribution?.megapixelsteps ?: 0.0,
            userId = dto.id,
            concurrency = dto.concurrency ?: 0,
            workerInvited = dto.workerInvited ?: 0,
            moderator = dto.moderator ?: false,
            kudosDetails = dto.kudosDetails?.let {
                UserKudosBreakdown(
                    accumulated = it.accumulated,
                    gifted = it.gifted,
                    donated = it.donated,
                    admin = it.admin,
                    received = it.received,
                    recurring = it.recurring,
                    awarded = it.awarded,
                    styled = it.styled,
                )
            },
            workerIds = safeWorkerIds,
            userStyles = safeStyles.map { UserStyleRef(id = it.id, name = it.name, type = it.type) },
            sharedKeyIds = safeSharedKeys,
            activeGenerationsCount = activeCount,
            monthlyKudosAmount = dto.monthlyKudos?.amount ?: 0,
            monthlyKudosLastReceived = dto.monthlyKudos?.lastReceived,
            service = dto.service ?: false,
            education = dto.education ?: false,
            customizer = dto.customizer ?: false,
            deleted = dto.deleted ?: false,
            pseudonymous = dto.pseudonymous ?: false,
            contact = dto.contact,
            publicWorkers = publicWorkersResolved,
            accountAgeSeconds = dto.accountAge ?: 0,
            usageMegapixelsteps = dto.usage?.megapixelsteps ?: 0.0,
            usageRequests = dto.usage?.requests ?: 0L,
            contributionsMegapixelsteps = dto.contributions?.megapixelsteps ?: 0.0,
            contributionsFulfillments = dto.contributions?.fulfillments ?: 0L,
            records = dto.records?.let { rec ->
                UserAllRecords(
                    usage = rec.usage?.let {
                        UserThingRecord(
                            megapixelsteps = it.megapixelsteps,
                            tokens = it.tokens,
                            requests = it.requests,
                        )
                    },
                    contribution = rec.contribution?.let {
                        UserThingRecord(
                            megapixelsteps = it.megapixelsteps,
                            tokens = it.tokens,
                            requests = it.requests,
                        )
                    },
                    fulfillment = rec.fulfillment?.let {
                        UserAmountRecord(
                            image = it.image,
                            text = it.text,
                            interrogation = it.interrogation,
                        )
                    },
                    request = rec.request?.let {
                        UserAmountRecord(
                            image = it.image,
                            text = it.text,
                            interrogation = it.interrogation,
                        )
                    },
                    style = rec.style?.let {
                        UserAmountRecord(
                            image = it.image,
                            text = it.text,
                            interrogation = it.interrogation,
                        )
                    },
                )
            },
            evaluatingKudos = dto.evaluatingKudos,
            flagged = dto.flagged,
            vpn = dto.vpn,
            special = dto.special,
            suspicious = dto.suspicious,
            adminComment = dto.adminComment,
            proxyPasskey = dto.proxyPasskey,
            usageMultiplier = dto.usageMultiplier,
            proxiedConcurrency = dto.proxiedConcurrency,
            isOwnProfile = isOwnProfile,
            workersVisible = workersVisible,
            fieldPresence = UserProfileFieldPresence(
                kudos = dto.kudos != null,
                concurrency = dto.concurrency != null,
                workerInvited = dto.workerInvited != null,
                activeGenerations = dto.activeGenerations != null,
                accountAge = dto.accountAge != null,
                workerCount = dto.workerCount != null,
                monthlyKudos = dto.monthlyKudos?.amount != null,
                trusted = dto.trusted != null,
                moderator = dto.moderator != null,
                service = dto.service != null,
                education = dto.education != null,
                customizer = dto.customizer != null,
                deleted = dto.deleted != null,
                pseudonymous = dto.pseudonymous != null,
                sharedKeys = dto.sharedkeyIds != null,
                styles = dto.styles != null,
                usage = dto.usage != null && (dto.usage.requests != null || dto.usage.megapixelsteps != null),
                usageRequests = dto.usage?.requests != null,
                usageMegapixelsteps = dto.usage?.megapixelsteps != null,
                contributions = dto.contributions != null && (dto.contributions.fulfillments != null || dto.contributions.megapixelsteps != null),
                contributionsFulfillments = dto.contributions?.fulfillments != null,
                contributionsMegapixelsteps = dto.contributions?.megapixelsteps != null,
                records = dto.records != null,
            ),
        )
    }

    suspend fun fetchLiveRemoteGenerations(
        suppressRateLimitErrors: Boolean = false,
    ): LiveGenerationsFetchResult {
        val key = settingsStore.settings.first().hordeApiKey
        val mode = AuthMode.inferFromKey(key)
        if (mode != AuthMode.USER_KEY) {
            return LiveGenerationsFetchResult(authMode = mode)
        }

        val userDto = try {
            hordeApi.findUser()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val is429 = httpStatusCode(t) == 429
            if (suppressRateLimitErrors && is429) {
                return LiveGenerationsFetchResult(authMode = mode, rateLimited = true)
            }
            return LiveGenerationsFetchResult(
                authMode = mode,
                rateLimited = is429,
                errorMessage = formatSubmissionError(t),
            )
        }

        val imageIds = userDto.activeGenerations?.image.orEmpty().distinct()
        val textIds = userDto.activeGenerations?.text.orEmpty().distinct()
        val alchemyIds = userDto.activeGenerations?.alchemy.orEmpty().distinct()
        if (imageIds.isEmpty()) {
            return LiveGenerationsFetchResult(
                authMode = mode,
                items = emptyList(),
                textRequestIds = textIds,
                alchemyRequestIds = alchemyIds,
            )
        }

        val existingRows = activeJobDao.findByIdsOrRequestIds(imageIds)
        val existingByKey = buildMap<String, ActiveJobEntity> {
            for (row in existingRows) {
                if (row.id.isNotBlank()) put(row.id, row)
                if (row.requestId.isNotBlank()) put(row.requestId, row)
            }
        }
        val trackedRequestIds = existingRows
            .filter { !it.dismissed }
            .flatMap { listOf(it.id, it.requestId) }
            .filter { it.isNotBlank() }
            .toSet()

        val items = mutableListOf<LiveRemoteGeneration>()
        for (requestId in imageIds) {
            val existing = existingByKey[requestId]
            var lookupError: String? = null
            var requestNotFound = false
            var checkNotFound = false

            val storedRequestJson = existing?.submittedPayloadJson
                ?.let { HordeJson.parseObjectOrNull(it) }
                ?.takeIf { LiveGenerationParser.hasMeaningfulRequestJson(it) }
            val reusedRequestJson = getCachedRequestParameters(requestId) ?: storedRequestJson
            val requestJson = if (reusedRequestJson != null) {
                cacheRequestParameters(requestId, reusedRequestJson)
                reusedRequestJson
            } else {
                try {
                    hordeApi.getImageRequestParameters(requestId).also { fetched ->
                        cacheRequestParameters(requestId, fetched)
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    if (suppressRateLimitErrors && httpStatusCode(t) == 429) {
                        return LiveGenerationsFetchResult(authMode = mode, rateLimited = true)
                    }
                    if (isHttp404(t)) {
                        requestNotFound = true
                    }
                    lookupError = formatSubmissionError(t)
                    null
                }
            }

            val checkSnapshot = try {
                hordeApi.checkGeneration(requestId).toSnapshot()
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (suppressRateLimitErrors && httpStatusCode(t) == 429) {
                    return LiveGenerationsFetchResult(authMode = mode, rateLimited = true)
                }
                if (isHttp404(t)) {
                    checkNotFound = true
                }
                if (lookupError == null) {
                    lookupError = formatSubmissionError(t)
                }
                null
            }

            val parsed = LiveGenerationParser.parse(
                requestId = requestId,
                requestJson = requestJson,
                check = checkSnapshot,
                isTrackedLocally = requestId in trackedRequestIds,
                requestLookupError = lookupError,
                requestNotFound = requestNotFound,
                checkNotFound = checkNotFound,
            )
            if (existing != null &&
                !LiveGenerationParser.isEmptyPayloadJson(parsed.rawRequestJson) &&
                (LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson) ||
                    LiveGenerationParser.isFallbackPrompt(existing.prompt, requestId))
            ) {
                persistFetchedMetadataIfTracked(parsed)
            }
            items += parsed
        }

        return LiveGenerationsFetchResult(
            authMode = mode,
            items = items,
            textRequestIds = textIds,
            alchemyRequestIds = alchemyIds,
        )
    }

    private fun markExternalRawRequestJson(rawJson: String): String {
        val obj = HordeJson.parseObjectOrNull(rawJson) ?: return "{}"
        if (!LiveGenerationParser.hasMeaningfulRequestJson(obj)) return "{}"
        if (StudioPayloadMetadata.hasDeclaredProvenance(obj)) {
            return rawJson
        }
        val marked = buildJsonObject {
            put("generator", "AI Horde (External)")
            obj.forEach { (k, v) -> put(k, v) }
        }
        return prettyJson.encodeToString(JsonObject.serializer(), marked)
    }

    private suspend fun persistFetchedMetadataIfTracked(live: LiveRemoteGeneration) {
        persistenceCoordinator.withRequestLock(live.requestId) {
            val existing = activeJobDao.findByIdsOrRequestIds(listOf(live.requestId)).firstOrNull()
                ?: return@withRequestLock
            val keyId = existing.requestId.ifBlank { live.requestId }
            if (!LiveGenerationParser.isEmptyPayloadJson(existing.submittedPayloadJson) &&
                !LiveGenerationParser.isFallbackPrompt(existing.prompt, keyId)
            ) {
                return@withRequestLock
            }
            val externalRawRequestJson = markExternalRawRequestJson(live.rawRequestJson)
            val merged = ActiveJobFactory.buildOrMergeAdoptedJob(
                existing = existing,
                live = live,
                externalRawRequestJson = externalRawRequestJson,
                preserveDismissedState = true,
            ).copy(
                status = existing.status,
                finished = maxOf(existing.finished, live.finished),
                processing = existing.processing,
                waitTimeSeconds = existing.waitTimeSeconds,
                queuePosition = existing.queuePosition,
                errorMessage = existing.errorMessage,
                dismissed = existing.dismissed,
                dismissedAtFinishedCount = existing.dismissedAtFinishedCount,
                studioDismissed = existing.studioDismissed,
            )
            activeJobDao.upsert(merged)
        }
    }

    suspend fun adoptRemoteGeneration(
        live: LiveRemoteGeneration,
        preserveDismissedState: Boolean = false,
    ) {
        cacheRequestParameters(live.requestId, HordeJson.parseObjectOrNull(live.rawRequestJson))
        persistenceCoordinator.withRequestLock(live.requestId) {
            val existing = activeJobDao.findByIdsOrRequestIds(listOf(live.requestId)).firstOrNull()
            val externalRawRequestJson = markExternalRawRequestJson(live.rawRequestJson)
            val entity = ActiveJobFactory.buildOrMergeAdoptedJob(
                existing = existing,
                live = live,
                externalRawRequestJson = externalRawRequestJson,
                preserveDismissedState = preserveDismissedState,
            )
            activeJobDao.upsert(entity)
        }
    }

    suspend fun collectOutsideClientResults(): OutsideCollectionSummary {
        val fetchResult = fetchLiveRemoteGenerations(suppressRateLimitErrors = true)
        if (fetchResult.authMode != AuthMode.USER_KEY || fetchResult.errorMessage != null || fetchResult.rateLimited) {
            return OutsideCollectionSummary(
                fetchResult = fetchResult,
                adoptedRequestIds = emptyList(),
            )
        }
        val allSummaries = activeJobDao.getAllSummaries()
        val existingIds = allSummaries
            .flatMap { listOf(it.id, it.requestId) }
            .filter { it.isNotBlank() }
            .toSet()
        val toAdopt = BackgroundCollectorPolicy.filterNewlyDiscoveredOutsideItems(
            fetchedItems = fetchResult.items,
            existingJobIds = existingIds,
        )
        val adoptedIds = mutableListOf<String>()
        for (item in toAdopt) {
            runCatchingCancellable { adoptRemoteGeneration(item) }
                .onSuccess { adoptedIds += item.requestId }
        }
        val adoptedSet = adoptedIds.toSet()
        val updatedItems = if (adoptedSet.isEmpty()) {
            fetchResult.items
        } else {
            fetchResult.items.map { item ->
                if (item.requestId in adoptedSet) item.copy(isTrackedLocally = true) else item
            }
        }
        return OutsideCollectionSummary(
            fetchResult = fetchResult.copy(items = updatedItems),
            adoptedRequestIds = adoptedIds,
        )
    }

    suspend fun cancelRemoteGeneration(requestId: String): Boolean {
        val existing = activeJobDao.findById(requestId)
        if (existing != null) {
            cancelJobWithPartialRecovery(requestId)
            return true
        }
        return try {
            hordeApi.cancelGeneration(requestId)
            true
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            false
        }
    }

    suspend fun searchCivitaiLoras(
        query: String,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
    ): List<AttachedLora> = searchCivitaiLorasPaged(
        query = query,
        allModels = allModels,
        selectedGroupIds = selectedGroupIds,
        nsfwFilter = nsfwFilter,
        pageToken = null,
    ).items

    suspend fun searchCivitaiLorasPaged(
        query: String,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
        pageToken: CivitaiSearchPageCursor? = null,
    ): CivitaiAssetSearchPage<AttachedLora> = searchCivitaiAssetsPaged(
        assetType = AssetFavoriteType.LORA,
        query = query,
        allModels = allModels,
        selectedGroupIds = selectedGroupIds,
        nsfwFilter = nsfwFilter,
        pageToken = pageToken,
        mapDto = { dto, preferredVersionId, preferredBaseModels ->
            mapCivitaiLoraDto(dto, preferredVersionId = preferredVersionId, preferredBaseModels = preferredBaseModels)
        },
        modelIdOf = { it.modelId },
        isNsfwOf = { it.isNsfw },
    )

    private suspend fun fetchCivitaiAssetVersionOrModel(
        modelId: Long,
        preferredVersionId: Long?,
        fallbackToModelIdWhenVersionMissing: Boolean,
    ): Pair<CivitaiModelDto?, CivitaiModelVersionDto?> {
        val verId = preferredVersionId?.takeIf { it > 0L }
        if (modelId <= 0L && verId == null) return null to null
        val apiKey = settingsStore.settings.first().civitaiApiKey
        val auth = apiKey.takeIf { it.isNotBlank() }?.let { "Bearer $it" }

        // Resolve by version ID first whenever a version ID is known, so we never confuse a
        // version ID with an unrelated Civitai model ID.
        if (verId != null) {
            val v = runCatchingCancellable { civitaiApi.getModelVersionById(auth, verId) }.getOrNull()
            if (v != null && (v.id == verId || v.id > 0L)) {
                val resolvedVersionId = v.id.takeIf { it > 0L } ?: verId
                val parentId = v.modelId?.takeIf { it > 0L } ?: modelId.takeIf { it > 0L }
                val parentDto = parentId?.let { pid ->
                    runCatchingCancellable { civitaiApi.getModelById(auth, pid) }.getOrNull()
                        ?.takeIf { dto -> dto.id == pid || dto.modelVersions.any { mv -> mv.id == resolvedVersionId } }
                }
                return parentDto to v.copy(id = resolvedVersionId)
            }
        }

        if (modelId > 0L && (verId == null || fallbackToModelIdWhenVersionMissing)) {
            val dto = runCatchingCancellable { civitaiApi.getModelById(auth, modelId) }.getOrNull()
            if (dto != null && (dto.id == modelId || dto.name.isNotBlank())) {
                return dto to null
            }
        }
        return null to null
    }

    suspend fun fetchCivitaiLoraById(
        modelId: Long,
        preferredVersionId: Long? = null,
    ): AttachedLora? {
        val (parentDto, versionDto) = fetchCivitaiAssetVersionOrModel(
            modelId = modelId,
            preferredVersionId = preferredVersionId,
            fallbackToModelIdWhenVersionMissing = false,
        )
        if (parentDto != null) {
            return mapCivitaiLoraDto(parentDto, preferredVersionId = versionDto?.id)
        }
        if (versionDto != null) {
            val resolvedVersionId = versionDto.id
            val parentId = versionDto.modelId?.takeIf { it > 0L } ?: modelId.takeIf { it > 0L }
            val mappedVersion = mapVersionDto(versionDto)
            val fallbackName = versionDto.model?.name?.trim()?.takeIf { it.isNotEmpty() } ?: "LoRA #$resolvedVersionId"
            return AttachedLora(
                id = "lora_${parentId ?: 0L}_$resolvedVersionId",
                modelId = parentId ?: 0L,
                name = fallbackName,
                versionName = versionDto.name.ifBlank { "v$resolvedVersionId" },
                modelVersionId = resolvedVersionId,
                baseModel = versionDto.baseModel.ifBlank { "SDXL 1.0" },
                trainedWords = versionDto.trainedWords.filter { w -> w.isNotBlank() },
                versions = listOf(mappedVersion),
                previews = mappedVersion.previews,
                description = CivitaiModelHelper.formatDescription(versionDto.description),
                isNsfw = versionDto.model?.nsfw == true,
            )
        }
        return null
    }

    suspend fun fetchCivitaiTiById(
        modelId: Long,
        preferredVersionId: Long? = null,
    ): AttachedTi? {
        val (parentDto, versionDto) = fetchCivitaiAssetVersionOrModel(
            modelId = modelId,
            preferredVersionId = preferredVersionId,
            fallbackToModelIdWhenVersionMissing = true,
        )
        if (parentDto != null) {
            return mapCivitaiTiDto(
                dto = parentDto,
                preferredBaseModels = null,
                preferredVersionId = versionDto?.id ?: preferredVersionId?.takeIf { it > 0L },
            )
        }
        if (versionDto != null) {
            val resolvedVersionId = versionDto.id
            val parentId = versionDto.modelId?.takeIf { it > 0L } ?: modelId.takeIf { it > 0L }
            val mappedVersion = mapVersionDto(versionDto)
            val fallbackName = versionDto.model?.name?.trim()?.takeIf { it.isNotEmpty() } ?: "Embedding #${parentId ?: resolvedVersionId}"
            val resolvedBaseModel = versionDto.baseModel.ifBlank { "SD 1.5" }
            return AttachedTi(
                id = "ti_${parentId ?: 0L}_$resolvedVersionId",
                modelId = parentId ?: 0L,
                modelVersionId = resolvedVersionId,
                name = fallbackName,
                versionLabel = "${versionDto.name.ifBlank { "v$resolvedVersionId" }} ($resolvedBaseModel)",
                strength = 1.0f,
                injectTi = TiInjectMode.NEGPROMPT,
                baseModel = resolvedBaseModel,
                description = CivitaiModelHelper.formatDescription(versionDto.description),
                isNsfw = versionDto.model?.nsfw == true,
                versions = listOf(mappedVersion),
                previews = mappedVersion.previews,
            )
        }
        return null
    }

    suspend fun searchCivitaiTis(
        query: String,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
    ): List<AttachedTi> = searchCivitaiTisPaged(
        query = query,
        allModels = allModels,
        selectedGroupIds = selectedGroupIds,
        nsfwFilter = nsfwFilter,
        pageToken = null,
    ).items

    suspend fun searchCivitaiTisPaged(
        query: String,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
        pageToken: CivitaiSearchPageCursor? = null,
    ): CivitaiAssetSearchPage<AttachedTi> = searchCivitaiAssetsPaged(
        assetType = AssetFavoriteType.TEXTUAL_INVERSION,
        query = query,
        allModels = allModels,
        selectedGroupIds = selectedGroupIds,
        nsfwFilter = nsfwFilter,
        pageToken = pageToken,
        mapDto = { dto, preferredVersionId, preferredBaseModels ->
            mapCivitaiTiDto(dto, preferredBaseModels = preferredBaseModels, preferredVersionId = preferredVersionId)
        },
        modelIdOf = { it.modelId },
        isNsfwOf = { it.isNsfw },
    )

    private fun civitaiGroupsFor(assetType: AssetFavoriteType): List<CivitaiBaseModelGroup> =
        when (assetType) {
            AssetFavoriteType.LORA -> HordeConstants.CIVITAI_LORA_GROUPS
            AssetFavoriteType.TEXTUAL_INVERSION -> HordeConstants.CIVITAI_TI_GROUPS
        }

    private fun civitaiApiTypesFor(assetType: AssetFavoriteType): List<String> =
        when (assetType) {
            AssetFavoriteType.LORA -> listOf("LORA", "LoCon", "DoRA")
            AssetFavoriteType.TEXTUAL_INVERSION -> listOf("TextualInversion")
        }

    private fun matchesCivitaiAssetType(assetType: AssetFavoriteType, dtoType: String?): Boolean =
        when (assetType) {
            AssetFavoriteType.LORA -> dtoType.equals("LORA", ignoreCase = true) ||
                dtoType.equals("LoCon", ignoreCase = true) ||
                dtoType.equals("DoRA", ignoreCase = true)
            AssetFavoriteType.TEXTUAL_INVERSION -> dtoType.equals("TextualInversion", ignoreCase = true)
        }

    private fun resolveCivitaiSearchBaseModels(
        assetType: AssetFavoriteType,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
    ): List<String>? {
        val groups = civitaiGroupsFor(assetType)
        val selected = if (allModels || selectedGroupIds.isEmpty()) {
            null
        } else {
            groups
                .filter { it.id in selectedGroupIds }
                .flatMap { it.apiValues }
                .distinct()
                .ifEmpty { null }
        }
        return when (assetType) {
            AssetFavoriteType.LORA -> selected
            AssetFavoriteType.TEXTUAL_INVERSION -> selected ?: groups.flatMap { it.apiValues }
        }
    }

    private suspend fun <T> searchCivitaiAssetsPaged(
        assetType: AssetFavoriteType,
        query: String,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter,
        pageToken: CivitaiSearchPageCursor?,
        mapDto: (CivitaiModelDto, preferredVersionId: Long?, preferredBaseModels: List<String>?) -> T?,
        modelIdOf: (T) -> Long,
        isNsfwOf: (T) -> Boolean,
    ): CivitaiAssetSearchPage<T> {
        val apiKey = settingsStore.settings.first().civitaiApiKey
        val auth = apiKey.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val trimmed = query.trim()
        val baseModels = resolveCivitaiSearchBaseModels(assetType, allModels, selectedGroupIds)
        val apiNsfw = nsfwFilter != TriStateNsfwFilter.SFW
        val searchLimit = if (nsfwFilter == TriStateNsfwFilter.NSFW) 40 else 20

        val pinned = mutableListOf<T>()
        val numericId = if (pageToken == null) trimmed.toLongOrNull() else null
        if (numericId != null) {
            runCatchingCancellable {
                val dto = civitaiApi.getModelById(auth, numericId)
                if (matchesCivitaiAssetType(assetType, dto.type)) {
                    mapDto(dto, null, baseModels)?.let(pinned::add)
                }
            }
            if (pinned.isEmpty()) {
                runCatchingCancellable {
                    val v = civitaiApi.getModelVersionById(auth, numericId)
                    if (matchesCivitaiAssetType(assetType, v.model?.type)) {
                        val parentId = v.modelId ?: numericId
                        val parentDto = runCatchingCancellable { civitaiApi.getModelById(auth, parentId) }.getOrNull()
                        if (parentDto != null) {
                            mapDto(parentDto, v.id, baseModels)?.let(pinned::add)
                        }
                    }
                }
            }
        }

        val searchResult = runCatchingCancellable {
            civitaiApi.searchModels(
                authHeader = auth,
                query = trimmed.ifEmpty { null },
                types = civitaiApiTypesFor(assetType),
                baseModels = baseModels,
                limit = searchLimit,
                nsfw = apiNsfw,
                cursor = pageToken?.cursor,
                page = pageToken?.page,
            )
        }
        val response = searchResult.getOrElse { error ->
            if (pinned.isNotEmpty()) {
                val filteredPinned = pinned.filter { nsfwFilter.matches(isNsfwOf(it)) }
                return CivitaiAssetSearchPage(items = filteredPinned)
            }
            return CivitaiAssetSearchPage(
                items = emptyList(),
                errorMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "Failed to load results from Civitai",
            )
        }

        val searched = response.items.mapNotNull { mapDto(it, null, baseModels) }
        val combined = LinkedHashMap<Long, T>()
        pinned.forEach { combined[modelIdOf(it)] = it }
        searched.forEach { item ->
            val id = modelIdOf(item)
            if (!combined.containsKey(id)) combined[id] = item
        }
        val filtered = combined.values.filter { nsfwFilter.matches(isNsfwOf(it)) }
        val nextToken = CivitaiSearchPaginationHelper.resolveNextCursor(
            nextCursor = response.metadata?.nextCursor,
            nextPageUrl = response.metadata?.nextPage,
            currentPage = response.metadata?.currentPage,
            totalPages = response.metadata?.totalPages,
            currentToken = pageToken,
        )
        return CivitaiAssetSearchPage(
            items = filtered,
            nextPageToken = nextToken,
            currentPage = response.metadata?.currentPage,
            totalPages = response.metadata?.totalPages,
        )
    }

    suspend fun fetchCivitaiImageMetadata(
        imageId: Long?,
        modelVersionId: Long?,
        imageUrl: String?,
    ): CivitaiPreview? =
        (fetchCivitaiImageMetadataResult(imageId, modelVersionId, imageUrl) as? CivitaiMetadataFetchResult.Found)?.preview

    suspend fun fetchCivitaiImageMetadataResult(
        imageId: Long?,
        modelVersionId: Long?,
        imageUrl: String?,
    ): CivitaiMetadataFetchResult {
        val cleanImageId = CivitaiModelHelper.extractImageId(imageId, imageUrl)
        val cleanVersionId = modelVersionId?.takeIf { it > 0L }
        if (cleanImageId == null && cleanVersionId == null) {
            return CivitaiMetadataFetchResult.NotAvailable
        }

        val apiKey = settingsStore.settings.first().civitaiApiKey
        val auth = apiKey.takeIf { it.isNotBlank() }?.let { "Bearer $it" }

        var lastError: Throwable? = null
        var matched: CivitaiImageDto? = null

        if (cleanImageId != null) {
            val response = runCatchingCancellable {
                civitaiApi.getImages(
                    authHeader = auth,
                    imageId = cleanImageId,
                    modelVersionId = null,
                    limit = 1,
                    nsfw = null,
                    browsingLevel = CIVITAI_ALL_BROWSING_LEVELS,
                    withMeta = true,
                    cursor = null,
                )
            }.onFailure { lastError = it }.getOrNull()

            if (response != null) {
                matched = response.items.firstOrNull { it.id == cleanImageId }
                    ?: if (!imageUrl.isNullOrBlank()) {
                        response.items.firstOrNull { CivitaiModelHelper.urlsMatch(it.url, imageUrl) }
                    } else {
                        null
                    }
            }
        }

        if (matched == null && cleanVersionId != null) {
            var cursor: String? = null
            val seenCursors = mutableSetOf<String>()
            for (page in 0 until MAX_CIVITAI_IMAGE_METADATA_PAGES) {
                val response = runCatchingCancellable {
                    civitaiApi.getImages(
                        authHeader = auth,
                        imageId = null,
                        modelVersionId = cleanVersionId,
                        limit = CIVITAI_IMAGE_METADATA_PAGE_LIMIT,
                        nsfw = null,
                        browsingLevel = CIVITAI_ALL_BROWSING_LEVELS,
                        withMeta = true,
                        cursor = cursor,
                    )
                }.onFailure { lastError = it }.getOrNull() ?: break

                val found = when {
                    cleanImageId != null -> response.items.firstOrNull { it.id == cleanImageId }
                        ?: if (!imageUrl.isNullOrBlank()) {
                            response.items.firstOrNull { CivitaiModelHelper.urlsMatch(it.url, imageUrl) }
                        } else {
                            null
                        }
                    !imageUrl.isNullOrBlank() -> response.items.firstOrNull {
                        CivitaiModelHelper.urlsMatch(it.url, imageUrl)
                    }
                    else -> response.items.firstOrNull()
                }
                if (found != null) {
                    matched = found
                    break
                }

                val nextCursor = response.metadata?.nextCursor?.trim()?.takeIf { it.isNotEmpty() }
                if (nextCursor == null || !seenCursors.add(nextCursor)) {
                    break
                }
                cursor = nextCursor
            }
        }

        val item = matched ?: return lastError?.let { error ->
            CivitaiMetadataFetchResult.Error(
                error.message?.takeIf { it.isNotBlank() }
                    ?: "Failed to load generation metadata from Civitai.",
            )
        } ?: CivitaiMetadataFetchResult.NotAvailable

        val parsed = CivitaiImageMetadataParser.parse(item.meta, item.width, item.height)
        return CivitaiMetadataFetchResult.Found(
            run {
                val resolvedUrl = item.url.ifBlank { imageUrl.orEmpty() }
                CivitaiPreview(
                    url = resolvedUrl,
                    isMature = item.isMature(),
                    width = item.width,
                    height = item.height,
                    imageId = item.id?.takeIf { it > 0L } ?: cleanImageId,
                    metadata = parsed,
                    metaUnavailable = parsed == null,
                    mediaType = item.type,
                    thumbnailUrl = CivitaiMediaHelper.resolveStillThumbnailUrl(resolvedUrl, item.type),
                )
            },
        )
    }

    private fun mapVersionDto(
        v: CivitaiModelVersionDto,
    ): CivitaiVersion {
        val primaryFile = v.files.firstOrNull { it.primary == true && (it.sizeKB ?: 0.0) > 0.0 }
            ?: v.files.firstOrNull { it.type.equals("Model", ignoreCase = true) && (it.sizeKB ?: 0.0) > 0.0 }
            ?: v.files.firstOrNull { (it.sizeKB ?: 0.0) > 0.0 }
        val previews = v.images.mapNotNull { img ->
            if (img.url.isBlank()) return@mapNotNull null
            CivitaiPreview(
                url = img.url,
                isMature = img.isMature(),
                width = img.width,
                height = img.height,
                imageId = CivitaiModelHelper.extractImageId(img.id, img.url),
                metadata = CivitaiImageMetadataParser.parse(img.meta, img.width, img.height),
                metaUnavailable = false,
                mediaType = img.type,
                thumbnailUrl = CivitaiMediaHelper.resolveStillThumbnailUrl(img.url, img.type),
            )
        }
        return CivitaiVersion(
            id = v.id,
            name = "${v.name} (${v.baseModel})",
            baseModel = v.baseModel,
            trainedWords = v.trainedWords.filter { w -> w.isNotBlank() },
            sizeKb = primaryFile?.sizeKB,
            description = CivitaiModelHelper.formatDescription(v.description),
            previews = previews,
        )
    }

    private data class MappedCivitaiAsset(
        val modelId: Long,
        val modelVersionId: Long,
        val name: String,
        val activeVersion: CivitaiModelVersionDto,
        val versions: List<CivitaiVersion>,
        val previews: List<CivitaiPreview>,
        val description: String,
        val isNsfw: Boolean,
    )

    private fun mapCivitaiModelDto(
        dto: CivitaiModelDto,
        preferredVersionId: Long? = null,
        preferredBaseModels: List<String>? = null,
    ): MappedCivitaiAsset? {
        val mappedVersions = dto.modelVersions.map { mapVersionDto(it) }
        val activeVersion = preferredVersionId?.let { vid ->
            dto.modelVersions.firstOrNull { it.id == vid }
        } ?: preferredBaseModels?.let { bases ->
            dto.modelVersions.firstOrNull { v -> bases.any { b -> b.equals(v.baseModel, ignoreCase = true) } }
        } ?: dto.modelVersions.firstOrNull() ?: return null

        val activeMappedVersion = mappedVersions.firstOrNull { it.id == activeVersion.id }
        val modelNsfw = dto.nsfw || (activeVersion.model?.nsfw == true)
        return MappedCivitaiAsset(
            modelId = dto.id,
            modelVersionId = activeVersion.id,
            name = dto.name,
            activeVersion = activeVersion,
            versions = mappedVersions,
            previews = activeMappedVersion?.previews.orEmpty(),
            description = CivitaiModelHelper.formatDescription(dto.description),
            isNsfw = modelNsfw,
        )
    }

    private fun mapCivitaiLoraDto(
        dto: CivitaiModelDto,
        preferredVersionId: Long? = null,
        preferredBaseModels: List<String>? = null,
    ): AttachedLora? {
        val mapped = mapCivitaiModelDto(dto, preferredVersionId, preferredBaseModels) ?: return null
        return AttachedLora(
            id = "lora_${mapped.modelId}_${mapped.modelVersionId}",
            modelId = mapped.modelId,
            name = mapped.name,
            versionName = mapped.activeVersion.name,
            modelVersionId = mapped.modelVersionId,
            strengthModel = 1.0f,
            strengthClip = 1.0f,
            baseModel = mapped.activeVersion.baseModel,
            trainedWords = mapped.activeVersion.trainedWords.filter { it.isNotBlank() },
            versions = mapped.versions,
            previews = mapped.previews,
            description = mapped.description,
            isNsfw = mapped.isNsfw,
        )
    }

    private fun mapCivitaiTiDto(
        dto: CivitaiModelDto,
        preferredBaseModels: List<String>?,
        preferredVersionId: Long? = null,
    ): AttachedTi? {
        val mapped = mapCivitaiModelDto(dto, preferredVersionId, preferredBaseModels) ?: return null
        return AttachedTi(
            id = "ti_${mapped.modelId}_${mapped.modelVersionId}",
            modelId = mapped.modelId,
            modelVersionId = mapped.modelVersionId,
            name = mapped.name,
            versionLabel = "${mapped.activeVersion.name} (${mapped.activeVersion.baseModel})",
            strength = 1.0f,
            injectTi = TiInjectMode.NEGPROMPT,
            baseModel = mapped.activeVersion.baseModel,
            description = mapped.description,
            isNsfw = mapped.isNsfw,
            versions = mapped.versions,
            previews = mapped.previews,
        )
    }

    suspend fun saveModelDefaults(
        modelName: String,
        steps: Int,
        sampler: String,
        scheduler: String,
        clipSkip: Int,
    ) {
        modelDefaultsDao.upsert(
            ModelDefaultsEntity(
                modelName = modelName,
                steps = steps,
                sampler = sampler,
                scheduler = scheduler,
                clipSkip = clipSkip,
            ),
        )
    }

    suspend fun resetModelDefaults(modelName: String) {
        modelDefaultsDao.deleteByModelName(modelName)
    }

    suspend fun submitGeneration(spec: StudioSubmissionSpec): List<ActiveJobEntity> {
        val plan = SubmissionQueueCoordinator.planStudioSubmission(spec)
        return SubmissionQueueCoordinator.persistAtomically(
            plan = plan,
            runInTransaction = { block -> database.withTransaction { block() } },
            insertJobs = { jobs -> activeJobDao.upsertAll(jobs) },
            insertHistory = { entries -> promptHistoryDao.upsertAll(entries) },
        )
    }

    suspend fun submitRawGenerationPayloads(
        spec: StudioSubmissionSpec,
        rawPayloadJsons: List<String>,
    ): List<ActiveJobEntity> {
        val plan = SubmissionQueueCoordinator.planRawSubmission(
            spec = spec,
            rawPayloadJsons = rawPayloadJsons,
            json = json,
        )
        return SubmissionQueueCoordinator.persistAtomically(
            plan = plan,
            runInTransaction = { block -> database.withTransaction { block() } },
            insertJobs = { jobs -> activeJobDao.upsertAll(jobs) },
            insertHistory = { entries -> promptHistoryDao.upsertAll(entries) },
        )
    }

    suspend fun enqueueReroll(image: SavedImage): ActiveJobEntity {
        val entity = ActiveJobFactory.buildRerollJob(
            image = image,
            json = json,
            prettyJson = prettyJson,
        )
        activeJobDao.upsert(entity)
        return entity
    }

    suspend fun resubmitJob(
        job: HordeJob,
        keepSameSeed: Boolean,
        overrideNsfw: Boolean? = null,
        overrideCensorNsfw: Boolean? = null,
        overrideClipSkip: Int? = null,
    ): ActiveJobEntity {
        val existingEntity = activeJobDao.findById(job.id)
        val entity = ActiveJobFactory.buildResubmitJob(
            job = job,
            existingEntity = existingEntity,
            keepSameSeed = keepSameSeed,
            overrideNsfw = overrideNsfw,
            overrideCensorNsfw = overrideCensorNsfw,
            overrideClipSkip = overrideClipSkip,
            json = json,
            prettyJson = prettyJson,
        )
        activeJobDao.upsert(entity)
        return entity
    }

    suspend fun hasAvailableDispatchSlot(): Boolean {
        val maxConcurrent = ConcurrentRequestPolicy.clampLimit(
            settingsStore.settings.first().maxConcurrentRequests,
        )
        val inFlightCount = SubmissionQueueCoordinator.countInFlightServerRequests(
            activeJobDao.getTrackedForPollingSummaries(),
        )
        return ConcurrentRequestPolicy.canDispatchMore(maxConcurrent, inFlightCount)
    }

    suspend fun dispatchLocalQueuedJob(job: ActiveJobEntity): JobPollNotification? = dispatchMutex.withLock {
        val currentJob = activeJobDao.findById(job.id) ?: return@withLock null
        if (currentJob.status != JobStatus.LOCAL_QUEUED.name || currentJob.dismissed) {
            return@withLock null
        }

        val maxConcurrent = ConcurrentRequestPolicy.clampLimit(
            settingsStore.settings.first().maxConcurrentRequests,
        )
        val inFlightCount = SubmissionQueueCoordinator.countInFlightServerRequests(
            activeJobDao.getTrackedForPollingSummaries(),
        )
        if (!ConcurrentRequestPolicy.canDispatchMore(maxConcurrent, inFlightCount)) {
            return@withLock null
        }

        val (storedPayload, apiPayload) = runCatching {
            val parsedObj = json.parseToJsonElement(currentJob.submittedPayloadJson).jsonObject
            val normalizedStored = StyleContractEngine.normalizeSubmissionPayload(parsedObj)
            val outboundApi = StyleContractEngine.prepareApiSubmissionPayload(normalizedStored)
            normalizedStored to outboundApi
        }.getOrElse { err ->
            val msg = err.message ?: "Invalid request payload"
            val failedWarnings = GenerationLifecycleClassifier.resolveWarningsForTransition(
                previousStatus = JobStatus.fromStorage(currentJob.status),
                previousProcessing = currentJob.processing,
                nextStatus = JobStatus.FAILED,
                finished = currentJob.finished,
                warnings = decodeWarnings(currentJob.warningsJson),
            )
            activeJobDao.upsert(
                currentJob.copy(
                    status = JobStatus.FAILED.name,
                    processing = 0,
                    waitTimeSeconds = 0,
                    errorMessage = msg,
                    warningsJson = encodeWarnings(failedWarnings),
                ),
            )
            return@withLock JobPollNotification(title = "Generation request failed", body = msg)
        }

        val paramsObj = apiPayload["params"]?.let { runCatching { it.jsonObject }.getOrNull() }
        val reqWidth = paramsObj?.get("width")?.jsonPrimitive?.intOrNull ?: currentJob.width
        val reqHeight = paramsObj?.get("height")?.jsonPrimitive?.intOrNull ?: currentJob.height
        val reqSteps = paramsObj?.get("steps")?.jsonPrimitive?.intOrNull ?: currentJob.steps
        val reqCount = paramsObj?.get("n")?.jsonPrimitive?.intOrNull ?: currentJob.total.coerceAtLeast(1)

        val inFlightEmbeddedCount = activeJobDao.getTrackedForPollingSummaries().count { summary ->
            val st = JobStatus.fromStorage(summary.status)
            !summary.dismissed &&
                st.isRunnable &&
                st != JobStatus.LOCAL_QUEUED &&
                JobAuthSource.fromStorage(summary.authSource) == JobAuthSource.EMBEDDED_SHARED
        }
        val (dispatchAuthSource, explicitApiKey, limitViolation) = sharedKeyManager
            ?.resolveDispatchAuthSource(
                width = reqWidth,
                height = reqHeight,
                steps = reqSteps,
                imageCount = reqCount,
                inFlightEmbeddedCount = inFlightEmbeddedCount,
            ) ?: Triple(JobAuthSource.USER, null, null)

        // Default behavior holds excess shared-key requests locally queued rather than silently spending personal kudos.
        if (dispatchAuthSource.isSharedKey && limitViolation != null && explicitApiKey == null) {
            val holdMessage = limitViolation.message
            if (currentJob.errorMessage != holdMessage) {
                activeJobDao.upsert(currentJob.copy(errorMessage = holdMessage))
            }
            return@withLock null
        }

        val storedPayloadJson = prettyJson.encodeToString(JsonObject.serializer(), storedPayload)
        val submitResult = runCatchingCancellable {
            submitAsyncForAuth(apiPayload, dispatchAuthSource, explicitApiKey)
        }
        val resp = submitResult.getOrNull()
        if (resp != null && resp.id.isNotBlank()) {
            pollingScheduler.clearSubmitRetries(currentJob.id)
            val warnings = resp.warnings.map { w ->
                RequestWarning(code = w.code, message = w.message)
            }
            val warningsJson = json.encodeToString(ListSerializer(RequestWarning.serializer()), warnings)
            val noWorkerWarning = warnings.firstOrNull { it.code.equals("NoAvailableWorker", ignoreCase = true) }
            val warningNotice = noWorkerWarning?.message?.takeIf { it.isNotBlank() }
                ?: warnings.firstOrNull()?.message?.takeIf { it.isNotBlank() }
            var shouldCancelRemote = false
            database.withTransaction {
                val latest = activeJobDao.findById(currentJob.id)
                if (latest == null || latest.status == JobStatus.FAILED.name || latest.dismissed) {
                    shouldCancelRemote = true
                    return@withTransaction
                }
                val nextStatus = when {
                    latest.status == JobStatus.PAUSED.name -> JobStatus.PAUSED.name
                    noWorkerWarning != null -> JobStatus.WAITING_IMPOSSIBLE.name
                    else -> JobStatus.QUEUED.name
                }
                activeJobDao.deleteById(currentJob.id)
                activeJobDao.upsert(
                    latest.copy(
                        id = resp.id,
                        requestId = resp.id,
                        status = nextStatus,
                        waitTimeSeconds = 15,
                        queuePosition = 0,
                        submittedPayloadJson = storedPayloadJson,
                        errorMessage = warningNotice,
                        warningsJson = warningsJson,
                        authSource = dispatchAuthSource.storageKey,
                    ),
                )
            }
            if (dispatchAuthSource == JobAuthSource.EMBEDDED_SHARED && !shouldCancelRemote) {
                sharedKeyManager?.recordEmbeddedKeyDispatched()
            }
            if (shouldCancelRemote) {
                runCatchingCancellable { cancelGenerationForAuth(resp.id, dispatchAuthSource, explicitApiKey) }
            }
            return@withLock null
        }

        val err = submitResult.exceptionOrNull()
        if (httpStatusCodeOrNull(err) == 429) {
            val retryAfterMs = (err as? HttpException)?.response()?.headers()?.get("Retry-After")
                ?.let { HordeRateLimitGovernor.parseRetryAfterMs(it, System.currentTimeMillis()) }
            val keepRetrying = pollingScheduler.recordSubmit429(
                jobId = currentJob.id,
                nowMs = monoClockMs(),
                headerDelayMs = retryAfterMs,
            )
            if (keepRetrying) {
                return@withLock null
            }
        } else {
            pollingScheduler.clearSubmitRetries(currentJob.id)
        }

        val message = formatSubmissionError(err)
        val failedWarnings = GenerationLifecycleClassifier.resolveWarningsForTransition(
            previousStatus = JobStatus.fromStorage(currentJob.status),
            previousProcessing = currentJob.processing,
            nextStatus = JobStatus.FAILED,
            finished = currentJob.finished,
            warnings = decodeWarnings(currentJob.warningsJson),
        )
        var shouldNotify = true
        database.withTransaction {
            val latest = activeJobDao.findById(currentJob.id)
            if (latest == null || latest.status == JobStatus.FAILED.name || latest.dismissed) {
                shouldNotify = false
                return@withTransaction
            }
            activeJobDao.upsert(
                latest.copy(
                    status = JobStatus.FAILED.name,
                    processing = 0,
                    waitTimeSeconds = 0,
                    submittedPayloadJson = storedPayloadJson,
                    errorMessage = message,
                    warningsJson = encodeWarnings(failedWarnings),
                ),
            )
        }
        return@withLock if (shouldNotify) {
            JobPollNotification(
                title = "Generation request failed",
                body = message,
            )
        } else {
            null
        }
    }

    suspend fun checkJobProgress(jobId: String): GenerationCheckDto {
        val authSource = activeJobDao.findById(jobId)?.authSource
            ?.let { JobAuthSource.fromStorage(it) }
            ?: JobAuthSource.USER
        return checkGenerationForAuth(jobId, authSource)
    }

    suspend fun fetchFullStatusAndSave(job: ActiveJobEntity, partialFromCancel: Boolean = false): Int {
        val lockKey = job.requestId.ifBlank { job.id }
        return persistenceCoordinator.withRequestLock(lockKey) {
            val statusDto: GenerationStatusDto = getGenerationStatusForAuth(job.id, JobAuthSource.fromStorage(job.authSource))
            persistGenerationsFromStatus(job, statusDto, partialFromCancel).savedCount
        }
    }

    suspend fun cancelJobWithPartialRecovery(jobId: String): Int {
        val initialJob = activeJobDao.findById(jobId) ?: return 0
        val lockKey = initialJob.requestId.ifBlank { initialJob.id }
        return persistenceCoordinator.withRequestLock(lockKey) {
            val job = activeJobDao.findById(jobId) ?: return@withRequestLock 0
            if (job.status == JobStatus.LOCAL_QUEUED.name || job.requestId.isBlank()) {
                val cancelledWarnings = GenerationLifecycleClassifier.resolveWarningsForTransition(
                    previousStatus = JobStatus.fromStorage(job.status),
                    previousProcessing = job.processing,
                    nextStatus = JobStatus.FAILED,
                    finished = 0,
                    warnings = decodeWarnings(job.warningsJson),
                )
                activeJobDao.upsert(
                    job.copy(
                        status = JobStatus.FAILED.name,
                        processing = 0,
                        waitTimeSeconds = 0,
                        errorMessage = "Cancelled",
                        warningsJson = encodeWarnings(cancelledWarnings),
                    ),
                )
                return@withRequestLock 0
            }
            val jobAuthSource = JobAuthSource.fromStorage(job.authSource)
            val statusDto = try {
                cancelGenerationForAuth(jobId, jobAuthSource)
            } catch (firstErr: Throwable) {
                if (firstErr is CancellationException) throw firstErr
                if (httpStatusCode(firstErr) == 429) {
                    val retryAfterMs = (firstErr as? HttpException)?.response()?.headers()?.get("Retry-After")
                        ?.let { HordeRateLimitGovernor.parseRetryAfterMs(it, System.currentTimeMillis()) }
                        ?: 5_000L
                    delay(retryAfterMs.coerceIn(1_000L, 15_000L))
                    try {
                        cancelGenerationForAuth(jobId, jobAuthSource)
                    } catch (retryErr: Throwable) {
                        if (retryErr is CancellationException) throw retryErr
                        return@withRequestLock handleCancelFailure(job, retryErr)
                    }
                } else {
                    return@withRequestLock handleCancelFailure(job, firstErr)
                }
            }
            val persistResult = persistGenerationsFromStatus(job, statusDto, partialFromCancel = true)
            val savedCount = persistResult.savedCount
            val finalFinished = maxOf(job.finished, savedCount)
            val nextStatus = if (finalFinished > 0) JobStatus.CANCELLED_PARTIAL else JobStatus.FAILED
            val errorMessage = when {
                persistResult.hasBlocks -> persistResult.errorMessage()
                finalFinished > 0 -> null
                else -> "Cancelled"
            }
            val resolvedWarnings = GenerationLifecycleClassifier.resolveWarningsForTransition(
                previousStatus = JobStatus.fromStorage(job.status),
                previousProcessing = job.processing,
                nextStatus = nextStatus,
                finished = finalFinished,
                warnings = decodeWarnings(job.warningsJson),
            )
            activeJobDao.upsert(
                job.copy(
                    status = nextStatus.name,
                    finished = finalFinished,
                    processing = 0,
                    waitTimeSeconds = 0,
                    seed = persistResult.resolvedSeed.ifBlank { job.seed },
                    errorMessage = errorMessage,
                    warningsJson = encodeWarnings(resolvedWarnings),
                ),
            )
            savedCount
        }
    }

    private suspend fun handleCancelFailure(job: ActiveJobEntity, t: Throwable): Int {
        if (isHttp404(t)) {
            val expiredTransition = GenerationLifecycleClassifier.classify(job.toProgressState(), PollApiOutcome.NotFound)
            activeJobDao.upsert(job.applying(expiredTransition, dismissed = false))
            return 0
        }
        val transient = GenerationLifecycleClassifier.classify(
            job.toProgressState(),
            PollApiOutcome.TransientFailure(formatPollingError(t), httpStatusCode(t)),
        )
        activeJobDao.upsert(job.applying(transient))
        return 0
    }

    suspend fun pollVisibleRunnableJob(job: ActiveJobEntity): JobPollNotification? =
        pollJob(job = job, isDismissedSync = false)

    suspend fun pollWeightedJob(job: ActiveJobEntity): JobPollNotification? =
        pollJob(job = job, isDismissedSync = job.dismissed)

    suspend fun cleanupDismissedLocalOrTerminalJobs() {
        val dismissedJobs = activeJobDao.getDismissed()
        for (job in dismissedJobs) {
            val status = JobStatus.fromStorage(job.status)
            if ((job.requestId.isBlank() || status == JobStatus.LOCAL_QUEUED) && status.isTerminal) {
                activeJobDao.deleteById(job.id)
            }
        }
    }

    suspend fun reconcileActiveJobsWithFindUser(
        activeServerJobs: List<ActiveJobEntity>,
    ): List<JobPollNotification> {
        val key = settingsStore.settings.first().hordeApiKey
        if (AuthMode.inferFromKey(key) != AuthMode.USER_KEY) {
            return emptyList()
        }
        val candidates = activeServerJobs.filter { job ->
            val status = JobStatus.fromStorage(job.status)
            job.requestId.isNotBlank() && status.isRunnable && status != JobStatus.LOCAL_QUEUED
        }
        if (candidates.isEmpty()) return emptyList()

        onInvalidateCacheCategory?.invoke("user")
        val userDto = runCatchingCancellable { hordeApi.findUser() }.getOrNull() ?: return emptyList()
        val activeImageIds = userDto.activeGenerations?.image?.toSet().orEmpty()

        val nowWall = System.currentTimeMillis()
        val missingFromActive = candidates.filter { job ->
            job.requestId !in activeImageIds && (nowWall - job.createdAtMillis) >= 3_000L
        }
        if (missingFromActive.isEmpty()) return emptyList()

        val notifications = mutableListOf<JobPollNotification>()
        for (job in missingFromActive) {
            harvestJobAfterReconcile(job)?.let(notifications::add)
        }
        return notifications
    }

    private suspend fun harvestJobAfterReconcile(job: ActiveJobEntity): JobPollNotification? {
        val lockKey = job.requestId.ifBlank { job.id }
        return persistenceCoordinator.withRequestLock(lockKey) {
            val currentJob = activeJobDao.findById(job.id) ?: job
            val currentStatus = JobStatus.fromStorage(currentJob.status)
            if (currentStatus.isTerminal && !currentJob.dismissed) {
                return@withRequestLock null
            }
            val isDismissedSync = currentJob.dismissed
            when (val statusResult = fetchStatusOutcome(currentJob.requestId.ifBlank { currentJob.id }, JobAuthSource.fromStorage(currentJob.authSource))) {
                is GenerationFetchResult.NotFound -> {
                    if (isDismissedSync && currentStatus.isTerminal) {
                        activeJobDao.deleteById(currentJob.id)
                        return@withRequestLock null
                    }
                    val expired = GenerationLifecycleClassifier.classify(
                        currentJob.toProgressState(),
                        PollApiOutcome.NotFound,
                    )
                    activeJobDao.upsert(
                        currentJob.applying(
                            transition = expired,
                            dismissed = false,
                            dismissedAtFinishedCount = 0,
                        ),
                    )
                    expiredNotification(expired)
                }

                is GenerationFetchResult.TransientFailure -> {
                    if (statusResult.httpCode == 429) {
                        pollingScheduler.deferJob(currentJob.id, monoClockMs() + 15_000L)
                    }
                    null
                }

                is GenerationFetchResult.Success -> {
                    val syntheticCheck = GenerationLifecycleClassifier.classify(
                        currentJob.toProgressState(),
                        PollApiOutcome.Success(statusResult.data.toSnapshot()),
                    )
                    val resolution = resolveStatusPollTransition(
                        currentJob = currentJob,
                        currentStatus = currentStatus,
                        checkTransition = syntheticCheck,
                        statusDto = statusResult.data,
                    )
                    if (isDismissedSync) {
                        val newFinishedArrived = shouldResurfaceDismissedJob(
                            currentJob.dismissedAtFinishedCount,
                            resolution.finalFinished,
                        )
                        val becameTerminal = !currentStatus.isTerminal && resolution.resolvedTransition.isTerminal
                        if (!newFinishedArrived && !becameTerminal) {
                            return@withRequestLock null
                        }
                    } else if (!resolution.statusTransition.isTerminal) {
                        activeJobDao.upsert(
                            currentJob.applying(
                                transition = resolution.resolvedTransition,
                                seed = resolution.resolvedSeed,
                            ),
                        )
                        return@withRequestLock null
                    }

                    val autoClear = !isDismissedSync &&
                        resolution.resolvedTransition.nextStatus == JobStatus.COMPLETED &&
                        settingsStore.settings.first().autoClearCompletedQueue
                    activeJobDao.upsert(
                        currentJob.applying(
                            transition = resolution.resolvedTransition,
                            dismissed = autoClear,
                            dismissedAtFinishedCount = if (autoClear) resolution.finalFinished else 0,
                            seed = resolution.resolvedSeed,
                        ),
                    )
                    buildPolledStatusNotification(
                        job = currentJob,
                        resolution = resolution,
                        isDismissedSync = isDismissedSync,
                    )
                }
            }
        }
    }

    suspend fun syncDismissedJobs(): List<JobPollNotification> {
        val dismissedJobs = activeJobDao.getDismissed()
        val notifications = mutableListOf<JobPollNotification>()
        for (job in dismissedJobs) {
            pollJob(job = job, isDismissedSync = true)?.let(notifications::add)
        }
        return notifications
    }

    private suspend fun pollJob(
        job: ActiveJobEntity,
        isDismissedSync: Boolean,
    ): JobPollNotification? {
        val lockKey = job.requestId.ifBlank { job.id }
        return persistenceCoordinator.withRequestLock(lockKey) {
            val currentJob = activeJobDao.findById(job.id) ?: job
            val currentStatus = JobStatus.fromStorage(currentJob.status)
            if (isDismissedSync) {
                if (currentJob.requestId.isBlank() || currentStatus == JobStatus.LOCAL_QUEUED) {
                    if (currentStatus.isTerminal) {
                        activeJobDao.deleteById(currentJob.id)
                    }
                    return@withRequestLock null
                }
            } else if (!currentStatus.isRunnable) {
                return@withRequestLock null
            }

            val checkOutcome = fetchCheckOutcome(currentJob.requestId.ifBlank { currentJob.id }, JobAuthSource.fromStorage(currentJob.authSource))
            if (checkOutcome is PollApiOutcome.TransientFailure && checkOutcome.httpCode == 429) {
                pollingScheduler.deferJob(currentJob.id, monoClockMs() + 15_000L)
                return@withRequestLock null
            }
            if (isDismissedSync) {
                if (checkOutcome is PollApiOutcome.NotFound) {
                    if (currentStatus.isTerminal) {
                        activeJobDao.deleteById(currentJob.id)
                        return@withRequestLock null
                    }
                    val expired = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), PollApiOutcome.NotFound)
                    activeJobDao.upsert(
                        currentJob.applying(
                            transition = expired,
                            dismissed = false,
                            dismissedAtFinishedCount = 0,
                            studioDismissed = false,
                        ),
                    )
                    return@withRequestLock expiredNotification(expired)
                }
                if (checkOutcome !is PollApiOutcome.Success) {
                    return@withRequestLock null
                }
            }

            val checkTransition = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), checkOutcome)
            if (isDismissedSync) {
                val snapshot = (checkOutcome as PollApiOutcome.Success).snapshot
                val newFinishedArrived = shouldResurfaceDismissedJob(currentJob.dismissedAtFinishedCount, snapshot.finished)
                val becameTerminal = !currentStatus.isTerminal && checkTransition.isTerminal
                if (!newFinishedArrived && !becameTerminal) {
                    return@withRequestLock null
                }
            } else if (!checkTransition.shouldFetchFullStatus) {
                val nextExpired = checkTransition.nextStatus == JobStatus.EXPIRED
                    val updated = currentJob.applying(
                        transition = checkTransition,
                        dismissed = if (nextExpired) false else currentJob.dismissed,
                        studioDismissed = if (nextExpired) false else currentJob.studioDismissed,
                    )
                    activeJobDao.upsert(updated)
                    return@withRequestLock if (nextExpired) {
                        expiredNotification(checkTransition.copy(errorMessage = updated.errorMessage))
                } else {
                    null
                }
            }

            when (val statusResult = fetchStatusOutcome(currentJob.requestId.ifBlank { currentJob.id }, JobAuthSource.fromStorage(currentJob.authSource))) {
                is GenerationFetchResult.NotFound -> {
                    if (isDismissedSync) return@withRequestLock null
                        val expired = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), PollApiOutcome.NotFound)
                        val updated = currentJob.applying(expired, dismissed = false, studioDismissed = false)
                        activeJobDao.upsert(updated)
                        expiredNotification(expired.copy(errorMessage = updated.errorMessage))
                }

                is GenerationFetchResult.TransientFailure -> {
                    if (statusResult.httpCode == 429) {
                        pollingScheduler.deferJob(currentJob.id, monoClockMs() + 15_000L)
                        return@withRequestLock null
                    }
                    if (isDismissedSync) return@withRequestLock null
                    val unobservable = GenerationLifecycleClassifier.classify(
                        currentJob.toProgressState(),
                        PollApiOutcome.TransientFailure(statusResult.message, statusResult.httpCode),
                    )
                    activeJobDao.upsert(currentJob.applying(unobservable))
                    null
                }

                is GenerationFetchResult.Success -> {
                    val resolution = resolveStatusPollTransition(
                        currentJob = currentJob,
                        currentStatus = currentStatus,
                        checkTransition = checkTransition,
                        statusDto = statusResult.data,
                    )
                    if (!isDismissedSync && !resolution.statusTransition.isTerminal) {
                        // Contradictory check vs status: keep non-terminal classified state and preserve progress.
                        activeJobDao.upsert(
                            currentJob.applying(
                                transition = resolution.resolvedTransition,
                                seed = resolution.resolvedSeed,
                            ),
                        )
                        return@withRequestLock null
                    }

                    val autoClear = !isDismissedSync &&
                        resolution.resolvedTransition.nextStatus == JobStatus.COMPLETED &&
                        settingsStore.settings.first().autoClearCompletedQueue
                    activeJobDao.upsert(
                        currentJob.applying(
                            transition = resolution.resolvedTransition,
                            dismissed = autoClear,
                            dismissedAtFinishedCount = if (autoClear) resolution.finalFinished else 0,
                            studioDismissed = autoClear,
                            seed = resolution.resolvedSeed,
                        ),
                    )
                    buildPolledStatusNotification(
                        job = currentJob,
                        resolution = resolution,
                        isDismissedSync = isDismissedSync,
                    )
                }
            }
        }
    }

    private data class PolledStatusResolution(
        val statusTransition: ClassifiedJobTransition,
        val resolvedTransition: ClassifiedJobTransition,
        val persistResult: PersistGenerationsResult,
        val finalFinished: Int,
        val resolvedSeed: String,
    )

    private suspend fun resolveStatusPollTransition(
        currentJob: ActiveJobEntity,
        currentStatus: JobStatus,
        checkTransition: ClassifiedJobTransition,
        statusDto: GenerationStatusDto,
    ): PolledStatusResolution {
        val statusTransition = GenerationLifecycleClassifier.classify(
            currentJob.toProgressState(),
            PollApiOutcome.Success(statusDto.toSnapshot()),
        )
        val partialFromCancel = currentStatus == JobStatus.CANCELLED_PARTIAL ||
            currentStatus == JobStatus.FAILED ||
            statusTransition.nextStatus == JobStatus.FAILED ||
            statusTransition.nextStatus == JobStatus.CANCELLED_PARTIAL
        val persistResult = persistGenerationsFromStatus(
            job = currentJob,
            statusDto = statusDto,
            partialFromCancel = partialFromCancel,
        )
        val saved = persistResult.savedCount
        // Censored/CSAM placeholders must not count as successfully completed generations.
        val finalFinished = if (persistResult.hasBlocks) {
            maxOf(currentJob.finished, saved)
        } else {
            maxOf(currentJob.finished, checkTransition.finished, statusTransition.finished, saved)
        }
        val resolvedSeed = persistResult.resolvedSeed.ifBlank { currentJob.seed }
        val resolvedTransition = when {
            !statusTransition.isTerminal -> statusTransition.copy(
                finished = finalFinished,
                errorMessage = persistResult.errorMessage() ?: statusTransition.errorMessage,
            )
            persistResult.allBlocked -> statusTransition.copy(
                nextStatus = JobStatus.FAILED,
                finished = finalFinished,
                errorMessage = persistResult.errorMessage() ?: "Censored NSFW",
            )
            statusTransition.nextStatus == JobStatus.FAILED ||
                statusTransition.nextStatus == JobStatus.CANCELLED_PARTIAL -> statusTransition.copy(
                nextStatus = if (finalFinished > 0) JobStatus.CANCELLED_PARTIAL else JobStatus.FAILED,
                finished = finalFinished,
                errorMessage = persistResult.errorMessage() ?: statusTransition.errorMessage,
            )
            else -> statusTransition.copy(
                finished = finalFinished,
                errorMessage = persistResult.errorMessage() ?: statusTransition.errorMessage,
            )
        }
        return PolledStatusResolution(
            statusTransition = statusTransition,
            resolvedTransition = resolvedTransition,
            persistResult = persistResult,
            finalFinished = finalFinished,
            resolvedSeed = resolvedSeed,
        )
    }

    private fun expiredNotification(transition: ClassifiedJobTransition): JobPollNotification =
        JobPollNotification(
            title = "Generation expired",
            body = transition.errorMessage ?: "Request expired from API",
        )

    private fun buildPolledStatusNotification(
        job: ActiveJobEntity,
        resolution: PolledStatusResolution,
        isDismissedSync: Boolean,
    ): JobPollNotification? {
        val persistResult = resolution.persistResult
        val resolvedTransition = resolution.resolvedTransition
        val finalFinished = resolution.finalFinished
        val saved = persistResult.savedCount
        val blockNotice = persistResult.errorMessage()

        if (isDismissedSync) {
            return when {
                resolvedTransition.nextStatus == JobStatus.FAILED -> JobPollNotification(
                    title = if (persistResult.allBlocked) "Generation blocked" else "Generation failed",
                    body = resolvedTransition.errorMessage ?: "Workers could not process this request.",
                )
                saved > 0 || persistResult.hasBlocks -> JobPollNotification(
                    title = when {
                        blockNotice != null && saved > 0 ->
                            "Saved $saved image(s); ${persistResult.blockedCount} blocked"
                        blockNotice != null -> "Generation blocked"
                        else -> "New result for request"
                    },
                    body = blockNotice ?: "${job.modelsJoined.replace("||", ", ")} · $finalFinished/${job.total}",
                )
                else -> null
            }
        }

        if (persistResult.allBlocked) {
            return JobPollNotification(
                title = "Generation blocked",
                body = blockNotice ?: "Censored NSFW",
            )
        }

        if (resolvedTransition.nextStatus == JobStatus.FAILED ||
            resolvedTransition.nextStatus == JobStatus.CANCELLED_PARTIAL
        ) {
            val failBody = when {
                finalFinished > 0 && persistResult.hasBlocks ->
                    "Saved $finalFinished image(s); ${persistResult.blockedCount} blocked"
                finalFinished > 0 -> "Saved $finalFinished image(s) before stop."
                blockNotice != null -> blockNotice
                else -> resolution.statusTransition.errorMessage ?: "Workers could not process this request."
            }
            return JobPollNotification(
                title = if (finalFinished > 0) "Partial images saved" else "Generation failed",
                body = failBody,
            )
        }

        if (saved == 0 && blockNotice == null) return null
        return JobPollNotification(
            title = when {
                saved > 0 && blockNotice != null ->
                    "Saved $saved image(s); ${persistResult.blockedCount} blocked"
                saved > 0 -> "Saved $saved WebP image(s)"
                else -> "Generation blocked"
            },
            body = blockNotice ?: job.modelsJoined.replace("||", ", "),
        )
    }

    suspend fun dismissJob(jobId: String) {
        val job = activeJobDao.findById(jobId) ?: return
        activeJobDao.dismissById(job.id, job.finished)
    }

    suspend fun dismissJobFromStudio(jobId: String) {
        val job = activeJobDao.findById(jobId) ?: return
        if (JobStatus.fromStorage(job.status).isError) {
            activeJobDao.dismissFromStudioById(job.id)
        } else {
            activeJobDao.dismissById(job.id, job.finished)
        }
    }

    suspend fun clearCompletedJobs() {
        activeJobDao.dismissCompleted()
    }

    /**
     * Result of attempting to persist generations from a status payload.
     * Censored NSFW / CSAM placeholder images are never written to storage or
     * [saved_images]; counts and reasons are reported so the job can surface under Errors.
     */
    data class PersistGenerationsResult(
        val savedCount: Int,
        val censoredCount: Int = 0,
        val csamCount: Int = 0,
        val resolvedSeed: String = "",
    ) {
        val blockedCount: Int get() = censoredCount + csamCount

        /** True when the payload had only censored/CSAM placeholders and nothing was saved. */
        val allBlocked: Boolean
            get() = savedCount == 0 && blockedCount > 0

        val hasBlocks: Boolean get() = blockedCount > 0

        /**
         * User-facing error / notice text. Null when nothing was blocked.
         * Includes counts when more than one generation was blocked.
         */
        fun errorMessage(): String? {
            if (!hasBlocks) return null
            val parts = mutableListOf<String>()
            if (csamCount > 0) {
                parts += if (csamCount == 1) "CSAM blocked" else "CSAM blocked ($csamCount)"
            }
            if (censoredCount > 0) {
                parts += if (censoredCount == 1) "Censored NSFW" else "Censored NSFW ($censoredCount)"
            }
            return parts.joinToString("; ")
        }
    }

    suspend fun persistGenerationsFromStatus(
        job: ActiveJobEntity,
        statusDto: GenerationStatusDto,
        partialFromCancel: Boolean,
    ): PersistGenerationsResult {
        val settings = settingsStore.settings.first()
        var newlySaved = 0
        var censoredCount = 0
        var csamCount = 0
        var capturedSeed = job.seed.trim().ifBlank { StyleContractEngine.extractSeedFromPayload(job.submittedPayloadJson) }
        for (gen: GeneratedImageDto in statusDto.generations) {
            if (capturedSeed.isBlank() && gen.seed.isNotBlank()) {
                capturedSeed = gen.seed.trim()
            }
            val blockReason = gen.galleryBlockReason()
            if (blockReason != null) {
                // Discard the white-on-black placeholder entirely — do not download or store.
                if (blockReason == "CSAM blocked") csamCount++ else censoredCount++
                continue
            }
            if (gen.img.isBlank()) continue
            val statusMeta = json.encodeToString(GeneratedImageDto.serializer(), gen)
            val createdAtMillis = System.currentTimeMillis()
            val outcome = persistenceCoordinator.persistGenerationIdempotently(
                generationId = gen.id,
                existsInDb = { id -> savedImageDao.findByGenerationId(id) != null },
                downloadBytes = { downloadGenerationBytes(gen.img) },
                saveFile = { rawBytes ->
                    storageManager.saveGeneratedWebp(
                        rawBytes = rawBytes,
                        generationId = gen.id,
                        requestId = job.requestId,
                        prompt = job.prompt,
                        negativePrompt = job.negativePrompt,
                        model = gen.model.ifBlank { job.modelsJoined.split("||").firstOrNull().orEmpty() },
                        seed = gen.seed,
                        steps = job.steps,
                        cfg = job.cfg,
                        clipSkip = job.clipSkip,
                        sampler = job.sampler,
                        scheduler = job.scheduler,
                        width = job.width,
                        height = job.height,
                        settings = settings,
                        requestJson = job.submittedPayloadJson,
                        statusMetadataJson = statusMeta,
                        styleId = job.styleId,
                        styleName = job.styleName,
                        rawPrompt = job.rawPrompt,
                        rawNegativePrompt = job.rawNegativePrompt,
                        createdAtMillis = createdAtMillis,
                    )
                },
                insertInDbTransaction = { stored ->
                    database.withTransaction {
                        val existing = savedImageDao.findByGenerationId(gen.id)
                        if (existing != null) return@withTransaction false
                        val rowId = savedImageDao.insertIgnore(
                            SavedImageEntity(
                                id = "img_${gen.id}",
                                requestId = job.requestId,
                                generationId = gen.id,
                                fileUri = stored.uriString,
                                prompt = job.prompt,
                                negativePrompt = job.negativePrompt,
                                model = gen.model.ifBlank { job.modelsJoined.split("||").firstOrNull().orEmpty() },
                                seed = gen.seed,
                                steps = job.steps,
                                cfg = job.cfg,
                                clipSkip = job.clipSkip,
                                sampler = job.sampler,
                                scheduler = job.scheduler,
                                width = job.width,
                                height = job.height,
                                destinationLabel = stored.destinationLabel,
                                isFavorite = false,
                                partialFromCancel = partialFromCancel,
                                requestJson = job.submittedPayloadJson,
                                statusMetadataJson = statusMeta,
                                createdAtMillis = createdAtMillis,
                                styleId = job.styleId,
                                styleName = job.styleName,
                                rawPrompt = job.rawPrompt,
                                rawNegativePrompt = job.rawNegativePrompt,
                                apiNsfw = gen.isApiNsfw(),
                            ),
                        )
                        rowId != -1L
                    }
                },
                deleteFile = { uriString ->
                    storageManager.deleteBackedFile(uriString)
                },
            )

            if (outcome is GenerationPersistOutcome.NewlyPersisted) {
                newlySaved++
            }
        }
        return PersistGenerationsResult(
            savedCount = newlySaved,
            censoredCount = censoredCount,
            csamCount = csamCount,
            resolvedSeed = capturedSeed,
        )
    }

    private suspend fun downloadGenerationBytes(imgField: String): ByteArray? = withContext(Dispatchers.IO) {
        if (imgField.startsWith("http://") || imgField.startsWith("https://")) {
            val req = HordeRateLimiterInterceptor.sanitizePresignedDownloadRequest(
                Request.Builder().url(imgField).build(),
            )
            return@withContext runCatchingCancellable {
                downloadOkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.bytes()
                }
            }.getOrNull()
        }
        runCatching { Base64.decode(imgField, Base64.DEFAULT) }.getOrNull()
    }

    suspend fun toggleHistoryFavorite(id: String, fav: Boolean) = promptHistoryDao.setFavorite(id, fav)
    suspend fun toggleImageFavorite(id: String, fav: Boolean) = savedImageDao.setFavorite(id, fav)
    suspend fun setSavedImageNsfwOverride(id: String, override: Boolean?) = savedImageDao.setNsfwOverride(id, override)

    suspend fun deleteSavedImage(image: SavedImage, deleteBackingFile: Boolean) {
        savedImageDao.deleteById(image.id)
        if (deleteBackingFile) {
            storageManager.deleteBackedFile(image.fileUri)
        }
    }

    data class ExternalMoveBatchResult(
        val movedCount: Int,
        val failedCount: Int,
    )

    suspend fun moveImageToExternalStorage(image: SavedImage): String? {
        if (!storageManager.isInternalImageUri(image.fileUri)) return null
        val settings = settingsStore.settings.first()
        return moveInternalImageUriToExternal(
            id = image.id,
            currentFileUri = image.fileUri,
            settings = settings,
        )?.destinationLabel
    }

    suspend fun moveAllInternalImagesToExternalStorage(): Int =
        moveAllInternalImagesToExternalStorageReport().movedCount

    suspend fun moveAllInternalImagesToExternalStorageReport(): ExternalMoveBatchResult {
        val settings = settingsStore.settings.first()
        val all = savedImageDao.getAll()
        var movedCount = 0
        var failedCount = 0
        for (entity in all) {
            if (!storageManager.isInternalImageUri(entity.fileUri)) continue
            val moved = moveInternalImageUriToExternal(
                id = entity.id,
                currentFileUri = entity.fileUri,
                settings = settings,
            )
            if (moved != null) {
                movedCount++
            } else {
                failedCount++
            }
        }
        return ExternalMoveBatchResult(
            movedCount = movedCount,
            failedCount = failedCount,
        )
    }

    private suspend fun moveInternalImageUriToExternal(
        id: String,
        currentFileUri: String,
        settings: AppSettings,
    ): StoredWebpResult? = storageManager.moveInternalImageToExternal(currentFileUri, settings) { external ->
        updateImageExternalUri(
            id = id,
            expectedFileUri = currentFileUri,
            external = external,
        )
    }

    private suspend fun updateImageExternalUri(
        id: String,
        expectedFileUri: String,
        external: StoredWebpResult,
    ): Boolean = database.withTransaction {
        savedImageDao.updateFileLocationIfMatching(
            id = id,
            expectedFileUri = expectedFileUri,
            fileUri = external.uriString,
            destinationLabel = external.destinationLabel,
        ) > 0
    }

    suspend fun syncNoMediaFiles() {
        val settings = settingsStore.settings.first()
        storageManager.syncNoMediaFiles(settings)
    }

    suspend fun pauseQueue() = activeJobDao.pauseAllActive()
    suspend fun resumeQueue() {
        database.withTransaction {
            activeJobDao.resumeAllLocalPaused()
            activeJobDao.resumeAllServerPaused()
        }
    }

    private fun formatSubmissionError(t: Throwable?): String =
        formatApiError(t, "submission error")

    internal fun formatApiError(t: Throwable?, fallbackLabel: String = "API error"): String {
        if (t is HttpException) {
            val parsed = parseHttpErrorBody(t)
            if (parsed.code == 429) {
                val retryAfterSec = t.response()?.headers()?.get("Retry-After")
                    ?.let { HordeRateLimitGovernor.parseRetryAfterMs(it, System.currentTimeMillis()) }
                    ?.let { ((it + 999L) / 1000L).coerceAtLeast(1L) }
                val waitHint = if (retryAfterSec != null) " Retry in ~${retryAfterSec}s." else " Please wait a moment and try again."
                return parsed.message?.let { "Rate limited (HTTP 429): $it$waitHint" }
                    ?: "Rate limited by AI Horde (HTTP 429).$waitHint"
            }
            return parsed.message?.let { "HTTP ${parsed.code}: $it" }
                ?: "HTTP ${parsed.code} $fallbackLabel"
        }
        return t?.message ?: "Network error"
    }

    suspend fun getTrackedJobsForPolling(): List<ActiveJobEntity> = activeJobDao.getTrackedForPolling()

    suspend fun updateJobRecord(job: ActiveJobEntity) = activeJobDao.upsert(job)

    suspend fun getAssetFavorites(): List<AssetFavorite> =
        AssetFavoritePolicy.deduplicate(assetFavoriteDao.getAll().map { it.toDomain() })

    suspend fun findAssetFavorite(id: String): AssetFavorite? = assetFavoriteDao.findById(id)?.toDomain()

    suspend fun isAssetFavorite(type: AssetFavoriteType, modelId: Long, modelVersionId: Long): Boolean =
        assetFavoriteDao.findExisting(type.name, modelId, modelVersionId) != null

    suspend fun saveLoraFavorite(
        lora: AttachedLora,
        customName: String? = null,
        strengthModel: Float = lora.strengthModel,
        strengthClip: Float = lora.strengthClip,
    ): AssetFavorite.Lora {
        val displayName = (customName ?: lora.name).trim()
        val existing = assetFavoriteDao.findExisting(AssetFavoriteType.LORA.name, lora.modelId, lora.modelVersionId)
        val nextSortOrder = existing?.sortOrder ?: (assetFavoriteDao.getAll().maxOfOrNull { it.sortOrder }?.plus(1) ?: 0)
        val candidate = AssetFavorite.Lora(
            id = existing?.id ?: UUID.randomUUID().toString(),
            modelId = lora.modelId,
            modelVersionId = lora.modelVersionId,
            name = displayName,
            assetName = lora.name,
            versionLabel = lora.versionName,
            baseModel = lora.baseModel,
            strengthModel = strengthModel,
            strengthClip = strengthClip,
            sourceUrl = if (lora.modelId > 0) "https://civitai.com/models/${lora.modelId}?modelVersionId=${lora.modelVersionId}" else "",
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            sortOrder = nextSortOrder,
            isAvailable = existing?.isAvailable ?: (lora.modelId > 0L),
            isNsfw = lora.isNsfw,
            displayInStudio = existing?.displayInStudio ?: false,
        )
        val validated = AssetFavoritePolicy.validate(candidate).getOrThrow() as AssetFavorite.Lora
        assetFavoriteDao.upsert(validated.toEntity())
        return validated
    }

    suspend fun saveTiFavorite(
        ti: AttachedTi,
        customName: String? = null,
        triggerText: String? = null,
        strength: Float = ti.strength,
    ): AssetFavorite.TextualInversion {
        val displayName = (customName ?: ti.name).trim()
        val rawTrigger = triggerText?.trim() ?: TemplatePrompts.formatEmbeddingSnippet(ti.modelId, strength)
        val existing = assetFavoriteDao.findExisting(AssetFavoriteType.TEXTUAL_INVERSION.name, ti.modelId, ti.modelVersionId)
        val nextSortOrder = existing?.sortOrder ?: (assetFavoriteDao.getAll().maxOfOrNull { it.sortOrder }?.plus(1) ?: 0)
        val candidate = AssetFavorite.TextualInversion(
            id = existing?.id ?: UUID.randomUUID().toString(),
            modelId = ti.modelId,
            modelVersionId = ti.modelVersionId,
            name = displayName,
            assetName = ti.name,
            versionLabel = ti.versionLabel,
            baseModel = ti.baseModel,
            triggerText = rawTrigger,
            strength = strength,
            sourceUrl = if (ti.modelId > 0) "https://civitai.com/models/${ti.modelId}" else "",
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            sortOrder = nextSortOrder,
            isAvailable = existing?.isAvailable ?: (ti.modelId > 0L),
            isNsfw = ti.isNsfw,
            displayInStudio = existing?.displayInStudio ?: false,
        )
        val validated = AssetFavoritePolicy.validate(candidate).getOrThrow() as AssetFavorite.TextualInversion
        assetFavoriteDao.upsert(validated.toEntity())
        return validated
    }

    suspend fun updateAssetFavorite(favorite: AssetFavorite) {
        val validated = AssetFavoritePolicy.validate(favorite).getOrThrow()
        assetFavoriteDao.upsert(validated.toEntity())
    }

    suspend fun markAssetFavoriteAvailability(id: String, available: Boolean) {
        val existing = assetFavoriteDao.findById(id) ?: return
        assetFavoriteDao.upsert(existing.copy(isAvailable = available))
    }

    suspend fun moveAssetFavorite(id: String, delta: Int) {
        if (delta == 0) return
        database.withTransaction {
            val all = AssetFavoritePolicy.deduplicate(assetFavoriteDao.getAll().map { it.toDomain() })
            val index = all.indexOfFirst { it.id == id }
            if (index < 0) return@withTransaction
            val targetIndex = (index + delta).coerceIn(0, all.lastIndex)
            if (targetIndex == index) return@withTransaction
            val reordered = all.toMutableList()
            val moved = reordered.removeAt(index)
            reordered.add(targetIndex, moved)
            val updatedEntities = reordered.mapIndexed { orderIdx, fav ->
                when (fav) {
                    is AssetFavorite.Lora -> fav.copy(sortOrder = orderIdx)
                    is AssetFavorite.TextualInversion -> fav.copy(sortOrder = orderIdx)
                }.toEntity()
            }
            assetFavoriteDao.upsertAll(updatedEntities)
        }
    }

    suspend fun deleteAssetFavorite(id: String) {
        assetFavoriteDao.deleteById(id)
    }

    suspend fun deleteAssetFavoriteByAsset(type: AssetFavoriteType, modelId: Long, modelVersionId: Long) {
        val existing = assetFavoriteDao.findExisting(type.name, modelId, modelVersionId)
        if (existing != null) {
            assetFavoriteDao.deleteById(existing.id)
        }
    }

    suspend fun exportDatabaseToUri(
        uri: Uri,
        includeApiKeys: Boolean = false,
    ): DatabaseSyncCounts = withContext(Dispatchers.IO) {
        val snapshot = captureDatabaseSnapshot()
        val currentSettings = settingsStore.settings.first()
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = snapshot.history,
            modelDefaults = snapshot.defaults,
            savedImages = snapshot.images,
            activeJobs = snapshot.jobs,
            assetFavorites = snapshot.favorites,
            settings = currentSettings,
            includeApiKeys = includeApiKeys,
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        val outStream = context.contentResolver.openOutputStream(uri)
            ?: error("Unable to open destination file")
        outStream.use { out ->
            out.write(encoded.toByteArray(Charsets.UTF_8))
        }
        val apiKeysIncluded = includeApiKeys && (
            bundle.appSettings?.hordeApiKey != null ||
                bundle.appSettings?.civitaiApiKey != null
            )
        DatabaseSyncCounts(
            promptHistoryCount = snapshot.history.size,
            modelDefaultsCount = snapshot.defaults.size,
            savedImagesCount = snapshot.images.size,
            activeJobsCount = snapshot.jobs.size,
            assetFavoritesCount = snapshot.favorites.size,
            apiKeysIncluded = apiKeysIncluded,
        )
    }

    suspend fun importDatabaseFromUri(uri: Uri, replaceExisting: Boolean): DatabaseSyncCounts =
        withContext(Dispatchers.IO) {
            DatabaseBackupCache.pruneBackupFiles(context.cacheDir)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to open backup file")
            val bundle = if (DatabaseBackupCodec.isSqliteDatabaseBytes(bytes)) {
                val tempDb = DatabaseBackupCache.createTempFile(context.cacheDir)
                try {
                    tempDb.writeBytes(bytes)
                    DatabaseBackupCodec.readSqliteFile(tempDb)
                } finally {
                    DatabaseBackupCache.deleteWithSidecars(tempDb)
                }
            } else {
                DatabaseBackupCodec.decodeJson(bytes.toString(Charsets.UTF_8))
            }

            // Validate the entire bundle before touching any storage. A bad backup is rejected
            // here with a clear error; neither Room nor DataStore is modified.
            DatabaseBackupCodec.validateBackupBundle(bundle)

            val importSnapshot = bundle.toRoomSnapshot()

            // Validate and compute the settings patch before touching Room so that a bad
            // settings section cannot leave the database partially modified with no settings
            // change applied. In replace mode the backup settings fully replace current
            // portable settings; in merge mode they are overlaid on current values.
            val mergedSettings: AppSettings? = bundle.appSettings?.let { settingsDto ->
                val current = settingsStore.settings.first()
                val base = if (replaceExisting) AppSettings(
                    hordeApiKey = current.hordeApiKey,
                    civitaiApiKey = current.civitaiApiKey,
                    launcherIcon = current.launcherIcon,
                    storageMode = current.storageMode,
                    safTreeUri = current.safTreeUri,
                    safFolderLabel = current.safFolderLabel,
                    keepImagesInInternalStorage = current.keepImagesInInternalStorage,
                    appStorageVolumePath = current.appStorageVolumePath,
                    appStorageVolumeLabel = current.appStorageVolumeLabel,
                    useSeparateActivities = current.useSeparateActivities,
                    collapsibleSections = current.collapsibleSections,
                    stylesPickerFilter = current.stylesPickerFilter,
                    modelsPickerFilter = current.modelsPickerFilter,
                    galleryFilter = current.galleryFilter,
                    onboardingCompleted = current.onboardingCompleted,
                    aiNoticeDismissed = current.aiNoticeDismissed,
                    notificationPromptShown = current.notificationPromptShown,
                    dismissedNewsItemId = current.dismissedNewsItemId,
                    lastNotifiedNewsItemId = current.lastNotifiedNewsItemId,
                    backgroundCollectorLastEnabled = current.backgroundCollectorLastEnabled,
                    sharedKeyEnabled = current.sharedKeyEnabled,
                    sharedKeyAutoOverflow = current.sharedKeyAutoOverflow,
                    sharedKeyMetadataJson = current.sharedKeyMetadataJson,
                    sharedKeyNoticeDismissedKey = current.sharedKeyNoticeDismissedKey,
                ) else current
                DatabaseBackupCodec.mergeSettings(settingsDto, base)
            }

            // For replace mode, snapshot the current Room contents before writing so we can
            // attempt a rollback if the subsequent DataStore write fails. The snapshot is taken
            // inside a read transaction to get a consistent view.
            val roomSnapshot: RoomSnapshot? = if (replaceExisting && mergedSettings != null) {
                database.withTransaction { captureDatabaseSnapshot() }
            } else {
                null
            }

            if (replaceExisting) {
                replaceAllDatabaseTables(importSnapshot)
            } else {
                writeDatabaseTables(importSnapshot, clearExisting = false)
            }

            // Apply portable settings atomically (single DataStore edit) after the Room
            // transaction succeeds. If DataStore fails and we have a Room snapshot (replace
            // mode), attempt a best-effort rollback of Room before rethrowing so the user
            // is not left with new DB data and old settings. The rollback itself may fail
            // (e.g. disk full); that failure is logged but does not suppress the original error.
            //
            // In merge mode (no snapshot) a DataStore failure after a successful Room upsert
            // leaves the upserted rows in place. The additive nature of a merge means partial
            // state is recoverable on retry; a rollback attempt is not warranted.
            val restoreHordeKey = !bundle.appSettings?.hordeApiKey.isNullOrBlank()
            val restoreCivitaiKey = !bundle.appSettings?.civitaiApiKey.isNullOrBlank()
            var settingsApplied = false
            if (mergedSettings != null) {
                runCatchingCancellable {
                    settingsStore.applyPortableSettings(
                        merged = mergedSettings,
                        restoreHordeApiKey = restoreHordeKey,
                        restoreCivitaiApiKey = restoreCivitaiKey,
                    )
                }
                    .onSuccess { settingsApplied = true }
                    .onFailure { dsErr ->
                        if (roomSnapshot != null) {
                            var rollbackFailed = false
                            runCatchingCancellable {
                                replaceAllDatabaseTables(roomSnapshot)
                            }.onFailure { rollbackErr ->
                                rollbackFailed = true
                                Log.w(
                                    "HordecraftRepo",
                                    "Room rollback failed after DataStore write error — " +
                                        "database may be in partially-imported state. " +
                                        "DataStore error: ${dsErr.message}",
                                    rollbackErr,
                                )
                            }
                            if (rollbackFailed) {
                                throw IllegalStateException(
                                    "Import failed: settings write error and database rollback also failed. " +
                                        "App data may be in a partially-imported state.",
                                    dsErr,
                                )
                            }
                        }
                        throw dsErr
                    }
            }

            DatabaseSyncCounts(
                promptHistoryCount = importSnapshot.history.size,
                modelDefaultsCount = importSnapshot.defaults.size,
                savedImagesCount = importSnapshot.images.size,
                activeJobsCount = importSnapshot.jobs.size,
                assetFavoritesCount = importSnapshot.favorites.size,
                settingsApplied = settingsApplied,
                apiKeysRestored = settingsApplied && (restoreHordeKey || restoreCivitaiKey),
            )
        }

    private suspend fun captureDatabaseSnapshot(): RoomSnapshot = RoomSnapshot(
        history = promptHistoryDao.getAll(),
        defaults = modelDefaultsDao.getAll(),
        images = savedImageDao.getAll(),
        jobs = activeJobDao.getAll(),
        favorites = assetFavoriteDao.getAll(),
    )

    internal suspend fun replaceAllDatabaseTables(bundle: DatabaseBackupBundle) {
        replaceAllDatabaseTables(bundle.toRoomSnapshot())
    }

    private suspend fun replaceAllDatabaseTables(snapshot: RoomSnapshot) {
        writeDatabaseTables(snapshot, clearExisting = true)
    }

    private suspend fun writeDatabaseTables(snapshot: RoomSnapshot, clearExisting: Boolean) {
        database.withTransaction {
            if (clearExisting) {
                promptHistoryDao.deleteAll()
                modelDefaultsDao.deleteAll()
                savedImageDao.deleteAll()
                activeJobDao.deleteAll()
                assetFavoriteDao.deleteAll()
            }
            if (snapshot.history.isNotEmpty()) promptHistoryDao.upsertAll(snapshot.history)
            if (snapshot.defaults.isNotEmpty()) modelDefaultsDao.upsertAll(snapshot.defaults)
            if (snapshot.images.isNotEmpty()) savedImageDao.upsertAll(snapshot.images)
            if (snapshot.jobs.isNotEmpty()) activeJobDao.upsertAll(snapshot.jobs)
            if (snapshot.favorites.isNotEmpty()) assetFavoriteDao.upsertAll(snapshot.favorites)
        }
    }

    private fun DatabaseBackupBundle.toRoomSnapshot(): RoomSnapshot = RoomSnapshot(
        history = promptHistory,
        defaults = modelDefaults,
        images = savedImages,
        jobs = activeJobs,
        favorites = AssetFavoritePolicy
            .deduplicate(assetFavorites.map { it.toDomain() })
            .map { it.toEntity() },
    )

    suspend fun importExternalImage(uri: Uri, meta: ParsedImageMetadata): SavedImage = withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open image stream")
        val genId = UUID.randomUUID().toString().replace("-", "").take(16)
        val modelLabel = meta.model?.ifBlank { null } ?: "Imported (${meta.generatorSource})"
        val cleanRequestJson = meta.rawPayloadJson?.takeIf { it.isNotBlank() } ?: meta.rawMetadataText
        val importStatusJson = buildImportStatusJson(meta)
        val effectiveCreatedAtMillis = ImageMetadataTimestamp.normalizeEpochMillis(meta.timestampMillis)
            ?: System.currentTimeMillis()
        val stored = storageManager.saveGeneratedWebp(
            rawBytes = rawBytes,
            generationId = genId,
            requestId = "imported_$genId",
            prompt = meta.prompt,
            negativePrompt = meta.negativePrompt,
            model = modelLabel,
            seed = meta.seed ?: "",
            steps = meta.steps ?: 20,
            cfg = meta.cfg ?: 7.0f,
            clipSkip = meta.clipSkip ?: 1,
            sampler = meta.sampler ?: "k_euler",
            scheduler = meta.scheduler ?: "karras",
            width = meta.width ?: 512,
            height = meta.height ?: 512,
            settings = settings,
            requestJson = cleanRequestJson,
            statusMetadataJson = importStatusJson,
            styleId = meta.styleId,
            styleName = meta.styleName,
            rawPrompt = meta.rawPrompt,
            rawNegativePrompt = meta.rawNegativePrompt,
            generatorName = meta.generatorSource.ifBlank { "External Image" },
            createdAtMillis = effectiveCreatedAtMillis,
        )
        val entity = SavedImageEntity(
            id = "img_$genId",
            requestId = "imported_$genId",
            generationId = genId,
            fileUri = stored.uriString,
            prompt = meta.prompt,
            negativePrompt = meta.negativePrompt,
            model = modelLabel,
            seed = meta.seed ?: "",
            steps = meta.steps ?: 20,
            cfg = meta.cfg ?: 7.0f,
            clipSkip = meta.clipSkip ?: 1,
            sampler = meta.sampler ?: "k_euler",
            scheduler = meta.scheduler ?: "karras",
            width = meta.width ?: 512,
            height = meta.height ?: 512,
            destinationLabel = stored.destinationLabel,
            isFavorite = false,
            partialFromCancel = false,
            requestJson = cleanRequestJson,
            statusMetadataJson = importStatusJson,
            createdAtMillis = effectiveCreatedAtMillis,
            styleId = meta.styleId,
            styleName = meta.styleName,
            rawPrompt = meta.rawPrompt,
            rawNegativePrompt = meta.rawNegativePrompt,
            apiNsfw = HordeNsfwDetector.isNsfwStatusJson(importStatusJson),
        )
        try {
            savedImageDao.upsert(entity)
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                runCatching { storageManager.deleteBackedFile(stored.uriString) }
            }
            throw t
        }
        entity.toDomain()
    }

    private suspend inline fun <T> callGenerationApi(block: () -> T): GenerationFetchResult<T> =
        try {
            GenerationFetchResult.Success(block())
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (isHttp404(t)) {
                GenerationFetchResult.NotFound
            } else {
                GenerationFetchResult.TransientFailure(formatPollingError(t), httpStatusCode(t))
            }
        }

    private suspend fun resolveKeyForAuthSource(authSource: JobAuthSource): String? =
        if (authSource.isSharedKey) sharedKeyManager?.resolveApiKeyForJob(authSource) else null

    private suspend fun submitAsyncForAuth(
        payload: JsonObject,
        authSource: JobAuthSource,
        explicitKey: String?,
    ): AsyncRequestResponseDto = if (authSource.isSharedKey && !explicitKey.isNullOrBlank()) {
        hordeApi.submitAsyncWithKey(payload, explicitKey)
    } else {
        hordeApi.submitAsync(payload)
    }

    private suspend fun checkGenerationForAuth(
        jobId: String,
        authSource: JobAuthSource,
    ): GenerationCheckDto {
        val explicitKey = resolveKeyForAuthSource(authSource)
        return if (!explicitKey.isNullOrBlank()) {
            hordeApi.checkGenerationWithKey(jobId, explicitKey)
        } else {
            hordeApi.checkGeneration(jobId)
        }
    }

    private suspend fun getGenerationStatusForAuth(
        jobId: String,
        authSource: JobAuthSource,
    ): GenerationStatusDto {
        val explicitKey = resolveKeyForAuthSource(authSource)
        return if (!explicitKey.isNullOrBlank()) {
            hordeApi.getGenerationStatusWithKey(jobId, explicitKey)
        } else {
            hordeApi.getGenerationStatus(jobId)
        }
    }

    private suspend fun cancelGenerationForAuth(
        jobId: String,
        authSource: JobAuthSource,
        preResolvedKey: String? = null,
    ): GenerationStatusDto {
        val explicitKey = preResolvedKey ?: resolveKeyForAuthSource(authSource)
        return if (!explicitKey.isNullOrBlank()) {
            hordeApi.cancelGenerationWithKey(jobId, explicitKey)
        } else {
            hordeApi.cancelGeneration(jobId)
        }
    }

    private suspend fun fetchCheckOutcome(
        jobId: String,
        authSource: JobAuthSource = JobAuthSource.USER,
    ): PollApiOutcome =
        when (val result = callGenerationApi { checkGenerationForAuth(jobId, authSource) }) {
            is GenerationFetchResult.Success -> PollApiOutcome.Success(result.data.toSnapshot())
            GenerationFetchResult.NotFound -> PollApiOutcome.NotFound
            is GenerationFetchResult.TransientFailure -> PollApiOutcome.TransientFailure(result.message, result.httpCode)
        }

    private suspend fun fetchStatusOutcome(
        jobId: String,
        authSource: JobAuthSource = JobAuthSource.USER,
    ): GenerationFetchResult<GenerationStatusDto> =
        callGenerationApi { getGenerationStatusForAuth(jobId, authSource) }

    private fun decodeWarnings(warningsJson: String): List<RequestWarning> =
        if (warningsJson.isBlank() || warningsJson == "[]") {
            emptyList()
        } else {
            runCatching {
                json.decodeFromString(ListSerializer(RequestWarning.serializer()), warningsJson)
            }.getOrDefault(emptyList())
        }

    private fun encodeWarnings(warnings: List<RequestWarning>): String =
        if (warnings.isEmpty()) {
            "[]"
        } else {
            json.encodeToString(ListSerializer(RequestWarning.serializer()), warnings)
        }

    private fun ActiveJobEntity.toProgressState(): JobProgressState = JobProgressState(
        status = JobStatus.fromStorage(status),
        total = total,
        finished = finished,
        processing = processing,
        waitTimeSeconds = waitTimeSeconds,
        queuePosition = queuePosition,
        hasRequestId = requestId.isNotBlank(),
        errorMessage = errorMessage,
        warnings = decodeWarnings(warningsJson),
        hasRequestMetadata = !LiveGenerationParser.isEmptyPayloadJson(submittedPayloadJson) ||
            !LiveGenerationParser.isFallbackPrompt(prompt, requestId.ifBlank { id }),
    )

    private fun ActiveJobEntity.applying(
        transition: ClassifiedJobTransition,
        dismissed: Boolean = this.dismissed,
        dismissedAtFinishedCount: Int = this.dismissedAtFinishedCount,
        studioDismissed: Boolean = this.studioDismissed,
        seed: String = this.seed,
    ): ActiveJobEntity {
        val resolvedWarnings = GenerationLifecycleClassifier.resolveWarningsForTransition(
            previousStatus = JobStatus.fromStorage(status),
            previousProcessing = processing,
            nextStatus = transition.nextStatus,
            finished = transition.finished,
            warnings = decodeWarnings(warningsJson),
        )
        val updated = copy(
            status = transition.nextStatus.name,
            finished = transition.finished,
            processing = transition.processing,
            waitTimeSeconds = transition.waitTimeSeconds,
            queuePosition = transition.queuePosition,
            seed = seed.ifBlank { this.seed },
            errorMessage = transition.errorMessage,
            warningsJson = encodeWarnings(resolvedWarnings),
            dismissed = dismissed,
            dismissedAtFinishedCount = dismissedAtFinishedCount,
            studioDismissed = studioDismissed,
        )
        return ActiveJobFactory.preserveLocalMetadata(existing = this, incoming = updated)
    }

    private fun httpStatusCodeOrNull(t: Throwable?): Int? =
        (t as? HttpException)?.code()

    private fun httpStatusCode(t: Throwable): Int? =
        (t as? HttpException)?.code()

    private fun formatPollingError(t: Throwable): String {
        val code = httpStatusCode(t)
        return if (code != null) {
            "API HTTP $code (retrying)"
        } else {
            "Network unreachable (retrying)"
        }
    }

    private fun isHttp404(t: Throwable): Boolean =
        t is HttpException && t.code() == 404

    private sealed interface GenerationFetchResult<out T> {
        data class Success<T>(val data: T) : GenerationFetchResult<T>
        data object NotFound : GenerationFetchResult<Nothing>
        data class TransientFailure(val message: String, val httpCode: Int? = null) : GenerationFetchResult<Nothing>
    }

    data class JobPollNotification(
        val title: String,
        val body: String,
    )

    data class LiveGenerationsFetchResult(
        val authMode: AuthMode,
        val items: List<LiveRemoteGeneration> = emptyList(),
        val textRequestIds: List<String> = emptyList(),
        val alchemyRequestIds: List<String> = emptyList(),
        val errorMessage: String? = null,
        val rateLimited: Boolean = false,
    )

    data class OutsideCollectionSummary(
        val fetchResult: LiveGenerationsFetchResult,
        val adoptedRequestIds: List<String> = emptyList(),
    ) {
        val adoptedCount: Int
            get() = adoptedRequestIds.size
    }

    /** Snapshot of Room table contents taken before a replace-mode import. Used for rollback. */
    private data class RoomSnapshot(
        val history: List<PromptHistoryEntity>,
        val defaults: List<ModelDefaultsEntity>,
        val images: List<SavedImageEntity>,
        val jobs: List<ActiveJobEntity>,
        val favorites: List<AssetFavoriteEntity> = emptyList(),
    )

    suspend fun transferKudos(recipientUsernameOrId: String, amount: Long): Double = withContext(Dispatchers.IO) {
        val payload = TransferKudosRequestDto(
            username = recipientUsernameOrId,
            amount = amount,
        )
        executeWithAdbLogging("kudos transfer") {
            hordeApi.transferKudos(payload).transferred
        }
    }

    suspend fun updateUserProfile(
        userId: Long,
        username: String? = null,
        contact: String? = null,
        publicWorkers: Boolean? = null,
    ): ModifyUserDto = withContext(Dispatchers.IO) {
        val payload = UpdateUserRequestDto(
            username = username,
            contact = contact,
            publicWorkers = publicWorkers,
        )
        val updated = executeWithAdbLogging("user profile update") {
            hordeApi.updateUser(userId, payload)
        }
        updated.publicWorkers?.let { enabled ->
            settingsStore.setPublicWorkersStatus(userId, enabled)
        }
        updated
    }

    suspend fun moderateUser(
        userId: Long,
        patch: UserModerationPatch,
        isOwnUser: Boolean = false,
    ): ModifyUserDto = withContext(Dispatchers.IO) {
        require(userId > 0L) { "Valid user ID is required" }
        val validationError = HordeManagementPolicy.validateUserModerationPatch(patch)
        require(validationError == null) { validationError ?: "Invalid moderation update" }
        val cleanUsername = patch.username
            ?.let { HordeManagementPolicy.extractEditableUsername(it, userId).trim() }
        val payload = UpdateUserRequestDto(
            username = cleanUsername,
            contact = patch.contact?.trim(),
            publicWorkers = patch.publicWorkers,
            kudos = patch.kudosDelta,
            concurrency = patch.concurrency,
            proxiedConcurrency = patch.proxiedConcurrency,
            usageMultiplier = patch.usageMultiplier,
            workerInvited = patch.workerInvited,
            monthlyKudos = patch.monthlyKudos,
            trusted = patch.trusted,
            moderator = patch.moderator,
            customizer = patch.customizer,
            vpn = patch.vpn,
            service = patch.service,
            education = patch.education,
            special = patch.special,
            flagged = patch.flagged,
            filtered = patch.filtered,
            resetSuspicion = patch.resetSuspicion,
            generateProxyPasskey = patch.generateProxyPasskey,
            adminComment = patch.adminComment?.trim(),
        )
        val updated = executeWithAdbLogging("moderate user #$userId") {
            hordeApi.updateUser(userId, payload)
        }
        if (isOwnUser) {
            updated.publicWorkers?.let { enabled ->
                settingsStore.setPublicWorkersStatus(userId, enabled)
            }
        }
        updated
    }

    suspend fun fetchSharedKeys(knownIds: List<String>? = null): List<HordeSharedKey> = withContext(Dispatchers.IO) {
        val ids = knownIds ?: executeWithAdbLogging("fetch user shared key IDs") {
            hordeApi.findUser().sharedkeyIds.orEmpty()
        }
        ids.distinct().mapNotNull { id ->
            try {
                executeWithAdbLogging("fetch shared key $id") {
                    hordeApi.getSharedKey(id).toDomain()
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                val unwrapped = (t.cause as? HttpException) ?: (t as? HttpException)
                if (unwrapped?.code() == 404) null else throw t
            }
        }
    }

    suspend fun createSharedKey(
        name: String,
        kudos: Long? = null,
        expiryDays: Int? = null,
        maxImagePixels: Long? = null,
        maxImageSteps: Int? = null,
        maxTextTokens: Int? = null,
    ): HordeSharedKey = withContext(Dispatchers.IO) {
        // Omit expiry from payload when unset per user specification (@EncodeDefault(NEVER))
        val payload = SharedKeyUpsertRequestDto(
            name = name.trim(),
            kudos = kudos,
            expiry = expiryDays,
            maxImagePixels = maxImagePixels,
            maxImageSteps = maxImageSteps,
            maxTextTokens = maxTextTokens,
        )
        executeWithAdbLogging("create shared key") {
            hordeApi.createSharedKey(payload).toDomain()
        }
    }

    suspend fun updateSharedKey(
        id: String,
        name: String? = null,
        kudos: Long? = null,
        expiryDays: Int? = null,
        maxImagePixels: Long? = null,
        maxImageSteps: Int? = null,
        maxTextTokens: Int? = null,
    ): HordeSharedKey = withContext(Dispatchers.IO) {
        val payload = SharedKeyUpsertRequestDto(
            name = name?.trim(),
            kudos = kudos,
            expiry = expiryDays,
            maxImagePixels = maxImagePixels,
            maxImageSteps = maxImageSteps,
            maxTextTokens = maxTextTokens,
        )
        executeWithAdbLogging("update shared key") {
            hordeApi.updateSharedKey(id, payload).toDomain()
        }
    }

    suspend fun deleteSharedKey(id: String): String = withContext(Dispatchers.IO) {
        executeWithAdbLogging("delete shared key") {
            hordeApi.deleteSharedKey(id).message
        }
    }

    suspend fun fetchMyWorkers(): List<HordeWorker> = withContext(Dispatchers.IO) {
        try {
            val collected = mutableListOf<WorkerDetailsDto>()
            var cursor: String? = null
            var pages = 0
            do {
                val page = executeWithAdbLogging("fetch my workers") {
                    hordeApi.getMyWorkers(limit = 50, cursor = cursor)
                }
                collected += page.workers
                cursor = page.nextCursor
                pages++
            } while (!cursor.isNullOrBlank() && pages < 20)
            collected.map { it.toDomain() }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val http = (t.cause as? HttpException) ?: (t as? HttpException)
            if (http?.code() == 404) {
                val user = executeWithAdbLogging("find user for workers fallback") { hordeApi.findUser() }
                user.workerIds.orEmpty().distinct().mapNotNull { workerId ->
                    runCatchingCancellable { fetchWorkerDetail(workerId) }.getOrNull()
                }
            } else {
                throw t
            }
        }
    }

    suspend fun fetchWorkerDetail(workerId: String): HordeWorker = withContext(Dispatchers.IO) {
        executeWithAdbLogging("fetch worker $workerId") {
            hordeApi.getWorker(workerId).toDomain()
        }
    }

    suspend fun fetchAllWorkersPage(
        cursor: String? = null,
        limit: Int = 50,
        type: String? = null,
        nameContains: String? = null,
        online: Boolean? = null,
        ownerId: Long? = null,
        teamId: String? = null,
        model: String? = null,
        sort: String? = null,
    ): WorkerDirectoryPage = withContext(Dispatchers.IO) {
        val cleanType = type?.trim()?.takeIf { it.isNotEmpty() }
        val cleanName = nameContains?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
        val cleanOwnerId = ownerId?.takeIf { it >= 0L }
        val cleanTeamId = teamId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanModel = model?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSort = sort?.trim()?.takeIf { it.isNotEmpty() }
        try {
            val page = executeWithAdbLogging("fetch workers page") {
                hordeApi.getWorkersPage(
                    limit = limit,
                    cursor = cursor,
                    type = cleanType,
                    nameContains = cleanName,
                    online = online,
                    ownerId = cleanOwnerId,
                    teamId = cleanTeamId,
                    model = cleanModel,
                    sort = cleanSort,
                )
            }
            val mapped = page.workers.map { it.toDomain() }
            WorkerDirectoryPage(
                workers = mapped,
                nextCursor = page.nextCursor,
                total = if (page.total > 0) page.total else mapped.size,
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val http = (t.cause as? HttpException) ?: (t as? HttpException)
            if (http?.code() == 404 && cursor == null) {
                val legacyWorkers = executeWithAdbLogging("fetch workers fallback") {
                    // `/v2/workers?name=` only supports exact worker names; keep `name = null`
                    // and filter `nameContains` and extra attributes client-side for full parity.
                    hordeApi.getWorkers(type = cleanType, name = null)
                }.map { it.toDomain() }
                val filtered = legacyWorkers.filter { worker ->
                    val matchesType = cleanType == null || worker.type.equals(cleanType, ignoreCase = true)
                    val matchesName = cleanName == null ||
                        worker.name.contains(cleanName, ignoreCase = true) ||
                        worker.id.contains(cleanName, ignoreCase = true) ||
                        (worker.owner?.contains(cleanName, ignoreCase = true) == true) ||
                        (worker.teamName?.contains(cleanName, ignoreCase = true) == true) ||
                        worker.models.any { it.contains(cleanName, ignoreCase = true) }
                    val matchesOnline = online == null || worker.online == online
                    val matchesOwner = cleanOwnerId == null ||
                        worker.owner?.trim()?.substringAfterLast('#')?.toLongOrNull() == cleanOwnerId
                    val matchesTeam = cleanTeamId == null ||
                        worker.teamId.equals(cleanTeamId, ignoreCase = true)
                    val matchesModel = cleanModel == null ||
                        worker.models.any { it.trim().equals(cleanModel, ignoreCase = true) }
                    matchesType && matchesName && matchesOnline && matchesOwner && matchesTeam && matchesModel
                }
                val sorted = HordeManagementPolicy.sortWorkers(
                    workers = filtered,
                    sortOption = WorkerSortOption.fromApiValue(cleanSort),
                )
                WorkerDirectoryPage(
                    workers = sorted,
                    nextCursor = null,
                    total = sorted.size,
                )
            } else {
                throw t
            }
        }
    }

    suspend fun fetchWorkersForUserId(userId: Long): UserWorkersLookupResult = withContext(Dispatchers.IO) {
        val user = try {
            executeWithAdbLogging("fetch user $userId for workers") {
                hordeApi.getUser(userId)
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val http = (t.cause as? HttpException) ?: (t as? HttpException)
            if (http?.code() == 404) {
                return@withContext UserWorkersLookupResult(
                    userId = userId,
                    notFound = true,
                )
            }
            throw t
        }
        val byIds = coroutineScope {
            user.workerIds.orEmpty().distinct().map { workerId ->
                async {
                    runCatchingCancellable { fetchWorkerDetail(workerId) }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }
        val byOwnerPage = runCatchingCancellable {
            hordeApi.getWorkersPage(limit = 100, ownerId = userId).workers.map { it.toDomain() }
        }.getOrDefault(emptyList())
        val merged = (byIds + byOwnerPage).distinctBy { it.id }
        val resolvedName = user.username.trim().takeIf { it.isNotEmpty() }
        UserWorkersLookupResult(
            userId = userId,
            username = resolvedName,
            totalWorkerCount = maxOf(user.workerCount ?: 0, merged.size),
            workers = merged,
            notFound = false,
            workersPrivate = merged.isEmpty() && (user.workerCount ?: 0) > 0,
        )
    }

    suspend fun updateWorker(
        id: String,
        name: String? = null,
        maintenance: Boolean? = null,
        maintenanceMsg: String? = null,
        team: String? = null,
        info: String? = null,
    ): ModifyWorkerDto = withContext(Dispatchers.IO) {
        val payload = UpdateWorkerRequestDto(
            maintenance = maintenance,
            maintenanceMsg = maintenanceMsg,
            info = info,
            name = name?.trim(),
            team = team,
        )
        executeWithAdbLogging("update worker $id") {
            hordeApi.updateWorker(id, payload)
        }
    }

    suspend fun deleteWorker(id: String): DeletedWorkerDto = withContext(Dispatchers.IO) {
        executeWithAdbLogging("delete worker $id") {
            hordeApi.deleteWorker(id)
        }
    }

    suspend fun fetchWorkerMessages(userId: Long? = null, workerId: String? = null): List<WorkerMessageItem> =
        withContext(Dispatchers.IO) {
            executeWithAdbLogging("fetch worker messages") {
                hordeApi.getWorkerMessages(userId = userId, workerId = workerId).map { it.toDomain() }
            }
        }

    suspend fun postWorkerMessage(
        workerId: String?,
        message: String,
        expiryHours: Int? = null,
    ): WorkerMessageItem = withContext(Dispatchers.IO) {
        val payload = PostWorkerMessageRequestDto(
            workerId = workerId?.takeIf { it.isNotBlank() },
            message = message.trim(),
            expiry = expiryHours,
        )
        executeWithAdbLogging("post worker message") {
            hordeApi.postWorkerMessage(payload).toDomain()
        }
    }

    suspend fun deleteWorkerMessage(messageId: String): String = withContext(Dispatchers.IO) {
        executeWithAdbLogging("delete worker message") {
            hordeApi.deleteWorkerMessage(messageId).message
        }
    }

    suspend fun fetchTeams(): List<HordeTeam> = withContext(Dispatchers.IO) {
        executeWithAdbLogging("fetch teams") {
            hordeApi.getTeams().map { it.toDomain() }
        }
    }

    suspend fun fetchTeamDetail(teamId: String): HordeTeam = withContext(Dispatchers.IO) {
        executeWithAdbLogging("fetch team $teamId") {
            hordeApi.getTeam(teamId).toDomain()
        }
    }

    suspend fun createTeam(name: String, info: String?): ModifyTeamDto = withContext(Dispatchers.IO) {
        val payload = TeamUpsertRequestDto(
            name = name.trim(),
            info = info?.trim()?.takeIf { it.isNotBlank() },
        )
        executeWithAdbLogging("create team") {
            hordeApi.createTeam(payload)
        }
    }

    suspend fun updateTeam(teamId: String, name: String?, info: String?): ModifyTeamDto = withContext(Dispatchers.IO) {
        val payload = TeamUpsertRequestDto(
            name = name?.trim()?.takeIf { it.isNotBlank() },
            info = info?.trim(),
        )
        executeWithAdbLogging("update team $teamId") {
            hordeApi.updateTeam(teamId, payload)
        }
    }

    suspend fun deleteTeam(teamId: String): DeletedTeamDto = withContext(Dispatchers.IO) {
        executeWithAdbLogging("delete team $teamId") {
            hordeApi.deleteTeam(teamId)
        }
    }

    internal suspend fun <T> executeWithAdbLogging(
        actionLabel: String,
        block: suspend () -> T,
    ): T {
        return try {
            block()
        } catch (firstErr: Throwable) {
            if (firstErr is CancellationException) throw firstErr
            val firstFailure = classifyApiFailure(actionLabel, firstErr)
            if (firstFailure.shouldRetryNonJson) {
                Log.w("HordeApi", "[$actionLabel] Non-JSON or 5xx response detected; retrying once...")
                try {
                    return block()
                } catch (retryErr: Throwable) {
                    if (retryErr is CancellationException) throw retryErr
                    val retryFailure = classifyApiFailure("$actionLabel (retry)", retryErr)
                    if (retryFailure.isNonJson) {
                        throw IllegalStateException(
                            "Server returned an invalid non-JSON response. Please try again later.",
                            retryErr,
                        )
                    }
                    throw IllegalStateException(retryFailure.userMessage, retryErr)
                }
            }
            throw IllegalStateException(firstFailure.userMessage, firstErr)
        }
    }

    private data class ApiFailureInfo(
        val userMessage: String,
        val isNonJson: Boolean,
        val shouldRetryNonJson: Boolean,
    )

    private data class ParsedHttpErrorBody(
        val code: Int,
        val rawBody: String,
        val isNonJson: Boolean,
        val message: String?,
    )

    private fun parseHttpErrorBody(err: HttpException): ParsedHttpErrorBody {
        val code = err.code()
        val rawBody = runCatching { err.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedJson = if (rawBody.isNotBlank()) {
            runCatching { json.parseToJsonElement(rawBody) }.getOrNull()
        } else {
            null
        }
        val isNonJson = parsedJson == null && rawBody.isNotBlank()
        val parsedMessage = parsedJson.jsonObjectOrNull()?.nonBlankStringOrNull("message")
        return ParsedHttpErrorBody(
            code = code,
            rawBody = rawBody,
            isNonJson = isNonJson,
            message = parsedMessage,
        )
    }

    private fun classifyApiFailure(actionLabel: String, err: Throwable): ApiFailureInfo {
        if (err is SerializationException) {
            val detail = err.message ?: "Malformed JSON payload"
            Log.e("HordeApi", "[$actionLabel] HTTP Status: 200 (SerializationException), Response Dump: $detail")
            return ApiFailureInfo(
                userMessage = "Server returned an invalid response. Please try again later.",
                isNonJson = true,
                shouldRetryNonJson = true,
            )
        }
        if (err is HttpException) {
            val parsed = parseHttpErrorBody(err)
            Log.e("HordeApi", "[$actionLabel] HTTP Status: ${parsed.code}, Response Dump: ${parsed.rawBody.ifBlank { "<empty>" }}")
            val userMsg = if (parsed.code == 429) {
                formatApiError(err, "$actionLabel failed")
            } else {
                parsed.message?.let { "HTTP ${parsed.code}: $it" }
                    ?: if (parsed.isNonJson) {
                        "HTTP ${parsed.code}: Unexpected non-JSON response from server. Please try again later."
                    } else {
                        "HTTP ${parsed.code} $actionLabel failed"
                    }
            }
            return ApiFailureInfo(
                userMessage = userMsg,
                isNonJson = parsed.isNonJson,
                shouldRetryNonJson = parsed.code != 429 && (parsed.isNonJson || parsed.code >= 500),
            )
        }
        val msg = err.localizedMessage ?: err.message ?: "Network error"
        Log.e("HordeApi", "[$actionLabel] HTTP Status: N/E, Error: $msg")
        return ApiFailureInfo(
            userMessage = msg,
            isNonJson = false,
            shouldRetryNonJson = false,
        )
    }

    private fun SharedKeyDto.toDomain(): HordeSharedKey = HordeSharedKey(
        id = id,
        username = username,
        name = name,
        kudos = kudos,
        expiry = expiry,
        utilized = utilized,
        maxImagePixels = maxImagePixels,
        maxImageSteps = maxImageSteps,
        maxTextTokens = maxTextTokens,
        activeUsage = activeUsage?.let {
            SharedKeyActiveUsageSummary(
                imageRequests = it.image?.requests ?: 0,
                imageQueued = it.image?.queued ?: 0,
                imageProcessing = it.image?.processing ?: 0,
                textRequests = it.text?.requests ?: 0,
                textQueued = it.text?.queued ?: 0,
                textProcessing = it.text?.processing ?: 0,
            )
        },
    )

    private fun WorkerMessageDto.toDomain(): WorkerMessageItem {
        val rawExpiry = expiry?.trim()?.takeIf { it.isNotEmpty() }
        val parsedHours = rawExpiry?.toIntOrNull() ?: parseExpiryHoursBetween(created, rawExpiry)
        return WorkerMessageItem(
            id = id,
            workerId = workerId,
            message = message,
            origin = origin,
            expiryHours = parsedHours,
            expiry = rawExpiry,
        )
    }

    private fun parseExpiryHoursBetween(createdRaw: String?, expiryRaw: String?): Int? {
        if (createdRaw.isNullOrBlank() || expiryRaw.isNullOrBlank()) return null
        val createdMillis = net.hordeslop.studio.domain.HordeManagementPolicy.parseIsoDateTimeMillis(createdRaw) ?: return null
        val expiryMillis = net.hordeslop.studio.domain.HordeManagementPolicy.parseIsoDateTimeMillis(expiryRaw) ?: return null
        val diffHours = ((expiryMillis - createdMillis) / 3_600_000L).toInt()
        return diffHours.coerceAtLeast(0)
    }

    private fun WorkerDetailsDto.toDomain(): HordeWorker = HordeWorker(
        id = id,
        name = name,
        type = type,
        online = online,
        maintenanceMode = maintenanceMode,
        paused = paused,
        info = info,
        teamId = team?.id?.takeIf { it.isNotBlank() },
        teamName = team?.name?.takeIf { it.isNotBlank() },
        performance = performance,
        threads = threads,
        uptimeSeconds = uptime,
        requestsFulfilled = requestsFulfilled,
        kudosRewards = kudosRewards,
        kudosGenerated = kudosDetails?.generated ?: 0.0,
        kudosUptime = kudosDetails?.uptime ?: 0L,
        nsfw = nsfw,
        owner = owner,
        trusted = trusted,
        uncompletedJobs = uncompletedJobs,
        nonconformantReplies = nonconformantReplies,
        models = models,
        forms = forms,
        annotationTypes = annotationTypes,
        bridgeAgent = bridgeAgent,
        maxPixels = maxPixels,
        megapixelstepsGenerated = megapixelstepsGenerated,
        img2img = img2img,
        painting = painting,
        postProcessing = postProcessing,
        lora = lora,
        controlnet = controlnet,
        extendedControlnet = extendedControlnet,
        sdxlControlnet = sdxlControlnet,
        acceptsChatJobs = acceptsChatJobs,
        acceptsPromptJobs = acceptsPromptJobs,
        chatConfig = chat?.let {
            WorkerChatConfig(
                modelId = it.modelId,
                features = it.features,
                maxContextLength = it.limits?.maxContextLength,
                maxLength = it.limits?.maxLength,
                toolsMaxTemperature = it.limits?.toolsMaxTemperature,
                imageTransports = it.imageTransports,
            )
        },
        maxLength = maxLength,
        maxContextLength = maxContextLength,
        tokensGenerated = tokensGenerated,
        messages = messages.map { it.toDomain() },
    )

    private fun TeamDetailsDto.toDomain(): HordeTeam = HordeTeam(
        id = id,
        name = name,
        info = info,
        requestsFulfilled = requestsFulfilled,
        kudos = kudos,
        uptimeSeconds = uptime,
        creator = creator,
        workerCount = workerCount,
        workers = workers.map {
            HordeTeamWorker(id = it.id, name = it.name, type = it.type, online = it.online)
        },
        models = models.map { TeamActiveModel(name = it.name, count = it.count) },
    )

    companion object {
        const val CIVITAI_ALL_BROWSING_LEVELS = 31
        const val CIVITAI_IMAGE_METADATA_PAGE_LIMIT = 100
        const val MAX_CIVITAI_IMAGE_METADATA_PAGES = 5
        const val MAX_STYLE_PAGE_CONCURRENCY = 2
        const val MAX_STYLE_API_PAGES = 15
        const val STYLE_API_PAGE_SIZE = 25

        fun mergeAndSortStyles(
            rawStyle: HordeStyle,
            repoStyles: List<HordeStyle>,
            apiStyles: List<HordeStyle>,
        ): List<HordeStyle> {
            val combined = buildList {
                addAll(repoStyles.map { it.copy(inRepo = true, inApi = false) })
                addAll(apiStyles.map { it.copy(inApi = true, inRepo = false) })
            }
            val sorted = combined.sortedWith(
                compareByDescending<HordeStyle> { it.isUserCreated }
                    .thenBy { it.name.lowercase() }
                    .thenByDescending { it.inApi }
                    .thenBy { it.id.lowercase() },
            )
            return listOf(rawStyle) + sorted
        }

        fun shouldResurfaceDismissedJob(dismissedAtFinishedCount: Int, apiFinishedCount: Int): Boolean =
            apiFinishedCount > dismissedAtFinishedCount

        internal fun buildImportStatusJson(meta: ParsedImageMetadata): String {
            val rawObj = meta.rawPayloadJson
                ?.takeIf { it.isNotBlank() }
                ?.let { HordeJson.parseObjectOrNull(it) }
            val embeddedGenResp = (rawObj?.get("generation_response") as? kotlinx.serialization.json.JsonObject)
                ?.let { resp ->
                    buildJsonObject {
                        resp.forEach { (k, v) ->
                            if (k != "img") put(k, v)
                        }
                    }.takeIf { it.isNotEmpty() }
                }
            return buildJsonObject {
                put("imported", true)
                put("generator", meta.generatorSource)
                put("format", meta.format)
                if (embeddedGenResp != null) {
                    put("generation_response", embeddedGenResp)
                }
            }.toString()
        }
    }
}
