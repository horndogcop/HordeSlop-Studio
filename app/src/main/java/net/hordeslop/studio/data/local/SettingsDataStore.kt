package net.hordeslop.studio.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.data.remote.StylesRepositoryNames as RepositoryNames
import net.hordeslop.studio.domain.BackgroundCollectorAutoMode
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.ConcurrentRequestPolicy
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.GalleryFilterPreferences
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GenerateButtonPlacement
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.ListDisplayMode
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.UserModelPreset
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.NavigationBarPolicy
import net.hordeslop.studio.domain.PromptExpandMode
import net.hordeslop.studio.domain.SettingsPolicy
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.domain.StorageMode
import net.hordeslop.studio.domain.StylesPickerFilterState
import java.util.WeakHashMap

private data class AppDataStores(
    val prefs: DataStore<Preferences>,
    val credentials: DataStore<Preferences>,
)

private object SettingsDataStoreRegistry {
    private val lock = Any()
    private val storesByAppContext = WeakHashMap<Context, AppDataStores>()

    fun getOrCreate(context: Context): AppDataStores {
        val appContext = context.applicationContext ?: context
        synchronized(lock) {
            return storesByAppContext.getOrPut(appContext) {
                val prefsFile = appContext.preferencesDataStoreFile(
                    SettingsDataStore.PREFS_DATASTORE_NAME,
                )
                val credentialsFile = appContext.preferencesDataStoreFile(
                    SettingsDataStore.CREDENTIALS_DATASTORE_NAME,
                )
                AppDataStores(
                    prefs = PreferenceDataStoreFactory.create { prefsFile },
                    credentials = PreferenceDataStoreFactory.create { credentialsFile },
                )
            }
        }
    }
}

private val Context.dataStore: DataStore<Preferences>
    get() = SettingsDataStoreRegistry.getOrCreate(this).prefs

private val Context.credentialsDataStore: DataStore<Preferences>
    get() = SettingsDataStoreRegistry.getOrCreate(this).credentials

data class AppSettings(
    val hordeApiKey: String = HordeConstants.ANONYMOUS_KEY,
    val civitaiApiKey: String = "",
    val apiBaseUrl: String = HordeConstants.DEFAULT_API_BASE_URL,
    val navLayout: NavLayoutMode = NavLayoutMode.BOTTOM,
    val navDestinations: List<ActivityDestination> = NavigationBarPolicy.DEFAULT_DESTINATIONS,
    val navItemStyle: NavItemStyle = NavItemStyle.IMAGES_AND_TEXT,
    val promptExpandMode: PromptExpandMode = PromptExpandMode.WHEN_FOCUSED,
    val promptExpandTipShown: Boolean = false,
    val generateButtonPlacement: GenerateButtonPlacement = GenerateButtonPlacement.SCROLLING,
    val showModelPreviews: Boolean = true,
    val pinNonSdModels: Boolean = false,
    val skipGalleryModalToFullscreen: Boolean = false,
    val autoClearCompletedQueue: Boolean = false,
    val useSeparateActivities: Boolean = false,
    val showRawRequestReview: Boolean = false,
    val stylesRepoUrls: List<String> = listOf(HordeConstants.DEFAULT_STYLES_REPO_URL),
    val stylesRepoNames: Map<String, String> = emptyMap(),
    val launcherIcon: LauncherIconChoice = LauncherIconChoice.SLIME_PENCIL,
    val storageMode: StorageMode = StorageMode.DOWNLOADS,
    val safTreeUri: String? = null,
    val safFolderLabel: String = "Downloads/HordeSlop Studio",
    val keepImagesInInternalStorage: Boolean = false,
    val appStorageVolumePath: String? = null,
    val appStorageVolumeLabel: String? = null,
    val preventMediaIndexing: Boolean = false,
    val persistCollapsedSections: Boolean = true,
    val collapsibleSections: CollapsibleSectionsState = CollapsibleSectionsState(),
    val stylesPickerFilter: StylesPickerFilterState = StylesPickerFilterState(),
    val modelsPickerFilter: ModelsPickerFilterState = ModelsPickerFilterState(),
    val galleryFilter: GalleryFilterPreferences = GalleryFilterPreferences(),
    val onboardingCompleted: Boolean = false,
    val aiNoticeDismissed: Boolean = false,
    val notificationPromptShown: Boolean = false,
    val dismissedNewsItemId: String = "",
    val newsNotificationsEnabled: Boolean = false,
    val lastNotifiedNewsItemId: String = "",
    val globalRateLimitSeconds: Int = SettingsPolicy.DEFAULT_RATE_LIMIT_SECONDS,
    val maxConcurrentRequests: Int = ConcurrentRequestPolicy.DEFAULT_LIMIT,
    val galleryColumns: Int = SettingsPolicy.DEFAULT_GALLERY_COLUMNS,
    val showGalleryPromptOverlay: Boolean = true,
    val listDisplayMode: ListDisplayMode = ListDisplayMode.SCROLL,
    val modelSelectionDispatchMode: ModelSelectionDispatchMode = ModelSelectionDispatchMode.HORDE_CHOSEN,
    val modelPresets: Map<String, UserModelPreset> = emptyMap(),
    val categoryPresets: Map<ModelBaselineKind, UserModelPreset> = emptyMap(),
    val galleryPagedMode: Boolean = false,
    val workersPagedMode: Boolean = false,
    val galleryNsfwDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.BLUR,
    val civitaiPreviewNsfwDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.BLUR,
    val lockStyleSize: Boolean = false,
    val backgroundCollectorAutoMode: BackgroundCollectorAutoMode = BackgroundCollectorAutoMode.NO,
    val backgroundCollectorLastEnabled: Boolean = false,
    val embedMetadataOnSave: Boolean = true,
    val shareMetadataPreference: ShareMetadataPreference = ShareMetadataPreference.ASK,
    val galleryDeleteImagePreference: GalleryDeleteImagePreference = GalleryDeleteImagePreference.ASK,
    val confirmDeleteGalleryError: Boolean = true,
    val civitaiLinkPreference: CivitaiLinkOpenPreference = CivitaiLinkOpenPreference.ASK,
    val publicWorkersUserId: Long = 0L,
    val publicWorkersEnabled: Boolean = false,
    // Device-bound non-secret shared-key state (never contains the shared key secret itself)
    val sharedKeyEnabled: Boolean = true,
    val sharedKeyAutoOverflow: Boolean = false,
    val sharedKeyMetadataJson: String = "",
    val sharedKeyNoticeDismissedKey: String = "",
)

class SettingsDataStore(private val context: Context) {
    companion object {
        const val PREFS_DATASTORE_NAME = "hordeslop_studio_prefs"
        const val CREDENTIALS_DATASTORE_NAME = "hordeslop_studio_credentials"
    }

    private object Keys {
        val HORDE_API_KEY = stringPreferencesKey("horde_api_key")
        val CIVITAI_API_KEY = stringPreferencesKey("civitai_api_key")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val NAV_LAYOUT = stringPreferencesKey("nav_layout")
        val NAV_DESTINATIONS = stringPreferencesKey("nav_destinations")
        val NAV_ITEM_STYLE = stringPreferencesKey("nav_item_style")
        val PROMPT_EXPAND_MODE = stringPreferencesKey("prompt_expand_mode")
        val PROMPT_EXPAND_TIP_SHOWN = booleanPreferencesKey("prompt_expand_tip_shown")
        val GENERATE_BUTTON_PLACEMENT = stringPreferencesKey("generate_button_placement")
        val SHOW_MODEL_PREVIEWS = booleanPreferencesKey("show_model_previews")
        val PIN_NON_SD_MODELS = booleanPreferencesKey("pin_non_sd_models")
        val SKIP_GALLERY_TO_FULLSCREEN = booleanPreferencesKey("skip_gallery_to_fullscreen")
        val AUTO_CLEAR_COMPLETED_QUEUE = booleanPreferencesKey("auto_clear_completed_queue")
        val USE_SEPARATE_ACTIVITIES = booleanPreferencesKey("use_separate_activities")
        val SHOW_RAW_REQUEST_REVIEW = booleanPreferencesKey("show_raw_request_review")
        val STYLES_REPO_URLS = stringPreferencesKey("styles_repo_urls")
        val STYLES_REPO_NAMES_JSON = stringPreferencesKey("styles_repo_names_json")
        val LAUNCHER_ICON = stringPreferencesKey("launcher_icon")
        val STORAGE_MODE = stringPreferencesKey("storage_mode")
        val SAF_TREE_URI = stringPreferencesKey("saf_tree_uri")
        val SAF_FOLDER_LABEL = stringPreferencesKey("saf_folder_label")
        val KEEP_IMAGES_INTERNAL = booleanPreferencesKey("keep_images_internal")
        val APP_STORAGE_VOLUME_PATH = stringPreferencesKey("app_storage_volume_path")
        val APP_STORAGE_VOLUME_LABEL = stringPreferencesKey("app_storage_volume_label")
        val PREVENT_MEDIA_INDEXING = booleanPreferencesKey("prevent_media_indexing")
        val ADVANCED_COLLAPSED = booleanPreferencesKey("advanced_collapsed")
        val PERSIST_COLLAPSED_SECTIONS = booleanPreferencesKey("persist_collapsed_sections")
        val COLLAPSED_SECTIONS_JSON = stringPreferencesKey("collapsed_sections_json")
        val STYLES_PICKER_FILTER_JSON = stringPreferencesKey("styles_picker_filter_json")
        val MODELS_PICKER_FILTER_JSON = stringPreferencesKey("models_picker_filter_json")
        val GALLERY_FILTER_JSON = stringPreferencesKey("gallery_filter_json")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AI_NOTICE_DISMISSED = booleanPreferencesKey("ai_notice_dismissed")
        val NOTIFICATION_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
        val DISMISSED_NEWS_ITEM_ID = stringPreferencesKey("dismissed_news_item_id")
        val NEWS_NOTIFICATIONS_ENABLED = booleanPreferencesKey("news_notifications_enabled")
        val LAST_NOTIFIED_NEWS_ITEM_ID = stringPreferencesKey("last_notified_news_item_id")
        val GLOBAL_RATE_LIMIT_SECONDS = intPreferencesKey("global_rate_limit_seconds")
        val MAX_CONCURRENT_REQUESTS = intPreferencesKey("max_concurrent_requests")
        val GALLERY_COLUMNS = intPreferencesKey("gallery_columns")
        val SHOW_GALLERY_PROMPT_OVERLAY = booleanPreferencesKey("show_gallery_prompt_overlay")
        val LIST_DISPLAY_MODE = stringPreferencesKey("list_display_mode")
        val MODEL_SELECTION_DISPATCH_MODE = stringPreferencesKey("model_selection_dispatch_mode")
        val USER_MODEL_PRESETS_JSON = stringPreferencesKey("user_model_presets_json")
        val CATEGORY_PRESETS_JSON = stringPreferencesKey("category_presets_json")
        val GALLERY_PAGED_MODE = booleanPreferencesKey("gallery_paged_mode")
        val WORKERS_PAGED_MODE = booleanPreferencesKey("workers_paged_mode")
        val GALLERY_NSFW_DISPLAY_MODE = stringPreferencesKey("gallery_nsfw_display_mode")
        val CIVITAI_PREVIEW_NSFW_DISPLAY_MODE = stringPreferencesKey("civitai_preview_nsfw_display_mode")
        val LOCK_STYLE_SIZE = booleanPreferencesKey("lock_style_size")
        val BACKGROUND_COLLECTOR_AUTO_MODE = stringPreferencesKey("background_collector_auto_mode")
        val BACKGROUND_COLLECTOR_LAST_ENABLED = booleanPreferencesKey("background_collector_last_enabled")
        val EMBED_METADATA_ON_SAVE = booleanPreferencesKey("embed_metadata_on_save")
        val SHARE_METADATA_PREFERENCE = stringPreferencesKey("share_metadata_preference")
        val GALLERY_DELETE_IMAGE_PREFERENCE = stringPreferencesKey("gallery_delete_image_preference")
        val CONFIRM_DELETE_GALLERY_ERROR = booleanPreferencesKey("confirm_delete_gallery_error")
        val CIVITAI_LINK_PREFERENCE = stringPreferencesKey("civitai_link_preference")
        val PUBLIC_WORKERS_USER_ID = longPreferencesKey("public_workers_user_id")
        val PUBLIC_WORKERS_ENABLED = booleanPreferencesKey("public_workers_enabled")
        // Stored strictly in cloud-backup-excluded credentialsDataStore (write-only; never in AppSettings)
        val USER_SHARED_KEY = stringPreferencesKey("user_shared_key")
        // Device-bound non-secret shared-key preferences & metadata cache
        val SHARED_KEY_ENABLED = booleanPreferencesKey("shared_key_enabled")
        val SHARED_KEY_AUTO_OVERFLOW = booleanPreferencesKey("shared_key_auto_overflow")
        val SHARED_KEY_METADATA_JSON = stringPreferencesKey("shared_key_metadata_json")
        val SHARED_KEY_NOTICE_DISMISSED_KEY = stringPreferencesKey("shared_key_notice_dismissed_key")
        val EMBEDDED_SHARED_KEY_STATES_JSON = stringPreferencesKey("embedded_shared_key_states_json")
    }

    private val sectionsJson = HordeJson.app

    private fun decodeStyleRepoNames(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { sectionsJson.decodeFromString<Map<String, String>>(raw) }
            .map { RepositoryNames.normalizeNames(it) }
            .getOrDefault(emptyMap())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val writeMutex = Mutex()

    private suspend fun editPrefs(transform: (MutablePreferences) -> Unit) {
        withContext(writeDispatcher) {
            writeMutex.withLock {
                context.dataStore.edit { transform(it) }
            }
        }
    }

    internal suspend fun seedLegacyCredentialsForTest(
        hordeApiKey: String?,
        civitaiApiKey: String?,
    ) {
        withContext(writeDispatcher) {
            writeMutex.withLock {
                context.credentialsDataStore.edit { creds ->
                    creds.remove(Keys.HORDE_API_KEY)
                    creds.remove(Keys.CIVITAI_API_KEY)
                }
                context.dataStore.edit { prefs ->
                    if (hordeApiKey != null) {
                        prefs[Keys.HORDE_API_KEY] = hordeApiKey
                    } else {
                        prefs.remove(Keys.HORDE_API_KEY)
                    }
                    if (civitaiApiKey != null) {
                        prefs[Keys.CIVITAI_API_KEY] = civitaiApiKey
                    } else {
                        prefs.remove(Keys.CIVITAI_API_KEY)
                    }
                }
            }
        }
    }

    /**
     * Move any API keys still stored in the legacy [dataStore] (`hordeslop_studio_prefs`) into
     * the cloud-backup-excluded [credentialsDataStore], then scrub them from [dataStore].
     */
    private suspend fun migrateLegacyCredentialsIfNeeded() {
        withContext(writeDispatcher + NonCancellable) {
            writeMutex.withLock {
                val currentPrefs = context.dataStore.data.first()
                val legacyHorde = currentPrefs[Keys.HORDE_API_KEY]
                val legacyCivitai = currentPrefs[Keys.CIVITAI_API_KEY]
                if (legacyHorde != null || legacyCivitai != null) {
                    context.credentialsDataStore.edit { creds ->
                        if (legacyHorde != null && !creds.contains(Keys.HORDE_API_KEY)) {
                            creds[Keys.HORDE_API_KEY] = legacyHorde
                        }
                        if (legacyCivitai != null && !creds.contains(Keys.CIVITAI_API_KEY)) {
                            creds[Keys.CIVITAI_API_KEY] = legacyCivitai
                        }
                    }
                    context.dataStore.edit { prefs ->
                        prefs.remove(Keys.HORDE_API_KEY)
                        prefs.remove(Keys.CIVITAI_API_KEY)
                    }
                }
            }
        }
    }

    val settings: Flow<AppSettings> = combine(
        context.dataStore.data,
        context.credentialsDataStore.data,
    ) { prefs, credPrefs ->
        if (prefs.contains(Keys.HORDE_API_KEY) || prefs.contains(Keys.CIVITAI_API_KEY)) {
            migrateLegacyCredentialsIfNeeded()
        }
        val storedListDisplayMode = prefs[Keys.LIST_DISPLAY_MODE]?.let { ListDisplayMode.fromKey(it) }
        val galleryPagedMode = prefs[Keys.GALLERY_PAGED_MODE] ?: (storedListDisplayMode == ListDisplayMode.PAGED)
        val workersPagedMode = prefs[Keys.WORKERS_PAGED_MODE] ?: (storedListDisplayMode == ListDisplayMode.PAGED)
        val resolvedListDisplayMode = storedListDisplayMode ?: if (galleryPagedMode) {
            ListDisplayMode.PAGED
        } else {
            ListDisplayMode.SCROLL
        }
        val parsedRepos = SettingsPolicy.parseStylesRepoUrls(prefs[Keys.STYLES_REPO_URLS])
        val persistCollapsedSections = prefs[Keys.PERSIST_COLLAPSED_SECTIONS] ?: true
        val legacyAdvancedCollapsed = prefs[Keys.ADVANCED_COLLAPSED] ?: true
        val rawSectionsJson = prefs[Keys.COLLAPSED_SECTIONS_JSON]
        val parsedSections = if (!persistCollapsedSections) {
            CollapsibleSectionsState()
        } else if (rawSectionsJson != null) {
            runCatching { sectionsJson.decodeFromString<CollapsibleSectionsState>(rawSectionsJson) }
                .getOrElse { CollapsibleSectionsState(studioAdvancedCollapsed = legacyAdvancedCollapsed) }
        } else {
            CollapsibleSectionsState(studioAdvancedCollapsed = legacyAdvancedCollapsed)
        }
        AppSettings(
            hordeApiKey = (credPrefs[Keys.HORDE_API_KEY] ?: prefs[Keys.HORDE_API_KEY])
                ?.ifBlank { HordeConstants.ANONYMOUS_KEY }
                ?: HordeConstants.ANONYMOUS_KEY,
            civitaiApiKey = credPrefs[Keys.CIVITAI_API_KEY] ?: prefs[Keys.CIVITAI_API_KEY] ?: "",
            apiBaseUrl = HordeConstants.normalizeBaseUrl(
                prefs[Keys.API_BASE_URL] ?: HordeConstants.DEFAULT_API_BASE_URL,
            ),
            navLayout = NavLayoutMode.fromKey(prefs[Keys.NAV_LAYOUT]),
            navDestinations = NavigationBarPolicy.normalizeKeys(
                prefs[Keys.NAV_DESTINATIONS]?.split(",")?.filter { it.isNotBlank() },
            ),
            navItemStyle = NavItemStyle.fromKey(prefs[Keys.NAV_ITEM_STYLE]),
            promptExpandMode = PromptExpandMode.fromKey(prefs[Keys.PROMPT_EXPAND_MODE]),
            promptExpandTipShown = prefs[Keys.PROMPT_EXPAND_TIP_SHOWN] ?: false,
            generateButtonPlacement = GenerateButtonPlacement.fromKey(prefs[Keys.GENERATE_BUTTON_PLACEMENT]),
            showModelPreviews = prefs[Keys.SHOW_MODEL_PREVIEWS] ?: true,
            pinNonSdModels = prefs[Keys.PIN_NON_SD_MODELS] ?: false,
            skipGalleryModalToFullscreen = prefs[Keys.SKIP_GALLERY_TO_FULLSCREEN] ?: false,
            autoClearCompletedQueue = prefs[Keys.AUTO_CLEAR_COMPLETED_QUEUE] ?: false,
            useSeparateActivities = prefs[Keys.USE_SEPARATE_ACTIVITIES] ?: false,
            showRawRequestReview = prefs[Keys.SHOW_RAW_REQUEST_REVIEW] ?: false,
            stylesRepoUrls = parsedRepos,
            stylesRepoNames = decodeStyleRepoNames(prefs[Keys.STYLES_REPO_NAMES_JSON]),
            launcherIcon = LauncherIconChoice.fromKey(prefs[Keys.LAUNCHER_ICON]),
            storageMode = StorageMode.fromKey(prefs[Keys.STORAGE_MODE]),
            safTreeUri = prefs[Keys.SAF_TREE_URI],
            safFolderLabel = prefs[Keys.SAF_FOLDER_LABEL] ?: "Downloads/HordeSlop Studio",
            keepImagesInInternalStorage = prefs[Keys.KEEP_IMAGES_INTERNAL] ?: false,
            appStorageVolumePath = prefs[Keys.APP_STORAGE_VOLUME_PATH]?.trim()?.takeIf { it.isNotEmpty() },
            appStorageVolumeLabel = prefs[Keys.APP_STORAGE_VOLUME_LABEL]?.trim()?.takeIf { it.isNotEmpty() },
            preventMediaIndexing = prefs[Keys.PREVENT_MEDIA_INDEXING] ?: false,
            persistCollapsedSections = persistCollapsedSections,
            collapsibleSections = parsedSections,
            stylesPickerFilter = prefs[Keys.STYLES_PICKER_FILTER_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<StylesPickerFilterState>(raw) }.getOrNull()
            } ?: StylesPickerFilterState(),
            modelsPickerFilter = prefs[Keys.MODELS_PICKER_FILTER_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<ModelsPickerFilterState>(raw) }.getOrNull()
            } ?: ModelsPickerFilterState(),
            galleryFilter = prefs[Keys.GALLERY_FILTER_JSON]?.let { raw ->
                GalleryFilterPreferences.decodeSafe(raw, sectionsJson)
            } ?: GalleryFilterPreferences(),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            aiNoticeDismissed = prefs[Keys.AI_NOTICE_DISMISSED] ?: false,
            notificationPromptShown = prefs[Keys.NOTIFICATION_PROMPT_SHOWN] ?: false,
            dismissedNewsItemId = prefs[Keys.DISMISSED_NEWS_ITEM_ID] ?: "",
            newsNotificationsEnabled = prefs[Keys.NEWS_NOTIFICATIONS_ENABLED] ?: false,
            lastNotifiedNewsItemId = prefs[Keys.LAST_NOTIFIED_NEWS_ITEM_ID] ?: "",
            globalRateLimitSeconds = SettingsPolicy.clampRateLimit(prefs[Keys.GLOBAL_RATE_LIMIT_SECONDS] ?: SettingsPolicy.DEFAULT_RATE_LIMIT_SECONDS),
            maxConcurrentRequests = ConcurrentRequestPolicy.clampLimit(
                prefs[Keys.MAX_CONCURRENT_REQUESTS] ?: ConcurrentRequestPolicy.DEFAULT_LIMIT,
            ),
            galleryColumns = SettingsPolicy.clampGalleryColumns(prefs[Keys.GALLERY_COLUMNS] ?: SettingsPolicy.DEFAULT_GALLERY_COLUMNS),
            showGalleryPromptOverlay = prefs[Keys.SHOW_GALLERY_PROMPT_OVERLAY] ?: true,
            listDisplayMode = resolvedListDisplayMode,
            modelSelectionDispatchMode = ModelSelectionDispatchMode.fromKey(prefs[Keys.MODEL_SELECTION_DISPATCH_MODE]),
            modelPresets = prefs[Keys.USER_MODEL_PRESETS_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<Map<String, UserModelPreset>>(raw) }.getOrNull()
            }.orEmpty(),
            categoryPresets = prefs[Keys.CATEGORY_PRESETS_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<Map<String, UserModelPreset>>(raw) }.getOrNull()
                    ?.mapNotNull { (k, v) -> ModelBaselineKind.entries.firstOrNull { it.name.equals(k, ignoreCase = true) }?.to(v) }
                    ?.toMap()
            }.orEmpty(),
            galleryPagedMode = galleryPagedMode,
            workersPagedMode = workersPagedMode,
            galleryNsfwDisplayMode = GalleryNsfwDisplayMode.fromKey(prefs[Keys.GALLERY_NSFW_DISPLAY_MODE]),
            civitaiPreviewNsfwDisplayMode = GalleryNsfwDisplayMode.fromKey(prefs[Keys.CIVITAI_PREVIEW_NSFW_DISPLAY_MODE]),
            lockStyleSize = prefs[Keys.LOCK_STYLE_SIZE] ?: false,
            backgroundCollectorAutoMode = BackgroundCollectorAutoMode.fromKey(
                prefs[Keys.BACKGROUND_COLLECTOR_AUTO_MODE],
            ),
            backgroundCollectorLastEnabled = prefs[Keys.BACKGROUND_COLLECTOR_LAST_ENABLED] ?: false,
            embedMetadataOnSave = prefs[Keys.EMBED_METADATA_ON_SAVE] ?: true,
            shareMetadataPreference = ShareMetadataPreference.fromKey(
                prefs[Keys.SHARE_METADATA_PREFERENCE],
            ),
            galleryDeleteImagePreference = GalleryDeleteImagePreference.fromKey(
                prefs[Keys.GALLERY_DELETE_IMAGE_PREFERENCE],
            ),
            confirmDeleteGalleryError = prefs[Keys.CONFIRM_DELETE_GALLERY_ERROR] ?: true,
            civitaiLinkPreference = CivitaiLinkOpenPreference.fromKey(
                prefs[Keys.CIVITAI_LINK_PREFERENCE],
            ),
            publicWorkersUserId = prefs[Keys.PUBLIC_WORKERS_USER_ID] ?: 0L,
            publicWorkersEnabled = prefs[Keys.PUBLIC_WORKERS_ENABLED] ?: false,
            sharedKeyEnabled = prefs[Keys.SHARED_KEY_ENABLED] ?: true,
            sharedKeyAutoOverflow = prefs[Keys.SHARED_KEY_AUTO_OVERFLOW] ?: false,
            sharedKeyMetadataJson = prefs[Keys.SHARED_KEY_METADATA_JSON] ?: "",
            sharedKeyNoticeDismissedKey = prefs[Keys.SHARED_KEY_NOTICE_DISMISSED_KEY] ?: "",
        )
    }

    suspend fun setHordeApiKey(key: String) {
        val clean = key.trim().ifEmpty { HordeConstants.ANONYMOUS_KEY }
        withContext(writeDispatcher) {
            writeMutex.withLock {
                val currentPrefs = context.dataStore.data.first()
                val currentCreds = context.credentialsDataStore.data.first()
                val previous = currentCreds[Keys.HORDE_API_KEY]
                    ?: currentPrefs[Keys.HORDE_API_KEY]
                    ?: HordeConstants.ANONYMOUS_KEY
                context.credentialsDataStore.edit { creds ->
                    creds[Keys.HORDE_API_KEY] = clean
                }
                if (currentPrefs.contains(Keys.HORDE_API_KEY) || previous != clean) {
                    context.dataStore.edit { prefs ->
                        prefs.remove(Keys.HORDE_API_KEY)
                        if (previous != clean) {
                            prefs.remove(Keys.PUBLIC_WORKERS_USER_ID)
                            prefs.remove(Keys.PUBLIC_WORKERS_ENABLED)
                        }
                    }
                }
            }
        }
    }

    suspend fun setPublicWorkersStatus(userId: Long, enabled: Boolean) {
        if (userId <= 0L) return
        editPrefs { prefs ->
            prefs[Keys.PUBLIC_WORKERS_USER_ID] = userId
            prefs[Keys.PUBLIC_WORKERS_ENABLED] = enabled
        }
    }

    suspend fun setCivitaiApiKey(key: String) {
        val clean = key.trim()
        withContext(writeDispatcher) {
            writeMutex.withLock {
                context.credentialsDataStore.edit { creds ->
                    creds[Keys.CIVITAI_API_KEY] = clean
                }
                if (context.dataStore.data.first().contains(Keys.CIVITAI_API_KEY)) {
                    context.dataStore.edit { prefs ->
                        prefs.remove(Keys.CIVITAI_API_KEY)
                    }
                }
            }
        }
    }

    suspend fun setApiBaseUrl(url: String) {
        editPrefs { it[Keys.API_BASE_URL] = HordeConstants.normalizeBaseUrl(url) }
    }

    suspend fun setNavLayout(mode: NavLayoutMode) {
        editPrefs { it[Keys.NAV_LAYOUT] = mode.storageKey }
    }

    suspend fun setNavDestinations(destinations: List<ActivityDestination>) {
        val normalized = NavigationBarPolicy.normalizeDestinations(destinations)
        editPrefs { it[Keys.NAV_DESTINATIONS] = normalized.joinToString(",") { dest -> dest.routeKey } }
    }

    suspend fun setNavItemStyle(style: NavItemStyle) {
        editPrefs { it[Keys.NAV_ITEM_STYLE] = style.storageKey }
    }

    suspend fun setPromptExpandMode(mode: PromptExpandMode) {
        editPrefs { it[Keys.PROMPT_EXPAND_MODE] = mode.storageKey }
    }

    suspend fun setPromptExpandTipShown(shown: Boolean) {
        editPrefs { it[Keys.PROMPT_EXPAND_TIP_SHOWN] = shown }
    }

    suspend fun setGenerateButtonPlacement(placement: GenerateButtonPlacement) {
        editPrefs { it[Keys.GENERATE_BUTTON_PLACEMENT] = placement.storageKey }
    }

    suspend fun setShowModelPreviews(enabled: Boolean) {
        editPrefs { it[Keys.SHOW_MODEL_PREVIEWS] = enabled }
    }

    suspend fun setPinNonSdModels(enabled: Boolean) {
        editPrefs { it[Keys.PIN_NON_SD_MODELS] = enabled }
    }

    suspend fun setSkipGalleryModalToFullscreen(enabled: Boolean) {
        editPrefs { it[Keys.SKIP_GALLERY_TO_FULLSCREEN] = enabled }
    }

    suspend fun setAutoClearCompletedQueue(enabled: Boolean) {
        editPrefs { it[Keys.AUTO_CLEAR_COMPLETED_QUEUE] = enabled }
    }

    suspend fun setUseSeparateActivities(enabled: Boolean) {
        editPrefs { it[Keys.USE_SEPARATE_ACTIVITIES] = enabled }
    }

    suspend fun setShowRawRequestReview(enabled: Boolean) {
        editPrefs { it[Keys.SHOW_RAW_REQUEST_REVIEW] = enabled }
    }

    suspend fun setStylesRepoUrls(urls: List<String>) {
        val clean = SettingsPolicy.normalizeStylesRepoUrls(urls)
        editPrefs { prefs ->
            val keptNames = RepositoryNames.pruneNames(
                decodeStyleRepoNames(prefs[Keys.STYLES_REPO_NAMES_JSON]),
                clean,
            )
            prefs[Keys.STYLES_REPO_URLS] = clean.joinToString("\n")
            prefs[Keys.STYLES_REPO_NAMES_JSON] = sectionsJson.encodeToString(keptNames)
        }
    }

    suspend fun setStylesRepository(
        urls: List<String>,
        names: Map<String, String>,
        clearedUrls: Set<String> = emptySet(),
    ) {
        val cleanUrls = SettingsPolicy.normalizeStylesRepoUrls(urls)
        val clearedLower = clearedUrls
            .map(RepositoryNames::canonicalize)
            .filter { it.isNotEmpty() }
            .map { it.lowercase() }
            .toSet()
        editPrefs { prefs ->
            val aliases = decodeStyleRepoNames(prefs[Keys.STYLES_REPO_NAMES_JSON]).toMutableMap()
            if (clearedLower.isNotEmpty()) {
                aliases.keys.removeAll { it.lowercase() in clearedLower }
            }
            val incoming = RepositoryNames.normalizeNames(names)
            val incomingLower = incoming.keys.map { it.lowercase() }.toSet()
            aliases.keys.removeAll { it.lowercase() in incomingLower }
            aliases.putAll(incoming)
            val cleanNames = RepositoryNames.pruneNames(aliases, cleanUrls)
            prefs[Keys.STYLES_REPO_URLS] = cleanUrls.joinToString("\n")
            prefs[Keys.STYLES_REPO_NAMES_JSON] = sectionsJson.encodeToString(cleanNames)
        }
    }

    suspend fun resetStylesRepoUrls() {
        editPrefs {
            it.remove(Keys.STYLES_REPO_URLS)
            it.remove(Keys.STYLES_REPO_NAMES_JSON)
        }
    }

    suspend fun setLauncherIcon(icon: LauncherIconChoice) {
        editPrefs { it[Keys.LAUNCHER_ICON] = icon.storageKey }
    }

    suspend fun setStorageDownloads() {
        editPrefs {
            it[Keys.STORAGE_MODE] = StorageMode.DOWNLOADS.storageKey
            it[Keys.SAF_FOLDER_LABEL] = "Downloads/HordeSlop Studio"
            it[Keys.KEEP_IMAGES_INTERNAL] = false
        }
    }

    suspend fun setStorageSafTree(uriString: String, displayName: String) {
        editPrefs {
            it[Keys.STORAGE_MODE] = StorageMode.SAF.storageKey
            it[Keys.SAF_TREE_URI] = uriString
            it[Keys.SAF_FOLDER_LABEL] = displayName
            it[Keys.KEEP_IMAGES_INTERNAL] = false
        }
    }

    suspend fun setKeepImagesInInternalStorage(enabled: Boolean) {
        editPrefs { prefs ->
            prefs[Keys.KEEP_IMAGES_INTERNAL] = enabled
            if (enabled) {
                prefs.remove(Keys.APP_STORAGE_VOLUME_PATH)
                prefs.remove(Keys.APP_STORAGE_VOLUME_LABEL)
            }
        }
    }

    suspend fun setAppStorageLocation(
        volumePath: String?,
        volumeLabel: String?,
    ) {
        val cleanPath = volumePath?.trim()?.takeIf { it.isNotEmpty() }
        val cleanLabel = volumeLabel?.trim()?.takeIf { it.isNotEmpty() }
        editPrefs { prefs ->
            prefs[Keys.KEEP_IMAGES_INTERNAL] = true
            if (cleanPath != null) {
                prefs[Keys.APP_STORAGE_VOLUME_PATH] = cleanPath
                if (cleanLabel != null) {
                    prefs[Keys.APP_STORAGE_VOLUME_LABEL] = cleanLabel
                } else {
                    prefs.remove(Keys.APP_STORAGE_VOLUME_LABEL)
                }
            } else {
                prefs.remove(Keys.APP_STORAGE_VOLUME_PATH)
                prefs.remove(Keys.APP_STORAGE_VOLUME_LABEL)
            }
        }
    }

    suspend fun setPreventMediaIndexing(enabled: Boolean) {
        editPrefs { it[Keys.PREVENT_MEDIA_INDEXING] = enabled }
    }

    suspend fun setCollapsibleSections(state: CollapsibleSectionsState) {
        editPrefs { prefs ->
            if (prefs[Keys.PERSIST_COLLAPSED_SECTIONS] == false) return@editPrefs
            prefs[Keys.COLLAPSED_SECTIONS_JSON] = sectionsJson.encodeToString(state)
            prefs[Keys.ADVANCED_COLLAPSED] = state.studioAdvancedCollapsed
        }
    }

    suspend fun setPersistCollapsedSections(
        enabled: Boolean,
        currentInMemoryState: CollapsibleSectionsState = CollapsibleSectionsState(),
    ) {
        editPrefs { prefs ->
            prefs[Keys.PERSIST_COLLAPSED_SECTIONS] = enabled
            if (enabled) {
                prefs[Keys.COLLAPSED_SECTIONS_JSON] = sectionsJson.encodeToString(currentInMemoryState)
                prefs[Keys.ADVANCED_COLLAPSED] = currentInMemoryState.studioAdvancedCollapsed
            } else {
                prefs.remove(Keys.COLLAPSED_SECTIONS_JSON)
                prefs.remove(Keys.ADVANCED_COLLAPSED)
            }
        }
    }

    suspend fun setStylesPickerFilter(state: StylesPickerFilterState) {
        editPrefs { prefs ->
            prefs[Keys.STYLES_PICKER_FILTER_JSON] = sectionsJson.encodeToString(state)
        }
    }

    suspend fun setModelsPickerFilter(state: ModelsPickerFilterState) {
        editPrefs { prefs ->
            prefs[Keys.MODELS_PICKER_FILTER_JSON] = sectionsJson.encodeToString(state)
        }
    }

    suspend fun setGalleryFilter(state: GalleryFilterPreferences) {
        editPrefs { prefs ->
            prefs[Keys.GALLERY_FILTER_JSON] = sectionsJson.encodeToString(state)
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        editPrefs { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun completeOnboarding(key: String) {
        val clean = key.trim().ifEmpty { HordeConstants.ANONYMOUS_KEY }
        withContext(writeDispatcher) {
            writeMutex.withLock {
                val currentPrefs = context.dataStore.data.first()
                val currentCreds = context.credentialsDataStore.data.first()
                val previous = currentCreds[Keys.HORDE_API_KEY]
                    ?: currentPrefs[Keys.HORDE_API_KEY]
                    ?: HordeConstants.ANONYMOUS_KEY
                context.credentialsDataStore.edit { creds ->
                    creds[Keys.HORDE_API_KEY] = clean
                }
                context.dataStore.edit { prefs ->
                    prefs.remove(Keys.HORDE_API_KEY)
                    prefs[Keys.ONBOARDING_COMPLETED] = true
                    if (previous != clean) {
                        prefs.remove(Keys.PUBLIC_WORKERS_USER_ID)
                        prefs.remove(Keys.PUBLIC_WORKERS_ENABLED)
                    }
                }
            }
        }
    }

    suspend fun setAiNoticeDismissed(dismissed: Boolean) {
        editPrefs { it[Keys.AI_NOTICE_DISMISSED] = dismissed }
    }

    suspend fun setNotificationPromptShown(shown: Boolean) {
        editPrefs { it[Keys.NOTIFICATION_PROMPT_SHOWN] = shown }
    }

    suspend fun setDismissedNewsItemId(itemId: String) {
        editPrefs { it[Keys.DISMISSED_NEWS_ITEM_ID] = itemId.trim() }
    }

    suspend fun setNewsNotificationsEnabled(enabled: Boolean) {
        editPrefs { it[Keys.NEWS_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setLastNotifiedNewsItemId(itemId: String) {
        editPrefs { it[Keys.LAST_NOTIFIED_NEWS_ITEM_ID] = itemId.trim() }
    }

    suspend fun setShowGalleryPromptOverlay(enabled: Boolean) {
        editPrefs { it[Keys.SHOW_GALLERY_PROMPT_OVERLAY] = enabled }
    }

    suspend fun setGalleryColumns(columns: Int) {
        editPrefs { it[Keys.GALLERY_COLUMNS] = SettingsPolicy.clampGalleryColumns(columns) }
    }

    suspend fun setListDisplayMode(mode: ListDisplayMode) {
        editPrefs { prefs ->
            prefs[Keys.LIST_DISPLAY_MODE] = mode.storageKey
            val paged = mode.isPaged
            prefs[Keys.GALLERY_PAGED_MODE] = paged
            prefs[Keys.WORKERS_PAGED_MODE] = paged
        }
    }

    suspend fun setModelSelectionDispatchMode(mode: ModelSelectionDispatchMode) {
        editPrefs { it[Keys.MODEL_SELECTION_DISPATCH_MODE] = mode.storageKey }
    }

    suspend fun upsertModelPreset(modelName: String, preset: UserModelPreset) {
        val clean = modelName.trim()
        if (clean.isEmpty()) return
        editPrefs { prefs ->
            val current = prefs[Keys.USER_MODEL_PRESETS_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<Map<String, UserModelPreset>>(raw) }.getOrNull()
            }.orEmpty().toMutableMap()
            current[clean] = preset
            prefs[Keys.USER_MODEL_PRESETS_JSON] = sectionsJson.encodeToString(current)
        }
    }

    suspend fun deleteModelPreset(modelName: String) {
        val norm = modelName.trim().lowercase(java.util.Locale.ROOT)
        editPrefs { prefs ->
            val current = prefs[Keys.USER_MODEL_PRESETS_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<Map<String, UserModelPreset>>(raw) }.getOrNull()
            }.orEmpty().filterKeys { it.trim().lowercase(java.util.Locale.ROOT) != norm }
            prefs[Keys.USER_MODEL_PRESETS_JSON] = sectionsJson.encodeToString(current)
        }
    }

    suspend fun upsertCategoryPreset(kind: ModelBaselineKind, preset: UserModelPreset) {
        editPrefs { prefs ->
            val current = prefs[Keys.CATEGORY_PRESETS_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<Map<String, UserModelPreset>>(raw) }.getOrNull()
            }.orEmpty().toMutableMap()
            current[kind.name] = preset
            prefs[Keys.CATEGORY_PRESETS_JSON] = sectionsJson.encodeToString(current)
        }
    }

    suspend fun deleteCategoryPreset(kind: ModelBaselineKind) {
        editPrefs { prefs ->
            val current = prefs[Keys.CATEGORY_PRESETS_JSON]?.let { raw ->
                runCatching { sectionsJson.decodeFromString<Map<String, UserModelPreset>>(raw) }.getOrNull()
            }.orEmpty().filterKeys { !it.equals(kind.name, ignoreCase = true) }
            prefs[Keys.CATEGORY_PRESETS_JSON] = sectionsJson.encodeToString(current)
        }
    }

    suspend fun setGalleryPagedMode(enabled: Boolean) {
        editPrefs { it[Keys.GALLERY_PAGED_MODE] = enabled }
    }

    suspend fun setWorkersPagedMode(enabled: Boolean) {
        editPrefs { it[Keys.WORKERS_PAGED_MODE] = enabled }
    }

    suspend fun setCivitaiPreviewNsfwDisplayMode(mode: GalleryNsfwDisplayMode) {
        editPrefs { it[Keys.CIVITAI_PREVIEW_NSFW_DISPLAY_MODE] = mode.storageKey }
    }

    suspend fun setGalleryNsfwDisplayMode(mode: GalleryNsfwDisplayMode) {
        editPrefs { it[Keys.GALLERY_NSFW_DISPLAY_MODE] = mode.storageKey }
    }

    suspend fun setLockStyleSize(enabled: Boolean) {
        editPrefs { it[Keys.LOCK_STYLE_SIZE] = enabled }
    }

    suspend fun setGlobalRateLimitSeconds(seconds: Int) {
        editPrefs { it[Keys.GLOBAL_RATE_LIMIT_SECONDS] = SettingsPolicy.clampRateLimit(seconds) }
    }

    suspend fun setMaxConcurrentRequests(maxRequests: Int) {
        editPrefs {
            it[Keys.MAX_CONCURRENT_REQUESTS] = ConcurrentRequestPolicy.clampLimit(maxRequests)
        }
    }

    suspend fun setBackgroundCollectorAutoMode(mode: BackgroundCollectorAutoMode) {
        editPrefs { it[Keys.BACKGROUND_COLLECTOR_AUTO_MODE] = mode.storageKey }
    }

    suspend fun setBackgroundCollectorLastEnabled(enabled: Boolean) {
        editPrefs { it[Keys.BACKGROUND_COLLECTOR_LAST_ENABLED] = enabled }
    }

    suspend fun setEmbedMetadataOnSave(enabled: Boolean) {
        editPrefs { prefs ->
            val current = prefs[Keys.EMBED_METADATA_ON_SAVE] ?: true
            prefs[Keys.EMBED_METADATA_ON_SAVE] = enabled
            if (current != enabled) {
                prefs.remove(Keys.SHARE_METADATA_PREFERENCE)
            }
        }
    }

    suspend fun setShareMetadataPreference(preference: ShareMetadataPreference) {
        editPrefs { prefs ->
            if (preference == ShareMetadataPreference.ASK) {
                prefs.remove(Keys.SHARE_METADATA_PREFERENCE)
            } else {
                prefs[Keys.SHARE_METADATA_PREFERENCE] = preference.storageKey
            }
        }
    }

    suspend fun setGalleryDeleteImagePreference(preference: GalleryDeleteImagePreference) {
        editPrefs { prefs ->
            if (preference == GalleryDeleteImagePreference.ASK) {
                prefs.remove(Keys.GALLERY_DELETE_IMAGE_PREFERENCE)
            } else {
                prefs[Keys.GALLERY_DELETE_IMAGE_PREFERENCE] = preference.storageKey
            }
        }
    }

    suspend fun setConfirmDeleteGalleryError(enabled: Boolean) {
        editPrefs { prefs ->
            prefs[Keys.CONFIRM_DELETE_GALLERY_ERROR] = enabled
        }
    }

    suspend fun setCivitaiLinkPreference(preference: CivitaiLinkOpenPreference) {
        editPrefs { prefs ->
            prefs[Keys.CIVITAI_LINK_PREFERENCE] = preference.storageKey
        }
    }

    suspend fun getUserSharedKey(): String? = withContext(writeDispatcher) {
        context.credentialsDataStore.data.first()[Keys.USER_SHARED_KEY]?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun setUserSharedKey(key: String) {
        val clean = key.trim()
        withContext(writeDispatcher) {
            writeMutex.withLock {
                context.credentialsDataStore.edit { creds ->
                    if (clean.isEmpty()) {
                        creds.remove(Keys.USER_SHARED_KEY)
                    } else {
                        creds[Keys.USER_SHARED_KEY] = clean
                    }
                }
            }
        }
    }

    suspend fun clearUserSharedKey() {
        setUserSharedKey("")
    }

    suspend fun setSharedKeyEnabled(enabled: Boolean) {
        editPrefs { prefs -> prefs[Keys.SHARED_KEY_ENABLED] = enabled }
    }

    suspend fun setSharedKeyAutoOverflow(enabled: Boolean) {
        editPrefs { prefs -> prefs[Keys.SHARED_KEY_AUTO_OVERFLOW] = enabled }
    }

    suspend fun setSharedKeyMetadataJson(metadataJson: String) {
        editPrefs { prefs ->
            if (metadataJson.isBlank()) {
                prefs.remove(Keys.SHARED_KEY_METADATA_JSON)
            } else {
                prefs[Keys.SHARED_KEY_METADATA_JSON] = metadataJson
            }
        }
    }

    suspend fun getEmbeddedSharedKeyStatesJson(): String = withContext(writeDispatcher) {
        context.dataStore.data.first()[Keys.EMBEDDED_SHARED_KEY_STATES_JSON] ?: ""
    }

    suspend fun setEmbeddedSharedKeyStatesJson(statesJson: String) {
        editPrefs { prefs ->
            if (statesJson.isBlank()) {
                prefs.remove(Keys.EMBEDDED_SHARED_KEY_STATES_JSON)
            } else {
                prefs[Keys.EMBEDDED_SHARED_KEY_STATES_JSON] = statesJson
            }
        }
    }

    suspend fun setSharedKeyNoticeDismissedKey(key: String) {
        editPrefs { prefs ->
            if (key.isBlank()) {
                prefs.remove(Keys.SHARED_KEY_NOTICE_DISMISSED_KEY)
            } else {
                prefs[Keys.SHARED_KEY_NOTICE_DISMISSED_KEY] = key
            }
        }
    }

    /**
     * Apply all portable settings from [merged] in a single DataStore edit, keeping the write
     * atomic. Device-bound fields (SAF URI, storage mode, launcher icon, onboarding flags) are
     * not touched; API keys are only restored when [restoreHordeApiKey] or [restoreCivitaiApiKey]
     * is explicitly enabled because the imported backup contained them.
     */
    suspend fun applyPortableSettings(
        merged: AppSettings,
        restoreHordeApiKey: Boolean = false,
        restoreCivitaiApiKey: Boolean = false,
    ) {
        withContext(writeDispatcher) {
            writeMutex.withLock {
                if (restoreHordeApiKey || restoreCivitaiApiKey) {
                    context.credentialsDataStore.edit { creds ->
                        if (restoreHordeApiKey) {
                            creds[Keys.HORDE_API_KEY] =
                                merged.hordeApiKey.trim().ifEmpty { HordeConstants.ANONYMOUS_KEY }
                        }
                        if (restoreCivitaiApiKey) {
                            creds[Keys.CIVITAI_API_KEY] = merged.civitaiApiKey.trim()
                        }
                    }
                }
                context.dataStore.edit { prefs ->
                    prefs.remove(Keys.HORDE_API_KEY)
                    prefs.remove(Keys.CIVITAI_API_KEY)
                    if (restoreHordeApiKey) {
                        prefs.remove(Keys.PUBLIC_WORKERS_USER_ID)
                        prefs.remove(Keys.PUBLIC_WORKERS_ENABLED)
                    }
                    prefs[Keys.API_BASE_URL] = HordeConstants.normalizeBaseUrl(merged.apiBaseUrl)
                    prefs[Keys.NAV_LAYOUT] = merged.navLayout.storageKey
                    prefs[Keys.NAV_DESTINATIONS] = NavigationBarPolicy.normalizeDestinations(merged.navDestinations)
                        .joinToString(",") { dest -> dest.routeKey }
                    prefs[Keys.NAV_ITEM_STYLE] = merged.navItemStyle.storageKey
                    prefs[Keys.PROMPT_EXPAND_MODE] = merged.promptExpandMode.storageKey
                    prefs[Keys.PROMPT_EXPAND_TIP_SHOWN] = merged.promptExpandTipShown
                    prefs[Keys.GENERATE_BUTTON_PLACEMENT] = merged.generateButtonPlacement.storageKey
                    prefs[Keys.SHOW_MODEL_PREVIEWS] = merged.showModelPreviews
                    prefs[Keys.PIN_NON_SD_MODELS] = merged.pinNonSdModels
                    prefs[Keys.SKIP_GALLERY_TO_FULLSCREEN] = merged.skipGalleryModalToFullscreen
                    prefs[Keys.AUTO_CLEAR_COMPLETED_QUEUE] = merged.autoClearCompletedQueue
                    prefs[Keys.SHOW_RAW_REQUEST_REVIEW] = merged.showRawRequestReview
                    val normalizedRepos = SettingsPolicy.normalizeStylesRepoUrls(merged.stylesRepoUrls)
                    prefs[Keys.STYLES_REPO_URLS] = normalizedRepos.joinToString("\n")
                    prefs[Keys.STYLES_REPO_NAMES_JSON] = sectionsJson.encodeToString(
                        RepositoryNames.pruneNames(merged.stylesRepoNames, normalizedRepos),
                    )
                    prefs[Keys.PREVENT_MEDIA_INDEXING] = merged.preventMediaIndexing
                    prefs[Keys.PERSIST_COLLAPSED_SECTIONS] = merged.persistCollapsedSections
                    if (!merged.persistCollapsedSections) {
                        prefs.remove(Keys.COLLAPSED_SECTIONS_JSON)
                        prefs.remove(Keys.ADVANCED_COLLAPSED)
                    }
                    prefs[Keys.GLOBAL_RATE_LIMIT_SECONDS] = SettingsPolicy.clampRateLimit(merged.globalRateLimitSeconds)
                    prefs[Keys.MAX_CONCURRENT_REQUESTS] = ConcurrentRequestPolicy.clampLimit(merged.maxConcurrentRequests)
                    prefs[Keys.GALLERY_COLUMNS] = SettingsPolicy.clampGalleryColumns(merged.galleryColumns)
                    prefs[Keys.SHOW_GALLERY_PROMPT_OVERLAY] = merged.showGalleryPromptOverlay
                    prefs[Keys.LIST_DISPLAY_MODE] = merged.listDisplayMode.storageKey
                    prefs[Keys.MODEL_SELECTION_DISPATCH_MODE] = merged.modelSelectionDispatchMode.storageKey
                    prefs[Keys.USER_MODEL_PRESETS_JSON] = sectionsJson.encodeToString(merged.modelPresets)
                    prefs[Keys.CATEGORY_PRESETS_JSON] = sectionsJson.encodeToString(merged.categoryPresets.mapKeys { it.key.name })
                    prefs[Keys.GALLERY_PAGED_MODE] = merged.galleryPagedMode
                    prefs[Keys.WORKERS_PAGED_MODE] = merged.workersPagedMode
                    prefs[Keys.GALLERY_NSFW_DISPLAY_MODE] = merged.galleryNsfwDisplayMode.storageKey
                    prefs[Keys.CIVITAI_PREVIEW_NSFW_DISPLAY_MODE] = merged.civitaiPreviewNsfwDisplayMode.storageKey
                    prefs[Keys.LOCK_STYLE_SIZE] = merged.lockStyleSize
                    prefs[Keys.BACKGROUND_COLLECTOR_AUTO_MODE] = merged.backgroundCollectorAutoMode.storageKey
                    prefs[Keys.EMBED_METADATA_ON_SAVE] = merged.embedMetadataOnSave
                    prefs[Keys.SHARE_METADATA_PREFERENCE] = merged.shareMetadataPreference.storageKey
                    prefs[Keys.GALLERY_DELETE_IMAGE_PREFERENCE] = merged.galleryDeleteImagePreference.storageKey
                    prefs[Keys.CONFIRM_DELETE_GALLERY_ERROR] = merged.confirmDeleteGalleryError
                    prefs[Keys.CIVITAI_LINK_PREFERENCE] = merged.civitaiLinkPreference.storageKey
                    prefs[Keys.NEWS_NOTIFICATIONS_ENABLED] = merged.newsNotificationsEnabled
                }
            }
        }
    }

    /**
     * Atomically reset user-configurable preferences to their canonical defaults in a single
     * DataStore edit under [writeMutex], removing legacy `advanced_collapsed` as well.
     *
     * Always preserved:
     * - Credentials DataStore (`horde_api_key`, `civitai_api_key`, `user_shared_key`)
     * - Coupled account/shared-key metadata (`public_workers_*`, `shared_key_metadata_json`,
     *   `shared_key_notice_dismissed_key`, `embedded_shared_key_states_json`)
     * - One-time onboarding/prompt/dedup flags (`onboarding_completed`, `notification_prompt_shown`,
     *   `ai_notice_dismissed`, `dismissed_news_item_id`, `last_notified_news_item_id`)
     *
     * Optional device-bound resets are gated behind [includeLauncherIcon] and [includeStorage].
     */
    suspend fun resetToDefaults(
        includeLauncherIcon: Boolean = false,
        includeStorage: Boolean = false,
    ) {
        withContext(writeDispatcher) {
            writeMutex.withLock {
                context.dataStore.edit { prefs ->
                    prefs.remove(Keys.API_BASE_URL)
                    prefs.remove(Keys.NAV_LAYOUT)
                    prefs.remove(Keys.NAV_DESTINATIONS)
                    prefs.remove(Keys.NAV_ITEM_STYLE)
                    prefs.remove(Keys.PROMPT_EXPAND_MODE)
                    prefs.remove(Keys.PROMPT_EXPAND_TIP_SHOWN)
                    prefs.remove(Keys.GENERATE_BUTTON_PLACEMENT)
                    prefs.remove(Keys.SHOW_MODEL_PREVIEWS)
                    prefs.remove(Keys.PIN_NON_SD_MODELS)
                    prefs.remove(Keys.SKIP_GALLERY_TO_FULLSCREEN)
                    prefs.remove(Keys.AUTO_CLEAR_COMPLETED_QUEUE)
                    prefs.remove(Keys.USE_SEPARATE_ACTIVITIES)
                    prefs.remove(Keys.SHOW_RAW_REQUEST_REVIEW)
                    prefs.remove(Keys.STYLES_REPO_URLS)
                    prefs.remove(Keys.STYLES_REPO_NAMES_JSON)
                    prefs.remove(Keys.PREVENT_MEDIA_INDEXING)
                    prefs.remove(Keys.ADVANCED_COLLAPSED)
                    prefs.remove(Keys.PERSIST_COLLAPSED_SECTIONS)
                    prefs.remove(Keys.COLLAPSED_SECTIONS_JSON)
                    prefs.remove(Keys.STYLES_PICKER_FILTER_JSON)
                    prefs.remove(Keys.MODELS_PICKER_FILTER_JSON)
                    prefs.remove(Keys.GALLERY_FILTER_JSON)
                    prefs.remove(Keys.NEWS_NOTIFICATIONS_ENABLED)
                    prefs.remove(Keys.GLOBAL_RATE_LIMIT_SECONDS)
                    prefs.remove(Keys.MAX_CONCURRENT_REQUESTS)
                    prefs.remove(Keys.GALLERY_COLUMNS)
                    prefs.remove(Keys.SHOW_GALLERY_PROMPT_OVERLAY)
                    prefs.remove(Keys.LIST_DISPLAY_MODE)
                    prefs.remove(Keys.MODEL_SELECTION_DISPATCH_MODE)
                    prefs.remove(Keys.USER_MODEL_PRESETS_JSON)
                    prefs.remove(Keys.CATEGORY_PRESETS_JSON)
                    prefs.remove(Keys.GALLERY_PAGED_MODE)
                    prefs.remove(Keys.WORKERS_PAGED_MODE)
                    prefs.remove(Keys.GALLERY_NSFW_DISPLAY_MODE)
                    prefs.remove(Keys.CIVITAI_PREVIEW_NSFW_DISPLAY_MODE)
                    prefs.remove(Keys.LOCK_STYLE_SIZE)
                    prefs.remove(Keys.BACKGROUND_COLLECTOR_AUTO_MODE)
                    prefs.remove(Keys.BACKGROUND_COLLECTOR_LAST_ENABLED)
                    prefs.remove(Keys.EMBED_METADATA_ON_SAVE)
                    prefs.remove(Keys.SHARE_METADATA_PREFERENCE)
                    prefs.remove(Keys.GALLERY_DELETE_IMAGE_PREFERENCE)
                    prefs.remove(Keys.CONFIRM_DELETE_GALLERY_ERROR)
                    prefs.remove(Keys.CIVITAI_LINK_PREFERENCE)
                    prefs.remove(Keys.SHARED_KEY_ENABLED)
                    prefs.remove(Keys.SHARED_KEY_AUTO_OVERFLOW)
                    if (includeLauncherIcon) {
                        prefs.remove(Keys.LAUNCHER_ICON)
                    }
                    if (includeStorage) {
                        prefs.remove(Keys.STORAGE_MODE)
                        prefs.remove(Keys.SAF_TREE_URI)
                        prefs.remove(Keys.SAF_FOLDER_LABEL)
                        prefs.remove(Keys.KEEP_IMAGES_INTERNAL)
                        prefs.remove(Keys.APP_STORAGE_VOLUME_PATH)
                        prefs.remove(Keys.APP_STORAGE_VOLUME_LABEL)
                    }
                }
            }
        }
    }
}
