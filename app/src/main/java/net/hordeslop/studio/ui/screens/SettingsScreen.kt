package net.hordeslop.studio.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import net.hordeslop.studio.data.remote.StylesRepositoryNames as RepositoryNames
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import net.hordeslop.studio.domain.ActiveSharedKeyStatus
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import net.hordeslop.studio.service.NotificationPermissionHelper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import net.hordeslop.studio.ui.components.AiHordeWebViewDialog
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeToastBanner
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.rememberFocusGuardedDraftState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppStorageVolumeOption
import net.hordeslop.studio.data.local.AppStorageVolumes
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.BackgroundCollectorAutoMode
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.ConcurrentRequestPolicy
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GenerateButtonPlacement
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.ImageFileConventions
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.ListDisplayMode
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.NavigationBarPolicy
import net.hordeslop.studio.domain.SettingsSectionKey
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.domain.StorageMode
import net.hordeslop.studio.domain.StylesRepoListPolicy
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordeColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    settings: AppSettings,
    toastMessage: String? = null,
) {
    val callbacks = remember(vm) { vm.toSettingsCallbacks() }
    val sections by vm.collapsibleSections.collectAsStateWithLifecycle()
    val sharedKeyStatus by vm.sharedKeyStatus.collectAsStateWithLifecycle()
    val imageRelinkState by vm.imageRelinkState.collectAsStateWithLifecycle()
    SettingsScreen(
        settings = settings,
        callbacks = callbacks,
        sections = sections,
        toastMessage = toastMessage,
        sharedKeyStatus = sharedKeyStatus,
        relinkUiState = imageRelinkState,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    callbacks: SettingsCallbacks,
    sections: CollapsibleSectionsState = CollapsibleSectionsState(),
    toastMessage: String? = null,
    sharedKeyStatus: ActiveSharedKeyStatus = ActiveSharedKeyStatus(),
    onOpenSupportedLinks: (() -> Unit)? = null,
    onPickStorageFolder: (() -> Unit)? = null,
    onExportDatabase: (() -> Unit)? = null,
    onLaunchExportPicker: ((Boolean) -> Unit)? = null,
    onImportDatabase: (() -> Unit)? = null,
    onOpenNotificationChannel: ((String) -> Unit)? = null,
    onOpenExternalUrl: ((String) -> Unit)? = null,
    appStorageVolumeProvider: (() -> List<AppStorageVolumeOption>)? = null,
    relinkUiState: ImageRelinkUiState = ImageRelinkUiState(),
) {
    val context = LocalContext.current

    var hasNotificationPermission by remember {
        mutableStateOf(NotificationPermissionHelper.canPostNotifications(context))
    }
    var pendingEnableNewsNotifications by remember { mutableStateOf(false) }
    var newsPermissionStatusMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        hasNotificationPermission = NotificationPermissionHelper.canPostNotifications(context)
        if (hasNotificationPermission) {
            newsPermissionStatusMessage = null
        }
    }
    val newsNotificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val canPost = NotificationPermissionHelper.canPostNotifications(context)
        hasNotificationPermission = canPost
        if (pendingEnableNewsNotifications) {
            pendingEnableNewsNotifications = false
            if (granted && canPost) {
                newsPermissionStatusMessage = null
                callbacks.setNewsNotificationsEnabled(true)
            } else {
                newsPermissionStatusMessage = if (!granted) {
                    "Notification permission denied. News updates remain off."
                } else {
                    "Notifications are blocked in system settings. News updates remain off."
                }
                callbacks.setNewsNotificationsEnabled(false)
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = NotificationPermissionHelper.canPostNotifications(context)
                if (hasNotificationPermission) {
                    newsPermissionStatusMessage = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var draftHordeKey by remember(settings.hordeApiKey) { mutableStateOf(settings.hordeApiKey) }
    var showHordeKey by remember { mutableStateOf(false) }
    var draftCivitaiKey by remember(settings.civitaiApiKey) { mutableStateOf(settings.civitaiApiKey) }
    var showCivitaiKey by remember { mutableStateOf(false) }

    val isOfficialEndpoint =
        HordeConstants.normalizeBaseUrl(settings.apiBaseUrl) == HordeConstants.DEFAULT_API_BASE_URL
    var serverAddressExpanded by remember { mutableStateOf(false) }
    var draftEndpointUrl by remember(settings.apiBaseUrl) { mutableStateOf(settings.apiBaseUrl) }
    val activeServerHost = remember(settings.apiBaseUrl) {
        settings.apiBaseUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .removeSuffix("/")
            .removeSuffix("/api/v2")
            .ifBlank { "aihorde.net" }
    }

    var showLauncherIconModal by remember { mutableStateOf(false) }
    var showNavCustomizeModal by remember { mutableStateOf(false) }
    var showPresetsModal by remember { mutableStateOf(false) }
    var showOssCreditsModal by remember { mutableStateOf(false) }
    var showPrivacyLegalModal by remember { mutableStateOf(false) }
    var showHordeWebView by remember { mutableStateOf(false) }
    var showResetDefaultsDialog by remember { mutableStateOf(false) }
    var showAppStorageDialog by remember { mutableStateOf(false) }
    var showResolveMissingDialog by rememberSaveable { mutableStateOf(false) }
    var resolveFolderUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var resolveFolderLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRescanAfterGrant by rememberSaveable { mutableStateOf(false) }
    var pendingRescanPrefix by rememberSaveable { mutableStateOf(ImageFileConventions.SAVED_IMAGE_FILE_PREFIX) }
    var pendingRescanImportUntracked by rememberSaveable { mutableStateOf(false) }
    val resolveFolderUri = remember(resolveFolderUriString) {
        resolveFolderUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }
    var showSharedKeyDialog by remember { mutableStateOf(false) }

    var editingRepoIndex by remember { mutableStateOf<Int?>(null) } // -1 for add, >=0 for edit
    var draftRepoUrl by remember { mutableStateOf("") }
    var draftRepoName by remember { mutableStateOf("") }
    var showExportDialog by remember { mutableStateOf(false) }
    var includeApiKeysOnExport by remember { mutableStateOf(false) }
    var pendingExportIncludeApiKeys by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var replaceExistingOnImport by remember { mutableStateOf(false) }

    val resolveFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        val shouldRescan = pendingRescanAfterGrant
        val rescanPrefix = pendingRescanPrefix
        val rescanImportUntracked = pendingRescanImportUntracked
        pendingRescanAfterGrant = false
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val label = DocumentFile.fromTreeUri(context, treeUri)?.name ?: "Selected Folder"
            resolveFolderUriString = treeUri.toString()
            resolveFolderLabel = label
            if (shouldRescan) {
                callbacks.startImageRelink(treeUri, label, rescanPrefix, rescanImportUntracked)
            }
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val display = DocumentFile.fromTreeUri(context, treeUri)?.name ?: "Selected Folder"
            callbacks.setStorageSafTree(treeUri.toString(), display)
        }
    }

    val exportDbLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            callbacks.exportDatabase(uri, pendingExportIncludeApiKeys)
        }
    }

    val importDbLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            replaceExistingOnImport = false
            pendingImportUri = uri
        }
    }

    fun openExternalUrl(url: String) {
        if (onOpenExternalUrl != null) {
            onOpenExternalUrl(url)
        } else {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    val currentAuthMode = AuthMode.inferFromKey(settings.hordeApiKey)

    val aiNoticeComposable = @Composable {
        Surface(
            color = Color(0xFF18202B),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .testTag(SettingsTestTags.AI_NOTICE_CARD),
        ) {
            Column(
                modifier = Modifier.padding(SettingsLayoutSpec.SubCardPadding),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = HordeColors.AmberText,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Built with AI",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.AmberText,
                        )
                    }
                    if (!settings.aiNoticeDismissed) {
                        HordeIconButton(
                            tooltip = "Dismiss AI Notice",
                            onClick = { callbacks.setAiNoticeDismissed(true) },
                            modifier = Modifier
                                .size(SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.AI_NOTICE_DISMISS_BUTTON),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Dismiss AI Notice",
                                tint = HordeColors.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "All code in HordeSlop Studio is 100% vibeslopped by AI: ${BuildConfig.AI_ATTRIBUTION_MODEL}.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = SettingsLayoutSpec.MaxContentWidth)
                .padding(SettingsLayoutSpec.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.SectionGap),
        ) {
            HordeToastBanner(
                message = toastMessage,
                onClear = callbacks.clearToast,
                autoDismissMillis = 2_800L,
            )

            // Top of Settings: AI Notice (if not dismissed)
            if (!settings.aiNoticeDismissed) {
                aiNoticeComposable()
            }

            // 1. AI Horde
            CollapsibleSettingsSectionCard(
                title = "AI Horde",
                collapsed = sections.settingsAiHordeCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.AI_HORDE) },
                sectionTestTag = SettingsTestTags.SECTION_AI_HORDE,
                headerTestTag = SettingsTestTags.HEADER_AI_HORDE,
                bodyTestTag = SettingsTestTags.BODY_AI_HORDE,
                trailing = {
                    Text(
                        text = when {
                            currentAuthMode == AuthMode.USER_KEY && sharedKeyStatus.isActiveForGeneration ->
                                "Personal + Shared Key"
                            sharedKeyStatus.isActiveForGeneration || currentAuthMode == AuthMode.SHARED_KEY ->
                                "Shared Key Active"
                            currentAuthMode == AuthMode.USER_KEY -> "Personal Key"
                            else -> "Anonymous"
                        },
                        fontSize = 12.sp,
                        color = HordeColors.TealSoft,
                    )
                },
            ) {
                val apiKeySection: @Composable () -> Unit = {
                    SettingsSubCard(modifier = Modifier.testTag(SettingsTestTags.HORDE_KEY_CARD)) {
                        val serverTriggerLabel = if (serverAddressExpanded) {
                            "Close server address editor"
                        } else {
                            "Edit server address"
                        }
                        val serverTooltip = if (serverAddressExpanded) {
                            "Close server address editor"
                        } else if (!isOfficialEndpoint) {
                            "Edit server address (custom: $activeServerHost)"
                        } else {
                            "Edit server address"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "API Key",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = HordeColors.TextPrimary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HordeIconButton(
                                    tooltip = sharedKeyStatus.buttonTooltip,
                                    onClick = { showSharedKeyDialog = true },
                                    modifier = Modifier
                                        .size(SettingsLayoutSpec.MinTouchTarget)
                                        .testTag(SettingsTestTags.API_KEY_SHARED_KEY_BUTTON),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = "Shared key",
                                        tint = when {
                                            sharedKeyStatus.isActiveForGeneration -> HordeColors.TealSoft
                                            sharedKeyStatus.hasUserSharedKey -> HordeColors.AmberText
                                            else -> HordeColors.TextMuted
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                HordeIconButton(
                                    tooltip = serverTooltip,
                                    onClick = { serverAddressExpanded = !serverAddressExpanded },
                                    modifier = Modifier
                                        .size(SettingsLayoutSpec.MinTouchTarget)
                                        .testTag(SettingsTestTags.HORDE_SERVER_ADDRESS_TRIGGER),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = serverTriggerLabel,
                                        tint = if (serverAddressExpanded) {
                                            HordeColors.TealSoft
                                        } else if (!isOfficialEndpoint) {
                                            HordeColors.AmberText
                                        } else {
                                            HordeColors.TextMuted
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        SettingsFieldActionRow(
                            value = draftHordeKey,
                            onValueChange = { draftHordeKey = it },
                            actionLabel = "Save",
                            onAction = { callbacks.saveHordeApiKey(draftHordeKey) },
                            placeholder = "Leave blank for anonymous",
                            isSecret = true,
                            secretVisible = showHordeKey,
                            onToggleSecretVisibility = { showHordeKey = !showHordeKey },
                            secretToggleContentDescription = if (showHordeKey) "Hide API Key" else "Show API Key",
                            inputTestTag = SettingsTestTags.HORDE_KEY_INPUT,
                            buttonTestTag = "save_horde_api_key_button",
                        )
                        if (serverAddressExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(SettingsTestTags.HORDE_SERVER_SECTION),
                                verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.FieldButtonGap),
                            ) {
                                SettingsFieldActionRow(
                                    value = draftEndpointUrl,
                                    onValueChange = { draftEndpointUrl = it },
                                    actionLabel = "Apply",
                                    onAction = { callbacks.saveApiBaseUrl(draftEndpointUrl) },
                                    placeholder = "https://aihorde.net/api/v2/",
                                    inputTestTag = "server_url_input",
                                    buttonTestTag = "apply_server_url_button",
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    HordeTextButton(
                                        tooltip = "Open server in webview",
                                        onClick = { showHordeWebView = true },
                                        modifier = Modifier.testTag("settings_open_aihorde_button"),
                                    ) {
                                        Text(activeServerHost, fontSize = 11.sp, color = HordeColors.TealSoft)
                                    }
                                    if (!isOfficialEndpoint || draftEndpointUrl != HordeConstants.DEFAULT_API_BASE_URL) {
                                        HordeTextButton(
                                            tooltip = "Reset server address to default AI Horde URL",
                                            onClick = {
                                                draftEndpointUrl = HordeConstants.DEFAULT_API_BASE_URL
                                                callbacks.saveApiBaseUrl(HordeConstants.DEFAULT_API_BASE_URL)
                                            },
                                            modifier = Modifier.testTag(SettingsTestTags.HORDE_SERVER_RESET_BUTTON),
                                        ) {
                                            Icon(
                                                Icons.Outlined.RestartAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = HordeColors.TealSoft,
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Reset to default", fontSize = 11.sp, color = HordeColors.TealSoft)
                                        }
                                    }
                                }
                            }
                        }
                        HordeTooltipBox(tooltip = sharedKeyStatus.buttonTooltip) {
                            val sharedKeySummary = when {
                                !isOfficialEndpoint ->
                                    "Paused on custom server (aihorde.net only)"
                                sharedKeyStatus.isEmbeddedActive && sharedKeyStatus.metadata != null ->
                                    "Included: ${sharedKeyStatus.metadata.displayName} · ${sharedKeyStatus.metadata.remainingKudosDisplay()}"
                                sharedKeyStatus.isActiveForGeneration && sharedKeyStatus.metadata != null ->
                                    "Active: ${sharedKeyStatus.metadata.displayName} · ${sharedKeyStatus.metadata.remainingKudosDisplay()}"
                                sharedKeyStatus.isActiveForGeneration ->
                                    "Shared key active (write-only)"
                                sharedKeyStatus.hasUserSharedKey && !sharedKeyStatus.enabled ->
                                    "Saved shared key disabled"
                                sharedKeyStatus.hasBundledEmbeddedKey && !sharedKeyStatus.embeddedRemoved ->
                                    "Included key available — or enter your own"
                                else ->
                                    "Tap to enter a shared key ID (write-only)"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                    .widthIn(min = SettingsLayoutSpec.MinTouchTarget)
                                    .clip(SettingsLayoutSpec.InputShape)
                                    .background(
                                        if (sharedKeyStatus.isActiveForGeneration) {
                                            HordeColors.TealPrimary.copy(alpha = 0.14f)
                                        } else {
                                            HordeColors.CardSurface
                                        },
                                    )
                                    .border(
                                        1.dp,
                                        if (sharedKeyStatus.isActiveForGeneration) {
                                            HordeColors.TealPrimary.copy(alpha = 0.45f)
                                        } else {
                                            HordeColors.BorderSubtle
                                        },
                                        SettingsLayoutSpec.InputShape,
                                    )
                                    .clickable { showSharedKeyDialog = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag(SettingsTestTags.SHARED_KEY_BUTTON),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                        tint = when {
                                            sharedKeyStatus.isActiveForGeneration -> HordeColors.TealSoft
                                            sharedKeyStatus.hasUserSharedKey -> HordeColors.AmberText
                                            else -> HordeColors.TextSecondary
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Shared Key",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = HordeColors.TextPrimary,
                                        )
                                        Text(
                                            text = sharedKeySummary,
                                            fontSize = 11.sp,
                                            color = if (sharedKeyStatus.isActiveForGeneration) {
                                                HordeColors.TealSoft
                                            } else {
                                                HordeColors.TextMuted
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (sharedKeyStatus.hasUserSharedKey || sharedKeyStatus.isActiveForGeneration) {
                                            "Manage"
                                        } else {
                                            "Enter"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HordeColors.TealSoft,
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = HordeColors.TextMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                val supportedLinksSection: @Composable () -> Unit = {
                    SettingsActionRowCard(
                        title = "Open Supported Links",
                        subtitle = "Associate aihorde.net, ArtBot & StableUI links in Open by Default",
                        trailingText = "Configure",
                        cardTestTag = SettingsTestTags.OPEN_SUPPORTED_LINKS_ROW,
                        onClick = {
                            if (onOpenSupportedLinks != null) {
                                onOpenSupportedLinks()
                            } else {
                                GenerationUrlParser.openByDefaultSettings(context)
                            }
                        },
                    )
                }

                val currentMaxConcurrent = ConcurrentRequestPolicy.clampLimit(settings.maxConcurrentRequests)
                var draftMaxConcurrent by remember {
                    mutableIntStateOf(currentMaxConcurrent)
                }
                val maxConcurrentDraft = rememberFocusGuardedDraftState(
                    externalValue = currentMaxConcurrent.toString(),
                    normalizeBeforeCommit = { raw ->
                        val resolved = raw.toIntOrNull()
                            ?.let(ConcurrentRequestPolicy::clampLimit)
                            ?: draftMaxConcurrent
                        draftMaxConcurrent = resolved
                        resolved.toString()
                    },
                    onCommit = { resolvedText ->
                        callbacks.setMaxConcurrentRequests(resolvedText.toInt())
                    },
                )
                LaunchedEffect(currentMaxConcurrent) {
                    if (!maxConcurrentDraft.hasFocus && draftMaxConcurrent != currentMaxConcurrent) {
                        draftMaxConcurrent = currentMaxConcurrent
                    }
                }

                val maxConcurrentSection: @Composable () -> Unit = {
                    val sharePct = ((draftMaxConcurrent.toFloat() / ConcurrentRequestPolicy.MAX_LIMIT.toFloat()) * 100f)
                        .roundToInt()
                        .coerceIn(1, 100)
                    val smartRateHelperText = when {
                        !isOfficialEndpoint ->
                            "Cap active requests (1–30). Custom servers use relaxed automatic rate limits."
                        draftMaxConcurrent >= ConcurrentRequestPolicy.MAX_LIMIT ->
                            "Cap active requests (1–30). Smart limiter at 100%."
                        else ->
                            "Cap active requests (1–30) and scale smart rate budget to $sharePct% when sharing with another UI."
                    }
                    SettingsSliderCard(
                        label = "Max Concurrent Requests",
                        valueText = ConcurrentRequestPolicy.formatLabel(draftMaxConcurrent),
                        value = draftMaxConcurrent.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ConcurrentRequestPolicy.snapToSliderStop(raw)
                            draftMaxConcurrent = snapped
                            maxConcurrentDraft.text = snapped.toString()
                        },
                        onValueChangeFinished = {
                            callbacks.setMaxConcurrentRequests(draftMaxConcurrent)
                        },
                        valueRange = ConcurrentRequestPolicy.MIN_LIMIT.toFloat()..ConcurrentRequestPolicy.MAX_LIMIT.toFloat(),
                        steps = 0,
                        helperText = smartRateHelperText,
                        cardTestTag = SettingsTestTags.HORDE_MAX_CONCURRENT_CARD,
                        labelTestTag = SettingsTestTags.HORDE_MAX_CONCURRENT_LABEL,
                        valueTestTag = SettingsTestTags.HORDE_MAX_CONCURRENT_VALUE,
                        sliderTestTag = SettingsTestTags.HORDE_MAX_CONCURRENT_SLIDER,
                        trailingInput = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(HordeColors.SubCardSurface)
                                    .border(
                                        1.dp,
                                        HordeColors.TealSoft.copy(alpha = 0.65f),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                BasicTextField(
                                    value = maxConcurrentDraft.text,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }
                                        maxConcurrentDraft.text = digits
                                        digits.toIntOrNull()?.let { parsed ->
                                            val clamped = ConcurrentRequestPolicy.clampLimit(parsed)
                                            draftMaxConcurrent = clamped
                                            callbacks.setMaxConcurrentRequests(clamped)
                                        }
                                    },
                                    singleLine = true,
                                    cursorBrush = SolidColor(HordeColors.TealSoft),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { maxConcurrentDraft.commit() },
                                    ),
                                    textStyle = TextStyle(
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HordeColors.TealSoft,
                                        textAlign = TextAlign.Center,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { focusState ->
                                            maxConcurrentDraft.onFocusChanged(focusState.isFocused)
                                        }
                                        .testTag(SettingsTestTags.HORDE_MAX_CONCURRENT_INPUT),
                                )
                            }
                        },
                    )
                }

                val backgroundCollectorSection: @Composable () -> Unit = {
                    SettingsChipGroupCard(
                        title = "Background Collector",
                        subtitle = "Automatically enable 30s background polling for outside-client results on launch",
                        cardTestTag = SettingsTestTags.HORDE_BACKGROUND_COLLECTOR_CARD,
                    ) {
                        BackgroundCollectorAutoMode.entries.forEach { mode ->
                            ToggleChipButton(
                                text = mode.label,
                                selected = settings.backgroundCollectorAutoMode == mode,
                                onClick = { callbacks.setBackgroundCollectorAutoMode(mode) },
                            )
                        }
                    }
                }

                // Row 1: API Key beside Max Concurrent Requests
                SettingsResponsiveColumns(
                    items = listOf(apiKeySection, maxConcurrentSection),
                )

                // Row 2: Background Collector beside Open Supported Links
                SettingsResponsiveColumns(
                    items = listOf(backgroundCollectorSection, supportedLinksSection),
                )
            }

            // 2. Interface & Controls
            CollapsibleSettingsSectionCard(
                title = "Interface & Controls",
                collapsed = sections.settingsInterfaceCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.INTERFACE) },
                sectionTestTag = SettingsTestTags.SECTION_INTERFACE,
                headerTestTag = SettingsTestTags.HEADER_INTERFACE,
                bodyTestTag = SettingsTestTags.BODY_INTERFACE,
            ) {
                val selectorItems: List<@Composable () -> Unit> = listOf(
                    {
                        SettingsActionRowCard(
                            title = "App Icon",
                            subtitle = settings.launcherIcon.settingsLabel,
                            trailingText = "Change",
                            cardTestTag = SettingsTestTags.APP_ICON_ROW,
                            onClick = { showLauncherIconModal = true },
                            leadingContent = {
                                LauncherIconPreview(choice = settings.launcherIcon, size = 24.dp)
                            },
                        )
                    },
                    {
                        SettingsChipGroupCard(
                            title = "Navigation",
                            subtitle = if (settings.navLayout == NavLayoutMode.MENU) {
                                "Drawer shows all destinations"
                            } else {
                                null
                            },
                            cardTestTag = SettingsTestTags.INTERFACE_NAV_CARD,
                            headerAction = {
                                HordeOutlinedButton(
                                    tooltip = if (settings.navLayout == NavLayoutMode.MENU) {
                                        "Switch to Bottom or Adaptive to customize items"
                                    } else {
                                        "Customize navigation destinations and display style"
                                    },
                                    enabled = settings.navLayout != NavLayoutMode.MENU,
                                    onClick = { showNavCustomizeModal = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(SettingsTestTags.INTERFACE_NAV_CUSTOMIZE_BUTTON),
                                ) {
                                    Text("Customize", fontSize = 11.sp)
                                }
                            },
                        ) {
                            NavLayoutMode.entries.forEach { mode ->
                                ToggleChipButton(
                                    text = mode.label,
                                    selected = settings.navLayout == mode,
                                    onClick = { callbacks.setNavLayout(mode) },
                                )
                            }
                        }
                    },
                    {
                        SettingsChipGroupCard(
                            title = "List display",
                            subtitle = "Default view for Gallery, Workers, Models, and Styles browsers",
                            cardTestTag = SettingsTestTags.INTERFACE_LIST_DISPLAY_CARD,
                        ) {
                            ListDisplayMode.entries.forEach { mode ->
                                ToggleChipButton(
                                    text = mode.label,
                                    selected = settings.listDisplayMode == mode,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(SettingsTestTags.listDisplayChip(mode)),
                                    onClick = { callbacks.setListDisplayMode(mode) },
                                )
                            }
                        }
                    },
                    {
                        SettingsChipGroupCard(
                            title = "Model selection",
                            subtitle = "Choose whether Horde picks from multiple models or the app picks one randomly with preset auto-apply",
                            cardTestTag = SettingsTestTags.MODEL_SELECTION_DISPATCH_CARD,
                        ) {
                            ModelSelectionDispatchMode.entries.forEach { mode ->
                                ToggleChipButton(
                                    text = mode.label,
                                    selected = settings.modelSelectionDispatchMode == mode,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(SettingsTestTags.modelSelectionChip(mode)),
                                    onClick = { callbacks.setModelSelectionDispatchMode(mode) },
                                )
                            }
                        }
                    },
                    {
                        SettingsActionRowCard(
                            title = "Model & Category Presets",
                            subtitle = "${settings.categoryPresets.size} category, ${settings.modelPresets.size} model presets",
                            trailingText = "Configure",
                            cardTestTag = SettingsTestTags.MODEL_CATEGORY_PRESETS_ROW,
                            onClick = { showPresetsModal = true },
                        )
                    },
                    {
                        SettingsChipGroupCard(title = "Generate Button") {
                            GenerateButtonPlacement.entries.forEach { placement ->
                                ToggleChipButton(
                                    text = placement.label,
                                    selected = settings.generateButtonPlacement == placement,
                                    onClick = { callbacks.setGenerateButtonPlacement(placement) },
                                )
                            }
                        }
                    },
                    {
                        SettingsChipGroupCard(title = "Gallery Columns") {
                            (1..6).forEach { count ->
                                ToggleChipButton(
                                    text = count.toString(),
                                    selected = settings.galleryColumns == count,
                                    modifier = Modifier
                                        .sizeIn(minWidth = 36.dp, minHeight = 36.dp)
                                        .testTag("gallery_columns_chip_$count"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                    square = true,
                                    onClick = { callbacks.setGalleryColumns(count) },
                                )
                            }
                        }
                    },
                    {
                        SettingsChipGroupCard(
                            title = "Gallery NSFW",
                            subtitle = "Default display mode for NSFW gallery images",
                            cardTestTag = SettingsTestTags.INTERFACE_GALLERY_NSFW_CARD,
                        ) {
                            GalleryNsfwDisplayMode.entries.forEach { mode ->
                                ToggleChipButton(
                                    text = mode.label,
                                    selected = settings.galleryNsfwDisplayMode == mode,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(SettingsTestTags.galleryNsfwChip(mode)),
                                    onClick = { callbacks.setGalleryNsfwDisplayMode(mode) },
                                )
                            }
                        }
                    },
                    {
                        SettingsChipGroupCard(
                            title = "When deleting images",
                            subtitle = "Choose whether the gallery asks before deleting images",
                            cardTestTag = SettingsTestTags.INTERFACE_GALLERY_DELETE_CARD,
                        ) {
                            GalleryDeleteImagePreference.entries.forEach { pref ->
                                ToggleChipButton(
                                    text = pref.label,
                                    selected = settings.galleryDeleteImagePreference == pref,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(SettingsTestTags.galleryDeleteChip(pref)),
                                    onClick = { callbacks.setGalleryDeleteImagePreference(pref) },
                                )
                            }
                        }
                    },
                )

                val toggleItems: List<@Composable () -> Unit> = listOf(
                    {
                        SettingsToggleRow(
                            title = "Model previews",
                            subtitle = "Show images when picking models",
                            checked = settings.showModelPreviews,
                            onCheckedChange = callbacks.setShowModelPreviews,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Pin non-SD models",
                            subtitle = "Show Flux, Z-Image, Qwen, Anima, Krea, MOSS, and Cascade models right below pseudo-models",
                            checked = settings.pinNonSdModels,
                            onCheckedChange = callbacks.setPinNonSdModels,
                            rowTestTag = SettingsTestTags.INTERFACE_PIN_NON_SD_TOGGLE,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Full-screen gallery",
                            subtitle = "Open tapped images in full screen",
                            checked = settings.skipGalleryModalToFullscreen,
                            onCheckedChange = callbacks.setSkipGalleryModalToFullscreen,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Gallery prompt preview",
                            subtitle = "Show prompt text overlay on gallery cards",
                            checked = settings.showGalleryPromptOverlay,
                            onCheckedChange = callbacks.setShowGalleryPromptOverlay,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Confirm deleting failed results",
                            subtitle = "Ask before removing failed generations from the gallery",
                            checked = settings.confirmDeleteGalleryError,
                            onCheckedChange = callbacks.setConfirmDeleteGalleryError,
                            rowTestTag = SettingsTestTags.INTERFACE_CONFIRM_DELETE_ERROR_TOGGLE,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Auto-clear completed requests",
                            subtitle = "Automatically clear finished items from Queue",
                            checked = settings.autoClearCompletedQueue,
                            onCheckedChange = callbacks.setAutoClearCompletedQueue,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Separate windows",
                            subtitle = "Open screens separately in Recents",
                            checked = settings.useSeparateActivities,
                            onCheckedChange = callbacks.setUseSeparateActivities,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Review raw API JSON",
                            subtitle = "Inspect and edit request JSON before sending",
                            checked = settings.showRawRequestReview,
                            onCheckedChange = callbacks.setShowRawRequestReview,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Lock style size",
                            subtitle = "Lock image size to dimensions provided by selected styles",
                            checked = settings.lockStyleSize,
                            onCheckedChange = callbacks.setLockStyleSize,
                        )
                    },
                    {
                        SettingsToggleRow(
                            title = "Remember collapsed sections",
                            subtitle = "Persist collapsed/expanded sections across app restarts",
                            checked = settings.persistCollapsedSections,
                            onCheckedChange = callbacks.setPersistCollapsedSections,
                            rowTestTag = SettingsTestTags.INTERFACE_PERSIST_SECTIONS_TOGGLE,
                        )
                    },
                )

                SettingsResponsiveColumns(
                    items = selectorItems,
                    gridTestTag = SettingsTestTags.INTERFACE_SELECTORS_GRID,
                )

                SettingsResponsiveColumns(
                    items = toggleItems,
                    gridTestTag = SettingsTestTags.INTERFACE_TOGGLES_GRID,
                )
            }

            // 3. Civitai
            CollapsibleSettingsSectionCard(
                title = "Civitai",
                collapsed = sections.settingsCivitaiCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.CIVITAI) },
                sectionTestTag = SettingsTestTags.SECTION_CIVITAI,
                headerTestTag = SettingsTestTags.HEADER_CIVITAI,
                bodyTestTag = SettingsTestTags.BODY_CIVITAI,
                trailing = {
                    Text(
                        text = if (settings.civitaiApiKey.isNotBlank()) "Saved" else "Optional",
                        fontSize = 12.sp,
                        color = if (settings.civitaiApiKey.isNotBlank()) HordeColors.TealSoft else HordeColors.TextMuted,
                    )
                },
            ) {
                SettingsSubCard(modifier = Modifier.testTag(SettingsTestTags.CIVITAI_KEY_CARD)) {
                    Text(
                        text = "Civitai API Key",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = HordeColors.TextPrimary,
                    )
                    Text(
                        text = "Optional key used for higher rate limits and private model lookups.",
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                    )
                    SettingsFieldActionRow(
                        value = draftCivitaiKey,
                        onValueChange = { draftCivitaiKey = it },
                        actionLabel = "Save",
                        onAction = { callbacks.saveCivitaiApiKey(draftCivitaiKey) },
                        placeholder = "Civitai key...",
                        isSecret = true,
                        secretVisible = showCivitaiKey,
                        onToggleSecretVisibility = { showCivitaiKey = !showCivitaiKey },
                        secretToggleContentDescription = if (showCivitaiKey) "Hide Civitai API Key" else "Show Civitai API Key",
                        inputTestTag = SettingsTestTags.CIVITAI_KEY_INPUT,
                        buttonTestTag = SettingsTestTags.SAVE_CIVITAI_KEY_BUTTON,
                    )
                }

                SettingsChipGroupCard(
                    title = "Civitai Links",
                    subtitle = "Choose how Civitai model and image links open from the LoRA & embedding browser",
                    cardTestTag = SettingsTestTags.CIVITAI_LINK_PREF_CARD,
                ) {
                    CivitaiLinkOpenPreference.entries.forEach { pref ->
                        ToggleChipButton(
                            text = pref.label,
                            selected = settings.civitaiLinkPreference == pref,
                            onClick = { callbacks.setCivitaiLinkPreference(pref) },
                        )
                    }
                }
            }

            // 4. Styles Repositories
            CollapsibleSettingsSectionCard(
                title = "Styles Repositories",
                collapsed = sections.settingsStylesReposCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.STYLES_REPOS) },
                sectionTestTag = SettingsTestTags.SECTION_STYLES_REPOS,
                headerTestTag = SettingsTestTags.HEADER_STYLES_REPOS,
                bodyTestTag = SettingsTestTags.BODY_STYLES_REPOS,
                trailing = {
                    Text(
                        text = "${settings.stylesRepoUrls.size} configured",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                },
            ) {
                ResponsiveActionButtonPair(
                    reverseOnNarrowStack = true,
                    first = { mod ->
                        HordeOutlinedButton(
                            tooltip = "Reset styles repositories to default",
                            onClick = { callbacks.resetStylesRepoUrls() },
                            shape = SettingsLayoutSpec.InputShape,
                            wrapperModifier = mod,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.STYLES_RESET_BUTTON),
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Reset", fontSize = 12.sp)
                        }
                    },
                    second = { mod ->
                        HordeButton(
                            tooltip = "Add a new styles repository",
                            onClick = {
                                draftRepoUrl = ""
                                draftRepoName = ""
                                editingRepoIndex = -1
                            },
                            shape = SettingsLayoutSpec.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                            wrapperModifier = mod,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.STYLES_ADD_BUTTON),
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = null,
                                tint = HordeColors.OnPrimaryInk,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Add Repo", fontSize = 12.sp, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                        }
                    },
                )

                var isClearingStylesCache by remember { mutableStateOf(false) }

                HordeOutlinedButton(
                    tooltip = "Clear cached styles from all repositories",
                    onClick = {
                        if (!isClearingStylesCache) {
                            isClearingStylesCache = true
                            callbacks.clearStylesCache()
                            isClearingStylesCache = false
                        }
                    },
                    enabled = !isClearingStylesCache,
                    shape = SettingsLayoutSpec.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                        .testTag(SettingsTestTags.CLEAR_STYLES_CACHE_BUTTON),
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Clear styles cache", fontSize = 12.sp)
                }

                val hasMultipleRepos = settings.stylesRepoUrls.size > 1
                if (settings.stylesRepoUrls.isEmpty()) {
                    SettingsSubCard {
                        Text(
                            text = "No styles repos configured.",
                            fontSize = 12.sp,
                            color = HordeColors.TextMuted,
                        )
                    }
                } else {
                    if (hasMultipleRepos) {
                        Text(
                            text = "Top repository is primary (unprefixed style IDs). Built-in previews apply only to the default AI Horde styles repo.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(SettingsLayoutSpec.FieldButtonGap)) {
                        settings.stylesRepoUrls.forEachIndexed { idx, repoUrl ->
                            val isPrimary = hasMultipleRepos && idx == 0
                            val displayRepoUrl = repoUrl.replace(Regex("^https?://raw\\.githubusercontent\\.com/"), "")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SettingsLayoutSpec.SubCardShape)
                                    .background(HordeColors.SubCardSurface)
                                    .border(
                                        1.dp,
                                        if (isPrimary) HordeColors.TealPrimary.copy(alpha = 0.6f) else HordeColors.BorderSubtle,
                                        SettingsLayoutSpec.SubCardShape,
                                    )
                                    .padding(
                                        start = SettingsLayoutSpec.SubCardPadding,
                                        end = 2.dp,
                                        top = 2.dp,
                                        bottom = 2.dp,
                                    )
                                    .testTag(SettingsTestTags.stylesRepoRow(idx)),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${RepositoryNames.resolveName(repoUrl, settings.stylesRepoNames)}: $displayRepoUrl",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HordeColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 4.dp),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (hasMultipleRepos) {
                                        HordeIconButton(
                                            tooltip = "Move repository up",
                                            enabled = idx > 0,
                                            onClick = {
                                                val reordered = StylesRepoListPolicy.moveBy(settings.stylesRepoUrls, idx, -1)
                                                if (reordered != settings.stylesRepoUrls) {
                                                    callbacks.saveStylesRepoUrls(reordered)
                                                }
                                            },
                                            modifier = Modifier.testTag(SettingsTestTags.stylesRepoMoveUp(idx)),
                                        ) {
                                            Icon(
                                                Icons.Outlined.ArrowUpward,
                                                contentDescription = "Move repo up",
                                                tint = if (idx > 0) HordeColors.TextSecondary else HordeColors.TextMuted.copy(alpha = 0.4f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        HordeIconButton(
                                            tooltip = "Move repository down",
                                            enabled = idx < settings.stylesRepoUrls.lastIndex,
                                            onClick = {
                                                val reordered = StylesRepoListPolicy.moveBy(settings.stylesRepoUrls, idx, 1)
                                                if (reordered != settings.stylesRepoUrls) {
                                                    callbacks.saveStylesRepoUrls(reordered)
                                                }
                                            },
                                            modifier = Modifier.testTag(SettingsTestTags.stylesRepoMoveDown(idx)),
                                        ) {
                                            Icon(
                                                Icons.Outlined.ArrowDownward,
                                                contentDescription = "Move repo down",
                                                tint = if (idx < settings.stylesRepoUrls.lastIndex) {
                                                    HordeColors.TextSecondary
                                                } else {
                                                    HordeColors.TextMuted.copy(alpha = 0.4f)
                                                },
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    HordeIconButton(
                                        tooltip = "Edit repository URL",
                                        onClick = {
                                            draftRepoUrl = repoUrl
                                            draftRepoName = RepositoryNames.associatedNameOrNull(repoUrl, settings.stylesRepoNames).orEmpty()
                                            editingRepoIndex = idx
                                        },
                                        modifier = Modifier.testTag(SettingsTestTags.stylesRepoEdit(idx)),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "Edit repo",
                                            tint = HordeColors.TextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    HordeIconButton(
                                        tooltip = "Remove repository",
                                        onClick = {
                                            val updated = settings.stylesRepoUrls.toMutableList().apply { removeAt(idx) }
                                            callbacks.saveStylesRepoUrls(updated)
                                        },
                                        modifier = Modifier.testTag(SettingsTestTags.stylesRepoRemove(idx)),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Remove repo",
                                            tint = HordeColors.RoseText,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Storage
            val activeStorageSummary = AppStorageVolumes.formatActiveStorageSummary(settings)
            val activeStoragePath = AppStorageVolumes.formatActiveStoragePath(settings)
            CollapsibleSettingsSectionCard(
                title = "Storage",
                collapsed = sections.settingsStorageCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.STORAGE) },
                sectionTestTag = SettingsTestTags.SECTION_STORAGE,
                headerTestTag = SettingsTestTags.HEADER_STORAGE,
                bodyTestTag = SettingsTestTags.BODY_STORAGE,
                trailing = {
                    Text(
                        text = activeStorageSummary,
                        fontSize = 12.sp,
                        color = HordeColors.TealSoft,
                    )
                },
            ) {
                SettingsActionRowCard(
                    title = "Saving to: $activeStoragePath",
                    subtitle = "Tap to choose a custom folder (local or cloud SAF / rclone)",
                    cardTestTag = SettingsTestTags.STORAGE_PICKER_CARD,
                    onClick = {
                        if (onPickStorageFolder != null) {
                            onPickStorageFolder()
                        } else {
                            safFolderLauncher.launch(null)
                        }
                    },
                    leadingContent = {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = HordeColors.TealSoft)
                    },
                    trailingText = "Choose",
                )

                ResponsiveActionButtonPair(
                    first = { mod ->
                        HordeOutlinedButton(
                            tooltip = "Save generated images to Downloads/HordeSlop Studio",
                            onClick = { callbacks.setStorageDownloads() },
                            shape = SettingsLayoutSpec.InputShape,
                            wrapperModifier = mod,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.STORAGE_DOWNLOADS_BUTTON),
                        ) {
                            Text(
                                text = "Downloads/HordeSlop Studio",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    second = { mod ->
                        HordeButton(
                            tooltip = "Save generated images in app storage",
                            onClick = { showAppStorageDialog = true },
                            shape = SettingsLayoutSpec.InputShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (settings.keepImagesInInternalStorage) HordeColors.TealPrimary else HordeColors.ElevatedButton,
                            ),
                            wrapperModifier = mod,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.STORAGE_INTERNAL_BUTTON),
                        ) {
                            Text(
                                text = "App Storage",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (settings.keepImagesInInternalStorage) HordeColors.OnPrimaryInk else HordeColors.TextPrimary,
                            )
                        }
                    },
                )

                val moveExternalCard: @Composable () -> Unit = {
                    HordeOutlinedButton(
                        tooltip = "Move all internal images to external storage",
                        onClick = { callbacks.moveAllInternalImagesToExternal() },
                        shape = SettingsLayoutSpec.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                            .testTag(SettingsTestTags.STORAGE_MOVE_EXTERNAL_BUTTON),
                    ) {
                        Text(
                            text = "Move internal images to external storage",
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!settings.keepImagesInInternalStorage) {
                    val hideMediaCard: @Composable () -> Unit = {
                        SettingsToggleRow(
                            title = "Hide images from gallery apps",
                            subtitle = "Prevent Android media indexing with a .nomedia file",
                            checked = settings.preventMediaIndexing,
                            onCheckedChange = callbacks.setPreventMediaIndexing,
                            rowTestTag = SettingsTestTags.STORAGE_HIDE_MEDIA_TOGGLE,
                        )
                    }
                    SettingsResponsiveColumns(items = listOf(hideMediaCard, moveExternalCard))
                } else {
                    moveExternalCard()
                }

                val embedMetadataCard: @Composable () -> Unit = {
                    SettingsToggleRow(
                        title = "Embed image metadata",
                        subtitle = "Save prompt, model, and generation parameters inside image files",
                        checked = settings.embedMetadataOnSave,
                        onCheckedChange = callbacks.setEmbedMetadataOnSave,
                        rowTestTag = SettingsTestTags.STORAGE_EMBED_METADATA_TOGGLE,
                    )
                }
                val shareMetadataCard: @Composable () -> Unit = {
                    SettingsChipGroupCard(
                        title = "When sharing images",
                        subtitle = "Changing automatic metadata embedding resets this choice to Ask every time",
                        cardTestTag = SettingsTestTags.STORAGE_SHARE_METADATA_CARD,
                    ) {
                        ShareMetadataPreference.entries.forEach { pref ->
                            ToggleChipButton(
                                text = pref.label,
                                selected = settings.shareMetadataPreference == pref,
                                onClick = { callbacks.setShareMetadataPreference(pref) },
                            )
                        }
                    }
                }
                SettingsResponsiveColumns(items = listOf(embedMetadataCard, shareMetadataCard))

                HordeOutlinedButton(
                    tooltip = "Scan a folder for saved images and relink missing database entries",
                    onClick = { showResolveMissingDialog = true },
                    shape = SettingsLayoutSpec.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                        .testTag(SettingsTestTags.STORAGE_RESOLVE_MISSING_BUTTON),
                ) {
                    Text(
                        text = if (relinkUiState.isScanning) {
                            "Resolve missing images (scanning...)"
                        } else {
                            "Resolve missing images"
                        },
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                relinkUiState.permissionPromptMessage?.takeIf { it.isNotBlank() }?.let { promptMsg ->
                    Text(
                        text = promptMsg,
                        fontSize = 11.sp,
                        color = HordeColors.AmberText,
                        modifier = Modifier.testTag(SettingsTestTags.STORAGE_RELINK_PERMISSION_NOTE),
                    )
                }
            }

            // 6. Database Backup & Restore
            CollapsibleSettingsSectionCard(
                title = "Database Backup & Restore",
                collapsed = sections.settingsDatabaseCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.DATABASE) },
                sectionTestTag = SettingsTestTags.SECTION_DATABASE,
                headerTestTag = SettingsTestTags.HEADER_DATABASE,
                bodyTestTag = SettingsTestTags.BODY_DATABASE,
            ) {
                Text(
                    text = "Back up or restore prompt history, favorites, model defaults, and gallery metadata. API keys are excluded by default.",
                    fontSize = 12.sp,
                    color = HordeColors.TextMuted,
                )
                ResponsiveActionButtonPair(
                    first = { mod ->
                        HordeOutlinedButton(
                            tooltip = "Export database backup to a JSON file",
                            onClick = {
                                if (onExportDatabase != null) {
                                    onExportDatabase()
                                } else {
                                    includeApiKeysOnExport = false
                                    showExportDialog = true
                                }
                            },
                            shape = SettingsLayoutSpec.InputShape,
                            wrapperModifier = mod,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.DB_EXPORT_BUTTON),
                        ) {
                            Text("Export", fontSize = 12.sp)
                        }
                    },
                    second = { mod ->
                        HordeButton(
                            tooltip = "Import and restore database from a JSON backup file",
                            onClick = {
                                if (onImportDatabase != null) {
                                    onImportDatabase()
                                } else {
                                    importDbLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                            },
                            shape = SettingsLayoutSpec.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.ElevatedButton),
                            wrapperModifier = mod,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                                .testTag(SettingsTestTags.DB_IMPORT_BUTTON),
                        ) {
                            Text("Import", fontSize = 12.sp, color = HordeColors.TextPrimary)
                        }
                    },
                )
                ResetSettingsActionRow(
                    onClick = { showResetDefaultsDialog = true },
                )
            }

            // 7. Notifications (second-to-last)
            CollapsibleSettingsSectionCard(
                title = "Notifications",
                collapsed = sections.settingsNotificationsCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.NOTIFICATIONS) },
                sectionTestTag = SettingsTestTags.SECTION_NOTIFICATIONS,
                headerTestTag = SettingsTestTags.HEADER_NOTIFICATIONS,
                bodyTestTag = SettingsTestTags.BODY_NOTIFICATIONS,
                trailing = {
                    Text(
                        text = "${HordeConstants.NOTIFICATION_CHANNELS.size} channels",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                },
            ) {
                val isPermissionRequired = NotificationPermissionHelper.isPermissionRequired()
                val runtimeGranted = NotificationPermissionHelper.hasRuntimePermission(context)
                val allEnabled = hasNotificationPermission

                SettingsActionRowCard(
                    title = "System Notifications",
                    subtitle = when {
                        allEnabled -> "Allowed · Progress and alerts appear in status bar"
                        isPermissionRequired && !runtimeGranted -> "Permission required on Android 13+ · Tap to grant"
                        else -> "Blocked in system settings · Tap to open settings"
                    },
                    trailingText = if (allEnabled) "Allowed" else if (isPermissionRequired && !runtimeGranted) "Grant" else "Blocked",
                    leadingContent = {
                        Icon(
                            imageVector = if (allEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                            contentDescription = "System notifications status",
                            tint = if (allEnabled) HordeColors.TealSoft else HordeColors.AmberText,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    cardTestTag = SettingsTestTags.NOTIFICATIONS_SYSTEM_PERMISSION_ROW,
                    onClick = {
                        if (isPermissionRequired && !runtimeGranted) {
                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            NotificationPermissionHelper.openNotificationSettings(context)
                        }
                    },
                )

                SettingsToggleRow(
                    title = "News Updates",
                    subtitle = "Check every 6 hours for AI Horde and HordeSlop Studio announcements",
                    checked = settings.newsNotificationsEnabled,
                    rowTestTag = SettingsTestTags.NOTIFICATIONS_NEWS_TOGGLE,
                    rowContentDescription = "News Updates. Check every 6 hours for AI Horde and HordeSlop Studio announcements.",
                    onCheckedChange = { enable ->
                        if (!enable) {
                            pendingEnableNewsNotifications = false
                            newsPermissionStatusMessage = null
                            callbacks.setNewsNotificationsEnabled(false)
                        } else if (isPermissionRequired && !NotificationPermissionHelper.hasRuntimePermission(context)) {
                            pendingEnableNewsNotifications = true
                            newsPermissionStatusMessage = null
                            newsNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!NotificationPermissionHelper.areNotificationsEnabled(context)) {
                            pendingEnableNewsNotifications = false
                            newsPermissionStatusMessage =
                                "Notifications are blocked in system settings. News updates remain off."
                            callbacks.setNewsNotificationsEnabled(false)
                        } else {
                            pendingEnableNewsNotifications = false
                            newsPermissionStatusMessage = null
                            callbacks.setNewsNotificationsEnabled(true)
                        }
                    },
                )
                val newsStatusNote = newsPermissionStatusMessage
                    ?: if (settings.newsNotificationsEnabled && !allEnabled) {
                        "Notifications are currently blocked in system settings."
                    } else {
                        null
                    }
                if (newsStatusNote != null) {
                    Text(
                        text = newsStatusNote,
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .testTag(SettingsTestTags.NOTIFICATIONS_NEWS_STATUS),
                    )
                }

                val channelItems: List<@Composable () -> Unit> = HordeConstants.NOTIFICATION_CHANNELS.map { ch ->
                    {
                        SettingsActionRowCard(
                            title = ch.name,
                            subtitle = ch.importanceLabel,
                            trailingText = if (ch.activeInMvp) "System" else "Later",
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    tint = if (ch.activeInMvp) HordeColors.TealSoft else HordeColors.TextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                if (onOpenNotificationChannel != null) {
                                    onOpenNotificationChannel(ch.id)
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                .putExtra(Settings.EXTRA_CHANNEL_ID, ch.id),
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
                SettingsResponsiveColumns(
                    items = channelItems,
                    gridTestTag = SettingsTestTags.NOTIFICATIONS_GRID,
                )
            }

            // 8. Licenses & Privacy (always last)
            CollapsibleSettingsSectionCard(
                title = "Licenses & Privacy",
                collapsed = sections.settingsLegalCollapsed,
                onToggle = { callbacks.toggleSettingsSection(SettingsSectionKey.LEGAL) },
                sectionTestTag = SettingsTestTags.SECTION_LEGAL,
                headerTestTag = SettingsTestTags.HEADER_LEGAL,
                bodyTestTag = SettingsTestTags.BODY_LEGAL,
            ) {
                val legalItems: List<@Composable () -> Unit> = listOf(
                    {
                        SettingsActionRowCard(
                            title = "Open Source Licenses",
                            subtitle = "Apache-2.0 / Unlicense",
                            trailingText = "View",
                            cardTestTag = SettingsTestTags.OPEN_OSS_LICENSES_ROW,
                            onClick = { showOssCreditsModal = true },
                            leadingContent = {
                                Icon(Icons.Outlined.Balance, contentDescription = null, tint = HordeColors.TealSoft)
                            },
                        )
                    },
                    {
                        SettingsActionRowCard(
                            title = "Privacy & Legal",
                            subtitle = "App privacy, AI Horde terms & links",
                            trailingText = "View",
                            cardTestTag = SettingsTestTags.OPEN_PRIVACY_LEGAL_ROW,
                            onClick = { showPrivacyLegalModal = true },
                            leadingContent = {
                                Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = HordeColors.TealSoft)
                            },
                        )
                    },
                )
                SettingsResponsiveColumns(
                    items = legalItems,
                    gridTestTag = SettingsTestTags.LEGAL_GRID,
                )
            }

            // Bottom of Settings: AI Notice (when dismissed from top)
            if (settings.aiNoticeDismissed) {
                aiNoticeComposable()
            }
        }
    }

    editingRepoIndex?.let { targetIdx ->
        AddEditStylesRepoDialog(
            isAdd = targetIdx < 0,
            draftRepoName = draftRepoName,
            onDraftRepoNameChange = { draftRepoName = it },
            draftRepoUrl = draftRepoUrl,
            onDraftRepoUrlChange = { draftRepoUrl = it },
            onDismiss = { editingRepoIndex = null },
            onSave = {
                val trimmed = draftRepoUrl.trim()
                if (trimmed.isNotEmpty()) {
                    callbacks.saveStylesRepository(
                        draftRepoName.trim(),
                        trimmed,
                        if (targetIdx >= 0) settings.stylesRepoUrls.getOrNull(targetIdx) else null,
                    )
                }
                editingRepoIndex = null
            },
        )
    }

    if (showExportDialog) {
        ExportDatabaseDialog(
            includeApiKeys = includeApiKeysOnExport,
            onIncludeApiKeysChange = { includeApiKeysOnExport = it },
            onDismiss = { showExportDialog = false },
            onConfirmExport = {
                val includeKeys = includeApiKeysOnExport
                pendingExportIncludeApiKeys = includeKeys
                showExportDialog = false
                if (onLaunchExportPicker != null) {
                    onLaunchExportPicker(includeKeys)
                } else {
                    exportDbLauncher.launch("hordeslop-studio-database.json")
                }
            },
        )
    }

    pendingImportUri?.let { uri ->
        ImportDatabaseDialog(
            replaceExistingOnImport = replaceExistingOnImport,
            onReplaceExistingChange = { replaceExistingOnImport = it },
            onDismiss = { pendingImportUri = null },
            onConfirmImport = {
                callbacks.importDatabase(uri, replaceExistingOnImport)
                pendingImportUri = null
            },
        )
    }

    if (showLauncherIconModal) {
        LauncherIconDialog(
            selectedChoice = settings.launcherIcon,
            onSelectChoice = { choice ->
                callbacks.setLauncherIcon(choice)
                showLauncherIconModal = false
            },
            onDismiss = { showLauncherIconModal = false },
        )
    }

    if (showPresetsModal) {
        CategoryAndModelPresetsDialog(
            categoryPresets = settings.categoryPresets,
            modelPresets = settings.modelPresets,
            onSaveCategoryPreset = callbacks.saveCategoryPreset,
            onResetCategoryPreset = callbacks.resetCategoryPreset,
            onDeleteModelPreset = callbacks.deleteModelPreset,
            onDismiss = { showPresetsModal = false },
        )
    }

    if (showNavCustomizeModal) {
        NavigationCustomizationDialog(
            selectedDestinations = settings.navDestinations,
            selectedItemStyle = settings.navItemStyle,
            onDestinationsChange = callbacks.setNavDestinations,
            onItemStyleChange = callbacks.setNavItemStyle,
            onResetDefaults = {
                callbacks.setNavDestinations(NavigationBarPolicy.DEFAULT_DESTINATIONS)
                callbacks.setNavItemStyle(NavItemStyle.IMAGES_AND_TEXT)
            },
            onDismiss = { showNavCustomizeModal = false },
        )
    }

    if (showOssCreditsModal) {
        OssLicensesDialog(
            onOpenUrl = ::openExternalUrl,
            onDismiss = { showOssCreditsModal = false },
        )
    }

    if (showPrivacyLegalModal) {
        PrivacyLegalDialog(
            onOpenUrl = ::openExternalUrl,
            onDismiss = { showPrivacyLegalModal = false },
        )
    }

    if (showSharedKeyDialog) {
        SharedKeySettingsDialog(
            status = sharedKeyStatus,
            onSaveKey = callbacks.saveUserSharedKey,
            onClearKey = callbacks.clearUserSharedKey,
            onSetEnabled = callbacks.setSharedKeyEnabled,
            onSetAutoOverflow = callbacks.setSharedKeyAutoOverflow,
            onRefresh = callbacks.refreshSharedKeyStatus,
            onEnableEmbeddedKey = callbacks.enableEmbeddedSharedKey,
            onInspectOwner = callbacks.openUserProfileByOwner,
            onDismiss = { showSharedKeyDialog = false },
        )
    }

    if (showHordeWebView) {
        val activeKey = draftHordeKey.ifBlank { settings.hordeApiKey }.trim().takeIf {
            it.isNotBlank() && it != HordeConstants.ANONYMOUS_KEY
        }
        AiHordeWebViewDialog(
            apiKey = activeKey,
            onDismiss = { showHordeWebView = false },
            onShowMessage = { callbacks.showToast(it) },
        )
    }
    if (showAppStorageDialog) {
        val removableVolumes = remember(showAppStorageDialog, appStorageVolumeProvider) {
            appStorageVolumeProvider?.invoke()
                ?: AppStorageVolumes.discoverRemovableAppStorageVolumes(context)
        }
        AppStorageDialog(
            currentSettings = settings,
            removableVolumes = removableVolumes,
            onConfirm = { volumePath, volumeLabel ->
                showAppStorageDialog = false
                callbacks.setAppStorageLocation(volumePath, volumeLabel)
            },
            onOpenUrl = ::openExternalUrl,
            onDismiss = { showAppStorageDialog = false },
        )
    }
    if (showResetDefaultsDialog) {
        ResetSettingsConfirmationDialog(
            onDismiss = { showResetDefaultsDialog = false },
            onConfirmReset = { includeLauncherIcon, includeStorage ->
                showResetDefaultsDialog = false
                callbacks.resetSettingsToDefaults(includeLauncherIcon, includeStorage)
            },
        )
    }
    if (showResolveMissingDialog) {
        ResolveMissingImagesModal(
            state = relinkUiState,
            selectedFolderUri = resolveFolderUri,
            selectedFolderLabel = resolveFolderLabel,
            onPickFolder = {
                pendingRescanAfterGrant = false
                resolveFolderLauncher.launch(resolveFolderUri)
            },
            onClearFolder = {
                pendingRescanAfterGrant = false
                resolveFolderUriString = null
                resolveFolderLabel = null
            },
            onStartScan = { folderUri, folderLabel, prefix, importUntracked ->
                pendingRescanAfterGrant = false
                callbacks.startImageRelink(folderUri, folderLabel, prefix, importUntracked)
            },
            onCancelScan = callbacks.cancelImageRelink,
            onDismiss = {
                pendingRescanAfterGrant = false
                showResolveMissingDialog = false
            },
            onGrantFolderAccess = { prefix, importUntracked ->
                pendingRescanAfterGrant = true
                pendingRescanPrefix = prefix
                pendingRescanImportUntracked = importUntracked
                resolveFolderLauncher.launch(resolveFolderUri)
            },
        )
    }
}
