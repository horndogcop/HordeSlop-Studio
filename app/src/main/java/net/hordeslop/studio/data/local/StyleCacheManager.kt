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
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.HordeStyleLoraParam
import net.hordeslop.studio.domain.HordeStyleTiParam
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.domain.sha256Hex
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class CachedStyleDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("source") val source: String,
    @SerialName("model") val model: String? = null,
    @SerialName("prompt_template") val promptTemplate: String = "{p}",
    @SerialName("negative_template") val negativeTemplate: String = "{np}",
    @SerialName("steps") val steps: Int? = null,
    @SerialName("cfg") val cfg: Float? = null,
    @SerialName("sampler") val sampler: String? = null,
    @SerialName("scheduler") val scheduler: String? = null,
    @SerialName("clip_skip") val clipSkip: Int? = null,
    @SerialName("width") val width: Int? = null,
    @SerialName("height") val height: Int? = null,
    @SerialName("locked_fields") val lockedFields: List<String> = emptyList(),
    @SerialName("preview_image_url") val previewImageUrl: String? = null,
    @SerialName("preview_image_urls") val previewImageUrls: List<String> = emptyList(),
    @SerialName("raw_prompt_template") val rawPromptTemplate: String? = null,
    @SerialName("categories") val categories: List<String> = emptyList(),
    @SerialName("creator") val creator: String? = null,
    @SerialName("is_user_created") val isUserCreated: Boolean = false,
    @SerialName("in_api") val inApi: Boolean = false,
    @SerialName("in_repo") val inRepo: Boolean = false,
    @SerialName("model_override_supported") val modelOverrideSupported: Boolean? = null,
    @SerialName("loras") val loras: List<HordeStyleLoraParam> = emptyList(),
    @SerialName("tis") val tis: List<HordeStyleTiParam> = emptyList(),
) {
    fun toHordeStyle(currentUsername: String? = null, defaultRepositoryUrl: String? = null): HordeStyle {
        return HordeStyle(
            id = id,
            name = name,
            source = source,
            model = model,
            promptTemplate = promptTemplate,
            negativeTemplate = negativeTemplate,
            steps = steps,
            cfg = cfg,
            sampler = sampler,
            scheduler = scheduler,
            clipSkip = clipSkip,
            width = width,
            height = height,
            lockedFields = lockedFields.flatMap { raw ->
                when (raw) {
                    "SIZE" -> listOf(StyleFieldLock.WIDTH, StyleFieldLock.HEIGHT, @Suppress("DEPRECATION") StyleFieldLock.SIZE)
                    else -> listOfNotNull(runCatching { StyleFieldLock.valueOf(raw) }.getOrNull())
                }
            }.toSet(),
            previewImageUrl = if (inApi) {
                previewImageUrl?.takeIf { ModelReferenceRepository.isAllowedApiStylePreviewUrl(it) }
                    ?: previewImageUrls.firstOrNull { ModelReferenceRepository.isAllowedApiStylePreviewUrl(it) }
            } else {
                previewImageUrl
            },
            previewImageUrls = if (inApi) {
                previewImageUrls.filter { ModelReferenceRepository.isAllowedApiStylePreviewUrl(it) }
            } else {
                previewImageUrls
            },
            rawPromptTemplate = rawPromptTemplate,
            categories = categories,
            creator = creator,
            isUserCreated = if (currentUsername != null) {
                ModelReferenceRepository.matchesCurrentUserCreator(creator, currentUsername)
            } else {
                isUserCreated
            },
            inApi = inApi,
            inRepo = inRepo,
            repositoryUrl = defaultRepositoryUrl,
            modelOverrideSupported = modelOverrideSupported,
            loras = loras,
            tis = tis,
        )
    }

    companion object {
        fun fromHordeStyle(style: HordeStyle): CachedStyleDto {
            return CachedStyleDto(
                id = style.id,
                name = style.name,
                source = style.source,
                model = style.model,
                promptTemplate = style.promptTemplate,
                negativeTemplate = style.negativeTemplate,
                steps = style.steps,
                cfg = style.cfg,
                sampler = style.sampler,
                scheduler = style.scheduler,
                clipSkip = style.clipSkip,
                width = style.width,
                height = style.height,
                lockedFields = style.lockedFields.map { it.name },
                previewImageUrl = style.previewImageUrl,
                previewImageUrls = style.previewImageUrls,
                rawPromptTemplate = style.rawPromptTemplate,
                categories = style.categories,
                creator = style.creator,
                isUserCreated = style.isUserCreated,
                inApi = style.inApi,
                inRepo = style.inRepo,
                modelOverrideSupported = style.modelOverrideSupported,
                loras = style.loras,
                tis = style.tis,
            )
        }
    }
}

@Serializable
data class StyleCacheBundleDto(
    @SerialName("schema_version") val schemaVersion: Int = StyleCacheManager.SCHEMA_VERSION,
    @SerialName("source_type") val sourceType: String, // "api" or "repository"
    @SerialName("source_url") val sourceUrl: String? = null,
    @SerialName("fetched_at") val fetchedAt: Long = System.currentTimeMillis(),
    @SerialName("expires_at") val expiresAt: Long = fetchedAt + StyleCacheManager.DEFAULT_TTL_MS,
    @SerialName("styles") val styles: List<CachedStyleDto> = emptyList(),
    @SerialName("categories") val categories: Map<String, List<String>> = emptyMap(),
    @SerialName("etag") val etag: String? = null,
    @SerialName("categories_etag") val categoriesEtag: String? = null,
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now > expiresAt
}

class StyleCacheManager(
    private val context: Context? = null,
    private val json: Json,
    baseCacheDir: File? = null,
    private val defaultTtlMs: Long = HordeConstants.STYLE_CACHE_DEFAULT_TTL_MS,
) {
    val cacheDir: File = baseCacheDir ?: File(
        context?.cacheDir ?: File(System.getProperty("java.io.tmpdir", "/tmp"), "hordeslop_cache"),
        "styles",
    )

    private val writeMutex = Mutex()
    private val memoryCache = ConcurrentHashMap<String, StyleCacheBundleDto>()

    companion object {
        const val SCHEMA_VERSION = 2
        const val DEFAULT_TTL_MS = HordeConstants.STYLE_CACHE_DEFAULT_TTL_MS
        const val API_CACHE_FILENAME = "api_styles.json"
        private const val API_MEM_KEY = "source_api"

        fun repoCacheKey(repoUrl: String): String {
            val normalized = ModelReferenceRepository.normalizeStylesRepoUrl(repoUrl)
            return "repo_${sha256Hex(normalized)}.json"
        }
    }

    suspend fun getCachedApiBundle(): StyleCacheBundleDto? = withContext(Dispatchers.IO) {
        val inMem = memoryCache[API_MEM_KEY]
        if (inMem != null) return@withContext inMem
        val file = File(cacheDir, API_CACHE_FILENAME)
        val read = readBundle(file)
        if (read != null) {
            memoryCache[API_MEM_KEY] = read
        }
        read
    }

    suspend fun saveCachedApiBundle(
        styles: List<HordeStyle>,
        ttlMs: Long = defaultTtlMs,
        now: Long = System.currentTimeMillis(),
        etag: String? = null,
    ): StyleCacheBundleDto = withContext(Dispatchers.IO) {
        val bundle = StyleCacheBundleDto(
            schemaVersion = SCHEMA_VERSION,
            sourceType = "api",
            sourceUrl = null,
            fetchedAt = now,
            expiresAt = now + ttlMs,
            styles = styles.map { CachedStyleDto.fromHordeStyle(it) },
            categories = emptyMap(),
            etag = etag,
        )
        val file = File(cacheDir, API_CACHE_FILENAME)
        writeMutex.withLock {
            writeBundleAtomically(file, bundle)
            memoryCache[API_MEM_KEY] = bundle
        }
        bundle
    }

    suspend fun getCachedRepoBundle(repoUrl: String): StyleCacheBundleDto? = withContext(Dispatchers.IO) {
        val normalized = ModelReferenceRepository.normalizeStylesRepoUrl(repoUrl)
        if (normalized.isBlank()) return@withContext null
        val memKey = "repo_$normalized"
        val inMem = memoryCache[memKey]
        if (inMem != null) return@withContext inMem
        val file = File(cacheDir, repoCacheKey(repoUrl))
        val read = readBundle(file)
        if (read != null) {
            memoryCache[memKey] = read
        }
        read
    }

    suspend fun saveCachedRepoBundle(
        repoUrl: String,
        styles: List<HordeStyle>,
        categories: Map<String, List<String>>,
        ttlMs: Long = defaultTtlMs,
        now: Long = System.currentTimeMillis(),
        etag: String? = null,
        categoriesEtag: String? = null,
    ): StyleCacheBundleDto = withContext(Dispatchers.IO) {
        val normalized = ModelReferenceRepository.normalizeStylesRepoUrl(repoUrl)
        val memKey = "repo_$normalized"
        val bundle = StyleCacheBundleDto(
            schemaVersion = SCHEMA_VERSION,
            sourceType = "repository",
            sourceUrl = normalized,
            fetchedAt = now,
            expiresAt = now + ttlMs,
            styles = styles.map { CachedStyleDto.fromHordeStyle(it) },
            categories = categories,
            etag = etag,
            categoriesEtag = categoriesEtag,
        )
        val file = File(cacheDir, repoCacheKey(repoUrl))
        writeMutex.withLock {
            writeBundleAtomically(file, bundle)
            memoryCache[memKey] = bundle
        }
        bundle
    }

    suspend fun clearCache(): Boolean = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            memoryCache.clear()
            if (!cacheDir.exists()) return@withContext true
            val files = cacheDir.listFiles() ?: return@withContext true
            var allSuccess = true
            for (file in files) {
                val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                if (!ok) allSuccess = false
            }
            allSuccess
        }
    }

    private fun readBundle(file: File): StyleCacheBundleDto? {
        if (!file.exists()) return null
        return runCatching {
            val content = file.readText(Charsets.UTF_8)
            val bundle = json.decodeFromString<StyleCacheBundleDto>(content)
            if (bundle.schemaVersion != SCHEMA_VERSION) {
                file.delete()
                null
            } else {
                bundle
            }
        }.getOrElse {
            // Malformed, corrupted, or unsupported JSON - evict file and return null
            runCatching { file.delete() }
            null
        }
    }

    private fun writeBundleAtomically(file: File, bundle: StyleCacheBundleDto) {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val tempFile = File(cacheDir, "${file.name}.${System.nanoTime()}.tmp")
        try {
            val content = json.encodeToString(bundle)
            tempFile.writeText(content, Charsets.UTF_8)
            if (!tempFile.renameTo(file)) {
                tempFile.copyTo(file, overwrite = true)
                tempFile.delete()
            }
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            throw e
        }
    }
}
