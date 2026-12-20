package net.hordeslop.studio.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.security.MessageDigest
import kotlin.math.roundToInt
import net.hordeslop.studio.data.local.ModelDefaultsEntity
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.HordePromptFormat
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelBaselines
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.domain.jsonPrimitiveOrNull
import net.hordeslop.studio.domain.runCatchingCancellable
import okhttp3.OkHttpClient
import okhttp3.Request

private const val MODEL_REF_URL =
    "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-image-model-reference/main/stable_diffusion.json"

data class ModelRefEntry(
    val baseline: String = "SD 1.5",
    val normalizedBaseline: String = baseline,
    val homepage: String = "",
    val configFilePaths: List<String> = emptyList(),
    val description: String = "",
    val showcases: List<String> = emptyList(),
    val defaultSteps: Int = 28,
    val defaultSampler: String = "k_euler",
    val defaultScheduler: String = "normal",
    val defaultClipSkip: Int = 1,
    val suggestedMinSteps: Int = 15,
    val suggestedMaxSteps: Int = 45,
    val suggestedMinCfg: Float = 3.5f,
    val suggestedMaxCfg: Float = 9.5f,
    val suggestedWidth: Int = 512,
    val suggestedHeight: Int = 512,
    val modelStyle: String = "",
    val tags: List<String> = emptyList(),
)

class ModelReferenceRepository(
    private val rawOkHttpClient: OkHttpClient,
    private val json: Json,
    private val modelRefUrl: String = MODEL_REF_URL,
) {
    private val fetchMutex = Mutex()

    @Volatile
    private var cachedRef: Map<String, ModelRefEntry>? = null

    suspend fun loadModelReference(): Map<String, ModelRefEntry> {
        cachedRef?.let { return it }
        return fetchMutex.withLock {
            cachedRef?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val result = mutableMapOf<String, ModelRefEntry>()
                var fetchSucceeded = false
                runCatchingCancellable {
                    val req = Request.Builder().url(modelRefUrl).build()
                    rawOkHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val body = resp.body?.string().orEmpty()
                        val root = json.parseToJsonElement(body).jsonObject
                        for ((modelName, elem) in root) {
                            val obj = elem.jsonObject
                            val rawBaseline = obj["baseline"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val homepage = obj["homepage"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            val description = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            val configObj = obj["config"] as? JsonObject
                            val configFilePaths = (configObj?.get("files") as? JsonArray)
                                ?.mapNotNull { fileElem ->
                                    (fileElem as? JsonObject)?.get("path")?.jsonPrimitiveOrNull()?.contentOrNull?.trim()
                                }
                                ?.filter { it.isNotEmpty() }
                                ?: emptyList()

                            val baselineKind = ModelBaselines.classifyKind(
                                name = modelName,
                                rawBaseline = rawBaseline,
                                configFilePaths = configFilePaths,
                                homepage = homepage,
                                description = description,
                            )
                            val isDistilled = ModelBaselines.isDistilledFastModel(modelName, rawBaseline)

                            val showcases = (obj["showcases"] as? JsonArray)
                                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                                ?: emptyList()
                            val minCfg = obj["min_cfg_scale"]?.jsonPrimitive?.floatOrNull
                                ?: if (isDistilled) 1f else 3.5f
                            val maxCfg = obj["max_cfg_scale"]?.jsonPrimitive?.floatOrNull
                                ?: if (isDistilled) 4f else 9.5f
                            val defDim = baselineKind.defaultDimension
                            val defSteps = when {
                                isDistilled -> 6
                                defDim >= 1024 -> 30
                                else -> 28
                            }
                            val refStyle = obj["style"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            val tags = (obj["tags"] as? JsonArray)
                                ?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull?.trim() }
                                ?.filter { it.isNotEmpty() }
                                ?: emptyList()
                            result[modelName] = ModelRefEntry(
                                baseline = rawBaseline.ifBlank { baselineKind.displayLabel },
                                normalizedBaseline = baselineKind.displayLabel,
                                homepage = homepage,
                                configFilePaths = configFilePaths,
                                description = description,
                                showcases = showcases,
                                defaultSteps = defSteps,
                                defaultSampler = configObj?.get("sampler")?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: "k_euler",
                                defaultScheduler = configObj?.get("scheduler")?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: "normal",
                                defaultClipSkip = baselineKind.defaultClipSkip,
                                suggestedMinSteps = if (isDistilled) 4 else 18,
                                suggestedMaxSteps = if (isDistilled) 10 else 45,
                                suggestedMinCfg = minCfg,
                                suggestedMaxCfg = maxCfg,
                                suggestedWidth = defDim,
                                suggestedHeight = defDim,
                                modelStyle = refStyle,
                                tags = tags,
                            )
                        }
                        fetchSucceeded = true
                    }
                }
                val immutableResult = result.toMap()
                if (fetchSucceeded && immutableResult.isNotEmpty()) {
                    cachedRef = immutableResult
                }
                immutableResult
            }
        }
    }

    fun mergeModels(
        activeModels: List<ActiveModelDto>,
        referenceMap: Map<String, ModelRefEntry>,
        savedDefaults: Map<String, ModelDefaultsEntity>,
        availabilityKnown: Boolean = true,
    ): List<HordeModel> {
        val refByNorm = HashMap<String, Pair<String, ModelRefEntry>>(referenceMap.size)
        for ((name, entry) in referenceMap) {
            val clean = name.trim()
            if (clean.isEmpty()) continue
            val norm = HordeModelAvailability.normalizeModelKey(clean)
            if (norm !in refByNorm) {
                refByNorm[norm] = clean to entry
            }
        }
        val defaultsByNorm = HashMap<String, ModelDefaultsEntity>(savedDefaults.size)
        for ((name, entity) in savedDefaults) {
            val norm = HordeModelAvailability.normalizeModelKey(name)
            if (norm.isNotEmpty() && norm !in defaultsByNorm) {
                defaultsByNorm[norm] = entity
            }
        }

        val deduplicatedActive = LinkedHashMap<String, ActiveModelDto>()
        for (dto in activeModels) {
            val isImageType = dto.type.isBlank() || dto.type.trim().equals("image", ignoreCase = true)
            val cleanName = dto.name.trim()
            if (!isImageType || cleanName.isEmpty()) continue
            val norm = HordeModelAvailability.normalizeModelKey(cleanName)
            val canonicalName = refByNorm[norm]?.first ?: cleanName
            val existing = deduplicatedActive[norm]
            if (existing == null) {
                deduplicatedActive[norm] = dto.copy(name = canonicalName)
            } else {
                deduplicatedActive[norm] = existing.copy(
                    count = maxOf(existing.count, dto.count),
                    queued = maxOf(existing.queued, dto.queued),
                    eta = if (existing.eta > 0 && dto.eta > 0) minOf(existing.eta, dto.eta) else maxOf(existing.eta, dto.eta),
                    performance = maxOf(existing.performance, dto.performance),
                )
            }
        }

        fun buildModel(
            name: String,
            ref: ModelRefEntry?,
            workers: Int,
            queued: Int,
            etaSeconds: Int,
        ): HordeModel {
            val baselineKind = ModelBaselines.classifyKind(
                name = name,
                rawBaseline = ref?.baseline,
                configFilePaths = ref?.configFilePaths.orEmpty(),
                homepage = ref?.homepage.orEmpty(),
                description = ref?.description.orEmpty(),
            )
            val isDistilled = ModelBaselines.isDistilledFastModel(name, ref?.baseline)
            val defDim = baselineKind.defaultDimension
            val defWidth = ref?.suggestedWidth ?: defDim
            val defHeight = ref?.suggestedHeight ?: defDim
            return HordeModel(
                name = name,
                baseline = baselineKind.displayLabel,
                workers = workers.coerceAtLeast(0),
                queued = queued.coerceAtLeast(0),
                etaSeconds = etaSeconds.coerceAtLeast(0),
                defaultSteps = ref?.defaultSteps ?: when {
                    isDistilled -> 6
                    defDim >= 1024 -> 30
                    else -> 28
                },
                defaultSampler = ref?.defaultSampler ?: "k_euler",
                defaultScheduler = ref?.defaultScheduler ?: "normal",
                defaultClipSkip = ref?.defaultClipSkip ?: baselineKind.defaultClipSkip,
                suggestedMinSteps = ref?.suggestedMinSteps ?: if (isDistilled) 4 else 18,
                suggestedMaxSteps = ref?.suggestedMaxSteps ?: if (isDistilled) 10 else 45,
                suggestedMinCfg = ref?.suggestedMinCfg ?: if (isDistilled) 1f else 3.5f,
                suggestedMaxCfg = ref?.suggestedMaxCfg ?: if (isDistilled) 4f else 9.5f,
                suggestedWidth = defWidth,
                suggestedHeight = defHeight,
                previewImageUrls = ref?.showcases.orEmpty(),
                showcaseText = ref?.description?.take(120).orEmpty(),
                description = ref?.description.orEmpty(),
                modelStyle = ref?.modelStyle.orEmpty(),
                tags = ref?.tags.orEmpty(),
                availabilityKnown = availabilityKnown,
            )
        }

        val list: List<HordeModel> = when {
            deduplicatedActive.isEmpty() && refByNorm.isEmpty() ->
                HordeConstants.FALLBACK_SEED_MODELS.map { it.copy(availabilityKnown = false) }
            deduplicatedActive.isEmpty() ->
                refByNorm.values.map { (name, ref) ->
                    buildModel(
                        name = name,
                        ref = ref,
                        workers = 0,
                        queued = 0,
                        etaSeconds = 0,
                    )
                }
            else -> buildList {
                for ((norm, dto) in deduplicatedActive) {
                    val ref = referenceMap[dto.name] ?: refByNorm[norm]?.second
                    add(
                        buildModel(
                            name = dto.name,
                            ref = ref,
                            workers = dto.count,
                            queued = dto.queued.roundToInt(),
                            etaSeconds = dto.eta,
                        ),
                    )
                }
                for ((norm, pair) in refByNorm) {
                    if (norm !in deduplicatedActive) {
                        add(
                            buildModel(
                                name = pair.first,
                                ref = pair.second,
                                workers = 0,
                                queued = 0,
                                etaSeconds = 0,
                            ),
                        )
                    }
                }
            }
        }

        return list.map { model ->
            val saved = savedDefaults[model.name]
                ?: defaultsByNorm[HordeModelAvailability.normalizeModelKey(model.name)]
                ?: return@map model
            model.copy(
                defaultSteps = saved.steps,
                defaultSampler = saved.sampler,
                defaultScheduler = saved.scheduler,
                defaultClipSkip = saved.clipSkip,
            )
        }.sortedWith(
            compareByDescending<HordeModel> { it.workers }
                .thenBy { it.name.lowercase() },
        )
    }

    private sealed interface ConditionalFetch<out T> {
        data class Success<T>(val data: T, val etag: String?) : ConditionalFetch<T>
        data class NotModified(val etag: String?) : ConditionalFetch<Nothing>
        data object Failure : ConditionalFetch<Nothing>
    }

    private val previewsMutex = Mutex()
    @Volatile
    private var cachedStylePreviews: Map<String, List<String>>? = null
    @Volatile
    private var cachedStylePreviewsEtag: String? = null

    suspend fun loadStylePreviews(
        previewsUrl: String = HordeConstants.DEFAULT_STYLES_PREVIEWS_URL,
        forceRefresh: Boolean = false,
    ): Map<String, List<String>> = withContext(Dispatchers.IO) {
        val isDefaultUrl = previewsUrl == HordeConstants.DEFAULT_STYLES_PREVIEWS_URL
        if (isDefaultUrl && !forceRefresh) {
            cachedStylePreviews?.let { return@withContext it }
        }
        previewsMutex.withLock {
            if (isDefaultUrl && !forceRefresh) {
                cachedStylePreviews?.let { return@withLock it }
            }
            val etagToSend = if (isDefaultUrl) cachedStylePreviewsEtag else null
            when (val fetched = fetchPreviewsMapFromUrl(previewsUrl, ifNoneMatch = etagToSend)) {
                is ConditionalFetch.NotModified -> {
                    if (isDefaultUrl && fetched.etag != null) {
                        cachedStylePreviewsEtag = fetched.etag
                    }
                    cachedStylePreviews.orEmpty()
                }
                is ConditionalFetch.Success -> {
                    if (isDefaultUrl && fetched.data.isNotEmpty()) {
                        cachedStylePreviews = fetched.data
                        cachedStylePreviewsEtag = fetched.etag
                    }
                    fetched.data
                }
                ConditionalFetch.Failure -> {
                    if (isDefaultUrl) cachedStylePreviews.orEmpty() else emptyMap()
                }
            }
        }
    }

    fun clearStylePreviewsCache() {
        cachedStylePreviews = null
        cachedStylePreviewsEtag = null
    }

    private fun fetchPreviewsMapFromUrl(
        url: String,
        ifNoneMatch: String? = null,
    ): ConditionalFetch<Map<String, List<String>>> {
        var outcome: ConditionalFetch<Map<String, List<String>>> = ConditionalFetch.Failure
        runCatchingCancellable {
            val reqBuilder = Request.Builder().url(url)
            if (!ifNoneMatch.isNullOrBlank()) {
                reqBuilder.header("If-None-Match", ifNoneMatch)
            }
            rawOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) {
                    outcome = ConditionalFetch.NotModified(etag = resp.header("ETag") ?: ifNoneMatch)
                    return@use
                }
                if (!resp.isSuccessful) return@use
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val result = mutableMapOf<String, List<String>>()
                for ((styleName, elem) in root) {
                    val obj = elem as? JsonObject ?: continue
                    val urls = listOfNotNull(
                        obj["place"]?.jsonPrimitiveOrNull()?.contentOrNull,
                        obj["person"]?.jsonPrimitiveOrNull()?.contentOrNull,
                        obj["thing"]?.jsonPrimitiveOrNull()?.contentOrNull,
                    ).filter { it.isNotBlank() }
                    if (urls.isNotEmpty()) {
                        result[styleName.trim().lowercase()] = urls
                    }
                }
                outcome = ConditionalFetch.Success(data = result, etag = resp.header("ETag"))
            }
        }
        return outcome
    }

    fun parseCategoriesJson(body: String): Map<String, List<String>> {
        val result = mutableMapOf<String, MutableList<String>>()
        val root = json.parseToJsonElement(body).jsonObject
        for ((categoryName, elem) in root) {
            val cleanCat = categoryName.trim()
            if (cleanCat.isEmpty()) continue
            val styleNames = elem as? JsonArray ?: continue
            for (entry in styleNames) {
                val nameKey = entry.jsonPrimitiveOrNull()?.contentOrNull?.trim()?.lowercase()
                    ?: continue
                if (nameKey.isEmpty()) continue
                val list = result.getOrPut(nameKey) { mutableListOf() }
                if (cleanCat !in list) list += cleanCat
            }
        }
        return result
    }

    private fun fetchCategoriesMapFromUrl(
        categoriesUrl: String,
        ifNoneMatch: String? = null,
    ): ConditionalFetch<Map<String, List<String>>> {
        var outcome: ConditionalFetch<Map<String, List<String>>> = ConditionalFetch.Failure
        runCatchingCancellable {
            val reqBuilder = Request.Builder().url(categoriesUrl)
            if (!ifNoneMatch.isNullOrBlank()) {
                reqBuilder.header("If-None-Match", ifNoneMatch)
            }
            rawOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) {
                    outcome = ConditionalFetch.NotModified(etag = resp.header("ETag") ?: ifNoneMatch)
                    return@use
                }
                if (!resp.isSuccessful) return@use
                val body = resp.body?.string().orEmpty()
                outcome = ConditionalFetch.Success(
                    data = parseCategoriesJson(body),
                    etag = resp.header("ETag"),
                )
            }
        }
        return outcome
    }

    private fun fetchRawTextFromUrl(
        url: String,
        ifNoneMatch: String? = null,
    ): ConditionalFetch<String> {
        var outcome: ConditionalFetch<String> = ConditionalFetch.Failure
        runCatchingCancellable {
            val reqBuilder = Request.Builder().url(url)
            if (!ifNoneMatch.isNullOrBlank()) {
                reqBuilder.header("If-None-Match", ifNoneMatch)
            }
            rawOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) {
                    outcome = ConditionalFetch.NotModified(etag = resp.header("ETag") ?: ifNoneMatch)
                    return@use
                }
                if (!resp.isSuccessful) return@use
                val body = resp.body?.string().orEmpty()
                outcome = ConditionalFetch.Success(
                    data = body,
                    etag = resp.header("ETag"),
                )
            }
        }
        return outcome
    }

    fun parseRepoStylesJson(
        body: String,
        isOfficialRepo: Boolean,
        previewsMap: Map<String, List<String>>,
        categoriesByStyleKey: Map<String, List<String>>,
        styleIdPrefix: String? = null,
    ): List<HordeStyle> {
        val list = mutableListOf<HordeStyle>()
        val root = json.parseToJsonElement(body).jsonObject
        for ((styleName, elem) in root) {
            val obj = elem as? JsonObject ?: continue
            val key = styleName.trim().lowercase()
            val rawPrompt = obj["prompt"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{p}###{np}"
            val (promptTemplate, negativeTemplate) = HordePromptFormat.splitPromptTemplate(rawPrompt)
            val modelName = obj["model"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: (obj["models"] as? JsonArray)?.firstOrNull()?.jsonPrimitiveOrNull()?.contentOrNull

            val steps = obj["steps"]?.jsonPrimitiveOrNull()?.intOrNull
            val cfg = obj["cfg_scale"]?.jsonPrimitiveOrNull()?.floatOrNull
            val sampler = obj["sampler_name"]?.jsonPrimitiveOrNull()?.contentOrNull
            val karras = obj["karras"]?.jsonPrimitiveOrNull()?.booleanOrNull
            val scheduler = obj["scheduler"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: karras?.let { if (it) "karras" else "normal" }
            val clipSkip = obj["clip_skip"]?.jsonPrimitiveOrNull()?.intOrNull
            val w = obj["width"]?.jsonPrimitiveOrNull()?.intOrNull
            val h = obj["height"]?.jsonPrimitiveOrNull()?.intOrNull

            val stylePreviews = if (isOfficialRepo) previewsMap[key].orEmpty().distinct() else emptyList()
            val cats = categoriesByStyleKey[key].orEmpty()
            val resolvedId = if (styleIdPrefix.isNullOrBlank()) styleName else "$styleIdPrefix$styleName"

            list += HordeStyle(
                id = resolvedId,
                name = styleName,
                source = "Styles repo",
                model = modelName,
                promptTemplate = promptTemplate,
                negativeTemplate = negativeTemplate,
                steps = steps,
                cfg = cfg,
                sampler = sampler,
                scheduler = scheduler,
                clipSkip = clipSkip,
                width = w,
                height = h,
                lockedFields = emptySet(),
                previewImageUrl = stylePreviews.firstOrNull(),
                previewImageUrls = stylePreviews,
                rawPromptTemplate = rawPrompt,
                categories = cats,
                inApi = false,
                inRepo = true,
            )
        }
        return list
    }

    suspend fun loadRepoStylesFromUrls(
        repoUrls: List<String>,
        previewsMap: Map<String, List<String>>,
        styleCacheManager: net.hordeslop.studio.data.local.StyleCacheManager? = null,
        forceRefresh: Boolean = false,
    ): Pair<List<HordeStyle>, Map<String, List<String>>> = withContext(Dispatchers.IO) {
        val allStyles = mutableListOf<HordeStyle>()
        val categoriesByStyleKey = mutableMapOf<String, MutableList<String>>()

        val normalizedRepos = repoUrls
            .map { normalizeStylesRepoUrl(it) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        for ((repoIndex, stylesUrl) in normalizedRepos.withIndex()) {
            val isPrimaryRepo = repoIndex == 0
            val isOfficialRepo = isOfficialStylesRepoUrl(stylesUrl)
            // Built-in previews come from the fixed official previews repo and apply only to the
            // default AI Horde styles repo regardless of list position; custom repos never inherit them.
            val allowRepoPreviews = isOfficialRepo
            val idPrefix = if (isPrimaryRepo) null else secondaryRepoStyleIdPrefix(stylesUrl)

            fun sanitizeRepoStyle(st: HordeStyle): HordeStyle {
                val baseName = st.name.ifBlank { st.id }
                val resolvedId = if (idPrefix == null) baseName else "$idPrefix$baseName"
                val allowedPreviews = if (allowRepoPreviews) {
                    val existing = st.previewImageUrls.ifEmpty { listOfNotNull(st.previewImageUrl) }
                    existing.ifEmpty { previewsMap[st.name.trim().lowercase()].orEmpty() }.distinct()
                } else {
                    emptyList()
                }
                return st.copy(
                    id = resolvedId,
                    source = "Styles repo",
                    previewImageUrl = allowedPreviews.firstOrNull(),
                    previewImageUrls = allowedPreviews,
                    inApi = false,
                    inRepo = true,
                )
            }

            val cachedBundle = styleCacheManager?.getCachedRepoBundle(stylesUrl)
            val isCacheValid = cachedBundle != null && !cachedBundle.isExpired() && !forceRefresh

            if (isCacheValid) {
                val cached = cachedBundle
                cached.categories.forEach { (styleKey, cats) ->
                    val target = categoriesByStyleKey.getOrPut(styleKey) { mutableListOf() }
                    cats.forEach { c -> if (c !in target) target += c }
                }
                for (dto in cached.styles) {
                    allStyles += sanitizeRepoStyle(dto.toHordeStyle())
                }
            } else {
                val categoriesUrl = siblingJsonUrl(stylesUrl, "categories.json")
                // Batch the repo metadata & styles requests concurrently (bounded to 2 calls).
                val (categoriesFetch, stylesBodyFetch) = coroutineScope {
                    val catDeferred = async(Dispatchers.IO) {
                        fetchCategoriesMapFromUrl(
                            categoriesUrl = categoriesUrl,
                            ifNoneMatch = cachedBundle?.categoriesEtag,
                        )
                    }
                    val stylesDeferred = async(Dispatchers.IO) {
                        fetchRawTextFromUrl(
                            url = stylesUrl,
                            ifNoneMatch = cachedBundle?.etag,
                        )
                    }
                    catDeferred.await() to stylesDeferred.await()
                }

                val resolvedCategories: Map<String, List<String>> = when (categoriesFetch) {
                    is ConditionalFetch.Success -> categoriesFetch.data
                    is ConditionalFetch.NotModified -> cachedBundle?.categories.orEmpty()
                    ConditionalFetch.Failure -> cachedBundle?.categories.orEmpty()
                }
                val resolvedCategoriesEtag: String? = when (categoriesFetch) {
                    is ConditionalFetch.Success -> categoriesFetch.etag
                    is ConditionalFetch.NotModified -> categoriesFetch.etag ?: cachedBundle?.categoriesEtag
                    ConditionalFetch.Failure -> cachedBundle?.categoriesEtag
                }

                when {
                    stylesBodyFetch is ConditionalFetch.Success -> {
                        val parsedStyles = parseRepoStylesJson(
                            body = stylesBodyFetch.data,
                            isOfficialRepo = allowRepoPreviews,
                            previewsMap = if (allowRepoPreviews) previewsMap else emptyMap(),
                            categoriesByStyleKey = resolvedCategories,
                            styleIdPrefix = idPrefix,
                        )
                        val liveStyles = parsedStyles.map(::sanitizeRepoStyle)
                        resolvedCategories.forEach { (styleKey, cats) ->
                            val target = categoriesByStyleKey.getOrPut(styleKey) { mutableListOf() }
                            cats.forEach { c -> if (c !in target) target += c }
                        }

                        val cachedStyles = cachedBundle?.styles?.map { sanitizeRepoStyle(it.toHordeStyle()) }.orEmpty()
                        val mergedStyles = mergeLiveAndCachedStyles(liveStyles, cachedStyles)
                        val mergedCategories = mergeCategories(resolvedCategories, cachedBundle?.categories.orEmpty())

                        styleCacheManager?.saveCachedRepoBundle(
                            repoUrl = stylesUrl,
                            styles = mergedStyles,
                            categories = mergedCategories,
                            etag = stylesBodyFetch.etag,
                            categoriesEtag = resolvedCategoriesEtag,
                        )

                        allStyles += mergedStyles
                    }

                    stylesBodyFetch is ConditionalFetch.NotModified && cachedBundle != null -> {
                        val refreshedCategories = if (categoriesFetch is ConditionalFetch.Success) {
                            mergeCategories(resolvedCategories, cachedBundle.categories)
                        } else {
                            cachedBundle.categories
                        }
                        refreshedCategories.forEach { (styleKey, cats) ->
                            val target = categoriesByStyleKey.getOrPut(styleKey) { mutableListOf() }
                            cats.forEach { c -> if (c !in target) target += c }
                        }
                        val reusedStyles = cachedBundle.styles.map { dto ->
                            val sanitized = sanitizeRepoStyle(dto.toHordeStyle())
                            if (categoriesFetch is ConditionalFetch.Success) {
                                val cats = refreshedCategories[sanitized.name.trim().lowercase()]
                                    ?: sanitized.categories
                                sanitized.copy(categories = cats)
                            } else {
                                sanitized
                            }
                        }
                        styleCacheManager?.saveCachedRepoBundle(
                            repoUrl = stylesUrl,
                            styles = reusedStyles,
                            categories = refreshedCategories,
                            etag = stylesBodyFetch.etag ?: cachedBundle.etag,
                            categoriesEtag = resolvedCategoriesEtag,
                        )
                        allStyles += reusedStyles
                    }

                    cachedBundle != null -> {
                        val cached = cachedBundle
                        cached.categories.forEach { (styleKey, cats) ->
                            val target = categoriesByStyleKey.getOrPut(styleKey) { mutableListOf() }
                            cats.forEach { c -> if (c !in target) target += c }
                        }
                        for (dto in cached.styles) {
                            allStyles += sanitizeRepoStyle(dto.toHordeStyle())
                        }
                    }
                }
            }
        }
        allStyles to categoriesByStyleKey.mapValues { it.value.toList() }
    }

    fun mapApiStyle(
        dto: HordeStyleDto,
        currentUsername: String? = null,
    ): HordeStyle {
        val (promptTemplate, negativeTemplate) = HordePromptFormat.splitPromptTemplate(dto.prompt)
        val params = dto.params
        val modelName = dto.models.firstOrNull()

        val steps = params?.get("steps")?.jsonPrimitiveOrNull()?.intOrNull
        val cfg = params?.get("cfg_scale")?.jsonPrimitiveOrNull()?.floatOrNull
        val sampler = params?.get("sampler_name")?.jsonPrimitiveOrNull()?.contentOrNull
        val karras = params?.get("karras")?.jsonPrimitiveOrNull()?.booleanOrNull
        val scheduler = params?.get("scheduler")?.jsonPrimitiveOrNull()?.contentOrNull
            ?: karras?.let { if (it) "karras" else "normal" }
        val clipSkip = params?.get("clip_skip")?.jsonPrimitiveOrNull()?.intOrNull
        val w = params?.get("width")?.jsonPrimitiveOrNull()?.intOrNull
        val h = params?.get("height")?.jsonPrimitiveOrNull()?.intOrNull
        val locks = resolveLockedFields(
            parameterPolicy = dto.parameterPolicy,
            hasModels = dto.models.isNotEmpty(),
            hasWidth = w != null && w > 0,
            hasHeight = h != null && h > 0,
        )

        // API styles use only their own primary preview from allowlisted hosts (never repo previews)
        // and only their own API tags (never repo categories).
        val primaryPreviewUrls = (dto.previews + dto.examples)
            .filter { it.primary }
            .mapNotNull { it.url?.trim()?.takeIf(::isAllowedApiStylePreviewUrl) }
            .distinct()
        val apiTags = dto.tags
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        return HordeStyle(
            id = dto.id.ifBlank { dto.name },
            name = dto.name,
            source = "Styles API",
            model = modelName,
            promptTemplate = promptTemplate,
            negativeTemplate = negativeTemplate,
            steps = steps,
            cfg = cfg,
            sampler = sampler,
            scheduler = scheduler,
            clipSkip = clipSkip,
            width = w,
            height = h,
            lockedFields = locks,
            previewImageUrl = primaryPreviewUrls.firstOrNull(),
            previewImageUrls = primaryPreviewUrls,
            rawPromptTemplate = dto.prompt,
            categories = apiTags,
            creator = dto.creator?.trim()?.takeIf { it.isNotEmpty() },
            isUserCreated = matchesCurrentUserCreator(dto.creator, currentUsername),
            inApi = true,
            inRepo = false,
        )
    }

    companion object {
        // NOTE: Users can submit a PR with a file to this repo (horndogcop/HordeSlop-Studio)
        // if they want their style preview repo added to this allowlist.
        // NOTE: It may be worth adding a setting for users to configure allowed style preview repos.
        val ALLOWED_API_STYLE_PREVIEW_URL_PREFIXES = listOf(
            "https://raw.githubusercontent.com/horndogcop/HordeSlop-Studio/images/",
            "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/",
            "https://raw.githubusercontent.com/Efreak/AI-Horde-Styles/",
        )

        fun isAllowedApiStylePreviewUrl(rawUrl: String?): Boolean {
            val url = rawUrl?.trim().orEmpty()
            if (url.isEmpty() || url.contains("..") || url.any { it.isWhitespace() }) return false
            return ALLOWED_API_STYLE_PREVIEW_URL_PREFIXES.any { prefix ->
                url.startsWith(prefix, ignoreCase = false)
            }
        }

        fun secondaryRepoStyleIdPrefix(normalizedRepoUrl: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(normalizedRepoUrl.toByteArray(Charsets.UTF_8))
            val shortHex = digest.take(4).joinToString("") { "%02x".format(it) }
            return "repo_$shortHex::"
        }
        fun resolveLockedFields(
            parameterPolicy: JsonObject?,
            hasModels: Boolean,
            hasWidth: Boolean,
            hasHeight: Boolean,
        ): Set<StyleFieldLock> {
            val policy = parameterPolicy ?: return emptySet()
            val override = policy["override"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()
                ?: return emptySet()
            if (override == "all") return emptySet()
            if (override != "listed") return emptySet()

            val overridable = (policy["overridable"] as? JsonArray)
                ?.mapNotNull { runCatching { it.jsonPrimitive.contentOrNull?.trim()?.lowercase() }.getOrNull() }
                ?.toSet()
                ?: emptySet()

            val locks = mutableSetOf<StyleFieldLock>()
            if (hasModels && "models" !in overridable && "model" !in overridable) {
                locks += StyleFieldLock.MODEL
            }
            if ("steps" !in overridable) locks += StyleFieldLock.STEPS
            if ("cfg_scale" !in overridable) locks += StyleFieldLock.CFG
            if ("sampler_name" !in overridable) locks += StyleFieldLock.SAMPLER
            if ("scheduler" !in overridable && "karras" !in overridable) {
                locks += StyleFieldLock.SCHEDULER
            }
            if ("clip_skip" !in overridable) locks += StyleFieldLock.CLIP_SKIP
            val sizeOverridable = "size" in overridable
            val widthLocked = hasWidth && "width" !in overridable && !sizeOverridable
            val heightLocked = hasHeight && "height" !in overridable && !sizeOverridable
            if (widthLocked) locks += StyleFieldLock.WIDTH
            if (heightLocked) locks += StyleFieldLock.HEIGHT
            if (widthLocked && heightLocked) {
                @Suppress("DEPRECATION")
                locks += StyleFieldLock.SIZE
            }
            return locks
        }

        fun resolveLockedFields(
            parameterPolicy: JsonObject?,
            hasModels: Boolean,
            hasSize: Boolean = true,
        ): Set<StyleFieldLock> = resolveLockedFields(
            parameterPolicy = parameterPolicy,
            hasModels = hasModels,
            hasWidth = hasSize,
            hasHeight = hasSize,
        )

        fun matchesCurrentUserCreator(creator: String?, currentUsername: String?): Boolean {
            val c = creator?.trim()?.lowercase().orEmpty()
            val u = currentUsername?.trim()?.lowercase().orEmpty()
            if (c.isEmpty() || u.isEmpty()) return false
            if (c == u) return true
            if (c.contains('#') && u.contains('#')) return false
            val cBase = c.substringBefore('#')
            val uBase = u.substringBefore('#')
            return cBase.isNotEmpty() && cBase == uBase
        }

        fun normalizeStylesRepoUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val githubBlob = Regex("^https?://github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$")
                .matchEntire(withScheme)
            if (githubBlob != null) {
                val (owner, repo, branch, path) = githubBlob.destructured
                return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
            }
            val githubTree = Regex("^https?://github\\.com/([^/]+)/([^/]+)/tree/([^/]+)(?:/(.*))?$")
                .matchEntire(withScheme)
            if (githubTree != null) {
                val (owner, repo, branch, subPath) = githubTree.destructured
                val base = "https://raw.githubusercontent.com/$owner/$repo/$branch"
                return if (subPath.isBlank()) "$base/styles.json" else "$base/${subPath.trimEnd('/')}/styles.json"
            }
            val githubRoot = Regex("^https?://github\\.com/([^/]+)/([^/]+)$")
                .matchEntire(withScheme)
            if (githubRoot != null) {
                val (owner, repo) = githubRoot.destructured
                return "https://raw.githubusercontent.com/$owner/$repo/main/styles.json"
            }
            return if (withScheme.endsWith(".json", ignoreCase = true)) {
                withScheme
            } else {
                "$withScheme/styles.json"
            }
        }

        fun isOfficialStylesRepoUrl(rawOrNormalizedUrl: String): Boolean {
            val normalized = normalizeStylesRepoUrl(rawOrNormalizedUrl)
            if (normalized.isBlank()) return false
            return normalized.equals(HordeConstants.DEFAULT_STYLES_REPO_URL, ignoreCase = true) ||
                normalized.equals(
                    "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/refs/heads/main/styles.json",
                    ignoreCase = true,
                )
        }

        fun siblingJsonUrl(stylesJsonUrl: String, fileName: String): String {
            val idx = stylesJsonUrl.lastIndexOf('/')
            return if (idx >= 0) {
                "${stylesJsonUrl.substring(0, idx + 1)}$fileName"
            } else {
                "$stylesJsonUrl/$fileName"
            }
        }

        fun mergeLiveAndCachedStyles(
            liveStyles: List<HordeStyle>,
            cachedStyles: List<HordeStyle>,
        ): List<HordeStyle> {
            fun dedupeKey(style: HordeStyle): String =
                style.id.trim().lowercase().ifEmpty { style.name.trim().lowercase() }

            val liveKeys = liveStyles.map(::dedupeKey).toSet()
            val cacheOnly = cachedStyles.filter { dedupeKey(it) !in liveKeys }
            return liveStyles + cacheOnly
        }

        fun mergeCategories(
            live: Map<String, List<String>>,
            cached: Map<String, List<String>>,
        ): Map<String, List<String>> {
            val result = live.mapValues { it.value.toMutableList() }.toMutableMap()
            cached.forEach { (k, list) ->
                val target = result.getOrPut(k) { mutableListOf() }
                list.forEach { c -> if (c !in target) target += c }
            }
            return result
        }
    }

}
