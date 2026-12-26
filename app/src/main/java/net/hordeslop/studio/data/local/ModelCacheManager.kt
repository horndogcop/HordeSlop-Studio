package net.hordeslop.studio.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import java.io.File

@Serializable
data class CachedModelDto(
    @SerialName("name") val name: String,
    @SerialName("baseline") val baseline: String = "SD 1.5",
    @SerialName("workers") val workers: Int = 0,
    @SerialName("queued") val queued: Int = 0,
    @SerialName("eta_seconds") val etaSeconds: Int = 0,
    @SerialName("default_steps") val defaultSteps: Int = 28,
    @SerialName("default_sampler") val defaultSampler: String = "k_euler",
    @SerialName("default_scheduler") val defaultScheduler: String = "normal",
    @SerialName("default_clip_skip") val defaultClipSkip: Int = 1,
    @SerialName("suggested_min_steps") val suggestedMinSteps: Int = 18,
    @SerialName("suggested_max_steps") val suggestedMaxSteps: Int = 45,
    @SerialName("suggested_min_cfg") val suggestedMinCfg: Float = 3.5f,
    @SerialName("suggested_max_cfg") val suggestedMaxCfg: Float = 9.5f,
    @SerialName("suggested_width") val suggestedWidth: Int = 512,
    @SerialName("suggested_height") val suggestedHeight: Int = 512,
    @SerialName("preview_image_urls") val previewImageUrls: List<String> = emptyList(),
    @SerialName("showcase_text") val showcaseText: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("model_style") val modelStyle: String = "",
    @SerialName("tags") val tags: List<String> = emptyList(),
    @SerialName("homepage") val homepage: String = "",
    @SerialName("version") val version: String = "",
    @SerialName("nsfw") val nsfw: Boolean = false,
    @SerialName("inpainting") val inpainting: Boolean = false,
    @SerialName("triggers") val triggers: List<String> = emptyList(),
    @SerialName("is_pending") val isPending: Boolean = false,
) {
    fun toHordeModel(availabilityKnown: Boolean = false): HordeModel = HordeModel(
        name = name,
        baseline = baseline,
        workers = workers.coerceAtLeast(0),
        queued = queued.coerceAtLeast(0),
        etaSeconds = etaSeconds.coerceAtLeast(0),
        defaultSteps = defaultSteps,
        defaultSampler = defaultSampler,
        defaultScheduler = defaultScheduler,
        defaultClipSkip = defaultClipSkip,
        suggestedMinSteps = suggestedMinSteps,
        suggestedMaxSteps = suggestedMaxSteps,
        suggestedMinCfg = suggestedMinCfg,
        suggestedMaxCfg = suggestedMaxCfg,
        suggestedWidth = suggestedWidth,
        suggestedHeight = suggestedHeight,
        previewImageUrls = previewImageUrls,
        showcaseText = showcaseText,
        description = description,
        modelStyle = modelStyle,
        tags = tags,
        availabilityKnown = availabilityKnown,
        homepage = homepage,
        version = version,
        nsfw = nsfw,
        inpainting = inpainting,
        triggers = triggers,
        isPending = isPending,
    )

    companion object {
        fun fromHordeModel(model: HordeModel): CachedModelDto = CachedModelDto(
            name = model.name,
            baseline = model.baseline,
            workers = model.workers.coerceAtLeast(0),
            queued = model.queued.coerceAtLeast(0),
            etaSeconds = model.etaSeconds.coerceAtLeast(0),
            defaultSteps = model.defaultSteps,
            defaultSampler = model.defaultSampler,
            defaultScheduler = model.defaultScheduler,
            defaultClipSkip = model.defaultClipSkip,
            suggestedMinSteps = model.suggestedMinSteps,
            suggestedMaxSteps = model.suggestedMaxSteps,
            suggestedMinCfg = model.suggestedMinCfg,
            suggestedMaxCfg = model.suggestedMaxCfg,
            suggestedWidth = model.suggestedWidth,
            suggestedHeight = model.suggestedHeight,
            previewImageUrls = model.previewImageUrls,
            showcaseText = model.showcaseText,
            description = model.description,
            modelStyle = model.modelStyle,
            tags = model.tags,
            homepage = model.homepage,
            version = model.version,
            nsfw = model.nsfw,
            inpainting = model.inpainting,
            triggers = model.triggers,
            isPending = model.isPending,
        )
    }
}

@Serializable
data class ModelCacheBundleDto(
    @SerialName("schema_version") val schemaVersion: Int = ModelCacheManager.SCHEMA_VERSION,
    @SerialName("fetched_at") val fetchedAt: Long = System.currentTimeMillis(),
    @SerialName("models") val models: List<CachedModelDto> = emptyList(),
)

@Serializable
data class ModelRefCacheSnapshot(
    @SerialName("schema_version") val schemaVersion: Int = ModelCacheManager.REF_SCHEMA_VERSION,
    @SerialName("ref_fetched_at") val refFetchedAt: Long = 0L,
    @SerialName("ref_last_updated") val refLastUpdated: Long? = null,
    @SerialName("ref_etag") val refEtag: String? = null,
    @SerialName("ref_json") val refJson: String = "",
    @SerialName("baselines_fetched_at") val baselinesFetchedAt: Long = 0L,
    @SerialName("baselines_etag") val baselinesEtag: String? = null,
    @SerialName("baselines_json") val baselinesJson: String = "",
    @SerialName("pending_fetched_at") val pendingFetchedAt: Long = 0L,
    @SerialName("pending_json") val pendingJson: String = "",
)

class ModelCacheManager(
    private val context: Context? = null,
    private val json: Json,
    baseCacheDir: File? = null,
) {
    val cacheDir: File = baseCacheDir ?: File(
        context?.cacheDir ?: File(System.getProperty("java.io.tmpdir", "/tmp"), "hordeslop_cache"),
        "models",
    )

    private val writeMutex = Mutex()

    @Volatile
    private var memoryBundle: ModelCacheBundleDto? = null

    @Volatile
    private var memoryRefSnapshot: ModelRefCacheSnapshot? = null

    suspend fun getCachedModels(
        savedDefaults: Map<String, ModelDefaultsEntity> = emptyMap(),
    ): List<HordeModel>? = withContext(Dispatchers.IO) {
        val bundle = memoryBundle ?: readBundleFromDisk()?.also { memoryBundle = it }
            ?: return@withContext null
        if (bundle.models.isEmpty()) return@withContext null
        val defaultsByNorm = HashMap<String, ModelDefaultsEntity>(savedDefaults.size)
        for ((key, entity) in savedDefaults) {
            val norm = HordeModelAvailability.normalizeModelKey(key)
            if (norm.isNotEmpty() && norm !in defaultsByNorm) {
                defaultsByNorm[norm] = entity
            }
        }
        bundle.models
            .filter { it.name.isNotBlank() }
            .distinctBy { HordeModelAvailability.normalizeModelKey(it.name) }
            .map { dto ->
                val base = dto.toHordeModel(availabilityKnown = false)
                val saved = savedDefaults[base.name]
                    ?: defaultsByNorm[HordeModelAvailability.normalizeModelKey(base.name)]
                if (saved != null) {
                    base.copy(
                        defaultSteps = saved.steps,
                        defaultSampler = saved.sampler,
                        defaultScheduler = saved.scheduler,
                        defaultClipSkip = saved.clipSkip,
                    )
                } else {
                    base
                }
            }
            .sortedWith(compareByDescending<HordeModel> { it.workers }.thenBy { it.name.lowercase() })
    }

    suspend fun saveCachedModels(models: List<HordeModel>) = withContext(Dispatchers.IO) {
        if (models.isEmpty()) return@withContext
        val bundle = ModelCacheBundleDto(
            schemaVersion = SCHEMA_VERSION,
            fetchedAt = System.currentTimeMillis(),
            models = models
                .filter { it.name.isNotBlank() }
                .distinctBy { HordeModelAvailability.normalizeModelKey(it.name) }
                .map(CachedModelDto::fromHordeModel),
        )
        writeMutex.withLock {
            memoryBundle = bundle
            writeAtomically(CATALOG_FILENAME, json.encodeToString(bundle))
        }
    }

    suspend fun getReferenceSnapshot(): ModelRefCacheSnapshot? = withContext(Dispatchers.IO) {
        memoryRefSnapshot ?: readReferenceSnapshotFromDisk()?.also { memoryRefSnapshot = it }
    }

    suspend fun saveReferenceSnapshot(
        updater: (ModelRefCacheSnapshot) -> ModelRefCacheSnapshot,
    ) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val current = memoryRefSnapshot ?: readReferenceSnapshotFromDisk() ?: ModelRefCacheSnapshot()
            val updated = updater(current).copy(schemaVersion = REF_SCHEMA_VERSION)
            memoryRefSnapshot = updated
            writeAtomically(REFERENCE_FILENAME, json.encodeToString(updated))
        }
    }

    private fun writeAtomically(filename: String, content: String) {
        runCatching {
            cacheDir.mkdirs()
            val target = File(cacheDir, filename)
            val temp = File(cacheDir, "$filename.tmp")
            temp.writeText(content, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
                temp.delete()
            }
        }
    }

    private fun readBundleFromDisk(): ModelCacheBundleDto? {
        val file = File(cacheDir, CATALOG_FILENAME)
        if (!file.isFile) return null
        return runCatching {
            val parsed = json.decodeFromString<ModelCacheBundleDto>(file.readText(Charsets.UTF_8))
            parsed.takeIf { it.schemaVersion == SCHEMA_VERSION && it.models.isNotEmpty() }
        }.getOrNull()
    }

    private fun readReferenceSnapshotFromDisk(): ModelRefCacheSnapshot? {
        val file = File(cacheDir, REFERENCE_FILENAME)
        if (!file.isFile) return null
        return runCatching {
            val parsed = json.decodeFromString<ModelRefCacheSnapshot>(file.readText(Charsets.UTF_8))
            parsed.takeIf { it.schemaVersion == REF_SCHEMA_VERSION }
        }.getOrNull()
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val REF_SCHEMA_VERSION = 1
        const val CATALOG_FILENAME = "models_catalog.json"
        const val REFERENCE_FILENAME = "models_reference_cache.json"
    }
}
