package net.hordeslop.studio.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToInt
import net.hordeslop.studio.data.local.ModelCacheManager
import net.hordeslop.studio.data.local.ModelDefaultsEntity
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.HordePromptFormat
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.HordeStyleLoraParam
import net.hordeslop.studio.domain.HordeStyleTiParam
import net.hordeslop.studio.domain.LoraVersionResolver
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.arrayOrNull
import net.hordeslop.studio.domain.ModelBaselines
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.domain.jsonPrimitiveOrNull
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.domain.sha256Hex
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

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
    val version: String = "",
    val nsfw: Boolean = false,
    val inpainting: Boolean = false,
    val triggers: List<String> = emptyList(),
    val isPending: Boolean = false,
)

data class ModelBaselineInfo(
    val name: String,
    val displayName: String,
    val nativeResolution: Int? = null,
    val alternativeNames: List<String> = emptyList(),
    val supportsControlNet: Boolean = true,
    val supportsTransparent: Boolean = false,
    val supportsQrCode: Boolean = false,
    val supportsRemix: Boolean = true,
    val isFlowMatching: Boolean = false,
)

data class ModelStatsEntry(
    val name: String,
    val workerCount: Int = 0,
    val queuedJobs: Int = 0,
    val queued: Double = 0.0,
    val etaSeconds: Int = 0,
    val performance: Double = 0.0,
    val usageDay: Int = 0,
    val usageMonth: Int = 0,
    val usageTotal: Long = 0L,
    val observedAt: Long? = null,
)

class ModelReferenceRepository(
    private val rawOkHttpClient: OkHttpClient,
    private val json: Json,
    private val modelRefUrl: String = DEFAULT_MODEL_REF_URL,
    private val legacyModelRefUrl: String = LEGACY_MODEL_REF_URL,
    private val lastUpdatedUrl: String = DEFAULT_LAST_UPDATED_URL,
    private val baselinesUrl: String = DEFAULT_BASELINES_URL,
    private val pendingUrl: String = DEFAULT_PENDING_URL,
    private val statsUrl: String = DEFAULT_STATS_URL,
    private val modelCacheManager: ModelCacheManager? = null,
    private val refTtlMs: Long = DEFAULT_REF_TTL_MS,
    private val baselinesTtlMs: Long = DEFAULT_BASELINES_TTL_MS,
    private val pendingTtlMs: Long = DEFAULT_PENDING_TTL_MS,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private val fetchMutex = Mutex()
    private val baselinesMutex = Mutex()
    private val pendingMutex = Mutex()

    @Volatile
    private var cachedRef: Map<String, ModelRefEntry>? = null

    @Volatile
    private var cachedRefFetchedAt: Long = 0L

    @Volatile
    private var cachedRefLastUpdated: Long? = null

    @Volatile
    private var cachedRefEtag: String? = null

    @Volatile
    private var cachedBaselines: Map<String, ModelBaselineInfo>? = null

    @Volatile
    private var cachedBaselinesFetchedAt: Long = 0L

    @Volatile
    private var cachedBaselinesEtag: String? = null

    @Volatile
    private var cachedPending: Map<String, ModelRefEntry>? = null

    @Volatile
    private var cachedPendingFetchedAt: Long = 0L

    suspend fun loadCachedReferenceFromDisk(): Map<String, ModelRefEntry> = withContext(Dispatchers.IO) {
        cachedRef?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
        val snap = modelCacheManager?.getReferenceSnapshot() ?: return@withContext emptyMap()
        if (snap.refJson.isBlank()) return@withContext emptyMap()
        val parsed = runCatching { parseModelReferenceJson(snap.refJson) }.getOrNull().orEmpty()
        if (parsed.isNotEmpty() && cachedRef == null) {
            cachedRef = parsed
            cachedRefFetchedAt = snap.refFetchedAt
            cachedRefLastUpdated = snap.refLastUpdated
            cachedRefEtag = snap.refEtag
        }
        val pendingParsed = if (snap.pendingJson.isNotBlank()) {
            runCatching { parseModelReferenceJson(snap.pendingJson, isPending = true) }.getOrNull().orEmpty()
        } else {
            emptyMap()
        }
        mergeReferenceAndPending(parsed, pendingParsed)
    }

    suspend fun loadModelReference(forceRefresh: Boolean = false): Map<String, ModelRefEntry> {
        val nowCheck = nowMs()
        val mem = cachedRef
        if (!forceRefresh && mem != null && (nowCheck - cachedRefFetchedAt) < refTtlMs) {
            return mem
        }
        return fetchMutex.withLock {
            val now = nowMs()
            val currentMem = cachedRef
            if (!forceRefresh && currentMem != null && (now - cachedRefFetchedAt) < refTtlMs) {
                return@withLock currentMem
            }
            withContext(Dispatchers.IO) {
                var knownRef = currentMem
                var knownEtag = cachedRefEtag
                var knownLastUpdated = cachedRefLastUpdated
                var hasDiskRef = false

                if (knownRef == null && modelCacheManager != null) {
                    val snap = runCatchingCancellable { modelCacheManager.getReferenceSnapshot() }.getOrNull()
                    if (snap != null && snap.refJson.isNotBlank()) {
                        val parsedDisk = runCatching { parseModelReferenceJson(snap.refJson) }.getOrNull().orEmpty()
                        if (parsedDisk.isNotEmpty()) {
                            hasDiskRef = true
                            knownRef = parsedDisk
                            knownEtag = snap.refEtag
                            knownLastUpdated = snap.refLastUpdated
                            cachedRef = parsedDisk
                            cachedRefFetchedAt = snap.refFetchedAt
                            cachedRefEtag = snap.refEtag
                            cachedRefLastUpdated = snap.refLastUpdated
                            if (!forceRefresh && (now - snap.refFetchedAt) < refTtlMs) {
                                return@withContext parsedDisk
                            }
                        }
                    }
                }

                // Only probe last_updated when revalidating an existing cached snapshot so cold loads
                // perform a single HTTP request.
                var remoteLastUpdated: Long? = null
                if (knownRef != null && lastUpdatedUrl.isNotBlank()) {
                    remoteLastUpdated = fetchLastUpdatedTimestamp(lastUpdatedUrl)
                    if (!forceRefresh &&
                        remoteLastUpdated != null &&
                        knownLastUpdated != null &&
                        remoteLastUpdated <= knownLastUpdated
                    ) {
                        cachedRefFetchedAt = now
                        modelCacheManager?.let { mgr ->
                            runCatchingCancellable {
                                mgr.saveReferenceSnapshot { prev ->
                                    prev.copy(refFetchedAt = now, refLastUpdated = remoteLastUpdated)
                                }
                            }
                        }
                        return@withContext knownRef
                    }
                }

                when (val primary = fetchRawTextFromUrl(modelRefUrl, ifNoneMatch = knownEtag)) {
                    is ConditionalFetch.NotModified -> {
                        if (knownRef != null) {
                            val updatedEtag = primary.etag ?: knownEtag
                            val updatedTimestamp = remoteLastUpdated ?: knownLastUpdated
                            cachedRefFetchedAt = now
                            cachedRefEtag = updatedEtag
                            cachedRefLastUpdated = updatedTimestamp
                            modelCacheManager?.let { mgr ->
                                runCatchingCancellable {
                                    mgr.saveReferenceSnapshot { prev ->
                                        prev.copy(
                                            refFetchedAt = now,
                                            refEtag = updatedEtag,
                                            refLastUpdated = updatedTimestamp,
                                        )
                                    }
                                }
                            }
                            return@withContext knownRef
                        }
                    }
                    is ConditionalFetch.Success -> {
                        val parsed = runCatching { parseModelReferenceJson(primary.data) }.getOrNull().orEmpty()
                        if (parsed.isNotEmpty()) {
                            val updatedTimestamp = remoteLastUpdated ?: knownLastUpdated
                            cachedRef = parsed
                            cachedRefFetchedAt = now
                            cachedRefEtag = primary.etag
                            cachedRefLastUpdated = updatedTimestamp
                            modelCacheManager?.let { mgr ->
                                runCatchingCancellable {
                                    mgr.saveReferenceSnapshot { prev ->
                                        prev.copy(
                                            refFetchedAt = now,
                                            refEtag = primary.etag,
                                            refLastUpdated = updatedTimestamp,
                                            refJson = primary.data,
                                        )
                                    }
                                }
                            }
                            return@withContext parsed
                        }
                    }
                    ConditionalFetch.Failure -> Unit
                }

                // Fallback to legacy GitHub raw JSON only when we have no cached v2 catalog,
                // so a transient outage never downgrades richer v2 metadata in memory.
                if (knownRef == null && legacyModelRefUrl.isNotBlank() && legacyModelRefUrl != modelRefUrl) {
                    when (val fallback = fetchRawTextFromUrl(legacyModelRefUrl)) {
                        is ConditionalFetch.Success -> {
                            val parsed = runCatching { parseModelReferenceJson(fallback.data) }.getOrNull().orEmpty()
                            if (parsed.isNotEmpty()) {
                                cachedRef = parsed
                                cachedRefFetchedAt = now
                                if (!hasDiskRef && modelCacheManager != null) {
                                    runCatchingCancellable {
                                        modelCacheManager.saveReferenceSnapshot { prev ->
                                            if (prev.refJson.isBlank()) {
                                                prev.copy(refFetchedAt = now, refJson = fallback.data)
                                            } else {
                                                prev
                                            }
                                        }
                                    }
                                }
                                return@withContext parsed
                            }
                        }
                        else -> Unit
                    }
                }

                knownRef ?: emptyMap()
            }
        }
    }

    suspend fun loadBaselines(forceRefresh: Boolean = false): Map<String, ModelBaselineInfo> {
        if (baselinesUrl.isBlank()) return emptyMap()
        val nowCheck = nowMs()
        val mem = cachedBaselines
        if (!forceRefresh && mem != null && (nowCheck - cachedBaselinesFetchedAt) < baselinesTtlMs) {
            return mem
        }
        return baselinesMutex.withLock {
            val now = nowMs()
            val currentMem = cachedBaselines
            if (!forceRefresh && currentMem != null && (now - cachedBaselinesFetchedAt) < baselinesTtlMs) {
                return@withLock currentMem
            }
            withContext(Dispatchers.IO) {
                var known = currentMem
                var knownEtag = cachedBaselinesEtag
                if (known == null && modelCacheManager != null) {
                    val snap = runCatchingCancellable { modelCacheManager.getReferenceSnapshot() }.getOrNull()
                    if (snap != null && snap.baselinesJson.isNotBlank()) {
                        val parsed = runCatching { parseBaselinesJson(snap.baselinesJson) }.getOrNull().orEmpty()
                        if (parsed.isNotEmpty()) {
                            known = parsed
                            knownEtag = snap.baselinesEtag
                            cachedBaselines = parsed
                            cachedBaselinesFetchedAt = snap.baselinesFetchedAt
                            cachedBaselinesEtag = snap.baselinesEtag
                            if (!forceRefresh && (now - snap.baselinesFetchedAt) < baselinesTtlMs) {
                                return@withContext parsed
                            }
                        }
                    }
                }

                when (val fetched = fetchRawTextFromUrl(baselinesUrl, ifNoneMatch = knownEtag)) {
                    is ConditionalFetch.NotModified -> {
                        if (known != null) {
                            val updatedEtag = fetched.etag ?: knownEtag
                            cachedBaselinesFetchedAt = now
                            cachedBaselinesEtag = updatedEtag
                            modelCacheManager?.let { mgr ->
                                runCatchingCancellable {
                                    mgr.saveReferenceSnapshot { prev ->
                                        prev.copy(baselinesFetchedAt = now, baselinesEtag = updatedEtag)
                                    }
                                }
                            }
                            return@withContext known
                        }
                    }
                    is ConditionalFetch.Success -> {
                        val parsed = runCatching { parseBaselinesJson(fetched.data) }.getOrNull().orEmpty()
                        if (parsed.isNotEmpty()) {
                            cachedBaselines = parsed
                            cachedBaselinesFetchedAt = now
                            cachedBaselinesEtag = fetched.etag
                            modelCacheManager?.let { mgr ->
                                runCatchingCancellable {
                                    mgr.saveReferenceSnapshot { prev ->
                                        prev.copy(
                                            baselinesFetchedAt = now,
                                            baselinesEtag = fetched.etag,
                                            baselinesJson = fetched.data,
                                        )
                                    }
                                }
                            }
                            return@withContext parsed
                        }
                    }
                    ConditionalFetch.Failure -> Unit
                }
                known ?: emptyMap()
            }
        }
    }

    suspend fun loadPendingModels(forceRefresh: Boolean = false): Map<String, ModelRefEntry> {
        if (pendingUrl.isBlank()) return emptyMap()
        val nowCheck = nowMs()
        val mem = cachedPending
        if (!forceRefresh && mem != null && (nowCheck - cachedPendingFetchedAt) < pendingTtlMs) {
            return mem
        }
        return pendingMutex.withLock {
            val now = nowMs()
            val currentMem = cachedPending
            if (!forceRefresh && currentMem != null && (now - cachedPendingFetchedAt) < pendingTtlMs) {
                return@withLock currentMem
            }
            withContext(Dispatchers.IO) {
                var known = currentMem
                if (known == null && modelCacheManager != null) {
                    val snap = runCatchingCancellable { modelCacheManager.getReferenceSnapshot() }.getOrNull()
                    if (snap != null && snap.pendingJson.isNotBlank()) {
                        val parsed = runCatching {
                            parseModelReferenceJson(snap.pendingJson, isPending = true)
                        }.getOrNull().orEmpty()
                        if (parsed.isNotEmpty()) {
                            known = parsed
                            cachedPending = parsed
                            cachedPendingFetchedAt = snap.pendingFetchedAt
                            if (!forceRefresh && (now - snap.pendingFetchedAt) < pendingTtlMs) {
                                return@withContext parsed
                            }
                        }
                    }
                }

                var unauthorizedOrUnavailable = false
                var bodyText: String? = null
                runCatchingCancellable {
                    val req = Request.Builder().url(pendingUrl).build()
                    rawOkHttpClient.newCall(req).execute().use { resp ->
                        when {
                            resp.code == 401 || resp.code == 403 || resp.code == 404 || resp.code == 503 -> {
                                unauthorizedOrUnavailable = true
                            }
                            resp.isSuccessful -> {
                                bodyText = resp.body?.string().orEmpty()
                            }
                        }
                    }
                }

                val body = bodyText
                if (body != null) {
                    val parsed = runCatching {
                        parseModelReferenceJson(body, isPending = true)
                    }.getOrNull().orEmpty()
                    cachedPending = parsed
                    cachedPendingFetchedAt = now
                    modelCacheManager?.let { mgr ->
                        runCatchingCancellable {
                            mgr.saveReferenceSnapshot { prev ->
                                prev.copy(pendingFetchedAt = now, pendingJson = body)
                            }
                        }
                    }
                    return@withContext parsed
                }

                if (unauthorizedOrUnavailable) {
                    // Cache non-retryable empty result for the TTL window so we don't spam 401/403.
                    val fallback = known ?: emptyMap()
                    cachedPending = fallback
                    cachedPendingFetchedAt = now
                    return@withContext fallback
                }

                known ?: emptyMap()
            }
        }
    }

    suspend fun loadModelStats(): Map<String, ModelStatsEntry> =
        fetchModelStatsResult().getOrDefault(emptyMap())

    suspend fun fetchModelStatsResult(): Result<Map<String, ModelStatsEntry>> = withContext(Dispatchers.IO) {
        if (statsUrl.isBlank()) {
            return@withContext Result.failure(IOException("Stats URL is blank"))
        }
        runCatchingCancellable {
            val req = Request.Builder().url(statsUrl).build()
            rawOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} fetching model stats")
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) {
                    throw IOException("Empty model stats response")
                }
                parseModelStatsJson(body)
            }
        }
    }

    fun parseModelReferenceJson(body: String, isPending: Boolean = false): Map<String, ModelRefEntry> {
        val result = LinkedHashMap<String, ModelRefEntry>()
        val root = json.parseToJsonElement(body).jsonObject
        for ((modelName, elem) in root) {
            val obj = elem as? JsonObject ?: continue
            val rawBaseline = obj["baseline"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
            val homepage = obj["homepage"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            val description = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
            val version = obj["version"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            val nsfw = obj["nsfw"]?.jsonPrimitiveOrNull()?.booleanOrNull ?: false
            val inpainting = obj["inpainting"]?.jsonPrimitiveOrNull()?.booleanOrNull ?: false

            val configObj = obj["config"] as? JsonObject
            val legacyPaths = (configObj?.get("files") as? JsonArray)
                ?.mapNotNull { fileElem ->
                    (fileElem as? JsonObject)?.get("path")?.jsonPrimitiveOrNull()?.contentOrNull?.trim()
                }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val v2DownloadNames = (configObj?.get("download") as? JsonArray)
                ?.mapNotNull { fileElem ->
                    (fileElem as? JsonObject)?.get("file_name")?.jsonPrimitiveOrNull()?.contentOrNull?.trim()
                }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val configFilePaths = (legacyPaths + v2DownloadNames).distinct()

            val baselineKind = ModelBaselines.classifyKind(
                name = modelName,
                rawBaseline = rawBaseline,
                configFilePaths = configFilePaths,
                homepage = homepage,
                description = description,
            )
            val isDistilled = ModelBaselines.isDistilledFastModel(modelName, rawBaseline)

            val requirementsObj = obj["requirements"] as? JsonObject
            val rawClipSkip = requirementsObj?.get("clip_skip")?.jsonPrimitiveOrNull()?.intOrNull
            val defaultClipSkip = if (baselineKind.supportsClipSkip && rawClipSkip != null && rawClipSkip in 1..12) {
                rawClipSkip
            } else {
                baselineKind.defaultClipSkip
            }

            val showcases = (obj["showcases"] as? JsonArray)
                ?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull?.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            val minCfg = obj["min_cfg_scale"]?.jsonPrimitiveOrNull()?.floatOrNull
                ?: if (isDistilled) 1f else 3.5f
            val maxCfg = obj["max_cfg_scale"]?.jsonPrimitiveOrNull()?.floatOrNull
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
            val triggers = when (val trigElem = obj["trigger"]) {
                is JsonArray -> trigElem
                    .mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull?.trim() }
                    .filter { it.isNotEmpty() }
                null -> emptyList()
                else -> listOfNotNull(
                    trigElem.jsonPrimitiveOrNull()?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() },
                )
            }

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
                defaultClipSkip = defaultClipSkip,
                suggestedMinSteps = if (isDistilled) 4 else 18,
                suggestedMaxSteps = if (isDistilled) 10 else 45,
                suggestedMinCfg = minCfg,
                suggestedMaxCfg = maxCfg,
                suggestedWidth = defDim,
                suggestedHeight = defDim,
                modelStyle = refStyle,
                tags = tags,
                version = version,
                nsfw = nsfw,
                inpainting = inpainting,
                triggers = triggers,
                isPending = isPending,
            )
        }
        return result.toMap()
    }

    fun parseBaselinesJson(body: String): Map<String, ModelBaselineInfo> {
        val result = LinkedHashMap<String, ModelBaselineInfo>()
        val root = json.parseToJsonElement(body).jsonObject
        val items = root["items"] as? JsonArray ?: return emptyMap()
        for (elem in items) {
            val obj = elem as? JsonObject ?: continue
            val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            if (name.isEmpty()) continue
            val displayName = obj["display_name"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim()
                ?.takeIf { it.isNotEmpty() } ?: name
            val nativeResolution = obj["native_resolution"]?.jsonPrimitiveOrNull()?.intOrNull
                ?.takeIf { it > 0 }
            val alternativeNames = (obj["alternative_names"] as? JsonArray)
                ?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull?.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            val capsObj = obj["capabilities"] as? JsonObject
            result[name.lowercase()] = ModelBaselineInfo(
                name = name,
                displayName = displayName,
                nativeResolution = nativeResolution,
                alternativeNames = alternativeNames,
                supportsControlNet = capsObj?.get("controlnet")?.jsonPrimitiveOrNull()?.booleanOrNull ?: true,
                supportsTransparent = capsObj?.get("transparent")?.jsonPrimitiveOrNull()?.booleanOrNull ?: false,
                supportsQrCode = capsObj?.get("qr_code")?.jsonPrimitiveOrNull()?.booleanOrNull ?: false,
                supportsRemix = capsObj?.get("remix")?.jsonPrimitiveOrNull()?.booleanOrNull ?: true,
                isFlowMatching = capsObj?.get("flow_matching")?.jsonPrimitiveOrNull()?.booleanOrNull ?: false,
            )
        }
        return result.toMap()
    }

    fun parseModelStatsJson(body: String): Map<String, ModelStatsEntry> {
        val result = LinkedHashMap<String, ModelStatsEntry>()
        val root = json.parseToJsonElement(body).jsonObject
        for ((modelName, elem) in root) {
            val cleanName = modelName.trim()
            if (cleanName.isEmpty()) continue
            val obj = elem as? JsonObject ?: continue
            val usageObj = obj["usage_stats"] as? JsonObject
            val norm = HordeModelAvailability.normalizeModelKey(cleanName)
            if (norm.isEmpty()) continue
            result[norm] = ModelStatsEntry(
                name = cleanName,
                workerCount = obj["worker_count"]?.jsonPrimitiveOrNull()?.intOrNull?.coerceAtLeast(0) ?: 0,
                queuedJobs = obj["queued_jobs"]?.jsonPrimitiveOrNull()?.intOrNull?.coerceAtLeast(0) ?: 0,
                queued = obj["queued"]?.jsonPrimitiveOrNull()?.doubleOrNull?.coerceAtLeast(0.0) ?: 0.0,
                etaSeconds = obj["eta"]?.jsonPrimitiveOrNull()?.intOrNull?.coerceAtLeast(0) ?: 0,
                performance = obj["performance"]?.jsonPrimitiveOrNull()?.doubleOrNull?.coerceAtLeast(0.0) ?: 0.0,
                usageDay = usageObj?.get("day")?.jsonPrimitiveOrNull()?.intOrNull?.coerceAtLeast(0) ?: 0,
                usageMonth = usageObj?.get("month")?.jsonPrimitiveOrNull()?.intOrNull?.coerceAtLeast(0) ?: 0,
                usageTotal = usageObj?.get("total")?.jsonPrimitiveOrNull()?.longOrNull?.coerceAtLeast(0L) ?: 0L,
                observedAt = obj["observed_at"]?.jsonPrimitiveOrNull()?.longOrNull,
            )
        }
        return result.toMap()
    }

    private fun fetchLastUpdatedTimestamp(url: String): Long? {
        var timestamp: Long? = null
        runCatchingCancellable {
            val req = Request.Builder().url(url).build()
            rawOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use
                val root = json.parseToJsonElement(body).jsonObject
                timestamp = root["last_updated"]?.jsonPrimitiveOrNull()?.longOrNull
            }
        }
        return timestamp
    }

    fun mergeModels(
        activeModels: List<ActiveModelDto>,
        referenceMap: Map<String, ModelRefEntry>,
        savedDefaults: Map<String, ModelDefaultsEntity>,
        availabilityKnown: Boolean = true,
        baselines: Map<String, ModelBaselineInfo> = emptyMap(),
    ): List<HordeModel> {
        val baselineByKey = HashMap<String, ModelBaselineInfo>(baselines.size * 2)
        for ((key, info) in baselines) {
            val cleanKey = key.trim().lowercase()
            if (cleanKey.isNotEmpty()) baselineByKey[cleanKey] = info
            val cleanName = info.name.trim().lowercase()
            if (cleanName.isNotEmpty() && cleanName !in baselineByKey) baselineByKey[cleanName] = info
            for (alt in info.alternativeNames) {
                val cleanAlt = alt.trim().lowercase()
                if (cleanAlt.isNotEmpty() && cleanAlt !in baselineByKey) baselineByKey[cleanAlt] = info
            }
        }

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
            val baselineInfo = ref?.baseline?.trim()?.lowercase()?.let { baselineByKey[it] }
            val resolvedBaselineLabel = if (baselineKind == ModelBaselineKind.OTHER && baselineInfo != null) {
                baselineInfo.displayName
            } else {
                baselineKind.displayLabel
            }
            val isDistilled = ModelBaselines.isDistilledFastModel(name, ref?.baseline)
            val defDim = if (baselineKind == ModelBaselineKind.OTHER && baselineInfo?.nativeResolution != null) {
                baselineInfo.nativeResolution
            } else {
                baselineKind.defaultDimension
            }
            val overrideNativeRes = if (baselineKind == ModelBaselineKind.OTHER) {
                baselineInfo?.nativeResolution
            } else {
                null
            }
            val defWidth = overrideNativeRes ?: ref?.suggestedWidth ?: defDim
            val defHeight = overrideNativeRes ?: ref?.suggestedHeight ?: defDim
            return HordeModel(
                name = name,
                baseline = resolvedBaselineLabel,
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
                homepage = ref?.homepage.orEmpty(),
                version = ref?.version.orEmpty(),
                nsfw = ref?.nsfw ?: false,
                inpainting = ref?.inpainting ?: false,
                triggers = ref?.triggers.orEmpty(),
                isPending = ref?.isPending ?: false,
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

            val styleParams = extractStyleParams(obj)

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
                steps = styleParams.steps,
                cfg = styleParams.cfg,
                sampler = styleParams.sampler,
                scheduler = styleParams.scheduler,
                clipSkip = styleParams.clipSkip,
                width = styleParams.width,
                height = styleParams.height,
                lockedFields = emptySet(),
                previewImageUrl = stylePreviews.firstOrNull(),
                previewImageUrls = stylePreviews,
                rawPromptTemplate = rawPrompt,
                categories = cats,
                inApi = false,
                inRepo = true,
                loras = styleParams.loras,
                tis = styleParams.tis,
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
        var categoriesByStyleKey: Map<String, List<String>> = emptyMap()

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
                    repositoryUrl = stylesUrl,
                )
            }

            val cachedBundle = styleCacheManager?.getCachedRepoBundle(stylesUrl)
            val isCacheValid = cachedBundle != null && !cachedBundle.isExpired() && !forceRefresh

            if (isCacheValid) {
                val cached = cachedBundle
                categoriesByStyleKey = mergeCategories(categoriesByStyleKey, cached.categories)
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
                        categoriesByStyleKey = mergeCategories(categoriesByStyleKey, resolvedCategories)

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
                        categoriesByStyleKey = mergeCategories(categoriesByStyleKey, refreshedCategories)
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
                        categoriesByStyleKey = mergeCategories(categoriesByStyleKey, cached.categories)
                        for (dto in cached.styles) {
                            allStyles += sanitizeRepoStyle(dto.toHordeStyle())
                        }
                    }
                }
            }
        }
        allStyles to categoriesByStyleKey
    }

    fun mapApiStyle(
        dto: HordeStyleDto,
        currentUsername: String? = null,
    ): HordeStyle = Companion.mapApiStyle(dto, currentUsername)

    companion object {
        fun mapApiStyle(
            dto: HordeStyleDto,
            currentUsername: String? = null,
        ): HordeStyle {
            val (promptTemplate, negativeTemplate) = HordePromptFormat.splitPromptTemplate(dto.prompt)
            val params = dto.params
            val modelName = dto.models.firstOrNull()

            val styleParams = extractStyleParams(params)
            val locks = resolveLockedFields(
                parameterPolicy = dto.parameterPolicy,
                hasModels = dto.models.isNotEmpty(),
                hasWidth = styleParams.width != null && styleParams.width > 0,
                hasHeight = styleParams.height != null && styleParams.height > 0,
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
                steps = styleParams.steps,
                cfg = styleParams.cfg,
                sampler = styleParams.sampler,
                scheduler = styleParams.scheduler,
                clipSkip = styleParams.clipSkip,
                width = styleParams.width,
                height = styleParams.height,
                lockedFields = locks,
                previewImageUrl = primaryPreviewUrls.firstOrNull(),
                previewImageUrls = primaryPreviewUrls,
                rawPromptTemplate = dto.prompt,
                categories = apiTags,
                creator = dto.creator?.trim()?.takeIf { it.isNotEmpty() },
                isUserCreated = matchesCurrentUserCreator(dto.creator, currentUsername),
                inApi = true,
                inRepo = false,
                modelOverrideSupported = resolveModelOverrideSupported(
                    parameterPolicy = dto.parameterPolicy,
                    hasModels = dto.models.isNotEmpty(),
                ),
                loras = styleParams.loras,
                tis = styleParams.tis,
            )
        }
        const val DEFAULT_MODEL_REF_URL =
            "https://models.aihorde.net/api/model_references/v2/image_generation"
        const val LEGACY_MODEL_REF_URL =
            "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-image-model-reference/main/stable_diffusion.json"
        const val DEFAULT_LAST_UPDATED_URL =
            "https://models.aihorde.net/api/model_references/v1/metadata/image_generation/last_updated"
        const val DEFAULT_BASELINES_URL =
            "https://models.aihorde.net/api/model_references/v2/image_generation/baselines/"
        const val DEFAULT_PENDING_URL =
            "https://models.aihorde.net/api/model_references/v2/image_generation/pending"
        const val DEFAULT_STATS_URL =
            "https://models.aihorde.net/api/model_references/statistics/image_generation/with-stats?include_workers=false"

        const val DEFAULT_REF_TTL_MS = 15L * 60L * 1000L
        const val DEFAULT_BASELINES_TTL_MS = 6L * 60L * 60L * 1000L
        const val DEFAULT_PENDING_TTL_MS = 15L * 60L * 1000L

        fun mergeReferenceAndPending(
            primary: Map<String, ModelRefEntry>,
            pending: Map<String, ModelRefEntry>,
        ): Map<String, ModelRefEntry> {
            if (pending.isEmpty()) return primary
            val merged = LinkedHashMap<String, ModelRefEntry>(primary.size + pending.size)
            val seenNorms = HashSet<String>(primary.size + pending.size)
            for ((name, entry) in primary) {
                val norm = HordeModelAvailability.normalizeModelKey(name)
                if (norm.isNotEmpty()) seenNorms += norm
                merged[name] = entry
            }
            for ((name, entry) in pending) {
                val norm = HordeModelAvailability.normalizeModelKey(name)
                if (norm.isNotEmpty() && norm in seenNorms) continue
                if (norm.isNotEmpty()) seenNorms += norm
                merged[name] = entry.copy(isPending = true)
            }
            return merged
        }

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

        private data class StyleParams(
            val steps: Int? = null,
            val cfg: Float? = null,
            val sampler: String? = null,
            val scheduler: String? = null,
            val clipSkip: Int? = null,
            val width: Int? = null,
            val height: Int? = null,
            val loras: List<HordeStyleLoraParam> = emptyList(),
            val tis: List<HordeStyleTiParam> = emptyList(),
        )

        private fun extractStyleParams(params: JsonObject?): StyleParams {
            val karras = params?.get("karras")?.jsonPrimitiveOrNull()?.booleanOrNull
            val scheduler = params?.get("scheduler")?.jsonPrimitiveOrNull()?.contentOrNull
                ?: karras?.let { if (it) "karras" else "normal" }
            return StyleParams(
                steps = params?.get("steps")?.jsonPrimitiveOrNull()?.intOrNull,
                cfg = params?.get("cfg_scale")?.jsonPrimitiveOrNull()?.floatOrNull,
                sampler = params?.get("sampler_name")?.jsonPrimitiveOrNull()?.contentOrNull,
                scheduler = scheduler,
                clipSkip = params?.get("clip_skip")?.jsonPrimitiveOrNull()?.intOrNull,
                width = params?.get("width")?.jsonPrimitiveOrNull()?.intOrNull,
                height = params?.get("height")?.jsonPrimitiveOrNull()?.intOrNull,
                loras = LoraVersionResolver.parseStyleLoraParams(params?.arrayOrNull("loras")),
                tis = LoraVersionResolver.parseStyleTiParams(params?.arrayOrNull("tis")),
            )
        }

        fun secondaryRepoStyleIdPrefix(normalizedRepoUrl: String): String {
            val shortHex = sha256Hex(normalizedRepoUrl).take(8)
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

        fun resolveModelOverrideSupported(
            parameterPolicy: JsonObject?,
            hasModels: Boolean,
        ): Boolean? {
            val policy = parameterPolicy ?: return if (hasModels) false else null
            val override = policy["override"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()
            return when (override) {
                "all" -> true
                "listed" -> {
                    if (!hasModels) {
                        true
                    } else {
                        val overridable = (policy["overridable"] as? JsonArray)
                            ?.mapNotNull { runCatching { it.jsonPrimitive.contentOrNull?.trim()?.lowercase() }.getOrNull() }
                            ?.toSet()
                            ?: emptySet()
                        "models" in overridable || "model" in overridable
                    }
                }
                "none" -> !hasModels
                else -> if (hasModels) false else null
            }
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
