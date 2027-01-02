package net.hordeslop.studio.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.domain.BackgroundCollectorAutoMode
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GenerateButtonPlacement
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.ListDisplayMode
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.SettingsSectionKey
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.PasswordApiKeyKeyboardOptions
import net.hordeslop.studio.ui.components.ResponsiveTwoColumnGrid
import net.hordeslop.studio.ui.components.SecretFieldTrailingActions
import net.hordeslop.studio.ui.components.passwordAutofill
import net.hordeslop.studio.ui.theme.HordeColors

internal object SettingsLayoutSpec {
    val WideLayoutBreakpoint = 600.dp
    val NarrowActionStackBreakpoint = 400.dp
    val MaxContentWidth = 960.dp

    val ScreenPadding = 16.dp
    val SectionGap = 12.dp
    val CardPadding = 14.dp
    val SectionContentGap = 12.dp
    val ControlGroupGap = 10.dp
    val SubCardPadding = 12.dp
    val FieldButtonGap = 8.dp
    val LabelControlGap = 6.dp
    val MinTouchTarget = 48.dp

    val SectionCardShape = RoundedCornerShape(16.dp)
    val SubCardShape = RoundedCornerShape(12.dp)
    val InputShape = RoundedCornerShape(10.dp)
}

object SettingsTestTags {
    const val STYLES_REPO_NAME_INPUT = "styles_repo_name_input"
    const val STYLES_REPO_URL_INPUT = "styles_repo_url_input"
    const val SECTION_AI_HORDE = "settings_section_ai_horde"
    const val SECTION_INTERFACE = "settings_section_interface"
    const val SECTION_CIVITAI = "settings_section_civitai"
    const val SECTION_STYLES_REPOS = "settings_section_styles_repos"
    const val SECTION_STORAGE = "settings_section_storage"
    const val SECTION_DATABASE = "settings_section_database"
    const val SECTION_NOTIFICATIONS = "settings_section_notifications"
    const val SECTION_LEGAL = "settings_section_legal"

    const val HEADER_AI_HORDE = "settings_header_ai_horde"
    const val HEADER_INTERFACE = "settings_header_interface"
    const val HEADER_CIVITAI = "settings_header_civitai"
    const val HEADER_STYLES_REPOS = "settings_header_styles_repos"
    const val HEADER_STORAGE = "settings_header_storage"
    const val HEADER_DATABASE = "settings_header_database"
    const val HEADER_NOTIFICATIONS = "settings_header_notifications"
    const val HEADER_LEGAL = "settings_header_legal"

    const val BODY_AI_HORDE = "settings_body_ai_horde"
    const val BODY_INTERFACE = "settings_body_interface"
    const val BODY_CIVITAI = "settings_body_civitai"
    const val BODY_STYLES_REPOS = "settings_body_styles_repos"
    const val BODY_STORAGE = "settings_body_storage"
    const val BODY_DATABASE = "settings_body_database"
    const val BODY_NOTIFICATIONS = "settings_body_notifications"
    const val BODY_LEGAL = "settings_body_legal"

    const val AI_NOTICE_CARD = "settings_ai_notice_card"
    const val AI_NOTICE_DISMISS_BUTTON = "settings_ai_notice_dismiss"

    const val HORDE_KEY_CARD = "horde_api_key_card"
    const val HORDE_SERVER_ADDRESS_TRIGGER = "horde_server_address_trigger"
    const val HORDE_SERVER_SECTION = "horde_server_inline_section"
    const val HORDE_SERVER_RESET_BUTTON = "horde_server_reset_button"
    const val HORDE_MAX_CONCURRENT_CARD = "horde_max_concurrent_card"
    const val HORDE_MAX_CONCURRENT_LABEL = "horde_max_concurrent_label"
    const val HORDE_MAX_CONCURRENT_VALUE = "horde_max_concurrent_value"
    const val HORDE_MAX_CONCURRENT_SLIDER = "horde_max_concurrent_slider"
    const val HORDE_MAX_CONCURRENT_INPUT = "horde_max_concurrent_input"
    const val OPEN_SUPPORTED_LINKS_ROW = "open_supported_links_row"
    const val HORDE_BACKGROUND_COLLECTOR_CARD = "horde_background_collector_card"

    const val APP_ICON_ROW = "app_icon_setting_row"
    const val INTERFACE_NAV_CARD = "interface_nav_card"
    const val INTERFACE_NAV_CUSTOMIZE_BUTTON = "interface_nav_customize_button"
    const val NAV_CUSTOMIZE_DIALOG = "nav_customize_dialog"
    const val NAV_CUSTOMIZE_RESET_BUTTON = "nav_customize_reset_button"
    const val NAV_CUSTOMIZE_DONE_BUTTON = "nav_customize_done_button"
    const val INTERFACE_LIST_DISPLAY_CARD = "interface_list_display_card"

    fun navDestinationToggle(dest: ActivityDestination): String = "nav_dest_toggle_${dest.routeKey}"
    fun navItemStyleChip(style: NavItemStyle): String = "nav_item_style_chip_${style.storageKey}"
    const val MODEL_SELECTION_DISPATCH_CARD = "model_selection_dispatch_card"
    const val MODEL_CATEGORY_PRESETS_ROW = "model_category_presets_row"
    const val MODEL_CATEGORY_PRESETS_DIALOG = "model_category_presets_dialog"

    fun categoryPresetSaveButton(kind: ModelBaselineKind): String = "category_preset_save_${kind.name}"
    fun categoryPresetResetButton(kind: ModelBaselineKind): String = "category_preset_reset_${kind.name}"
    fun modelPresetDeleteButton(modelName: String): String = "model_preset_delete_${modelName}"
    const val INTERFACE_GALLERY_NSFW_CARD = "interface_gallery_nsfw_card"
    const val INTERFACE_GALLERY_DELETE_CARD = "interface_gallery_delete_card"
    const val INTERFACE_SELECTORS_GRID = "interface_selectors_grid"
    const val INTERFACE_TOGGLES_GRID = "interface_controls_dual_grid"
    const val INTERFACE_PIN_NON_SD_TOGGLE = "interface_pin_non_sd_toggle"
    const val INTERFACE_CONFIRM_DELETE_ERROR_TOGGLE = "interface_confirm_delete_error_toggle"
    const val INTERFACE_PERSIST_SECTIONS_TOGGLE = "interface_persist_sections_toggle"

    fun listDisplayChip(mode: ListDisplayMode): String = "list_display_chip_${mode.storageKey}"
    fun modelSelectionChip(mode: ModelSelectionDispatchMode): String = "model_selection_chip_${mode.storageKey}"
    fun galleryNsfwChip(mode: GalleryNsfwDisplayMode): String = "gallery_nsfw_chip_${mode.storageKey}"
    fun galleryDeleteChip(pref: GalleryDeleteImagePreference): String = "gallery_delete_chip_${pref.storageKey}"

    const val CIVITAI_KEY_CARD = "civitai_api_key_card"
    const val HORDE_KEY_INPUT = "horde_api_key_input"
    const val HORDE_KEY_PASTE_BUTTON = "horde_api_key_input_paste_button"
    const val HORDE_KEY_VISIBILITY_TOGGLE = "horde_api_key_input_visibility_toggle"
    const val SHARED_KEY_BUTTON = "settings_shared_key_button"
    const val API_KEY_SHARED_KEY_BUTTON = "settings_api_key_shared_key_button"
    const val SHARED_KEY_DIALOG = "settings_shared_key_dialog"
    const val SHARED_KEY_INPUT = "settings_shared_key_input"
    const val SHARED_KEY_INPUT_PASTE_BUTTON = "settings_shared_key_input_paste_button"
    const val SHARED_KEY_SAVE_BUTTON = "settings_shared_key_save_button"
    const val SHARED_KEY_CLEAR_BUTTON = "settings_shared_key_clear_button"
    const val SHARED_KEY_ENABLED_TOGGLE = "settings_shared_key_enabled_toggle"
    const val SHARED_KEY_AUTO_OVERFLOW_TOGGLE = "settings_shared_key_auto_overflow_toggle"
    const val SHARED_KEY_USE_EMBEDDED_BUTTON = "settings_shared_key_use_embedded_button"
    const val CIVITAI_KEY_INPUT = "civitai_api_key_input"
    const val CIVITAI_KEY_PASTE_BUTTON = "civitai_api_key_input_paste_button"
    const val CIVITAI_KEY_VISIBILITY_TOGGLE = "civitai_api_key_input_visibility_toggle"
    const val SAVE_CIVITAI_KEY_BUTTON = "save_civitai_api_key_button"
    const val CIVITAI_LINK_PREF_CARD = "civitai_link_pref_card"

    const val STYLES_ADD_BUTTON = "styles_repos_add_button"
    const val STYLES_RESET_BUTTON = "styles_repos_reset_button"
    const val CLEAR_STYLES_CACHE_BUTTON = "clear_styles_cache_button"
    fun stylesRepoRow(index: Int): String = "styles_repo_row_$index"
    fun stylesRepoMoveUp(index: Int): String = "styles_repo_move_up_$index"
    fun stylesRepoMoveDown(index: Int): String = "styles_repo_move_down_$index"
    fun stylesRepoEdit(index: Int): String = "styles_repo_edit_$index"
    fun stylesRepoRemove(index: Int): String = "styles_repo_remove_$index"

    const val STORAGE_PICKER_CARD = "storage_picker_card"
    const val STORAGE_DOWNLOADS_BUTTON = "storage_downloads_button"
    const val STORAGE_INTERNAL_BUTTON = "storage_internal_button"
    const val APP_STORAGE_DIALOG = "app_storage_dialog"
    const val APP_STORAGE_WARNING_CARD = "app_storage_warning_card"
    const val APP_STORAGE_VOLUME_SELECTOR = "app_storage_volume_selector"
    const val APP_STORAGE_VOLUME_INTERNAL = "app_storage_volume_internal"
    const val APP_STORAGE_REMOVABLE_NOTICE = "app_storage_removable_notice"
    const val APP_STORAGE_FALLBACK_WARNING = "app_storage_fallback_warning"
    const val APP_STORAGE_CLOUD_TIP = "app_storage_cloud_tip"
    const val APP_STORAGE_ROUND_SYNC_LINK = "app_storage_round_sync_link"
    const val APP_STORAGE_RSAF_LINK = "app_storage_rsaf_link"
    const val APP_STORAGE_CANCEL_BUTTON = "app_storage_cancel_button"
    const val APP_STORAGE_CONFIRM_BUTTON = "app_storage_confirm_button"

    fun appStorageRemovableVolumeOption(index: Int): String = "app_storage_volume_removable_$index"
    const val STORAGE_HIDE_MEDIA_TOGGLE = "storage_hide_media_toggle"
    const val STORAGE_MOVE_EXTERNAL_BUTTON = "storage_move_external_button"
    const val STORAGE_RESOLVE_MISSING_BUTTON = "storage_resolve_missing_button"
    const val STORAGE_RELINK_PERMISSION_NOTE = "storage_relink_permission_note"
    const val STORAGE_EMBED_METADATA_TOGGLE = "storage_embed_metadata_toggle"
    const val STORAGE_SHARE_METADATA_CARD = "storage_share_metadata_card"

    const val DB_EXPORT_BUTTON = "database_export_button"
    const val DB_IMPORT_BUTTON = "database_import_button"
    const val DB_EXPORT_DIALOG = "database_export_dialog"
    const val DB_EXPORT_WARNING_BANNER = "database_export_warning_banner"
    const val DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX = "database_export_include_api_keys_checkbox"
    const val DB_EXPORT_CONFIRM_BUTTON = "database_export_confirm_button"
    const val SETTINGS_RESET_DEFAULTS_BUTTON = "settings_reset_defaults_button"
    const val SETTINGS_RESET_DIALOG = "settings_reset_dialog"
    const val SETTINGS_RESET_LAUNCHER_ICON_CHECKBOX = "settings_reset_launcher_icon_checkbox"
    const val SETTINGS_RESET_STORAGE_CHECKBOX = "settings_reset_storage_checkbox"
    const val SETTINGS_RESET_CONFIRM_BUTTON = "settings_reset_confirm_button"
    const val SETTINGS_RESET_CANCEL_BUTTON = "settings_reset_cancel_button"

    const val NOTIFICATIONS_SYSTEM_PERMISSION_ROW = "notifications_system_permission_row"
    const val NOTIFICATIONS_GRID = "notifications_channels_grid"
    const val NOTIFICATIONS_NEWS_TOGGLE = "notifications_news_updates_toggle"
    const val NOTIFICATIONS_NEWS_STATUS = "notifications_news_updates_status"
    const val LEGAL_GRID = "legal_actions_grid"
    const val OPEN_OSS_LICENSES_ROW = "open_oss_licenses_row"
    const val OPEN_PRIVACY_LEGAL_ROW = "open_privacy_legal_row"
}

data class SettingsCallbacks(
    val clearToast: () -> Unit,
    val saveHordeApiKey: (String) -> Unit,
    val saveApiBaseUrl: (String) -> Unit,
    val saveUserSharedKey: (String, () -> Unit) -> Unit = { _, _ -> },
    val clearUserSharedKey: () -> Unit = {},
    val setSharedKeyEnabled: (Boolean) -> Unit = {},
    val setSharedKeyAutoOverflow: (Boolean) -> Unit = {},
    val refreshSharedKeyStatus: () -> Unit = {},
    val enableEmbeddedSharedKey: () -> Unit = {},
    val setGlobalRateLimitSeconds: (Int) -> Unit = {},
    val setMaxConcurrentRequests: (Int) -> Unit = {},
    val setBackgroundCollectorAutoMode: (BackgroundCollectorAutoMode) -> Unit = {},
    val setNavLayout: (NavLayoutMode) -> Unit,
    val setNavDestinations: (List<ActivityDestination>) -> Unit = {},
    val setNavItemStyle: (NavItemStyle) -> Unit = {},
    val setGenerateButtonPlacement: (GenerateButtonPlacement) -> Unit,
    val setGalleryColumns: (Int) -> Unit,
    val setShowModelPreviews: (Boolean) -> Unit,
    val setPinNonSdModels: (Boolean) -> Unit = {},
    val setSkipGalleryModalToFullscreen: (Boolean) -> Unit,
    val setShowGalleryPromptOverlay: (Boolean) -> Unit,
    val setListDisplayMode: (ListDisplayMode) -> Unit = {},
    val setModelSelectionDispatchMode: (ModelSelectionDispatchMode) -> Unit = {},
    val saveCategoryPreset: (ModelBaselineKind) -> Unit = {},
    val resetCategoryPreset: (ModelBaselineKind) -> Unit = {},
    val deleteModelPreset: (String) -> Unit = {},
    val setGalleryPagedMode: (Boolean) -> Unit,
    val setGalleryNsfwDisplayMode: (GalleryNsfwDisplayMode) -> Unit = {},
    val setAutoClearCompletedQueue: (Boolean) -> Unit,
    val setUseSeparateActivities: (Boolean) -> Unit,
    val setShowRawRequestReview: (Boolean) -> Unit,
    val setLockStyleSize: (Boolean) -> Unit = {},
    val setPersistCollapsedSections: (Boolean) -> Unit = {},
    val toggleSettingsSection: (SettingsSectionKey) -> Unit = {},
    val setLauncherIcon: (LauncherIconChoice) -> Unit,
    val saveCivitaiApiKey: (String) -> Unit,
    val setCivitaiLinkPreference: (CivitaiLinkOpenPreference) -> Unit = {},
    val saveStylesRepoUrls: (List<String>) -> Unit,
    val saveStylesRepository: (name: String, url: String, originalUrl: String?) -> Unit = { _, _, _ -> },
    val resetStylesRepoUrls: () -> Unit,
    val clearStylesCache: () -> Unit = {},
    val setStorageDownloads: () -> Unit,
    val setStorageSafTree: (String, String) -> Unit,
    val setKeepImagesInInternalStorage: (Boolean) -> Unit,
    val setAppStorageLocation: (String?, String?) -> Unit = { _, _ -> },
    val setPreventMediaIndexing: (Boolean) -> Unit,
    val setEmbedMetadataOnSave: (Boolean) -> Unit = {},
    val setShareMetadataPreference: (ShareMetadataPreference) -> Unit = {},
    val setGalleryDeleteImagePreference: (GalleryDeleteImagePreference) -> Unit = {},
    val setConfirmDeleteGalleryError: (Boolean) -> Unit = {},
    val moveAllInternalImagesToExternal: () -> Unit,
    val startImageRelink: (folderUri: Uri?, folderLabel: String?, filenamePrefix: String, importUntracked: Boolean) -> Unit = { _, _, _, _ -> },
    val cancelImageRelink: () -> Unit = {},
    val exportDatabase: (Uri, Boolean) -> Unit,
    val importDatabase: (Uri, Boolean) -> Unit,
    val setAiNoticeDismissed: (Boolean) -> Unit,
    val setNewsNotificationsEnabled: (Boolean) -> Unit = {},
    val resetSettingsToDefaults: (Boolean, Boolean) -> Unit = { _, _ -> },
    val showToast: (String) -> Unit = {},
    val openUserProfileByOwner: (String) -> Unit = {},
)

fun MainViewModel.toSettingsCallbacks(): SettingsCallbacks = SettingsCallbacks(
    clearToast = ::clearToast,
    showToast = ::showToast,
    openUserProfileByOwner = ::openUserProfileByOwner,
    saveHordeApiKey = ::saveHordeApiKey,
    saveApiBaseUrl = ::saveApiBaseUrl,
    saveUserSharedKey = ::saveUserSharedKey,
    clearUserSharedKey = ::clearUserSharedKey,
    setSharedKeyEnabled = ::setSharedKeyEnabled,
    setSharedKeyAutoOverflow = ::setSharedKeyAutoOverflow,
    refreshSharedKeyStatus = ::refreshSharedKeyStatus,
    enableEmbeddedSharedKey = ::optInEmbeddedSharedKey,
    setGlobalRateLimitSeconds = ::setGlobalRateLimitSeconds,
    setMaxConcurrentRequests = ::setMaxConcurrentRequests,
    setBackgroundCollectorAutoMode = ::setBackgroundCollectorAutoMode,
    setNavLayout = ::setNavLayout,
    setNavDestinations = ::setNavDestinations,
    setNavItemStyle = ::setNavItemStyle,
    setGenerateButtonPlacement = ::setGenerateButtonPlacement,
    setGalleryColumns = ::setGalleryColumns,
    setShowModelPreviews = ::setShowModelPreviews,
    setPinNonSdModels = ::setPinNonSdModels,
    setSkipGalleryModalToFullscreen = ::setSkipGalleryModalToFullscreen,
    setShowGalleryPromptOverlay = ::setShowGalleryPromptOverlay,
    setListDisplayMode = ::setListDisplayMode,
    setModelSelectionDispatchMode = ::setModelSelectionDispatchMode,
    saveCategoryPreset = ::saveCategoryPreset,
    resetCategoryPreset = ::resetCategoryPreset,
    deleteModelPreset = ::deleteModelPreset,
    setGalleryPagedMode = ::setGalleryPagedMode,
    setGalleryNsfwDisplayMode = ::setGalleryNsfwDisplayMode,
    setAutoClearCompletedQueue = ::setAutoClearCompletedQueue,
    setUseSeparateActivities = ::setUseSeparateActivities,
    setShowRawRequestReview = ::setShowRawRequestReview,
    setLockStyleSize = ::setLockStyleSize,
    setPersistCollapsedSections = ::setPersistCollapsedSections,
    toggleSettingsSection = ::toggleSettingsSection,
    setLauncherIcon = ::setLauncherIcon,
    saveCivitaiApiKey = ::saveCivitaiApiKey,
    setCivitaiLinkPreference = ::setCivitaiLinkPreference,
    saveStylesRepoUrls = ::saveStylesRepoUrls,
    saveStylesRepository = ::saveStylesRepository,
    resetStylesRepoUrls = ::resetStylesRepoUrls,
    clearStylesCache = ::clearStylesCache,
    setStorageDownloads = ::setStorageDownloads,
    setStorageSafTree = ::setStorageSafTree,
    setKeepImagesInInternalStorage = ::setKeepImagesInInternalStorage,
    setAppStorageLocation = ::setAppStorageLocation,
    setPreventMediaIndexing = ::setPreventMediaIndexing,
    setEmbedMetadataOnSave = ::setEmbedMetadataOnSave,
    setShareMetadataPreference = ::setShareMetadataPreference,
    setGalleryDeleteImagePreference = ::setGalleryDeleteImagePreference,
    setConfirmDeleteGalleryError = ::setConfirmDeleteGalleryError,
    moveAllInternalImagesToExternal = ::moveAllInternalImagesToExternal,
    startImageRelink = { folderUri, folderLabel, prefix, importUntracked ->
        startImageRelink(
            folderUri = folderUri,
            folderLabel = folderLabel,
            filenamePrefix = prefix,
            importUntracked = importUntracked,
            fromImport = false,
        )
    },
    cancelImageRelink = ::cancelImageRelink,
    exportDatabase = { uri, includeApiKeys -> exportDatabase(uri, includeApiKeys) },
    importDatabase = ::importDatabase,
    setAiNoticeDismissed = ::setAiNoticeDismissed,
    setNewsNotificationsEnabled = ::setNewsNotificationsEnabled,
    resetSettingsToDefaults = ::resetSettingsToDefaults,
)

@Composable
internal fun CollapsibleSettingsSectionCard(
    title: String,
    collapsed: Boolean,
    onToggle: () -> Unit,
    sectionTestTag: String,
    headerTestTag: String,
    bodyTestTag: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = HordeColors.CardSurface,
        shape = SettingsLayoutSpec.SectionCardShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, SettingsLayoutSpec.SectionCardShape)
            .testTag(sectionTestTag),
    ) {
        Column(
            modifier = Modifier.padding(SettingsLayoutSpec.CardPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.SectionContentGap),
        ) {
            CollapsiblePrefHeader(
                title = title,
                collapsed = collapsed,
                onToggle = onToggle,
                headerTestTag = headerTestTag,
                trailing = trailing,
            )
            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(150)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(bodyTestTag),
                    verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.ControlGroupGap),
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun CollapsiblePrefHeader(
    title: String,
    collapsed: Boolean,
    onToggle: () -> Unit,
    headerTestTag: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    HordeTooltipBox(tooltip = if (collapsed) "Expand $title" else "Collapse $title") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .testTag(headerTestTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                    contentDescription = if (collapsed) "Expand $title" else "Collapse $title",
                    tint = HordeColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}

@Composable
internal fun SettingsSubCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = HordeColors.SubCardSurface,
        shape = SettingsLayoutSpec.SubCardShape,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, SettingsLayoutSpec.SubCardShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SettingsLayoutSpec.SubCardPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.LabelControlGap),
            content = content,
        )
    }
}

@Composable
internal fun SettingsFieldActionRow(
    value: String,
    onValueChange: (String) -> Unit,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    actionTooltip: String = actionLabel,
    placeholder: String = "",
    isSecret: Boolean = false,
    secretVisible: Boolean = false,
    onToggleSecretVisibility: (() -> Unit)? = null,
    secretToggleContentDescription: String? = null,
    inputTestTag: String? = null,
    buttonTestTag: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.FieldButtonGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            shape = SettingsLayoutSpec.InputShape,
            placeholder = if (placeholder.isNotEmpty()) {
                {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                null
            },
            visualTransformation = if (isSecret && !secretVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = if (isSecret) {
                PasswordApiKeyKeyboardOptions
            } else {
                KeyboardOptions.Default
            },
            trailingIcon = if (isSecret) {
                {
                    SecretFieldTrailingActions(
                        secretVisible = secretVisible,
                        onPaste = onValueChange,
                        onToggleVisibility = onToggleSecretVisibility,
                        visibilityToggleContentDescription = secretToggleContentDescription,
                        pasteTestTag = inputTestTag?.let { "${it}_paste_button" },
                        visibilityTestTag = inputTestTag?.let { "${it}_visibility_toggle" },
                    )
                }
            } else {
                null
            },
            modifier = Modifier
                .weight(1f)
                .let { if (inputTestTag != null) it.testTag(inputTestTag) else it }
                .let { if (isSecret) it.passwordAutofill(onValueChange) else it },
        )
        HordeButton(
            tooltip = actionTooltip,
            onClick = onAction,
            shape = SettingsLayoutSpec.InputShape,
            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
            modifier = Modifier
                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                .let { if (buttonTestTag != null) it.testTag(buttonTestTag) else it },
        ) {
            Text(
                text = actionLabel,
                color = HordeColors.OnPrimaryInk,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SettingsSliderCard(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    cardTestTag: String? = null,
    labelTestTag: String? = null,
    valueTestTag: String? = null,
    sliderTestTag: String? = null,
    trailingInput: (@Composable () -> Unit)? = null,
) {
    SettingsSubCard(
        modifier = modifier.let { if (cardTestTag != null) it.testTag(cardTestTag) else it },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
                modifier = if (labelTestTag != null) Modifier.testTag(labelTestTag) else Modifier,
            )
            Text(
                text = valueText,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TealSoft,
                modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier,
            )
        }
        if (helperText != null) {
            Text(
                text = helperText,
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
            )
        }
        if (trailingInput != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Slider(
                    value = value,
                    onValueChange = onValueChange,
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = valueRange,
                    steps = steps,
                    modifier = Modifier
                        .weight(1f)
                        .let { if (sliderTestTag != null) it.testTag(sliderTestTag) else it },
                )
                trailingInput()
            }
        } else {
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (sliderTestTag != null) it.testTag(sliderTestTag) else it },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsChipGroupCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    cardTestTag: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    chips: @Composable () -> Unit,
) {
    SettingsSubCard(
        modifier = modifier.let { if (cardTestTag != null) it.testTag(cardTestTag) else it },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            headerAction?.invoke()
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chips()
        }
    }
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    rowTestTag: String? = null,
    rowContentDescription: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
            .clip(SettingsLayoutSpec.SubCardShape)
            .background(HordeColors.SubCardSurface)
            .border(1.dp, HordeColors.BorderSubtle, SettingsLayoutSpec.SubCardShape)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = SettingsLayoutSpec.SubCardPadding, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                if (rowContentDescription != null) {
                    contentDescription = rowContentDescription
                }
            }
            .let { if (rowTestTag != null) it.testTag(rowTestTag) else it },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
internal fun SettingsActionRowCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tooltip: String = title,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingText: String? = null,
    cardTestTag: String? = null,
) {
    HordeTooltipBox(
        tooltip = tooltip,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                .clip(SettingsLayoutSpec.SubCardShape)
                .background(HordeColors.SubCardSurface)
                .border(1.dp, HordeColors.BorderSubtle, SettingsLayoutSpec.SubCardShape)
                .clickable(onClick = onClick)
                .padding(SettingsLayoutSpec.SubCardPadding)
                .let { if (cardTestTag != null) it.testTag(cardTestTag) else it },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                leadingContent?.invoke()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = HordeColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = HordeColors.TealSoft,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun SettingsResponsiveColumns(
    items: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
    gridTestTag: String? = null,
) {
    ResponsiveTwoColumnGrid(
        items = items,
        modifier = modifier,
        gridTestTag = gridTestTag,
        twoColumnBreakpoint = SettingsLayoutSpec.WideLayoutBreakpoint,
        horizontalSpacing = SettingsLayoutSpec.SectionContentGap,
        verticalSpacing = SettingsLayoutSpec.ControlGroupGap,
    )
}

@Composable
internal fun ResponsiveActionButtonPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    reverseOnNarrowStack: Boolean = false,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stackActions = maxWidth < SettingsLayoutSpec.NarrowActionStackBreakpoint
        if (stackActions) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.FieldButtonGap),
            ) {
                if (reverseOnNarrowStack) {
                    second(Modifier.fillMaxWidth())
                    first(Modifier.fillMaxWidth())
                } else {
                    first(Modifier.fillMaxWidth())
                    second(Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.FieldButtonGap),
            ) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}
