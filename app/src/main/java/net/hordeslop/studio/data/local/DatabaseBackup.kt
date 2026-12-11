package net.hordeslop.studio.data.local

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.BackgroundCollectorAutoMode
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.ConcurrentRequestPolicy
import net.hordeslop.studio.domain.GenerateButtonPlacement
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.domain.StorageMode
import java.io.File

@Serializable
data class PromptHistoryBackupDto(
    val id: String,
    val title: String? = null,
    val prompt: String,
    val negativePrompt: String = "",
    val model: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val timestampMillis: Long = 0L,
    val isFavorite: Boolean = false,
    val requestJson: String = "{}",
    val styleId: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
)

@Serializable
data class ModelDefaultsBackupDto(
    val modelName: String,
    val steps: Int = 30,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val clipSkip: Int = 1,
)

@Serializable
data class SavedImageBackupDto(
    val id: String,
    val requestId: String,
    val generationId: String,
    val fileUri: String,
    val prompt: String,
    val negativePrompt: String = "",
    val model: String = "",
    val seed: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val width: Int = 1024,
    val height: Int = 1024,
    val destinationLabel: String = "",
    val isFavorite: Boolean = false,
    val partialFromCancel: Boolean = false,
    val requestJson: String = "{}",
    val statusMetadataJson: String = "{}",
    val createdAtMillis: Long = 0L,
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
)

@Serializable
data class ActiveJobBackupDto(
    val id: String,
    val requestId: String,
    val prompt: String,
    val negativePrompt: String = "",
    val modelsJoined: String = "",
    val status: String = "COMPLETED",
    val waitTimeSeconds: Int = 0,
    val queuePosition: Int = 0,
    val finished: Int = 0,
    val processing: Int = 0,
    val total: Int = 0,
    val seed: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val width: Int = 1024,
    val height: Int = 1024,
    val submittedPayloadJson: String = "{}",
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val dismissed: Boolean = false,
    val dismissedAtFinishedCount: Int = 0,
    val warningsJson: String = "[]",
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
)

@Serializable
data class AssetFavoriteBackupDto(
    val id: String,
    val type: String,
    val modelId: Long,
    val modelVersionId: Long = 0L,
    val name: String,
    val assetName: String = "",
    val versionLabel: String = "",
    val baseModel: String = "",
    val strengthModel: Float = 1.0f,
    val strengthClip: Float = 1.0f,
    val triggerText: String = "",
    val sourceUrl: String = "",
    val createdAtMillis: Long = 0L,
    val sortOrder: Int = 0,
    val isAvailable: Boolean = true,
    val isNsfw: Boolean = false,
)

/**
 * Portable app settings included in a backup.
 *
 * Portability policy:
 * - INCLUDED: layout/UI prefs, gallery settings, style repo URLs, rate limit, generation button
 *   placement, model preview toggle, gallery overlays, queue/review flags.
 * - OPTIONAL SECRETS (explicit opt-in only): hordeApiKey, civitaiApiKey — excluded by default
 *   unless the user explicitly confirms including API keys during backup creation.
 * - EXCLUDED (device-bound): safTreeUri, launcherIcon, useSeparateActivities, onboardingCompleted,
 *   aiNoticeDismissed, collapsibleSections — omitted; safe defaults are used on restore.
 * - EXCLUDED (device-bound storage): storageMode, safFolderLabel, keepImagesInInternalStorage —
 *   device-specific, omitted.
 * - apiBaseUrl: included because it may point to a private/self-hosted instance the user intentionally
 *   configured.
 */
@Serializable
data class AppSettingsBackupDto(
    val apiBaseUrl: String = HordeConstants.DEFAULT_API_BASE_URL,
    val navLayout: String = NavLayoutMode.BOTTOM.storageKey,
    val generateButtonPlacement: String = GenerateButtonPlacement.SCROLLING.storageKey,
    val showModelPreviews: Boolean = true,
    val skipGalleryModalToFullscreen: Boolean = false,
    val autoClearCompletedQueue: Boolean = false,
    val showRawRequestReview: Boolean = false,
    val stylesRepoUrls: List<String> = listOf(HordeConstants.DEFAULT_STYLES_REPO_URL),
    val preventMediaIndexing: Boolean = false,
    val persistCollapsedSections: Boolean = true,
    val globalRateLimitSeconds: Int = 3,
    val maxConcurrentRequests: Int = ConcurrentRequestPolicy.DEFAULT_LIMIT,
    val galleryColumns: Int = 2,
    val showGalleryPromptOverlay: Boolean = true,
    val galleryPagedMode: Boolean = false,
    val lockStyleSize: Boolean = false,
    val backgroundCollectorAutoMode: String = BackgroundCollectorAutoMode.NO.storageKey,
    val embedMetadataOnSave: Boolean = true,
    val shareMetadataPreference: String = ShareMetadataPreference.ASK.storageKey,
    val civitaiLinkPreference: String = CivitaiLinkOpenPreference.ASK.storageKey,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val hordeApiKey: String? = null,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val civitaiApiKey: String? = null,
)

@Serializable
data class DatabaseBackupBundle(
    val app: String = "hordeslop-studio",
    val formatVersion: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val appSettings: AppSettingsBackupDto? = null,
    val promptHistory: List<PromptHistoryBackupDto> = emptyList(),
    val modelDefaults: List<ModelDefaultsBackupDto> = emptyList(),
    val savedImages: List<SavedImageBackupDto> = emptyList(),
    val activeJobs: List<ActiveJobBackupDto> = emptyList(),
    val assetFavorites: List<AssetFavoriteBackupDto> = emptyList(),
)

data class DatabaseSyncCounts(
    val promptHistoryCount: Int,
    val modelDefaultsCount: Int,
    val savedImagesCount: Int,
    val activeJobsCount: Int,
    val assetFavoritesCount: Int = 0,
    /** True if a portable settings section was present in the backup and applied successfully. */
    val settingsApplied: Boolean = false,
    /** True if API keys were explicitly included in an exported backup. */
    val apiKeysIncluded: Boolean = false,
    /** True if API keys stored in an imported backup were restored. */
    val apiKeysRestored: Boolean = false,
) {
    val totalCount: Int
        get() = promptHistoryCount + modelDefaultsCount + savedImagesCount + activeJobsCount + assetFavoritesCount
}

object DatabaseBackupCodec {
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val backupJson = HordeJson.prettyBackup

    fun buildBundle(
        promptHistory: List<PromptHistoryEntity>,
        modelDefaults: List<ModelDefaultsEntity>,
        savedImages: List<SavedImageEntity>,
        activeJobs: List<ActiveJobEntity>,
        assetFavorites: List<AssetFavoriteEntity> = emptyList(),
        settings: AppSettings? = null,
        includeApiKeys: Boolean = false,
        exportedAtMillis: Long = System.currentTimeMillis(),
    ): DatabaseBackupBundle = DatabaseBackupBundle(
        exportedAtMillis = exportedAtMillis,
        appSettings = settings?.let {
            AppSettingsBackupDto(
                apiBaseUrl = it.apiBaseUrl,
                navLayout = it.navLayout.storageKey,
                generateButtonPlacement = it.generateButtonPlacement.storageKey,
                showModelPreviews = it.showModelPreviews,
                skipGalleryModalToFullscreen = it.skipGalleryModalToFullscreen,
                autoClearCompletedQueue = it.autoClearCompletedQueue,
                showRawRequestReview = it.showRawRequestReview,
                stylesRepoUrls = it.stylesRepoUrls,
                preventMediaIndexing = it.preventMediaIndexing,
                persistCollapsedSections = it.persistCollapsedSections,
                globalRateLimitSeconds = it.globalRateLimitSeconds,
                maxConcurrentRequests = it.maxConcurrentRequests,
                galleryColumns = it.galleryColumns,
                showGalleryPromptOverlay = it.showGalleryPromptOverlay,
                galleryPagedMode = it.galleryPagedMode,
                lockStyleSize = it.lockStyleSize,
                backgroundCollectorAutoMode = it.backgroundCollectorAutoMode.storageKey,
                embedMetadataOnSave = it.embedMetadataOnSave,
                shareMetadataPreference = it.shareMetadataPreference.storageKey,
                civitaiLinkPreference = it.civitaiLinkPreference.storageKey,
                hordeApiKey = if (includeApiKeys) {
                    it.hordeApiKey.trim().takeIf { key ->
                        key.isNotEmpty() && key != HordeConstants.ANONYMOUS_KEY
                    }
                } else {
                    null
                },
                civitaiApiKey = if (includeApiKeys) {
                    it.civitaiApiKey.trim().takeIf { key -> key.isNotEmpty() }
                } else {
                    null
                },
            )
        },
        promptHistory = promptHistory.map {
            PromptHistoryBackupDto(
                id = it.id,
                title = it.title,
                prompt = it.prompt,
                negativePrompt = it.negativePrompt,
                model = it.model,
                steps = it.steps,
                cfg = it.cfg,
                clipSkip = it.clipSkip,
                sampler = it.sampler,
                scheduler = it.scheduler,
                timestampMillis = it.timestampMillis,
                isFavorite = it.isFavorite,
                requestJson = it.requestJson,
                styleId = it.styleId,
                rawPrompt = it.rawPrompt,
                rawNegativePrompt = it.rawNegativePrompt,
            )
        },
        modelDefaults = modelDefaults.map {
            ModelDefaultsBackupDto(
                modelName = it.modelName,
                steps = it.steps,
                sampler = it.sampler,
                scheduler = it.scheduler,
                clipSkip = it.clipSkip,
            )
        },
        savedImages = savedImages.map {
            SavedImageBackupDto(
                id = it.id,
                requestId = it.requestId,
                generationId = it.generationId,
                fileUri = it.fileUri,
                prompt = it.prompt,
                negativePrompt = it.negativePrompt,
                model = it.model,
                seed = it.seed,
                steps = it.steps,
                cfg = it.cfg,
                clipSkip = it.clipSkip,
                sampler = it.sampler,
                scheduler = it.scheduler,
                width = it.width,
                height = it.height,
                destinationLabel = it.destinationLabel,
                isFavorite = it.isFavorite,
                partialFromCancel = it.partialFromCancel,
                requestJson = it.requestJson,
                statusMetadataJson = it.statusMetadataJson,
                createdAtMillis = it.createdAtMillis,
                styleId = it.styleId,
                styleName = it.styleName,
                rawPrompt = it.rawPrompt,
                rawNegativePrompt = it.rawNegativePrompt,
            )
        },
        activeJobs = activeJobs.map {
            ActiveJobBackupDto(
                id = it.id,
                requestId = it.requestId,
                prompt = it.prompt,
                negativePrompt = it.negativePrompt,
                modelsJoined = it.modelsJoined,
                status = it.status,
                waitTimeSeconds = it.waitTimeSeconds,
                queuePosition = it.queuePosition,
                finished = it.finished,
                processing = it.processing,
                total = it.total,
                seed = it.seed,
                steps = it.steps,
                cfg = it.cfg,
                clipSkip = it.clipSkip,
                sampler = it.sampler,
                scheduler = it.scheduler,
                width = it.width,
                height = it.height,
                submittedPayloadJson = it.submittedPayloadJson,
                errorMessage = it.errorMessage,
                createdAtMillis = it.createdAtMillis,
                dismissed = it.dismissed,
                dismissedAtFinishedCount = it.dismissedAtFinishedCount,
                warningsJson = it.warningsJson,
                styleId = it.styleId,
                styleName = it.styleName,
                rawPrompt = it.rawPrompt,
                rawNegativePrompt = it.rawNegativePrompt,
            )
        },
        assetFavorites = assetFavorites.map {
            AssetFavoriteBackupDto(
                id = it.id,
                type = it.type,
                modelId = it.modelId,
                modelVersionId = it.modelVersionId,
                name = it.name,
                assetName = it.assetName,
                versionLabel = it.versionLabel,
                baseModel = it.baseModel,
                strengthModel = it.strengthModel,
                strengthClip = it.strengthClip,
                triggerText = it.triggerText,
                sourceUrl = it.sourceUrl,
                createdAtMillis = it.createdAtMillis,
                sortOrder = it.sortOrder,
                isAvailable = it.isAvailable,
                isNsfw = it.isNsfw,
            )
        },
    )

    fun encodeJson(bundle: DatabaseBackupBundle): String = backupJson.encodeToString(bundle)

    fun decodeJson(rawJson: String): DatabaseBackupBundle {
        val parsed = backupJson.decodeFromString<DatabaseBackupBundle>(rawJson)
        require(parsed.formatVersion >= 1) { "Unsupported backup format version" }
        return parsed
    }

    /**
     * Convert a decoded [AppSettingsBackupDto] into an [AppSettings] patch that can be applied
     * via [SettingsDataStore]. Returns the target settings with portable fields merged over
     * [current]. Device-bound fields in [current] are preserved unchanged; API keys are only
     * replaced when the backup explicitly includes non-blank keys.
     */
    fun mergeSettings(dto: AppSettingsBackupDto, current: AppSettings): AppSettings = current.copy(
        hordeApiKey = dto.hordeApiKey?.trim()?.takeIf { it.isNotEmpty() } ?: current.hordeApiKey,
        civitaiApiKey = dto.civitaiApiKey?.trim()?.takeIf { it.isNotEmpty() } ?: current.civitaiApiKey,
        apiBaseUrl = HordeConstants.normalizeBaseUrl(dto.apiBaseUrl),
        navLayout = NavLayoutMode.fromKey(dto.navLayout),
        generateButtonPlacement = GenerateButtonPlacement.fromKey(dto.generateButtonPlacement),
        showModelPreviews = dto.showModelPreviews,
        skipGalleryModalToFullscreen = dto.skipGalleryModalToFullscreen,
        autoClearCompletedQueue = dto.autoClearCompletedQueue,
        showRawRequestReview = dto.showRawRequestReview,
        stylesRepoUrls = dto.stylesRepoUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { listOf(HordeConstants.DEFAULT_STYLES_REPO_URL) },
        preventMediaIndexing = dto.preventMediaIndexing,
        persistCollapsedSections = dto.persistCollapsedSections,
        globalRateLimitSeconds = dto.globalRateLimitSeconds.coerceIn(1, 30),
        maxConcurrentRequests = ConcurrentRequestPolicy.clampLimit(dto.maxConcurrentRequests),
        galleryColumns = dto.galleryColumns.coerceIn(1, 6),
        showGalleryPromptOverlay = dto.showGalleryPromptOverlay,
        galleryPagedMode = dto.galleryPagedMode,
        lockStyleSize = dto.lockStyleSize,
        backgroundCollectorAutoMode = BackgroundCollectorAutoMode.fromKey(dto.backgroundCollectorAutoMode),
        embedMetadataOnSave = dto.embedMetadataOnSave,
        shareMetadataPreference = ShareMetadataPreference.fromKey(dto.shareMetadataPreference),
        civitaiLinkPreference = CivitaiLinkOpenPreference.fromKey(dto.civitaiLinkPreference),
    )

    /**
     * Validate a [DatabaseBackupBundle] before any writes are made. Throws [IllegalArgumentException]
     * describing the first problem found, so callers can surface a clear error without touching
     * Room or DataStore.
     *
     * Validation policy (two-layer design):
     * - This function is the **import gate**: it rejects clearly invalid values so no writes occur.
     * - [mergeSettings] is the **defensive layer**: it clamps the same numeric fields for direct
     *   callers that construct a DTO without going through this validator (e.g. in tests or future
     *   code paths). When called from [importDatabaseFromUri], validation always runs first, so
     *   [mergeSettings] never sees out-of-range values from an import. The two layers are
     *   intentionally redundant.
     *
     * Fields validated here:
     * - Format version must be >= 1 (also checked in [decodeJson]).
     * - If appSettings is present, `globalRateLimitSeconds` must be in [1, 30] and `galleryColumns`
     *   in [1, 6].
     * - Enum-keyed string fields (`navLayout`, `generateButtonPlacement`) are intentionally NOT
     *   validated. An unrecognised key means the backup was produced by a newer app version with
     *   an enum variant this version doesn't know; the `fromKey` helpers fall back to safe
     *   defaults, preserving forward compatibility.
     * - Database entities must have non-blank primary keys (id / modelName).
     */
    fun validateBackupBundle(bundle: DatabaseBackupBundle) {
        require(bundle.formatVersion >= 1) { "Unsupported backup format version: ${bundle.formatVersion}" }

        bundle.appSettings?.let { s ->
            require(s.globalRateLimitSeconds in 1..30) {
                "Invalid globalRateLimitSeconds in backup: ${s.globalRateLimitSeconds} (must be 1–30)"
            }
            require(s.maxConcurrentRequests in ConcurrentRequestPolicy.MIN_LIMIT..HordeConstants.MAX_CONCURRENT_REQUESTS_LIMIT) {
                "Invalid maxConcurrentRequests in backup: ${s.maxConcurrentRequests} (must be ${ConcurrentRequestPolicy.MIN_LIMIT}–${HordeConstants.MAX_CONCURRENT_REQUESTS_LIMIT})"
            }
            require(s.galleryColumns in 1..6) {
                "Invalid galleryColumns in backup: ${s.galleryColumns} (must be 1–6)"
            }
        }

        bundle.promptHistory.forEachIndexed { i, e ->
            require(e.id.isNotBlank()) { "promptHistory[$i] has a blank id" }
        }
        bundle.modelDefaults.forEachIndexed { i, e ->
            require(e.modelName.isNotBlank()) { "modelDefaults[$i] has a blank modelName" }
        }
        bundle.savedImages.forEachIndexed { i, e ->
            require(e.id.isNotBlank()) { "savedImages[$i] has a blank id" }
        }
        bundle.activeJobs.forEachIndexed { i, e ->
            require(e.id.isNotBlank()) { "activeJobs[$i] has a blank id" }
        }
        bundle.assetFavorites.forEachIndexed { i, e ->
            require(e.id.isNotBlank()) { "assetFavorites[$i] has a blank id" }
            require(e.name.isNotBlank()) { "assetFavorites[$i] has a blank name" }
        }
    }

    fun isSqliteDatabaseBytes(bytes: ByteArray): Boolean {
        if (bytes.size < SQLITE_MAGIC.size) return false
        for (i in SQLITE_MAGIC.indices) {
            if (bytes[i] != SQLITE_MAGIC[i]) return false
        }
        return true
    }

    fun readSqliteFile(dbFile: File): DatabaseBackupBundle {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        db.use { sqlite ->
            val tables = mutableSetOf<String>()
            sqlite.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                while (c.moveToNext()) {
                    tables += c.getString(0)
                }
            }
            val expectedAny = listOf("prompt_history", "model_defaults", "saved_images", "active_jobs", "asset_favorites")
            require(expectedAny.any { it in tables }) { "SQLite file is not a HordeSlop Studio database" }

            val promptHistory = if ("prompt_history" in tables) {
                buildList {
                    sqlite.rawQuery("SELECT * FROM prompt_history", null).use { c ->
                        while (c.moveToNext()) {
                            add(
                                PromptHistoryBackupDto(
                                    id = c.str("id"),
                                    title = c.nullableStr("title"),
                                    prompt = c.str("prompt"),
                                    negativePrompt = c.str("negativePrompt"),
                                    model = c.str("model"),
                                    steps = c.int("steps", 30),
                                    cfg = c.flt("cfg", 7.0f),
                                    clipSkip = c.int("clipSkip", 1),
                                    sampler = c.str("sampler", "k_euler"),
                                    scheduler = c.str("scheduler", "normal"),
                                    timestampMillis = c.lng("timestampMillis", 0L),
                                    isFavorite = c.bool("isFavorite", false),
                                    requestJson = c.str("requestJson", "{}"),
                                    styleId = c.nullableStr("styleId"),
                                    rawPrompt = c.nullableStr("rawPrompt"),
                                    rawNegativePrompt = c.nullableStr("rawNegativePrompt"),
                                ),
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }

            val modelDefaults = if ("model_defaults" in tables) {
                buildList {
                    sqlite.rawQuery("SELECT * FROM model_defaults", null).use { c ->
                        while (c.moveToNext()) {
                            add(
                                ModelDefaultsBackupDto(
                                    modelName = c.str("modelName"),
                                    steps = c.int("steps", 30),
                                    sampler = c.str("sampler", "k_euler"),
                                    scheduler = c.str("scheduler", "normal"),
                                    clipSkip = c.int("clipSkip", 1),
                                ),
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }

            val savedImages = if ("saved_images" in tables) {
                buildList {
                    sqlite.rawQuery("SELECT * FROM saved_images", null).use { c ->
                        while (c.moveToNext()) {
                            add(
                                SavedImageBackupDto(
                                    id = c.str("id"),
                                    requestId = c.str("requestId"),
                                    generationId = c.str("generationId"),
                                    fileUri = c.str("fileUri"),
                                    prompt = c.str("prompt"),
                                    negativePrompt = c.str("negativePrompt"),
                                    model = c.str("model"),
                                    seed = c.str("seed"),
                                    steps = c.int("steps", 30),
                                    cfg = c.flt("cfg", 7.0f),
                                    clipSkip = c.int("clipSkip", 1),
                                    sampler = c.str("sampler", "k_euler"),
                                    scheduler = c.str("scheduler", "normal"),
                                    width = c.int("width", 1024),
                                    height = c.int("height", 1024),
                                    destinationLabel = c.str("destinationLabel"),
                                    isFavorite = c.bool("isFavorite", false),
                                    partialFromCancel = c.bool("partialFromCancel", false),
                                    requestJson = c.str("requestJson", "{}"),
                                    statusMetadataJson = c.str("statusMetadataJson", "{}"),
                                    createdAtMillis = c.lng("createdAtMillis", 0L),
                                    styleId = c.nullableStr("styleId"),
                                    styleName = c.nullableStr("styleName"),
                                    rawPrompt = c.nullableStr("rawPrompt"),
                                    rawNegativePrompt = c.nullableStr("rawNegativePrompt"),
                                ),
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }

            val activeJobs = if ("active_jobs" in tables) {
                buildList {
                    sqlite.rawQuery("SELECT * FROM active_jobs", null).use { c ->
                        while (c.moveToNext()) {
                            add(
                                ActiveJobBackupDto(
                                    id = c.str("id"),
                                    requestId = c.str("requestId"),
                                    prompt = c.str("prompt"),
                                    negativePrompt = c.str("negativePrompt"),
                                    modelsJoined = c.str("modelsJoined"),
                                    status = c.str("status", "COMPLETED"),
                                    waitTimeSeconds = c.int("waitTimeSeconds", 0),
                                    queuePosition = c.int("queuePosition", 0),
                                    finished = c.int("finished", 0),
                                    processing = c.int("processing", 0),
                                    total = c.int("total", 0),
                                    seed = c.str("seed"),
                                    steps = c.int("steps", 30),
                                    cfg = c.flt("cfg", 7.0f),
                                    clipSkip = c.int("clipSkip", 1),
                                    sampler = c.str("sampler", "k_euler"),
                                    scheduler = c.str("scheduler", "normal"),
                                    width = c.int("width", 1024),
                                    height = c.int("height", 1024),
                                    submittedPayloadJson = c.str("submittedPayloadJson", "{}"),
                                    errorMessage = c.nullableStr("errorMessage"),
                                    createdAtMillis = c.lng("createdAtMillis", 0L),
                                    dismissed = c.bool("dismissed", false),
                                    dismissedAtFinishedCount = c.int("dismissedAtFinishedCount", 0),
                                    warningsJson = c.str("warningsJson", "[]"),
                                    styleId = c.nullableStr("styleId"),
                                    styleName = c.nullableStr("styleName"),
                                    rawPrompt = c.nullableStr("rawPrompt"),
                                    rawNegativePrompt = c.nullableStr("rawNegativePrompt"),
                                ),
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }

            val assetFavorites = if ("asset_favorites" in tables) {
                buildList {
                    sqlite.rawQuery("SELECT * FROM asset_favorites", null).use { c ->
                        while (c.moveToNext()) {
                            add(
                                AssetFavoriteBackupDto(
                                    id = c.str("id"),
                                    type = c.str("type", "LORA"),
                                    modelId = c.lng("modelId", 0L),
                                    modelVersionId = c.lng("modelVersionId", 0L),
                                    name = c.str("name"),
                                    assetName = c.str("assetName"),
                                    versionLabel = c.str("versionLabel"),
                                    baseModel = c.str("baseModel"),
                                    strengthModel = c.flt("strengthModel", 0.75f),
                                    strengthClip = c.flt("strengthClip", 0.75f),
                                    triggerText = c.str("triggerText"),
                                    sourceUrl = c.str("sourceUrl"),
                                    createdAtMillis = c.lng("createdAtMillis", 0L),
                                    sortOrder = c.int("sortOrder", 0),
                                    isAvailable = c.bool("isAvailable", true),
                                    isNsfw = c.bool("isNsfw", false),
                                ),
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }

            return DatabaseBackupBundle(
                promptHistory = promptHistory,
                modelDefaults = modelDefaults,
                savedImages = savedImages,
                activeJobs = activeJobs,
                assetFavorites = assetFavorites,
            )
        }
    }

    fun PromptHistoryBackupDto.toEntity() = PromptHistoryEntity(
        id = id,
        title = title,
        prompt = prompt,
        negativePrompt = negativePrompt,
        model = model,
        steps = steps,
        cfg = cfg,
        clipSkip = clipSkip,
        sampler = sampler,
        scheduler = scheduler,
        timestampMillis = timestampMillis,
        isFavorite = isFavorite,
        requestJson = requestJson,
        styleId = styleId,
        rawPrompt = rawPrompt,
        rawNegativePrompt = rawNegativePrompt,
    )

    fun ModelDefaultsBackupDto.toEntity() = ModelDefaultsEntity(
        modelName = modelName,
        steps = steps,
        sampler = sampler,
        scheduler = scheduler,
        clipSkip = clipSkip,
    )

    fun SavedImageBackupDto.toEntity() = SavedImageEntity(
        id = id,
        requestId = requestId,
        generationId = generationId,
        fileUri = fileUri,
        prompt = prompt,
        negativePrompt = negativePrompt,
        model = model,
        seed = seed,
        steps = steps,
        cfg = cfg,
        clipSkip = clipSkip,
        sampler = sampler,
        scheduler = scheduler,
        width = width,
        height = height,
        destinationLabel = destinationLabel,
        isFavorite = isFavorite,
        partialFromCancel = partialFromCancel,
        requestJson = requestJson,
        statusMetadataJson = statusMetadataJson,
        createdAtMillis = createdAtMillis,
        styleId = styleId,
        styleName = styleName,
        rawPrompt = rawPrompt,
        rawNegativePrompt = rawNegativePrompt,
    )

    fun ActiveJobBackupDto.toEntity() = ActiveJobEntity(
        id = id,
        requestId = requestId,
        prompt = prompt,
        negativePrompt = negativePrompt,
        modelsJoined = modelsJoined,
        status = status,
        waitTimeSeconds = waitTimeSeconds,
        queuePosition = queuePosition,
        finished = finished,
        processing = processing,
        total = total,
        seed = seed,
        steps = steps,
        cfg = cfg,
        clipSkip = clipSkip,
        sampler = sampler,
        scheduler = scheduler,
        width = width,
        height = height,
        submittedPayloadJson = submittedPayloadJson,
        errorMessage = errorMessage,
        createdAtMillis = createdAtMillis,
        dismissed = dismissed,
        dismissedAtFinishedCount = dismissedAtFinishedCount,
        warningsJson = warningsJson,
        styleId = styleId,
        styleName = styleName,
        rawPrompt = rawPrompt,
        rawNegativePrompt = rawNegativePrompt,
    )

    fun AssetFavoriteBackupDto.toEntity() = AssetFavoriteEntity(
        id = id,
        type = type,
        modelId = modelId,
        modelVersionId = modelVersionId,
        name = name,
        assetName = assetName,
        versionLabel = versionLabel,
        baseModel = baseModel,
        strengthModel = strengthModel,
        strengthClip = strengthClip,
        triggerText = triggerText,
        sourceUrl = sourceUrl,
        createdAtMillis = createdAtMillis,
        sortOrder = sortOrder,
        isAvailable = isAvailable,
        isNsfw = isNsfw,
    )

    private fun Cursor.str(col: String, fallback: String = ""): String {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getString(idx) ?: fallback else fallback
    }

    private fun Cursor.nullableStr(col: String): String? {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getString(idx) else null
    }

    private fun Cursor.int(col: String, fallback: Int = 0): Int {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getInt(idx) else fallback
    }

    private fun Cursor.lng(col: String, fallback: Long = 0L): Long {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getLong(idx) else fallback
    }

    private fun Cursor.flt(col: String, fallback: Float = 0f): Float {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getFloat(idx) else fallback
    }

    private fun Cursor.bool(col: String, fallback: Boolean = false): Boolean {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getInt(idx) != 0 else fallback
    }
}

object DatabaseBackupCache {
    const val BACKUP_FILE_PREFIX = "hordeslop_db_backup_"
    const val LEGACY_IMPORT_PREFIX = "hordeslop_import_"
    const val BACKUP_FILE_SUFFIX = ".db"
    const val MAX_AGE_MS = 24L * 60L * 60L * 1000L
    const val MAX_RETAINED_SNAPSHOTS = 2

    private val SIDECAR_SUFFIXES = listOf("-wal", "-shm", "-journal")

    fun createTempFile(cacheDir: File): File {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        return File.createTempFile(BACKUP_FILE_PREFIX, BACKUP_FILE_SUFFIX, cacheDir)
    }

    fun deleteWithSidecars(dbFile: File) {
        runCatching { dbFile.delete() }
        for (suffix in SIDECAR_SUFFIXES) {
            runCatching { File("${dbFile.absolutePath}$suffix").delete() }
        }
    }

    fun pruneBackupFiles(
        cacheDir: File,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMs: Long = MAX_AGE_MS,
        maxRetained: Int = MAX_RETAINED_SNAPSHOTS,
    ): Int {
        if (!cacheDir.exists() || !cacheDir.isDirectory) return 0
        val files = cacheDir.listFiles() ?: return 0
        val cutoff = nowMillis - maxAgeMs

        val snapshotFiles = files.filter { file ->
            file.isFile && isTrackedDbFile(file.name)
        }

        var deletedCount = 0
        val remaining = mutableListOf<File>()
        for (file in snapshotFiles) {
            if (file.lastModified() < cutoff) {
                deleteWithSidecars(file)
                deletedCount++
            } else {
                remaining += file
            }
        }

        val cap = maxRetained.coerceAtLeast(0)
        if (remaining.size > cap) {
            val sortedNewestFirst = remaining.sortedWith(
                compareByDescending<File> { it.lastModified() }
                    .thenByDescending { it.name },
            )
            sortedNewestFirst.drop(cap).forEach { excess ->
                deleteWithSidecars(excess)
                deletedCount++
            }
        }

        // Remove orphaned SQLite sidecar files whose parent .db file is absent
        for (file in files) {
            if (!file.isFile) continue
            val sidecarSuffix = SIDECAR_SUFFIXES.firstOrNull { suffix ->
                isTrackedSidecarFile(file.name, suffix)
            } ?: continue
            val parentDbName = file.name.removeSuffix(sidecarSuffix)
            val parentDb = File(cacheDir, parentDbName)
            if (!parentDb.exists()) {
                runCatching { file.delete() }
                deletedCount++
            }
        }

        return deletedCount
    }

    private fun isTrackedDbFile(name: String): Boolean =
        (name.startsWith(BACKUP_FILE_PREFIX) || name.startsWith(LEGACY_IMPORT_PREFIX)) &&
            name.endsWith(BACKUP_FILE_SUFFIX)

    private fun isTrackedSidecarFile(name: String, sidecarSuffix: String): Boolean =
        (name.startsWith(BACKUP_FILE_PREFIX) || name.startsWith(LEGACY_IMPORT_PREFIX)) &&
            name.endsWith("$BACKUP_FILE_SUFFIX$sidecarSuffix")
}
