package net.hordeslop.studio.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.ActiveJobDao
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AssetFavoriteDao
import net.hordeslop.studio.data.local.AssetFavoriteEntity
import net.hordeslop.studio.data.local.DatabaseBackupCache
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.DatabaseBackupCodec.toEntity
import net.hordeslop.studio.data.local.DatabaseSyncCounts
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.ModelDefaultsDao
import net.hordeslop.studio.data.local.ModelDefaultsEntity
import net.hordeslop.studio.data.local.PromptHistoryDao
import net.hordeslop.studio.data.local.PromptHistoryEntity
import net.hordeslop.studio.data.local.SavedImageDao
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.SettingsDataStore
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
) {
    private val prettyJson = HordeJson.pretty
    val persistenceCoordinator: GenerationPersistenceCoordinator = GenerationPersistenceCoordinator()
    private val dispatchMutex = Mutex()

    val settingsFlow: Flow<AppSettings> = settingsStore.settings

    val assetFavoritesFlow: Flow<List<AssetFavorite>> = assetFavoriteDao.observeAll().map { list ->
        AssetFavoritePolicy.deduplicate(list.map { it.toDomain() })
    }

    val historyFlow: Flow<List<PromptRecord>> = promptHistoryDao.observeAll().map { list ->
        list.map { e ->
            PromptRecord(
                id = e.id,
                title = e.title,
                prompt = e.prompt,
                negativePrompt = e.negativePrompt,
                model = e.model,
                steps = e.steps,
                cfg = e.cfg,
                clipSkip = e.clipSkip,
                sampler = e.sampler,
                scheduler = e.scheduler,
                timestampMillis = e.timestampMillis,
                isFavorite = e.isFavorite,
                requestJson = e.requestJson,
                styleId = e.styleId,
                rawPrompt = e.rawPrompt,
                rawNegativePrompt = e.rawNegativePrompt,
            )
        }
    }

    val modelDefaultsFlow: Flow<Map<String, ModelDefaultsEntity>> =
        modelDefaultsDao.observeAll().map { list -> list.associateBy { it.modelName } }

    val savedImagesFlow: Flow<List<SavedImage>> = savedImageDao.observeAll().map { list ->
        list.map { e ->
            SavedImage(
                id = e.id,
                requestId = e.requestId,
                generationId = e.generationId,
                fileUri = e.fileUri,
                prompt = e.prompt,
                negativePrompt = e.negativePrompt,
                model = e.model,
                seed = e.seed,
                steps = e.steps,
                cfg = e.cfg,
                clipSkip = e.clipSkip,
                sampler = e.sampler,
                scheduler = e.scheduler,
                width = e.width,
                height = e.height,
                destinationLabel = e.destinationLabel,
                isFavorite = e.isFavorite,
                partialFromCancel = e.partialFromCancel,
                requestJson = e.requestJson,
                statusMetadataJson = e.statusMetadataJson,
                createdAtMillis = e.createdAtMillis,
                styleId = e.styleId,
                styleName = e.styleName,
                rawPrompt = e.rawPrompt,
                rawNegativePrompt = e.rawNegativePrompt,
            )
        }
    }

    val activeJobsFlow: Flow<List<HordeJob>> = activeJobDao.observeVisible().map { list ->
        list.map { e ->
            HordeJob(
                id = e.id,
                requestId = e.requestId,
                prompt = e.prompt,
                negativePrompt = e.negativePrompt,
                models = e.modelsJoined.split("||").filter { it.isNotBlank() },
                status = JobStatus.fromStorage(e.status),
                waitTimeSeconds = e.waitTimeSeconds,
                queuePosition = e.queuePosition,
                finished = e.finished,
                processing = e.processing,
                total = e.total,
                submittedPayloadJson = e.submittedPayloadJson,
                errorMessage = e.errorMessage,
                createdAtMillis = e.createdAtMillis,
                warnings = decodeWarnings(e.warningsJson),
                seed = e.seed.trim().ifBlank { StyleContractEngine.extractSeedFromPayload(e.submittedPayloadJson) },
                styleId = e.styleId,
                styleName = e.styleName,
                rawPrompt = e.rawPrompt,
                rawNegativePrompt = e.rawNegativePrompt,
            )
        }
    }

    suspend fun loadCachedModelsSnapshot(): List<HordeModel>? = withContext(Dispatchers.IO) {
        val savedDefaults = modelDefaultsFlow.first()
        if (savedDefaults.isEmpty()) return@withContext null
        val base = modelRefRepo.mergeModels(emptyList(), emptyMap(), savedDefaults)
        val existingNames = base.mapTo(HashSet()) { it.name }
        val extras = savedDefaults.values
            .filter { it.modelName.isNotBlank() && it.modelName !in existingNames }
            .map { saved ->
                val isXl = saved.modelName.contains("XL", ignoreCase = true)
                val isFlux = saved.modelName.contains("Flux", ignoreCase = true)
                HordeModel(
                    name = saved.modelName,
                    baseline = when {
                        isFlux -> "Flux.1"
                        isXl -> "SDXL"
                        else -> "SD 1.5"
                    },
                    workers = 0,
                    queued = 0,
                    etaSeconds = 0,
                    defaultSteps = saved.steps,
                    defaultSampler = saved.sampler,
                    defaultScheduler = saved.scheduler,
                    defaultClipSkip = saved.clipSkip,
                    suggestedMinSteps = 10,
                    suggestedMaxSteps = 60,
                    suggestedMinCfg = 1f,
                    suggestedMaxCfg = 15f,
                    suggestedWidth = if (isXl || isFlux) 1024 else 512,
                    suggestedHeight = if (isXl || isFlux) 1024 else 512,
                )
            }
        base + extras
    }

    suspend fun loadCachedStylesSnapshot(): List<HordeStyle>? = withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        val cachedApiBundle = styleCacheManager.getCachedApiBundle()
        val apiStyles = cachedApiBundle?.styles?.map { it.toHordeStyle() }.orEmpty()
        val repoStyles = settings.stylesRepoUrls
            .map { ModelReferenceRepository.normalizeStylesRepoUrl(it) }
            .filter { it.isNotBlank() }
            .flatMap { url ->
                styleCacheManager.getCachedRepoBundle(url)?.styles?.map { it.toHordeStyle() }.orEmpty()
            }
        if (apiStyles.isEmpty() && repoStyles.isEmpty()) return@withContext null
        val rawStyle = HordeStyle(id = "none", name = "Raw Prompt", source = "None")
        val merged = mergeAndSortStyles(rawStyle = rawStyle, repoStyles = repoStyles, apiStyles = apiStyles)
        merged
    }

    suspend fun fetchModels(): List<HordeModel> {
        val savedDefaults = modelDefaultsFlow.first()
        val refMap = modelRefRepo.loadModelReference()
        val live = runCatchingCancellable { hordeApi.getModels("image") }.getOrDefault(emptyList())
        return modelRefRepo.mergeModels(live, refMap, savedDefaults)
    }

    suspend fun clearStylesCache(): Boolean = withContext(Dispatchers.IO) {
        val cleared = styleCacheManager.clearCache()
        if (cleared) {
            modelRefRepo.clearStylePreviewsCache()
        }
        cleared
    }

    suspend fun fetchStyles(
        knownUsername: String? = null,
        forceRefresh: Boolean = false,
    ): List<HordeStyle> = coroutineScope {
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
                val publicWorkerIds = if (dto.workerCount > 0 && dto.id > 0L) {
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
                val activeCount = (dto.activeGenerations?.image?.size ?: 0) +
                    (dto.activeGenerations?.text?.size ?: 0) +
                    (dto.activeGenerations?.alchemy?.size ?: 0)
                UserStatsSummary(
                    authMode = AuthMode.USER_KEY,
                    username = dto.username,
                    trusted = dto.trusted,
                    kudos = dto.kudos,
                    recordsRequests = dto.usage?.requests ?: dto.records?.request?.image ?: dto.records?.usage?.requests ?: 0L,
                    recordsMegapixels = (dto.usage?.megapixelsteps ?: dto.records?.usage?.megapixelsteps ?: 0.0) / 30.0,
                    workerCount = dto.workerCount,
                    kudosEarnedWorkers = dto.contributions?.megapixelsteps ?: dto.records?.contribution?.megapixelsteps ?: 0.0,
                    userId = dto.id,
                    concurrency = dto.concurrency,
                    workerInvited = dto.workerInvited,
                    moderator = dto.moderator,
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
                    workerIds = dto.workerIds,
                    userStyles = dto.styles.map { UserStyleRef(id = it.id, name = it.name, type = it.type) },
                    sharedKeyIds = dto.sharedkeyIds,
                    activeGenerationsCount = activeCount,
                    monthlyKudosAmount = dto.monthlyKudos?.amount ?: 0,
                    monthlyKudosLastReceived = dto.monthlyKudos?.lastReceived,
                    service = dto.service,
                    education = dto.education,
                    customizer = dto.customizer,
                    deleted = dto.deleted,
                    pseudonymous = dto.pseudonymous,
                    contact = dto.contact,
                    publicWorkers = resolvedPublicWorkers,
                    accountAgeSeconds = dto.accountAge,
                    usageMegapixelsteps = dto.usage?.megapixelsteps ?: 0.0,
                    usageRequests = dto.usage?.requests ?: 0L,
                    contributionsMegapixelsteps = dto.contributions?.megapixelsteps ?: 0.0,
                    contributionsFulfillments = dto.contributions?.fulfillments ?: 0L,
                    records = dto.records?.let { rec ->
                        UserAllRecords(
                            usage = rec.usage?.let {
                                UserThingRecord(
                                    megapixelsteps = it.megapixelsteps ?: 0.0,
                                    tokens = it.tokens ?: 0L,
                                    requests = it.requests ?: 0L,
                                )
                            } ?: UserThingRecord(),
                            contribution = rec.contribution?.let {
                                UserThingRecord(
                                    megapixelsteps = it.megapixelsteps ?: 0.0,
                                    tokens = it.tokens ?: 0L,
                                    requests = it.requests ?: 0L,
                                )
                            } ?: UserThingRecord(),
                            fulfillment = rec.fulfillment?.let {
                                UserAmountRecord(
                                    image = it.image ?: 0L,
                                    text = it.text ?: 0L,
                                    interrogation = it.interrogation ?: 0L,
                                )
                            } ?: UserAmountRecord(),
                            request = rec.request?.let {
                                UserAmountRecord(
                                    image = it.image ?: 0L,
                                    text = it.text ?: 0L,
                                    interrogation = it.interrogation ?: 0L,
                                )
                            } ?: UserAmountRecord(),
                            style = rec.style?.let {
                                UserAmountRecord(
                                    image = it.image ?: 0L,
                                    text = it.text ?: 0L,
                                    interrogation = it.interrogation ?: 0L,
                                )
                            } ?: UserAmountRecord(),
                        )
                    },
                )
            }
        }
    }

    suspend fun fetchLiveRemoteGenerations(): LiveGenerationsFetchResult {
        val key = settingsStore.settings.first().hordeApiKey
        val mode = AuthMode.inferFromKey(key)
        if (mode != AuthMode.USER_KEY) {
            return LiveGenerationsFetchResult(authMode = mode)
        }

        val userDto = try {
            hordeApi.findUser()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            return LiveGenerationsFetchResult(
                authMode = mode,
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

        val trackedRequestIds = activeJobDao.getVisibleSummaries()
            .filter { !it.dismissed }
            .flatMap { listOf(it.id, it.requestId) }
            .filter { it.isNotBlank() }
            .toSet()

        val items = mutableListOf<LiveRemoteGeneration>()
        for (requestId in imageIds) {
            var lookupError: String? = null
            val requestJson = try {
                hordeApi.getImageRequestParameters(requestId)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                lookupError = formatSubmissionError(t)
                null
            }

            val checkSnapshot = try {
                hordeApi.checkGeneration(requestId).toSnapshot()
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (lookupError == null) {
                    lookupError = formatSubmissionError(t)
                }
                null
            }

            items += LiveGenerationParser.parse(
                requestId = requestId,
                requestJson = requestJson,
                check = checkSnapshot,
                isTrackedLocally = requestId in trackedRequestIds,
                requestLookupError = lookupError,
            )
        }

        return LiveGenerationsFetchResult(
            authMode = mode,
            items = items,
            textRequestIds = textIds,
            alchemyRequestIds = alchemyIds,
        )
    }

    private fun markExternalRawRequestJson(rawJson: String): String {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return rawJson
        val obj = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull() ?: return rawJson
        if (obj.containsKey("generator") || obj.containsKey("studio_style") || obj.containsKey("studio_loras")) {
            return rawJson
        }
        val marked = buildJsonObject {
            put("generator", "AI Horde (External)")
            obj.forEach { (k, v) -> put(k, v) }
        }
        return prettyJson.encodeToString(JsonObject.serializer(), marked)
    }

    suspend fun adoptRemoteGeneration(live: LiveRemoteGeneration) {
        val existing = activeJobDao.findById(live.requestId)
        val externalRawRequestJson = markExternalRawRequestJson(live.rawRequestJson)
        val total = live.imageCount
            .coerceAtLeast(live.finished + live.processing + live.waiting)
            .coerceAtLeast(1)
        val nextStatus = when {
            live.processing > 0 -> JobStatus.PROCESSING
            else -> JobStatus.QUEUED
        }
        val entity = if (existing != null) {
            existing.copy(
                requestId = live.requestId,
                prompt = existing.prompt.ifBlank { live.prompt.ifBlank { "Request ${live.requestId.take(8)}" } },
                negativePrompt = existing.negativePrompt.ifBlank { live.negativePrompt },
                modelsJoined = existing.modelsJoined.ifBlank { live.models.joinToString("||") },
                status = if (JobStatus.fromStorage(existing.status).isTerminal) existing.status else nextStatus.name,
                waitTimeSeconds = live.waitTimeSeconds,
                queuePosition = live.queuePosition,
                finished = maxOf(existing.finished, live.finished),
                processing = live.processing,
                total = maxOf(existing.total, total),
                submittedPayloadJson = existing.submittedPayloadJson.ifBlank { externalRawRequestJson },
                dismissed = false,
                dismissedAtFinishedCount = 0,
            )
        } else {
            ActiveJobEntity(
                id = live.requestId,
                requestId = live.requestId,
                prompt = live.prompt.ifBlank { "Request ${live.requestId.take(8)}" },
                negativePrompt = live.negativePrompt,
                modelsJoined = live.models.joinToString("||"),
                status = nextStatus.name,
                waitTimeSeconds = live.waitTimeSeconds,
                queuePosition = live.queuePosition,
                finished = live.finished,
                processing = live.processing,
                total = total,
                seed = live.seed.orEmpty(),
                steps = live.steps ?: 30,
                cfg = live.cfg ?: 7.0f,
                clipSkip = live.clipSkip ?: 1,
                sampler = live.sampler ?: "k_euler",
                scheduler = live.scheduler ?: "normal",
                width = live.width ?: 512,
                height = live.height ?: 512,
                submittedPayloadJson = externalRawRequestJson,
                errorMessage = null,
                createdAtMillis = System.currentTimeMillis(),
                dismissed = false,
                dismissedAtFinishedCount = 0,
            )
        }
        activeJobDao.upsert(entity)
    }

    suspend fun collectOutsideClientResults(): OutsideCollectionSummary {
        val fetchResult = fetchLiveRemoteGenerations()
        if (fetchResult.authMode != AuthMode.USER_KEY || fetchResult.errorMessage != null) {
            return OutsideCollectionSummary(
                fetchResult = fetchResult,
                adoptedRequestIds = emptyList(),
            )
        }
        val existingIds = activeJobDao.getAllSummaries()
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
    ): List<AttachedLora> {
        val apiKey = settingsStore.settings.first().civitaiApiKey
        val auth = apiKey.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val trimmed = query.trim()
        val baseModels = if (allModels || selectedGroupIds.isEmpty()) {
            null
        } else {
            HordeConstants.CIVITAI_LORA_GROUPS
                .filter { it.id in selectedGroupIds }
                .flatMap { it.apiValues }
                .distinct()
                .ifEmpty { null }
        }
        val apiNsfw = nsfwFilter != TriStateNsfwFilter.SFW
        val searchLimit = if (nsfwFilter == TriStateNsfwFilter.NSFW) 40 else 20

        val pinned = mutableListOf<AttachedLora>()
        val numericId = trimmed.toLongOrNull()
        if (numericId != null) {
            runCatchingCancellable {
                val dto = civitaiApi.getModelById(auth, numericId)
                if (dto.type.equals("LORA", ignoreCase = true) ||
                    dto.type.equals("LoCon", ignoreCase = true) ||
                    dto.type.equals("DoRA", ignoreCase = true)
                ) {
                    mapCivitaiLoraDto(dto, preferredBaseModels = baseModels)?.let(pinned::add)
                }
            }
            if (pinned.isEmpty()) {
                runCatchingCancellable {
                    val v = civitaiApi.getModelVersionById(auth, numericId)
                    if (v.model?.type.equals("LORA", ignoreCase = true) ||
                        v.model?.type.equals("LoCon", ignoreCase = true) ||
                        v.model?.type.equals("DoRA", ignoreCase = true)
                    ) {
                        val parentId = v.modelId ?: numericId
                        val parentDto = runCatchingCancellable { civitaiApi.getModelById(auth, parentId) }.getOrNull()
                        if (parentDto != null) {
                            mapCivitaiLoraDto(parentDto, preferredVersionId = v.id)?.let(pinned::add)
                        }
                    }
                }
            }
        }

        val searched = runCatchingCancellable {
            civitaiApi.searchModels(
                authHeader = auth,
                query = trimmed.ifEmpty { null },
                type = "LORA",
                baseModels = baseModels,
                limit = searchLimit,
                nsfw = apiNsfw,
            ).items.mapNotNull { mapCivitaiLoraDto(it, preferredBaseModels = baseModels) }
        }.getOrDefault(emptyList())

        val combined = LinkedHashMap<Long, AttachedLora>()
        pinned.forEach { combined[it.modelId] = it }
        searched.forEach { if (!combined.containsKey(it.modelId)) combined[it.modelId] = it }
        return combined.values.filter { nsfwFilter.matches(it.isNsfw) }
    }

    suspend fun fetchCivitaiLoraById(
        modelId: Long,
        preferredVersionId: Long? = null,
    ): AttachedLora? {
        val verId = preferredVersionId?.takeIf { it > 0L }
        if (modelId <= 0L && verId == null) return null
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
                if (parentDto != null) {
                    return mapCivitaiLoraDto(parentDto, preferredVersionId = resolvedVersionId)
                }
                val mappedVersion = mapVersionDto(v.copy(id = resolvedVersionId), modelNsfw = v.model?.nsfw == true)
                val fallbackName = v.model?.name?.trim()?.takeIf { it.isNotEmpty() } ?: "LoRA #$resolvedVersionId"
                return AttachedLora(
                    id = "lora_${parentId ?: 0L}_$resolvedVersionId",
                    modelId = parentId ?: 0L,
                    name = fallbackName,
                    versionName = v.name.ifBlank { "v$resolvedVersionId" },
                    modelVersionId = resolvedVersionId,
                    baseModel = v.baseModel.ifBlank { "SDXL 1.0" },
                    trainedWords = v.trainedWords.filter { w -> w.isNotBlank() },
                    versions = listOf(mappedVersion),
                    previews = mappedVersion.previews,
                    description = CivitaiModelHelper.formatDescription(v.description),
                    isNsfw = v.model?.nsfw == true,
                )
            }
        }

        if (modelId > 0L && verId == null) {
            val dto = runCatchingCancellable { civitaiApi.getModelById(auth, modelId) }.getOrNull()
            if (dto != null && (dto.id == modelId || dto.name.isNotBlank())) {
                return mapCivitaiLoraDto(dto, preferredVersionId = null)
            }
        }
        return null
    }

    suspend fun searchCivitaiTis(
        query: String,
        allModels: Boolean,
        selectedGroupIds: Set<String>,
        nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
    ): List<AttachedTi> {
        val apiKey = settingsStore.settings.first().civitaiApiKey
        val auth = apiKey.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        val trimmed = query.trim()
        val allowedTiBases = HordeConstants.CIVITAI_TI_GROUPS.flatMap { it.apiValues }
        val baseModels = if (allModels || selectedGroupIds.isEmpty()) {
            null
        } else {
            HordeConstants.CIVITAI_TI_GROUPS
                .filter { it.id in selectedGroupIds }
                .flatMap { it.apiValues }
                .distinct()
                .ifEmpty { null }
        }
        val apiNsfw = nsfwFilter != TriStateNsfwFilter.SFW
        val searchLimit = if (nsfwFilter == TriStateNsfwFilter.NSFW) 40 else 20

        val pinned = mutableListOf<AttachedTi>()
        val numericId = trimmed.toLongOrNull()
        if (numericId != null) {
            runCatchingCancellable {
                val dto = civitaiApi.getModelById(auth, numericId)
                if (dto.type.equals("TextualInversion", ignoreCase = true)) {
                    mapCivitaiTiDto(dto, baseModels ?: allowedTiBases)?.let(pinned::add)
                }
            }
            if (pinned.isEmpty()) {
                runCatchingCancellable {
                    val v = civitaiApi.getModelVersionById(auth, numericId)
                    if (v.model?.type.equals("TextualInversion", ignoreCase = true)) {
                        val parentId = v.modelId ?: numericId
                        val parentDto = runCatchingCancellable { civitaiApi.getModelById(auth, parentId) }.getOrNull()
                        if (parentDto != null) {
                            mapCivitaiTiDto(parentDto, baseModels ?: allowedTiBases, preferredVersionId = v.id)?.let(pinned::add)
                        }
                    }
                }
            }
        }

        val searched = runCatchingCancellable {
            civitaiApi.searchModels(
                authHeader = auth,
                query = trimmed.ifEmpty { null },
                type = "TextualInversion",
                baseModels = baseModels ?: allowedTiBases,
                limit = searchLimit,
                nsfw = apiNsfw,
            ).items.mapNotNull { mapCivitaiTiDto(it, baseModels ?: allowedTiBases) }
        }.getOrDefault(emptyList())

        val combined = LinkedHashMap<Long, AttachedTi>()
        pinned.forEach { combined[it.modelId] = it }
        searched.forEach { if (!combined.containsKey(it.modelId)) combined[it.modelId] = it }
        return combined.values.filter { nsfwFilter.matches(it.isNsfw) }
    }

    suspend fun fetchCivitaiImageMetadata(
        imageId: Long?,
        modelVersionId: Long?,
        imageUrl: String?,
    ): CivitaiPreview? {
        val cleanImageId = CivitaiModelHelper.extractImageId(imageId, imageUrl)
        val cleanVersionId = modelVersionId?.takeIf { it > 0L }
        if (cleanImageId == null && cleanVersionId == null) return null

        val apiKey = settingsStore.settings.first().civitaiApiKey
        val auth = apiKey.takeIf { it.isNotBlank() }?.let { "Bearer $it" }

        val items = runCatchingCancellable {
            civitaiApi.getImages(
                authHeader = auth,
                imageId = cleanImageId,
                modelVersionId = if (cleanImageId == null) cleanVersionId else null,
                limit = if (cleanImageId != null) 1 else 20,
                nsfw = "X",
            ).items
        }.getOrElse { return null }

        val matched = when {
            cleanImageId != null -> items.firstOrNull { it.id == cleanImageId } ?: items.firstOrNull()
            !imageUrl.isNullOrBlank() -> items.firstOrNull { urlsMatch(it.url, imageUrl) }
            else -> items.firstOrNull()
        } ?: return null

        val parsed = CivitaiImageMetadataParser.parse(matched.meta, matched.width, matched.height)
        val mature = (matched.nsfwLevel ?: 0) > 2 ||
            matched.nsfw.equals("Soft", true) ||
            matched.nsfw.equals("Mature", true) ||
            matched.nsfw.equals("X", true)
        return CivitaiPreview(
            url = matched.url.ifBlank { imageUrl.orEmpty() },
            isMature = mature,
            width = matched.width,
            height = matched.height,
            imageId = matched.id.takeIf { it > 0L } ?: cleanImageId,
            metadata = parsed,
            metaUnavailable = parsed == null,
        )
    }

    private fun urlsMatch(a: String, b: String): Boolean {
        if (a.equals(b, ignoreCase = true)) return true
        val normA = a.substringBefore('?').substringAfterLast('/')
        val normB = b.substringBefore('?').substringAfterLast('/')
        return normA.isNotBlank() && normA.equals(normB, ignoreCase = true)
    }

    private fun mapVersionDto(
        v: net.hordeslop.studio.data.remote.CivitaiModelVersionDto,
        modelNsfw: Boolean,
    ): CivitaiVersion {
        val primaryFile = v.files.firstOrNull { it.primary == true && (it.sizeKB ?: 0.0) > 0.0 }
            ?: v.files.firstOrNull { it.type.equals("Model", ignoreCase = true) && (it.sizeKB ?: 0.0) > 0.0 }
            ?: v.files.firstOrNull { (it.sizeKB ?: 0.0) > 0.0 }
        val previews = v.images.mapNotNull { img ->
            if (img.url.isBlank()) return@mapNotNull null
            val mature = (img.nsfwLevel ?: 0) > 2 ||
                img.nsfw.equals("Soft", true) ||
                img.nsfw.equals("Mature", true) ||
                img.nsfw.equals("X", true) ||
                modelNsfw
            CivitaiPreview(
                url = img.url,
                isMature = mature,
                width = img.width,
                height = img.height,
                imageId = CivitaiModelHelper.extractImageId(img.id, img.url),
                metadata = CivitaiImageMetadataParser.parse(img.meta, img.width, img.height),
                metaUnavailable = false,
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

    private fun mapCivitaiLoraDto(
        dto: CivitaiModelDto,
        preferredVersionId: Long? = null,
        preferredBaseModels: List<String>? = null,
    ): AttachedLora? {
        val mappedVersions = dto.modelVersions.map { mapVersionDto(it, dto.nsfw) }
        val activeVersionDto = preferredVersionId?.let { vid ->
            dto.modelVersions.firstOrNull { it.id == vid }
        } ?: preferredBaseModels?.let { bases ->
            dto.modelVersions.firstOrNull { v -> bases.any { b -> b.equals(v.baseModel, ignoreCase = true) } }
        } ?: dto.modelVersions.firstOrNull() ?: return null

        val activeMappedVersion = mappedVersions.firstOrNull { it.id == activeVersionDto.id }
        val modelNsfw = dto.nsfw || (activeVersionDto.model?.nsfw == true)
        return AttachedLora(
            id = "lora_${dto.id}_${activeVersionDto.id}",
            modelId = dto.id,
            name = dto.name,
            versionName = activeVersionDto.name,
            modelVersionId = activeVersionDto.id,
            strengthModel = 1.0f,
            strengthClip = 1.0f,
            baseModel = activeVersionDto.baseModel,
            trainedWords = activeVersionDto.trainedWords.filter { it.isNotBlank() },
            versions = mappedVersions,
            previews = activeMappedVersion?.previews.orEmpty(),
            description = CivitaiModelHelper.formatDescription(dto.description),
            isNsfw = modelNsfw,
        )
    }

    private fun mapCivitaiTiDto(
        dto: CivitaiModelDto,
        allowedBases: List<String>,
        preferredVersionId: Long? = null,
    ): AttachedTi? {
        val mappedVersions = dto.modelVersions.map { mapVersionDto(it, dto.nsfw) }
        val activeVersion = preferredVersionId?.let { vid ->
            dto.modelVersions.firstOrNull { it.id == vid }
        } ?: dto.modelVersions.firstOrNull { v ->
            allowedBases.any { b -> b.equals(v.baseModel, ignoreCase = true) }
        } ?: dto.modelVersions.firstOrNull() ?: return null

        val activeMappedVersion = mappedVersions.firstOrNull { it.id == activeVersion.id }
        val modelNsfw = dto.nsfw || (activeVersion.model?.nsfw == true)
        return AttachedTi(
            id = "ti_${dto.id}_${activeVersion.id}",
            modelId = dto.id,
            modelVersionId = activeVersion.id,
            name = dto.name,
            versionLabel = "${activeVersion.name} (${activeVersion.baseModel})",
            strength = 1.0f,
            injectTi = TiInjectMode.NEGPROMPT,
            baseModel = activeVersion.baseModel,
            description = CivitaiModelHelper.formatDescription(dto.description),
            isNsfw = modelNsfw,
            versions = mappedVersions,
            previews = activeMappedVersion?.previews.orEmpty(),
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
        val parsedReq = runCatching {
            json.parseToJsonElement(image.requestJson).jsonObject
        }.getOrNull()

        val cleanedParams = buildJsonObject {
            val existingParams = parsedReq?.get("params") as? JsonObject
            existingParams?.forEach { (k, v) ->
                if (k != "seed") put(k, v)
            }
            put("n", 1)
        }
        val rawPayload = buildJsonObject {
            if (parsedReq != null) {
                parsedReq.forEach { (k, v) ->
                    if (k == "params") put("params", cleanedParams) else put(k, v)
                }
            } else {
                val combined = if (image.negativePrompt.isBlank()) image.prompt
                else "${image.prompt} ### ${image.negativePrompt}"
                put("prompt", combined)
                put("models", kotlinx.serialization.json.JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(image.model))))
                put("params", cleanedParams)
            }
        }
        val payload = StyleContractEngine.normalizeSubmissionPayload(rawPayload)
        val payloadStr = prettyJson.encodeToString(JsonObject.serializer(), payload)
        val entity = ActiveJobEntity(
            id = "local_${UUID.randomUUID()}",
            requestId = "",
            prompt = image.prompt,
            negativePrompt = image.negativePrompt,
            modelsJoined = image.model,
            status = JobStatus.LOCAL_QUEUED.name,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            seed = "",
            steps = image.steps,
            cfg = image.cfg,
            clipSkip = image.clipSkip,
            sampler = image.sampler,
            scheduler = image.scheduler,
            width = image.width,
            height = image.height,
            submittedPayloadJson = payloadStr,
            errorMessage = null,
            createdAtMillis = System.currentTimeMillis(),
            styleId = image.styleId,
            styleName = image.styleName,
            rawPrompt = image.rawPrompt,
            rawNegativePrompt = image.rawNegativePrompt,
        )
        activeJobDao.upsert(entity)
        return entity
    }

    suspend fun resubmitJob(job: HordeJob, keepSameSeed: Boolean): ActiveJobEntity {
        val existingEntity = activeJobDao.findById(job.id)
        val parsedReq = runCatching {
            json.parseToJsonElement(job.submittedPayloadJson).jsonObject
        }.getOrNull()
        val existingParams = parsedReq?.get("params") as? JsonObject
        val payloadSeed = (existingParams?.get("seed") as? kotlinx.serialization.json.JsonPrimitive)
            ?.contentOrNull
            ?.trim()
            .orEmpty()
        val resolvedSeed = job.seed.trim()
            .ifBlank { existingEntity?.seed?.trim().orEmpty() }
            .ifBlank { payloadSeed }

        if (keepSameSeed && resolvedSeed.isBlank()) {
            throw IllegalStateException("No seed is available to resubmit with the same seed")
        }

        val fallbackN = (existingParams?.get("n")?.jsonPrimitive?.intOrNull ?: job.total)
            .coerceIn(1, HordeConstants.MAX_IMAGES_PER_REQUEST)

        val steps = existingParams?.get("steps")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.steps
            ?: 30
        val cfg = existingParams?.get("cfg_scale")?.jsonPrimitive?.floatOrNull
            ?: existingEntity?.cfg
            ?: 7.0f
        val clipSkip = existingParams?.get("clip_skip")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.clipSkip
            ?: 1
        val sampler = existingParams?.get("sampler_name")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: existingEntity?.sampler?.ifBlank { null }
            ?: "k_euler"
        val scheduler = existingParams?.get("scheduler")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: existingEntity?.scheduler?.ifBlank { null }
            ?: "normal"
        val width = existingParams?.get("width")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.width
            ?: 512
        val height = existingParams?.get("height")?.jsonPrimitive?.intOrNull
            ?: existingEntity?.height
            ?: 512

        val cleanedParams = buildJsonObject {
            if (existingParams != null && existingParams.isNotEmpty()) {
                existingParams.forEach { (k, v) ->
                    if (k != "seed") put(k, v)
                }
                if (!existingParams.containsKey("n")) {
                    put("n", fallbackN)
                }
            } else {
                put("n", fallbackN)
                put("steps", steps)
                put("cfg_scale", cfg)
                put("clip_skip", clipSkip)
                put("sampler_name", sampler)
                put("scheduler", scheduler)
                put("width", width)
                put("height", height)
            }
            if (keepSameSeed) {
                put("seed", resolvedSeed)
            }
        }

        val hasPromptInParsed = parsedReq?.get("prompt")?.jsonPrimitive?.contentOrNull?.isNotBlank() == true
        val rawPayload = buildJsonObject {
            if (parsedReq != null && hasPromptInParsed) {
                parsedReq.forEach { (k, v) ->
                    if (k == "params") put("params", cleanedParams) else put(k, v)
                }
                if (!parsedReq.containsKey("params")) {
                    put("params", cleanedParams)
                }
            } else {
                val combined = if (job.negativePrompt.isBlank()) {
                    job.prompt
                } else {
                    "${job.prompt} ### ${job.negativePrompt}"
                }
                put("prompt", combined)
                if (job.models.isNotEmpty()) {
                    put(
                        "models",
                        kotlinx.serialization.json.JsonArray(
                            job.models.map { kotlinx.serialization.json.JsonPrimitive(it) },
                        ),
                    )
                }
                put("params", cleanedParams)
            }
        }

        val payload = StyleContractEngine.normalizeSubmissionPayload(rawPayload)
        val payloadStr = prettyJson.encodeToString(JsonObject.serializer(), payload)
        val rawPrompt = payload["prompt"]?.jsonPrimitive?.contentOrNull
        val (resolvedPrompt, resolvedNegPrompt) = if (rawPrompt != null) {
            val idx = rawPrompt.indexOf("###")
            if (idx >= 0) {
                rawPrompt.substring(0, idx).trim() to rawPrompt.substring(idx + 3).trim()
            } else {
                rawPrompt.trim() to ""
            }
        } else {
            job.prompt to job.negativePrompt
        }
        val modelsList = payload["models"]?.let { elem ->
            runCatching { elem.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrNull()
        }?.filter { it.isNotBlank() } ?: job.models

        val entity = ActiveJobEntity(
            id = "local_${UUID.randomUUID()}",
            requestId = "",
            prompt = resolvedPrompt,
            negativePrompt = resolvedNegPrompt,
            modelsJoined = modelsList.joinToString("||"),
            status = JobStatus.LOCAL_QUEUED.name,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = fallbackN,
            seed = if (keepSameSeed) resolvedSeed else "",
            steps = steps,
            cfg = cfg,
            clipSkip = clipSkip,
            sampler = sampler,
            scheduler = scheduler,
            width = width,
            height = height,
            submittedPayloadJson = payloadStr,
            errorMessage = null,
            createdAtMillis = System.currentTimeMillis(),
            dismissed = false,
            dismissedAtFinishedCount = 0,
            warningsJson = "[]",
            styleId = job.styleId ?: existingEntity?.styleId,
            styleName = job.styleName ?: existingEntity?.styleName,
            rawPrompt = job.rawPrompt ?: existingEntity?.rawPrompt,
            rawNegativePrompt = job.rawNegativePrompt ?: existingEntity?.rawNegativePrompt,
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

        val storedPayloadJson = prettyJson.encodeToString(JsonObject.serializer(), storedPayload)
        val submitResult = runCatchingCancellable { hordeApi.submitAsync(apiPayload) }
        val resp = submitResult.getOrNull()
        if (resp != null && resp.id.isNotBlank()) {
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
                    ),
                )
            }
            if (shouldCancelRemote) {
                runCatchingCancellable { hordeApi.cancelGeneration(resp.id) }
            }
            return@withLock null
        }

        val err = submitResult.exceptionOrNull()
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

    suspend fun checkJobProgress(jobId: String): GenerationCheckDto = hordeApi.checkGeneration(jobId)

    suspend fun fetchFullStatusAndSave(job: ActiveJobEntity, partialFromCancel: Boolean = false): Int {
        val lockKey = job.requestId.ifBlank { job.id }
        return persistenceCoordinator.withRequestLock(lockKey) {
            val statusDto: GenerationStatusDto = hordeApi.getGenerationStatus(job.id)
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
            val statusDto = try {
                hordeApi.cancelGeneration(jobId)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (isHttp404(t)) {
                    val expiredTransition = GenerationLifecycleClassifier.classify(job.toProgressState(), PollApiOutcome.NotFound)
                    activeJobDao.upsert(job.applying(expiredTransition, dismissed = false))
                    return@withRequestLock 0
                }
                val transient = GenerationLifecycleClassifier.classify(
                    job.toProgressState(),
                    PollApiOutcome.TransientFailure(formatPollingError(t), httpStatusCode(t)),
                )
                activeJobDao.upsert(job.applying(transient))
                return@withRequestLock 0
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

    suspend fun pollVisibleRunnableJob(job: ActiveJobEntity): JobPollNotification? {
        val lockKey = job.requestId.ifBlank { job.id }
        return persistenceCoordinator.withRequestLock(lockKey) {
            val currentJob = activeJobDao.findById(job.id) ?: job
            val currentStatus = JobStatus.fromStorage(currentJob.status)
            if (!currentStatus.isRunnable) return@withRequestLock null

            val checkOutcome = fetchCheckOutcome(currentJob.id)
            val checkTransition = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), checkOutcome)

            if (!checkTransition.shouldFetchFullStatus) {
                val updated = currentJob.applying(
                    transition = checkTransition,
                    dismissed = if (checkTransition.nextStatus == JobStatus.EXPIRED) false else currentJob.dismissed,
                )
                activeJobDao.upsert(updated)
                return@withRequestLock if (checkTransition.nextStatus == JobStatus.EXPIRED) {
                    JobPollNotification(
                        title = "Generation expired",
                        body = checkTransition.errorMessage ?: "Request expired from API",
                    )
                } else {
                    null
                }
            }

            // Persist non-terminal progress guard? Do not overwrite with terminal before status endpoint confirms.
            val statusResult = fetchStatusOutcome(currentJob.id)
            return@withRequestLock when (statusResult) {
                is StatusFetchOutcome.NotFound -> {
                    val expired = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), PollApiOutcome.NotFound)
                    activeJobDao.upsert(currentJob.applying(expired, dismissed = false))
                    JobPollNotification(
                        title = "Generation expired",
                        body = expired.errorMessage ?: "Request expired from API",
                    )
                }

                is StatusFetchOutcome.TransientFailure -> {
                    val unobservable = GenerationLifecycleClassifier.classify(
                        currentJob.toProgressState(),
                        PollApiOutcome.TransientFailure(statusResult.message, statusResult.httpCode),
                    )
                    activeJobDao.upsert(currentJob.applying(unobservable))
                    null
                }

                is StatusFetchOutcome.Success -> {
                    val statusDto = statusResult.dto
                    val statusTransition = GenerationLifecycleClassifier.classify(
                        currentJob.toProgressState(),
                        PollApiOutcome.Success(statusDto.toSnapshot()),
                    )
                    val persistResult = persistGenerationsFromStatus(
                        job = currentJob,
                        statusDto = statusDto,
                        partialFromCancel = statusTransition.nextStatus == JobStatus.FAILED ||
                            statusTransition.nextStatus == JobStatus.CANCELLED_PARTIAL,
                    )
                    val saved = persistResult.savedCount
                    // Censored/CSAM placeholders must not count as successfully completed generations.
                    val finalFinished = if (persistResult.hasBlocks) {
                        maxOf(currentJob.finished, saved)
                    } else {
                        maxOf(currentJob.finished, checkTransition.finished, statusTransition.finished, saved)
                    }

                    val resolvedSeed = persistResult.resolvedSeed.ifBlank { currentJob.seed }

                    if (!statusTransition.isTerminal) {
                        // Contradictory check vs status: keep non-terminal classified state and preserve progress.
                        activeJobDao.upsert(
                            currentJob.applying(
                                transition = statusTransition.copy(finished = finalFinished),
                                seed = resolvedSeed,
                            ),
                        )
                        return@withRequestLock null
                    }

                    if (persistResult.allBlocked) {
                        activeJobDao.upsert(
                            currentJob.applying(
                                transition = statusTransition.copy(
                                    nextStatus = JobStatus.FAILED,
                                    finished = finalFinished,
                                    errorMessage = persistResult.errorMessage()
                                        ?: "Censored NSFW",
                                ),
                                dismissed = false,
                                seed = resolvedSeed,
                            ),
                        )
                        return@withRequestLock JobPollNotification(
                            title = "Generation blocked",
                            body = persistResult.errorMessage() ?: "Censored NSFW",
                        )
                    }

                    if (statusTransition.nextStatus == JobStatus.FAILED ||
                        statusTransition.nextStatus == JobStatus.CANCELLED_PARTIAL
                    ) {
                        val terminalStatus = if (finalFinished > 0) JobStatus.CANCELLED_PARTIAL else JobStatus.FAILED
                        val failBody = when {
                            finalFinished > 0 && persistResult.hasBlocks ->
                                "Saved $finalFinished image(s); ${persistResult.blockedCount} blocked"
                            finalFinished > 0 -> "Saved $finalFinished image(s) before stop."
                            persistResult.errorMessage() != null -> persistResult.errorMessage()!!
                            else -> statusTransition.errorMessage ?: "Workers could not process this request."
                        }
                        activeJobDao.upsert(
                            currentJob.applying(
                                transition = statusTransition.copy(
                                    nextStatus = terminalStatus,
                                    finished = finalFinished,
                                    errorMessage = persistResult.errorMessage() ?: statusTransition.errorMessage,
                                ),
                                dismissed = false,
                                seed = resolvedSeed,
                            ),
                        )
                        return@withRequestLock JobPollNotification(
                            title = if (finalFinished > 0) "Partial images saved" else "Generation failed",
                            body = failBody,
                        )
                    }

                    val autoClear = settingsStore.settings.first().autoClearCompletedQueue
                    activeJobDao.upsert(
                        currentJob.applying(
                            transition = statusTransition.copy(
                                finished = finalFinished,
                                errorMessage = persistResult.errorMessage() ?: statusTransition.errorMessage,
                            ),
                            dismissed = autoClear,
                            dismissedAtFinishedCount = if (autoClear) finalFinished else 0,
                            seed = resolvedSeed,
                        ),
                    )
                    val blockNotice = persistResult.errorMessage()
                    if (saved == 0 && blockNotice == null) {
                        null
                    } else {
                        JobPollNotification(
                            title = when {
                                saved > 0 && blockNotice != null ->
                                    "Saved $saved image(s); ${persistResult.blockedCount} blocked"
                                saved > 0 -> "Saved $saved WebP image(s)"
                                else -> "Generation blocked"
                            },
                            body = blockNotice ?: currentJob.modelsJoined.replace("||", ", "),
                        )
                    }
                }
            }
        }
    }

    suspend fun syncDismissedJobs(): List<JobPollNotification> {
        val dismissedJobs = activeJobDao.getDismissed()
        val notifications = mutableListOf<JobPollNotification>()
        for (job in dismissedJobs) {
            val lockKey = job.requestId.ifBlank { job.id }
            val notif = persistenceCoordinator.withRequestLock(lockKey) {
                val currentJob = activeJobDao.findById(job.id) ?: job
                val currentStatus = JobStatus.fromStorage(currentJob.status)
                if (currentJob.requestId.isBlank() || currentStatus == JobStatus.LOCAL_QUEUED) {
                    if (currentStatus.isTerminal) {
                        activeJobDao.deleteById(currentJob.id)
                    }
                    return@withRequestLock null
                }

                val checkOutcome = fetchCheckOutcome(currentJob.id)
                if (checkOutcome is PollApiOutcome.NotFound) {
                    if (currentStatus.isTerminal) {
                        activeJobDao.deleteById(currentJob.id)
                        return@withRequestLock null
                    } else {
                        val expired = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), PollApiOutcome.NotFound)
                        activeJobDao.upsert(currentJob.applying(expired, dismissed = false, dismissedAtFinishedCount = 0))
                        return@withRequestLock JobPollNotification(
                            title = "Generation expired",
                            body = expired.errorMessage ?: "Request expired from API",
                        )
                    }
                }
                if (checkOutcome !is PollApiOutcome.Success) {
                    return@withRequestLock null
                }

                val checkTransition = GenerationLifecycleClassifier.classify(currentJob.toProgressState(), checkOutcome)
                val newFinishedArrived = shouldResurfaceDismissedJob(currentJob.dismissedAtFinishedCount, checkOutcome.snapshot.finished)
                val becameTerminal = !currentStatus.isTerminal && checkTransition.isTerminal
                if (!newFinishedArrived && !becameTerminal) {
                    return@withRequestLock null
                }

                val statusResult = fetchStatusOutcome(currentJob.id)
                if (statusResult !is StatusFetchOutcome.Success) {
                    return@withRequestLock null
                }
                val statusDto = statusResult.dto
                val statusTransition = GenerationLifecycleClassifier.classify(
                    currentJob.toProgressState(),
                    PollApiOutcome.Success(statusDto.toSnapshot()),
                )
                val partial = currentStatus == JobStatus.CANCELLED_PARTIAL ||
                    currentStatus == JobStatus.FAILED ||
                    statusTransition.nextStatus == JobStatus.FAILED ||
                    statusTransition.nextStatus == JobStatus.CANCELLED_PARTIAL
                val persistResult = persistGenerationsFromStatus(currentJob, statusDto, partialFromCancel = partial)
                val saved = persistResult.savedCount
                val finalFinished = if (persistResult.hasBlocks) {
                    maxOf(currentJob.finished, saved)
                } else {
                    maxOf(currentJob.finished, checkTransition.finished, statusTransition.finished, saved)
                }
                val resolvedTransition = when {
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

                activeJobDao.upsert(
                    currentJob.applying(
                        transition = resolvedTransition,
                        dismissed = false,
                        dismissedAtFinishedCount = 0,
                        seed = persistResult.resolvedSeed.ifBlank { currentJob.seed },
                    ),
                )
                if (resolvedTransition.nextStatus == JobStatus.FAILED) {
                    JobPollNotification(
                        title = if (persistResult.allBlocked) "Generation blocked" else "Generation failed",
                        body = resolvedTransition.errorMessage ?: "Workers could not process this request.",
                    )
                } else if (saved > 0 || persistResult.hasBlocks) {
                    val blockNotice = persistResult.errorMessage()
                    JobPollNotification(
                        title = when {
                            blockNotice != null && saved > 0 ->
                                "Saved $saved image(s); ${persistResult.blockedCount} blocked"
                            blockNotice != null -> "Generation blocked"
                            else -> "New result for request"
                        },
                        body = blockNotice
                            ?: "${currentJob.modelsJoined.replace("||", ", ")} · $finalFinished/${currentJob.total}",
                    )
                } else {
                    null
                }
            }
            if (notif != null) {
                notifications += notif
            }
        }
        return notifications
    }

    suspend fun dismissJob(jobId: String) {
        val job = activeJobDao.findById(jobId) ?: return
        activeJobDao.dismissById(job.id, job.finished)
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
                                createdAtMillis = System.currentTimeMillis(),
                                styleId = job.styleId,
                                styleName = job.styleName,
                                rawPrompt = job.rawPrompt,
                                rawNegativePrompt = job.rawNegativePrompt,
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
            val req = Request.Builder().url(imgField).build()
            downloadOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                return@withContext resp.body?.bytes()
            }
        }
        runCatching { Base64.decode(imgField, Base64.DEFAULT) }.getOrNull()
    }

    suspend fun toggleHistoryFavorite(id: String, fav: Boolean) = promptHistoryDao.setFavorite(id, fav)
    suspend fun toggleImageFavorite(id: String, fav: Boolean) = savedImageDao.setFavorite(id, fav)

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
        val moved = storageManager.moveInternalImageToExternal(image.fileUri, settings) { external ->
            database.withTransaction {
                savedImageDao.updateFileLocationIfMatching(
                    id = image.id,
                    expectedFileUri = image.fileUri,
                    fileUri = external.uriString,
                    destinationLabel = external.destinationLabel,
                ) > 0
            }
        } ?: return null
        return moved.destinationLabel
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
            val moved = storageManager.moveInternalImageToExternal(entity.fileUri, settings) { external ->
                database.withTransaction {
                    savedImageDao.updateFileLocationIfMatching(
                        id = entity.id,
                        expectedFileUri = entity.fileUri,
                        fileUri = external.uriString,
                        destinationLabel = external.destinationLabel,
                    ) > 0
                }
            }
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
            val body = runCatching { t.response()?.errorBody()?.string() }.getOrNull()
            if (!body.isNullOrBlank()) {
                val parsedMsg = runCatching {
                    json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                if (!parsedMsg.isNullOrBlank()) return "HTTP ${t.code()}: $parsedMsg"
            }
            return "HTTP ${t.code()} $fallbackLabel"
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
        val history = promptHistoryDao.getAll()
        val defaults = modelDefaultsDao.getAll()
        val images = savedImageDao.getAll()
        val jobs = activeJobDao.getAll()
        val favorites = assetFavoriteDao.getAll()
        val currentSettings = settingsStore.settings.first()
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = history,
            modelDefaults = defaults,
            savedImages = images,
            activeJobs = jobs,
            assetFavorites = favorites,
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
            promptHistoryCount = history.size,
            modelDefaultsCount = defaults.size,
            savedImagesCount = images.size,
            activeJobsCount = jobs.size,
            assetFavoritesCount = favorites.size,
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

            val historyEntities = bundle.promptHistory.map { it.toEntity() }
            val defaultEntities = bundle.modelDefaults.map { it.toEntity() }
            val imageEntities = bundle.savedImages.map { it.toEntity() }
            val jobEntities = bundle.activeJobs.map { it.toEntity() }
            val favoriteEntities = AssetFavoritePolicy
                .deduplicate(bundle.assetFavorites.map { it.toEntity().toDomain() })
                .map { it.toEntity() }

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
                    useSeparateActivities = current.useSeparateActivities,
                    collapsibleSections = current.collapsibleSections,
                    stylesPickerFilter = current.stylesPickerFilter,
                    modelsPickerFilter = current.modelsPickerFilter,
                    onboardingCompleted = current.onboardingCompleted,
                    aiNoticeDismissed = current.aiNoticeDismissed,
                    backgroundCollectorLastEnabled = current.backgroundCollectorLastEnabled,
                ) else current
                DatabaseBackupCodec.mergeSettings(settingsDto, base)
            }

            // For replace mode, snapshot the current Room contents before writing so we can
            // attempt a rollback if the subsequent DataStore write fails. The snapshot is taken
            // inside a read transaction to get a consistent view.
            val roomSnapshot: RoomSnapshot? = if (replaceExisting && mergedSettings != null) {
                database.withTransaction {
                    RoomSnapshot(
                        history = promptHistoryDao.getAll(),
                        defaults = modelDefaultsDao.getAll(),
                        images = savedImageDao.getAll(),
                        jobs = activeJobDao.getAll(),
                        favorites = assetFavoriteDao.getAll(),
                    )
                }
            } else {
                null
            }

            database.withTransaction {
                if (replaceExisting) {
                    promptHistoryDao.deleteAll()
                    modelDefaultsDao.deleteAll()
                    savedImageDao.deleteAll()
                    activeJobDao.deleteAll()
                    assetFavoriteDao.deleteAll()
                }
                if (historyEntities.isNotEmpty()) promptHistoryDao.upsertAll(historyEntities)
                if (defaultEntities.isNotEmpty()) modelDefaultsDao.upsertAll(defaultEntities)
                if (imageEntities.isNotEmpty()) savedImageDao.upsertAll(imageEntities)
                if (jobEntities.isNotEmpty()) activeJobDao.upsertAll(jobEntities)
                if (favoriteEntities.isNotEmpty()) assetFavoriteDao.upsertAll(favoriteEntities)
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
                                database.withTransaction {
                                    promptHistoryDao.deleteAll()
                                    modelDefaultsDao.deleteAll()
                                    savedImageDao.deleteAll()
                                    activeJobDao.deleteAll()
                                    assetFavoriteDao.deleteAll()
                                    if (roomSnapshot.history.isNotEmpty()) promptHistoryDao.upsertAll(roomSnapshot.history)
                                    if (roomSnapshot.defaults.isNotEmpty()) modelDefaultsDao.upsertAll(roomSnapshot.defaults)
                                    if (roomSnapshot.images.isNotEmpty()) savedImageDao.upsertAll(roomSnapshot.images)
                                    if (roomSnapshot.jobs.isNotEmpty()) activeJobDao.upsertAll(roomSnapshot.jobs)
                                    if (roomSnapshot.favorites.isNotEmpty()) assetFavoriteDao.upsertAll(roomSnapshot.favorites)
                                }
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
                promptHistoryCount = historyEntities.size,
                modelDefaultsCount = defaultEntities.size,
                savedImagesCount = imageEntities.size,
                activeJobsCount = jobEntities.size,
                assetFavoritesCount = favoriteEntities.size,
                settingsApplied = settingsApplied,
                apiKeysRestored = settingsApplied && (restoreHordeKey || restoreCivitaiKey),
            )
        }

    suspend fun importExternalImage(uri: Uri, meta: ParsedImageMetadata): SavedImage = withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open image stream")
        val genId = UUID.randomUUID().toString().replace("-", "").take(16)
        val modelLabel = meta.model?.ifBlank { null } ?: "Imported (${meta.generatorSource})"
        val cleanRequestJson = meta.rawPayloadJson?.takeIf { it.isNotBlank() } ?: meta.rawMetadataText
        val importStatusJson = buildImportStatusJson(meta)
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
            createdAtMillis = System.currentTimeMillis(),
            styleId = meta.styleId,
            styleName = meta.styleName,
            rawPrompt = meta.rawPrompt,
            rawNegativePrompt = meta.rawNegativePrompt,
        )
        try {
            savedImageDao.upsert(entity)
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                runCatching { storageManager.deleteBackedFile(stored.uriString) }
            }
            throw t
        }
        SavedImage(
            id = entity.id,
            requestId = entity.requestId,
            generationId = entity.generationId,
            fileUri = entity.fileUri,
            prompt = entity.prompt,
            negativePrompt = entity.negativePrompt,
            model = entity.model,
            seed = entity.seed,
            steps = entity.steps,
            cfg = entity.cfg,
            clipSkip = entity.clipSkip,
            sampler = entity.sampler,
            scheduler = entity.scheduler,
            width = entity.width,
            height = entity.height,
            destinationLabel = entity.destinationLabel,
            isFavorite = entity.isFavorite,
            partialFromCancel = entity.partialFromCancel,
            requestJson = entity.requestJson,
            statusMetadataJson = entity.statusMetadataJson,
            createdAtMillis = entity.createdAtMillis,
            styleId = entity.styleId,
            styleName = entity.styleName,
            rawPrompt = entity.rawPrompt,
            rawNegativePrompt = entity.rawNegativePrompt,
        )
    }

    private suspend fun fetchCheckOutcome(jobId: String): PollApiOutcome =
        try {
            PollApiOutcome.Success(hordeApi.checkGeneration(jobId).toSnapshot())
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (isHttp404(t)) {
                PollApiOutcome.NotFound
            } else {
                PollApiOutcome.TransientFailure(formatPollingError(t), httpStatusCode(t))
            }
        }

    private suspend fun fetchStatusOutcome(jobId: String): StatusFetchOutcome =
        try {
            StatusFetchOutcome.Success(hordeApi.getGenerationStatus(jobId))
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (isHttp404(t)) {
                StatusFetchOutcome.NotFound
            } else {
                StatusFetchOutcome.TransientFailure(formatPollingError(t), httpStatusCode(t))
            }
        }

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
    )

    private fun ActiveJobEntity.applying(
        transition: ClassifiedJobTransition,
        dismissed: Boolean = this.dismissed,
        dismissedAtFinishedCount: Int = this.dismissedAtFinishedCount,
        seed: String = this.seed,
    ): ActiveJobEntity {
        val resolvedWarnings = GenerationLifecycleClassifier.resolveWarningsForTransition(
            previousStatus = JobStatus.fromStorage(status),
            previousProcessing = processing,
            nextStatus = transition.nextStatus,
            finished = transition.finished,
            warnings = decodeWarnings(warningsJson),
        )
        return copy(
            status = transition.nextStatus.name,
            finished = transition.finished,
            processing = transition.processing,
            waitTimeSeconds = transition.waitTimeSeconds,
            queuePosition = transition.queuePosition,
            seed = seed,
            errorMessage = transition.errorMessage,
            warningsJson = encodeWarnings(resolvedWarnings),
            dismissed = dismissed,
            dismissedAtFinishedCount = dismissedAtFinishedCount,
        )
    }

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

    private sealed interface StatusFetchOutcome {
        data class Success(val dto: GenerationStatusDto) : StatusFetchOutcome
        data object NotFound : StatusFetchOutcome
        data class TransientFailure(val message: String, val httpCode: Int? = null) : StatusFetchOutcome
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
        val payload = buildJsonObject {
            put("username", recipientUsernameOrId)
            put("amount", amount)
        }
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
        val payload = buildJsonObject {
            username?.let { put("username", it) }
            contact?.let { put("contact", it) }
            publicWorkers?.let { put("public_workers", it) }
        }
        val updated = executeWithAdbLogging("user profile update") {
            hordeApi.updateUser(userId, payload)
        }
        updated.publicWorkers?.let { enabled ->
            settingsStore.setPublicWorkersStatus(userId, enabled)
        }
        updated
    }

    suspend fun fetchSharedKeys(knownIds: List<String>? = null): List<HordeSharedKey> = withContext(Dispatchers.IO) {
        val ids = knownIds ?: executeWithAdbLogging("fetch user shared key IDs") {
            hordeApi.findUser().sharedkeyIds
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
        val payload = buildJsonObject {
            put("name", name.trim())
            kudos?.let { put("kudos", it) }
            // Omit expiry from payload when unset per user specification
            expiryDays?.let { put("expiry", it) }
            maxImagePixels?.let { put("max_image_pixels", it) }
            maxImageSteps?.let { put("max_image_steps", it) }
            maxTextTokens?.let { put("max_text_tokens", it) }
        }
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
        val payload = buildJsonObject {
            name?.let { put("name", it.trim()) }
            kudos?.let { put("kudos", it) }
            expiryDays?.let { put("expiry", it) }
            maxImagePixels?.let { put("max_image_pixels", it) }
            maxImageSteps?.let { put("max_image_steps", it) }
            maxTextTokens?.let { put("max_text_tokens", it) }
        }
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
                user.workerIds.distinct().mapNotNull { workerId ->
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
    ): WorkerDirectoryPage = withContext(Dispatchers.IO) {
        val cleanType = type?.trim()?.takeIf { it.isNotEmpty() }
        val cleanName = nameContains?.trim()?.takeIf { it.isNotEmpty() }
        try {
            val page = executeWithAdbLogging("fetch workers page") {
                hordeApi.getWorkersPage(
                    limit = limit,
                    cursor = cursor,
                    type = cleanType,
                    nameContains = cleanName,
                    online = online,
                    ownerId = ownerId,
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
                    hordeApi.getWorkers(type = cleanType, name = null)
                }.map { it.toDomain() }
                val filtered = legacyWorkers.filter { worker ->
                    val matchesName = cleanName == null ||
                        worker.name.contains(cleanName, ignoreCase = true) ||
                        worker.id.contains(cleanName, ignoreCase = true) ||
                        (worker.owner?.contains(cleanName, ignoreCase = true) == true) ||
                        (worker.teamName?.contains(cleanName, ignoreCase = true) == true) ||
                        worker.models.any { it.contains(cleanName, ignoreCase = true) }
                    val matchesOnline = online == null || worker.online == online
                    val matchesOwner = ownerId == null ||
                        worker.owner?.trim()?.substringAfterLast('#')?.toLongOrNull() == ownerId
                    matchesName && matchesOnline && matchesOwner
                }
                WorkerDirectoryPage(
                    workers = filtered,
                    nextCursor = null,
                    total = filtered.size,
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
            user.workerIds.distinct().map { workerId ->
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
            totalWorkerCount = maxOf(user.workerCount, merged.size),
            workers = merged,
            notFound = false,
            workersPrivate = merged.isEmpty() && user.workerCount > 0,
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
        val payload = buildJsonObject {
            maintenance?.let { put("maintenance", it) }
            maintenanceMsg?.let { put("maintenance_msg", it) }
            info?.let { put("info", it) }
            name?.let { put("name", it.trim()) }
            team?.let { put("team", it) }
        }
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
        val payload = buildJsonObject {
            workerId?.takeIf { it.isNotBlank() }?.let { put("worker_id", it) }
            put("message", message.trim())
            expiryHours?.let { put("expiry", it) }
        }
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
        val payload = buildJsonObject {
            put("name", name.trim())
            info?.trim()?.takeIf { it.isNotBlank() }?.let { put("info", it) }
        }
        executeWithAdbLogging("create team") {
            hordeApi.createTeam(payload)
        }
    }

    suspend fun updateTeam(teamId: String, name: String?, info: String?): ModifyTeamDto = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            name?.trim()?.takeIf { it.isNotBlank() }?.let { put("name", it) }
            info?.trim()?.let { put("info", it) }
        }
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
            val code = err.code()
            val rawBody = runCatching { err.response()?.errorBody()?.string() }.getOrNull().orEmpty()
            Log.e("HordeApi", "[$actionLabel] HTTP Status: $code, Response Dump: ${rawBody.ifBlank { "<empty>" }}")
            val parsedJson = if (rawBody.isNotBlank()) {
                runCatching { json.parseToJsonElement(rawBody) }.getOrNull()
            } else {
                null
            }
            val isNonJson = parsedJson == null && rawBody.isNotBlank()
            val parsedMessage = runCatching {
                parsedJson?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            val userMsg = parsedMessage?.takeIf { it.isNotBlank() }
                ?.let { "HTTP $code: $it" }
                ?: if (isNonJson) {
                    "HTTP $code: Unexpected non-JSON response from server. Please try again later."
                } else {
                    "HTTP $code $actionLabel failed"
                }
            return ApiFailureInfo(
                userMessage = userMsg,
                isNonJson = isNonJson,
                shouldRetryNonJson = isNonJson || code >= 500,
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

        internal fun buildImportStatusJson(meta: ParsedImageMetadata): String = buildJsonObject {
            put("imported", true)
            put("generator", meta.generatorSource)
            put("format", meta.format)
        }.toString()
    }
}
