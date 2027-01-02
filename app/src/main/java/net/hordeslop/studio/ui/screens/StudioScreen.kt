package net.hordeslop.studio.ui.screens

import android.content.Context
import net.hordeslop.studio.data.remote.StylesRepositoryNames as RepositoryNames
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.hordeslop.studio.domain.NumberFormatters
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.ModelStyleBrowserEngine
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.CivitaiMetadataFetchResult
import net.hordeslop.studio.domain.CivitaiModelFilterDefaults
import net.hordeslop.studio.domain.CivitaiModelHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.ClipboardHelper
import net.hordeslop.studio.domain.GenerateButtonPlacement
import net.hordeslop.studio.domain.GenerationLifecycleClassifier
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.LiveGenerationParser
import net.hordeslop.studio.domain.LoraTriggerMode
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelBaselines
import net.hordeslop.studio.domain.PromptExpandMode
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.PromptTarget
import androidx.compose.material.icons.outlined.Warning
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.JobAuthSource
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.SharedKeyLimitViolation
import net.hordeslop.studio.domain.SharedKeyPolicy
import net.hordeslop.studio.domain.SizeMathEngine
import net.hordeslop.studio.domain.SliderMath
import net.hordeslop.studio.domain.SliderZone
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.StudioSectionSummaryFormatter
import net.hordeslop.studio.domain.StyleFieldLock
import net.hordeslop.studio.domain.StyleSizeResolution
import net.hordeslop.studio.domain.SummaryIndicator
import net.hordeslop.studio.domain.SummaryIndicatorTone
import net.hordeslop.studio.domain.TemplatePrompts
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.service.NotificationPermissionHelper
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.components.CollapsibleSectionHeader
import net.hordeslop.studio.ui.components.ConfirmDeleteDialog
import net.hordeslop.studio.ui.components.HordeCheckboxRow
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.rememberFocusGuard
import net.hordeslop.studio.ui.components.rememberFocusGuardedDraftState
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeToastBanner
import net.hordeslop.studio.ui.components.PasteGenerationUrlDialog
import net.hordeslop.studio.ui.components.launchActivityForDestination
import net.hordeslop.studio.ui.theme.HordeColors
import net.hordeslop.studio.ui.theme.sliderZoneColor
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    vm: MainViewModel,
    studio: StudioUiState,
    settings: AppSettings,
    history: List<PromptRecord>,
    jobs: List<HordeJob>,
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isWideLayout = config.screenWidthDp >= 600
    val isTablet = config.screenWidthDp >= 720

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* state handled by system settings/helper */ },
    )
    val requestNotificationPermissionIfNeeded = {
        if (!settings.notificationPromptShown &&
            NotificationPermissionHelper.isPermissionRequired() &&
            !NotificationPermissionHelper.hasRuntimePermission(context)
        ) {
            vm.setNotificationPromptShown(true)
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val sections by vm.collapsibleSections.collectAsStateWithLifecycle()
    val stylesPickerFilter by vm.stylesPickerFilter.collectAsStateWithLifecycle()
    val modelsPickerFilter by vm.modelsPickerFilter.collectAsStateWithLifecycle()
    val sharedKeyStatus by vm.sharedKeyStatus.collectAsStateWithLifecycle()

    var showHistoryModalMode by remember { mutableStateOf<String?>(null) } // "history" | "favorites" | null
    var promptFocused by remember { mutableStateOf(false) }
    var negativePromptFocused by remember { mutableStateOf(false) }
    val fieldAlpha: (String, Float) -> Float = { key, base ->
        if (key in studio.omittedRequestFields) base * 0.45f else base
    }
    fun maybeShowPromptExpandTip() {
        if (!settings.promptExpandTipShown) {
            vm.markPromptExpandTipShown()
            vm.showToast("Tip: Tap the expand icon inside the prompt box to switch between Focus, Always, or Never expand.")
        }
    }
    var showPasteUrlDialog by remember { mutableStateOf(false) }
    var pasteUrlInitialText by remember { mutableStateOf("") }
    var pasteUrlAllowRawText by remember { mutableStateOf(false) }
    var showModelModal by remember { mutableStateOf(false) }
    var showStylesModal by remember { mutableStateOf(false) }
    var showSizeModal by remember { mutableStateOf(false) }
    var civitaiSearchTab by remember { mutableStateOf<String?>(null) } // "lora" | "ti" | "favorites" | null
    var loraDetailTarget by remember { mutableStateOf<AttachedLora?>(null) }
    var tiDetailTarget by remember { mutableStateOf<AttachedTi?>(null) }
    var inspectedStyleLora by remember { mutableStateOf<AttachedLora?>(null) }
    var inspectedStyleTi by remember { mutableStateOf<AttachedTi?>(null) }
    var previewDetailTarget by remember { mutableStateOf<PreviewDetailTarget?>(null) }
    var pendingCivitaiLinkUrl by remember { mutableStateOf<String?>(null) }
    var activeCivitaiWebViewUrl by remember { mutableStateOf<String?>(null) }
    var sharedFavNsfwFilter by rememberSaveable { mutableStateOf(TriStateNsfwFilter.BOTH) }
    var loraFilterState by remember { mutableStateOf(CivitaiTabFilterState()) }
    var tiFilterState by remember { mutableStateOf(CivitaiTabFilterState()) }
    var lastDefaultInitModelsKey by remember { mutableStateOf<String?>(null) }
    var editingFavorite by remember { mutableStateOf<AssetFavorite?>(null) }
    var pendingRemoveFavorite by remember { mutableStateOf<AssetFavorite?>(null) }
    var pendingRawReviewPayloads by remember { mutableStateOf<List<String>?>(null) }
    var viewOnlyRawJsonPayloads by remember { mutableStateOf<List<String>?>(null) }

    val assetFavorites by vm.assetFavorites.collectAsState()
    val favoritePreviews by vm.favoritePreviews.collectAsState()
    var revealedCivitaiPreviewUrls by rememberSaveable { mutableStateOf(setOf<String>()) }

    fun revealCivitaiPreview(preview: CivitaiPreview) {
        revealedCivitaiPreviewUrls = revealedCivitaiPreviewUrls + preview.url
    }

    fun openFavoriteDetails(fav: AssetFavorite) {
        when (fav) {
            is AssetFavorite.Lora -> {
                loraDetailTarget = AssetFavoritePolicy.resolveLoraDetailTarget(
                    favorite = fav,
                    attachedLoras = studio.loras,
                    catalogLoras = studio.civitaiResultsLoras,
                )
            }
            is AssetFavorite.TextualInversion -> {
                tiDetailTarget = AssetFavoritePolicy.resolveTiDetailTarget(
                    favorite = fav,
                    attachedTis = studio.tis,
                    catalogTis = studio.civitaiResultsTis,
                )
            }
        }
    }

    fun openCivitaiBrowser(tab: String) {
        val modelsKey = studio.selectedModels.joinToString("|")
        if (modelsKey != lastDefaultInitModelsKey) {
            val loraDefaults = CivitaiModelFilterDefaults.resolveDefaultFilters(studio.selectedModels, studio.models, "lora")
            val tiDefaults = CivitaiModelFilterDefaults.resolveDefaultFilters(studio.selectedModels, studio.models, "ti")
            loraFilterState = loraFilterState.copy(
                allModels = loraDefaults.allModels,
                groupIds = loraDefaults.selectedGroupIds,
            )
            tiFilterState = tiFilterState.copy(
                allModels = tiDefaults.allModels,
                groupIds = tiDefaults.selectedGroupIds,
            )
            lastDefaultInitModelsKey = modelsKey
        }
        civitaiSearchTab = tab
    }

    fun openCivitaiUrl(url: String) {
        when (settings.civitaiLinkPreference) {
            CivitaiLinkOpenPreference.ASK -> pendingCivitaiLinkUrl = url
            CivitaiLinkOpenPreference.WEBVIEW -> activeCivitaiWebViewUrl = url
            CivitaiLinkOpenPreference.BROWSER -> {
                if (!GenerationUrlParser.forwardToBrowser(context, url)) {
                    vm.showToast("No external browser available")
                }
            }
        }
    }

    val primaryModel = studio.primaryModel
    val activeStyle = studio.activeStyle
    val activeNonEmptyStyles = studio.activeStyles.filter { it.id != "none" }
    val isMultiStyle = studio.multiStyleEnabled && activeNonEmptyStyles.size > 1
    val enabledParamAlpha = if (isMultiStyle) 0.90f else 1.0f
    val sizeResolution = studio.resolveSize(sizeLockEnabled = settings.lockStyleSize)
    val sizeLocked = sizeResolution.isLocked
    val supportsClipSkip = remember(studio.selectedModels, studio.models) {
        ModelBaselines.supportsClipSkip(studio.selectedModels, studio.models)
    }
    val modelLocked = studio.isFieldLocked(StyleFieldLock.MODEL)
    val stepsLocked = studio.isFieldLocked(StyleFieldLock.STEPS)
    val cfgLocked = studio.isFieldLocked(StyleFieldLock.CFG)
    val clipSkipLocked = supportsClipSkip && studio.isFieldLocked(StyleFieldLock.CLIP_SKIP)
    val samplerLocked = studio.isFieldLocked(StyleFieldLock.SAMPLER)
    val schedulerLocked = studio.isFieldLocked(StyleFieldLock.SCHEDULER)
    val lockedStudioFields = remember(
        studio.activeStyles,
        studio.selectedModels,
        studio.steps,
        studio.cfg,
        studio.clipSkip,
        studio.sampler,
        studio.scheduler,
        sizeResolution,
        supportsClipSkip,
        modelLocked,
        stepsLocked,
        cfgLocked,
        clipSkipLocked,
        samplerLocked,
        schedulerLocked,
    ) {
        resolveLockedStudioFields(
            studio = studio,
            sizeResolution = sizeResolution,
            supportsClipSkip = supportsClipSkip,
            modelLocked = modelLocked,
            stepsLocked = stepsLocked,
            cfgLocked = cfgLocked,
            clipSkipLocked = clipSkipLocked,
            samplerLocked = samplerLocked,
            schedulerLocked = schedulerLocked,
        )
    }
    val inFlightEmbeddedCount = remember(jobs) {
        jobs.count { job ->
            job.authSource == JobAuthSource.EMBEDDED_SHARED &&
                job.status.isRunnable &&
                job.status != JobStatus.LOCAL_QUEUED
        }
    }
    val sharedKeyLimitViolation = remember(
        sharedKeyStatus,
        sizeResolution.width,
        sizeResolution.height,
        studio.steps,
        studio.imageCount,
        inFlightEmbeddedCount,
    ) {
        if (!sharedKeyStatus.isActiveForGeneration) {
            null
        } else {
            val serverViolation = SharedKeyPolicy.checkImageRequestLimits(
                metadata = sharedKeyStatus.metadata,
                width = sizeResolution.width,
                height = sizeResolution.height,
                steps = studio.steps,
                imageCount = studio.imageCount,
            )
            val appViolation = if (sharedKeyStatus.isEmbeddedActive) {
                SharedKeyPolicy.checkEmbeddedAppLimits(
                    limits = sharedKeyStatus.embeddedLimits,
                    usesCount = sharedKeyStatus.embeddedUsesCount,
                    inFlightEmbeddedCount = inFlightEmbeddedCount,
                )
            } else {
                null
            }
            val reasons = (serverViolation?.reasons.orEmpty() + appViolation?.reasons.orEmpty()).distinct()
            if (reasons.isEmpty()) null else SharedKeyLimitViolation(reasons)
        }
    }

    LaunchedEffect(Unit) {
        vm.refreshQueueTracking()
    }

    val renderGenerateBlock: @Composable (Boolean) -> Unit = { isPinnedTop ->
        GenerateActionBar(
            imageCount = studio.imageCount,
            onChangeCount = vm::updateImageCount,
            onResetAll = vm::resetAllParametersToDefaults,
            onViewJson = { viewOnlyRawJsonPayloads = vm.prepareRawSubmissionPayloads() },
            onGenerate = {
                if (studio.prompt.isBlank()) {
                    vm.showToast("Enter a prompt first")
                } else {
                    requestNotificationPermissionIfNeeded()
                    if (settings.showRawRequestReview) {
                        pendingRawReviewPayloads = vm.prepareRawSubmissionPayloads()
                    } else {
                        vm.submitGenerate()
                    }
                }
            },
            isWideLayout = isWideLayout,
            isPinnedTop = isPinnedTop,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (settings.generateButtonPlacement == GenerateButtonPlacement.TOP) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HordeColors.BarSurface)
                    .border(1.dp, HordeColors.BorderSubtle)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                renderGenerateBlock(true)
            }
        }

        if (sharedKeyLimitViolation != null) {
            SharedKeyLimitWarningBanner(
                violation = sharedKeyLimitViolation,
                autoOverflowEnabled = sharedKeyStatus.autoOverflow,
                switchActionLabel = if (AuthMode.inferFromKey(settings.hordeApiKey) == AuthMode.USER_KEY) {
                    "Use Personal Key"
                } else {
                    "Use Anonymous"
                },
                onSwitchToPersonalKey = { vm.setSharedKeyEnabled(false) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HordeToastBanner(
                message = studio.toastMessage,
                onClear = vm::clearToast,
                borderColor = HordeColors.TealPrimary.copy(alpha = 0.4f),
            )

            // 1. Prompt Section (inline auto-growing editors with bottom-right actions and tri-state expand mode)
            StudioCard(modifier = Modifier.testTag("studio_section_prompt")) {
                CollapsibleSectionHeader(
                    title = "Prompt",
                    collapsed = sections.studioPromptCollapsed,
                    onToggle = {
                        vm.updateCollapsibleSections { it.copy(studioPromptCollapsed = !it.studioPromptCollapsed) }
                    },
                    headerTestTag = "studio_header_prompt",
                    trailing = {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SmallHeaderChip(
                                label = "Link",
                                icon = { Icon(Icons.Outlined.Link, null, modifier = Modifier.size(14.dp), tint = HordeColors.TealSoft) },
                                modifier = Modifier.testTag("studio_paste_url_button"),
                                onClick = {
                                    pasteUrlInitialText = ""
                                    pasteUrlAllowRawText = false
                                    showPasteUrlDialog = true
                                },
                            )
                            SmallHeaderChip(
                                label = "Reset",
                                icon = { Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(14.dp), tint = HordeColors.TextSecondary) },
                                onClick = vm::resetPromptToTemplate,
                            )
                            SmallHeaderChip(
                                label = "Favorites",
                                icon = { Icon(Icons.Outlined.StarBorder, null, modifier = Modifier.size(14.dp), tint = HordeColors.AmberText) },
                                modifier = Modifier.testTag("studio_favorites_button"),
                                onClick = { showHistoryModalMode = "favorites" },
                            )
                            SmallHeaderChip(
                                label = "History",
                                icon = { Icon(Icons.Outlined.History, null, modifier = Modifier.size(14.dp), tint = HordeColors.TextSecondary) },
                                modifier = Modifier.testTag("studio_history_button"),
                                onClick = { showHistoryModalMode = "history" },
                            )
                        }
                    },
                )
                if (!sections.studioPromptCollapsed) {
                    InlineAutoGrowingPromptBox(
                        value = studio.prompt,
                        onValueChange = vm::updatePrompt,
                        placeholder = "Describe image...",
                        minLines = 3,
                        collapsedMaxLines = 5,
                        expandMode = settings.promptExpandMode,
                        focused = promptFocused,
                        onFocusedChange = { promptFocused = it },
                        overflowLineThreshold = 4,
                        overflowCharThreshold = 220,
                        onOverflowOrToggleTip = ::maybeShowPromptExpandTip,
                        onCycleExpandMode = { vm.setPromptExpandMode(settings.promptExpandMode.next()) },
                        onCopy = { vm.copyText("prompt", studio.prompt) },
                        onPaste = {
                            val pasted = ClipboardHelper.readPrimaryText(context) ?: return@InlineAutoGrowingPromptBox
                            val parsedLink = GenerationUrlParser.parseString(pasted)
                            if (parsedLink?.hasMetadata == true) {
                                pasteUrlInitialText = parsedLink.originalUrl
                                pasteUrlAllowRawText = true
                                showPasteUrlDialog = true
                            } else {
                                vm.updatePrompt(pasted)
                            }
                        },
                        onClear = { vm.updatePrompt("") },
                        inputTestTag = "studio_prompt_input",
                        actionsTestTag = "studio_prompt_inline_actions",
                        expandButtonTestTag = "studio_prompt_expand_mode_button",
                        expandButtonDescription = "Prompt expand: ${settings.promptExpandMode.label}",
                        copyDescription = "Copy",
                        pasteDescription = "Paste",
                        clearDescription = "Clear",
                        modifier = Modifier.alpha(fieldAlpha("prompt", 1f)),
                    )

                    InlineAutoGrowingPromptBox(
                        value = studio.negativePrompt,
                        onValueChange = vm::updateNegativePrompt,
                        placeholder = "Negative prompt...",
                        minLines = 2,
                        collapsedMaxLines = 3,
                        expandMode = settings.promptExpandMode,
                        focused = negativePromptFocused,
                        onFocusedChange = { negativePromptFocused = it },
                        overflowLineThreshold = 2,
                        overflowCharThreshold = 140,
                        onOverflowOrToggleTip = ::maybeShowPromptExpandTip,
                        onCycleExpandMode = { vm.setPromptExpandMode(settings.promptExpandMode.next()) },
                        onCopy = { vm.copyText("negative", studio.negativePrompt) },
                        onPaste = {
                            ClipboardHelper.readPrimaryText(context)?.let(vm::updateNegativePrompt)
                        },
                        onClear = { vm.updateNegativePrompt("") },
                        inputTestTag = "studio_negative_prompt_input",
                        actionsTestTag = "studio_negative_prompt_inline_actions",
                        expandButtonTestTag = "studio_negative_prompt_expand_mode_button",
                        expandButtonDescription = "Negative prompt expand: ${settings.promptExpandMode.label}",
                        copyDescription = "Copy negative prompt",
                        pasteDescription = "Paste negative prompt",
                        clearDescription = "Clear negative prompt",
                        copyButtonTestTag = "studio_negative_prompt_copy_button",
                        pasteButtonTestTag = "studio_negative_prompt_paste_button",
                        clearButtonTestTag = "studio_negative_prompt_clear_button",
                        modifier = Modifier.alpha((if (studio.cfg <= 1f) 0.45f else 1f) * fieldAlpha("prompt", 1f)),
                    )
                }
            }

            // 2. Styles & Models + Selected Size Readout (compact titleless single row on wide screens)
            StudioCard(modifier = Modifier.testTag("studio_section_models")) {
                val renderStylePicker: @Composable () -> Unit = {
                    PickerRowButton(
                        label = "Style",
                        value = when {
                            activeNonEmptyStyles.size > 1 -> "${activeNonEmptyStyles.first().name} +${activeNonEmptyStyles.size - 1}"
                            activeNonEmptyStyles.size == 1 -> activeNonEmptyStyles.first().name
                            else -> activeStyle?.name ?: "Raw Prompt"
                        },
                        locked = false,
                        onClick = { showStylesModal = true },
                    )
                }
                val renderModelsPicker: @Composable () -> Unit = {
                    Box(modifier = Modifier.alpha(fieldAlpha("models", if (!studio.isFieldLocked(StyleFieldLock.MODEL)) 1.0f else 0.55f))) {
                        PickerRowButton(
                            label = "Models",
                            value = if (studio.selectedModels.size == 1) studio.selectedModels.first()
                            else "${studio.selectedModels.first()} +${studio.selectedModels.size - 1}",
                            locked = studio.isFieldLocked(StyleFieldLock.MODEL),
                            modifier = Modifier.testTag("studio_models_picker_button"),
                            onClick = { showModelModal = true },
                        )
                    }
                }
                val renderSizePicker: @Composable () -> Unit = {
                    val sizeOmittedAlpha = if ("width" in studio.omittedRequestFields || "height" in studio.omittedRequestFields) 0.45f else 1f
                    Box(modifier = Modifier.alpha(sizeResolution.parameterAlpha * sizeOmittedAlpha).testTag("studio_size_picker_box")) {
                        PickerRowButton(
                            label = "Size",
                            value = "${sizeResolution.width} × ${sizeResolution.height} · ${SizeMathEngine.formatAspectRatioLabel(sizeResolution.width, sizeResolution.height)} · ${SizeMathEngine.formatMegapixels(sizeResolution.width, sizeResolution.height)}",
                            locked = sizeLocked,
                            lockIcon = sizeResolution.isAnyLocked,
                            modifier = Modifier.testTag("studio_size_picker_button"),
                            onClick = { if (!sizeLocked) showSizeModal = true },
                        )
                    }
                }
                val modelAvailability = remember(
                    studio.selectedModels,
                    studio.models,
                    studio.loadingModels,
                    studio.modelsAvailabilityStale,
                ) {
                    HordeModelAvailability.summarizeSelectedModels(
                        selectedModels = studio.selectedModels,
                        availableModels = studio.models,
                        loading = studio.loadingModels,
                        isStale = studio.modelsAvailabilityStale,
                    )
                }
                val renderAvailabilityRow: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = modelAvailability.text,
                            fontSize = 11.sp,
                            color = when {
                                modelAvailability.isWarning -> HordeColors.AmberText
                                modelAvailability.isPositive -> HordeColors.TealSoft
                                else -> HordeColors.TextMuted
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_selected_models_availability"),
                        )
                        if (studio.modelsAvailabilityStale && !studio.loadingModels) {
                            HordeTextButton(
                                tooltip = "Retry loading live model worker counts",
                                onClick = { vm.refreshCatalogs(force = true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("studio_models_retry_button"),
                            ) {
                                Text(
                                    text = "Retry",
                                    fontSize = 11.sp,
                                    color = HordeColors.AmberText,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                if (isWideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("studio_wide_pickers_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) { renderStylePicker() }
                        if (!modelLocked) {
                            Box(modifier = Modifier.weight(1f)) { renderModelsPicker() }
                        }
                        if (!sizeLocked) {
                            Box(modifier = Modifier.weight(1f)) { renderSizePicker() }
                        }
                    }
                    renderAvailabilityRow()
                } else {
                    CollapsibleSectionHeader(
                        title = "Style & Models",
                        collapsed = sections.studioModelsCollapsed,
                        onToggle = {
                            vm.updateCollapsibleSections { it.copy(studioModelsCollapsed = !it.studioModelsCollapsed) }
                        },
                        headerTestTag = "studio_header_models",
                    )
                    if (!sections.studioModelsCollapsed) {
                        renderStylePicker()
                        if (!modelLocked) {
                            renderModelsPicker()
                        }
                        renderAvailabilityRow()
                        if (!sizeLocked) {
                            renderSizePicker()
                        }
                    }
                }
            }

            // 3. Sampling & Collapsible Advanced
            StudioCard(modifier = Modifier.testTag("studio_section_sampling")) {
                CollapsibleSectionHeader(
                    title = "Sampling",
                    collapsed = sections.studioSamplingCollapsed,
                    onToggle = {
                        vm.updateCollapsibleSections { it.copy(studioSamplingCollapsed = !it.studioSamplingCollapsed) }
                    },
                    headerTestTag = "studio_header_sampling",
                )
                if (!sections.studioSamplingCollapsed) {
                    // Steps (Logarithmic 1..50 centered on suggested range, manual up to 100)
                    val stepsZone = SliderMath.stepsZone(studio.steps, primaryModel.suggestedMinSteps, primaryModel.suggestedMaxSteps)
                    // CFG (Logarithmic 1..20 centered on suggested range)
                    val cfgZone = SliderMath.cfgZone(studio.cfg, primaryModel.suggestedMinCfg, primaryModel.suggestedMaxCfg)
                    val renderStepsSlider: @Composable () -> Unit = {
                        Box(modifier = Modifier.alpha(fieldAlpha("steps", if (studio.isFieldLocked(StyleFieldLock.STEPS)) 0.7f else enabledParamAlpha))) {
                            LogIntSliderRow(
                                label = "Steps",
                                value = studio.steps,
                                sliderPosition = SliderMath.stepsToSlider(
                                    steps = studio.steps,
                                    suggestedMinSteps = primaryModel.suggestedMinSteps,
                                    suggestedMaxSteps = primaryModel.suggestedMaxSteps,
                                ),
                                onSliderChange = { pos ->
                                    vm.updateSteps(
                                        SliderMath.sliderToSteps(
                                            t = pos,
                                            suggestedMinSteps = primaryModel.suggestedMinSteps,
                                            suggestedMaxSteps = primaryModel.suggestedMaxSteps,
                                        ),
                                    )
                                },
                                onManualChange = vm::updateSteps,
                                minVal = 1,
                                maxVal = SliderMath.STEPS_MANUAL_MAX,
                                zone = stepsZone,
                                enabled = !studio.isFieldLocked(StyleFieldLock.STEPS),
                            )
                        }
                    }
                    val renderCfgSlider: @Composable () -> Unit = {
                        Box(modifier = Modifier.alpha(fieldAlpha("cfg_scale", if (studio.isFieldLocked(StyleFieldLock.CFG)) 0.7f else enabledParamAlpha))) {
                            LogFloatSliderRow(
                                label = "CFG Scale",
                                value = studio.cfg,
                                sliderPosition = SliderMath.cfgToSlider(
                                    cfg = studio.cfg,
                                    suggestedMinCfg = primaryModel.suggestedMinCfg,
                                    suggestedMaxCfg = primaryModel.suggestedMaxCfg,
                                ),
                                onSliderChange = { pos ->
                                    vm.updateCfg(
                                        SliderMath.sliderToCfg(
                                            t = pos,
                                            suggestedMinCfg = primaryModel.suggestedMinCfg,
                                            suggestedMaxCfg = primaryModel.suggestedMaxCfg,
                                        ),
                                    )
                                },
                                onManualChange = vm::updateCfg,
                                decimals = 1,
                                zone = cfgZone,
                                enabled = !studio.isFieldLocked(StyleFieldLock.CFG),
                            )
                        }
                    }
                    if (isWideLayout) {
                        if (!stepsLocked && !cfgLocked) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(modifier = Modifier.weight(1f)) { renderStepsSlider() }
                                Box(modifier = Modifier.weight(1f)) { renderCfgSlider() }
                            }
                        } else if (!stepsLocked) {
                            renderStepsSlider()
                        } else if (!cfgLocked) {
                            renderCfgSlider()
                        }
                    } else {
                        if (!stepsLocked) renderStepsSlider()
                        if (!cfgLocked) renderCfgSlider()
                    }
                    val primaryKind = remember(primaryModel) { ModelBaselines.classifyModel(primaryModel) }
                    val preferClipSkipTop = primaryKind == ModelBaselineKind.PONY ||
                        primaryKind == ModelBaselineKind.ILLUSTRIOUS ||
                        primaryKind == ModelBaselineKind.NOOBAI
                    val showClipSkipBesideSampler = supportsClipSkip && (!studio.clipSkipInAdvanced || preferClipSkipTop)
                    val clipZone = SliderMath.clipSkipZone(studio.clipSkip)
                    val renderClipSkipSlider: @Composable () -> Unit = {
                        Box(modifier = Modifier.alpha(fieldAlpha("clip_skip", if (studio.isFieldLocked(StyleFieldLock.CLIP_SKIP)) 0.7f else enabledParamAlpha))) {
                            LinearIntSliderRow(
                                label = "Clip Skip",
                                value = studio.clipSkip,
                                minVal = SliderMath.CLIP_SKIP_MIN,
                                maxVal = SliderMath.CLIP_SKIP_MAX,
                                onValueChange = vm::updateClipSkip,
                                zone = clipZone,
                                enabled = !studio.isFieldLocked(StyleFieldLock.CLIP_SKIP),
                            )
                        }
                    }
                    val renderSchedulerDropdown: @Composable () -> Unit = {
                        Box(modifier = Modifier.alpha(fieldAlpha("scheduler", if (studio.isFieldLocked(StyleFieldLock.SCHEDULER)) 0.7f else enabledParamAlpha))) {
                            DropdownFieldRow(
                                label = "Scheduler",
                                selected = studio.scheduler,
                                options = HordeConstants.OFFICIAL_SCHEDULERS,
                                enabled = !studio.isFieldLocked(StyleFieldLock.SCHEDULER),
                                onSelect = vm::updateScheduler,
                            )
                        }
                    }
                    val renderSamplerDropdown: @Composable () -> Unit = {
                        Box(modifier = Modifier.alpha(fieldAlpha("sampler_name", if (studio.isFieldLocked(StyleFieldLock.SAMPLER)) 0.7f else enabledParamAlpha))) {
                            DropdownFieldRow(
                                label = "Sampler",
                                selected = studio.sampler,
                                options = if (studio.showAllSamplers) {
                                    studio.allSamplers
                                } else {
                                    studio.recommendedSamplers
                                },
                                enabled = !studio.isFieldLocked(StyleFieldLock.SAMPLER),
                                onSelect = vm::updateSampler,
                                trailingHeaderAction = {
                                    Text(
                                        text = if (studio.showAllSamplers) "Recommended" else "All samplers",
                                        fontSize = 11.sp,
                                        color = if (studio.isFieldLocked(StyleFieldLock.SAMPLER)) HordeColors.TextMuted else HordeColors.TealSoft,
                                        modifier = Modifier.clickable(enabled = !studio.isFieldLocked(StyleFieldLock.SAMPLER)) {
                                            vm.toggleAllSamplers()
                                        },
                                    )
                                },
                            )
                        }
                    }
                    val showClipSkipInSampling = showClipSkipBesideSampler && !clipSkipLocked
                    val showSamplingTopDivider = if (isWideLayout) {
                        !stepsLocked || !cfgLocked || !samplerLocked || showClipSkipInSampling
                    } else {
                        !stepsLocked || !cfgLocked || !samplerLocked || (supportsClipSkip && !studio.clipSkipInAdvanced && !clipSkipLocked)
                    }
                    if (isWideLayout) {
                        if (!samplerLocked && showClipSkipInSampling) {
                            Row(
                                modifier = Modifier.fillMaxWidth().testTag("studio_wide_sampler_pair_row"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Box(modifier = Modifier.weight(1f)) { renderSamplerDropdown() }
                                Box(modifier = Modifier.weight(1f)) { renderClipSkipSlider() }
                            }
                        } else if (!samplerLocked) {
                            Box(modifier = Modifier.fillMaxWidth().testTag("studio_wide_sampler_pair_row")) {
                                renderSamplerDropdown()
                            }
                        } else if (showClipSkipInSampling) {
                            Box(modifier = Modifier.fillMaxWidth().testTag("studio_wide_sampler_pair_row")) {
                                renderClipSkipSlider()
                            }
                        }
                    } else {
                        if (supportsClipSkip && !studio.clipSkipInAdvanced && !clipSkipLocked) {
                            renderClipSkipSlider()
                        }
                        if (!samplerLocked) {
                            renderSamplerDropdown()
                        }
                    }

                    if (showSamplingTopDivider) {
                        HorizontalDivider(color = HordeColors.BorderSubtle)
                    }

                    val supportsHiresFix = remember(studio.primaryModel) {
                        HordeConstants.supportsHiresFix(studio.primaryModel)
                    }
                    val supportsTransparent = remember(studio.primaryModel) {
                        HordeConstants.supportsTransparentGeneration(studio.primaryModel)
                    }
                    val advancedSummary = remember(
                        studio.seed,
                        studio.scheduler,
                        studio.clipSkip,
                        supportsClipSkip,
                        studio.clipSkipInAdvanced,
                        studio.nsfw,
                        studio.censorNsfw,
                        studio.hiresFix,
                        supportsHiresFix,
                        studio.transparent,
                        supportsTransparent,
                    ) {
                        StudioSectionSummaryFormatter.formatAdvanced(
                            seed = studio.seed,
                            scheduler = studio.scheduler,
                            clipSkip = studio.clipSkip,
                            supportsClipSkip = supportsClipSkip,
                            clipSkipInAdvanced = studio.clipSkipInAdvanced,
                            nsfw = studio.nsfw,
                            censorNsfw = studio.censorNsfw,
                            hiresFix = studio.hiresFix,
                            supportsHiresFix = supportsHiresFix,
                            transparent = studio.transparent,
                            supportsTransparent = supportsTransparent,
                        )
                    }
                    // Collapsible Advanced Section (shared & optionally persisted state)
                    CollapsibleSectionHeader(
                        title = "Advanced",
                        collapsed = sections.studioAdvancedCollapsed,
                        onToggle = {
                            vm.updateCollapsibleSections {
                                it.copy(studioAdvancedCollapsed = !it.studioAdvancedCollapsed)
                            }
                        },
                        headerTestTag = "studio_header_advanced",
                        iconAtEnd = true,
                        collapsedSummary = advancedSummary,
                    )

                    if (!sections.studioAdvancedCollapsed) {
                        if (isWideLayout) {
                            if (!schedulerLocked) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    SeedInputField(
                                        seed = studio.seed,
                                        enabled = true,
                                        onSeedChange = vm::updateSeed,
                                        modifier = Modifier.weight(1f).alpha(fieldAlpha("seed", 1f)),
                                    )
                                    Box(modifier = Modifier.weight(1f)) { renderSchedulerDropdown() }
                                }
                            } else {
                                SeedInputField(
                                    seed = studio.seed,
                                    enabled = true,
                                    onSeedChange = vm::updateSeed,
                                    modifier = Modifier.fillMaxWidth().alpha(fieldAlpha("seed", 1f)),
                                )
                            }
                            if (supportsClipSkip && !showClipSkipBesideSampler && !clipSkipLocked) {
                                renderClipSkipSlider()
                            }
                        } else {
                            SeedInputField(
                                seed = studio.seed,
                                enabled = true,
                                onSeedChange = vm::updateSeed,
                                modifier = Modifier.fillMaxWidth().alpha(fieldAlpha("seed", 1f)),
                            )
                            if (!schedulerLocked) {
                                renderSchedulerDropdown()
                            }
                            if (supportsClipSkip && studio.clipSkipInAdvanced && !clipSkipLocked) {
                                renderClipSkipSlider()
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HordeCheckboxRow(
                                label = "Allow NSFW",
                                checked = studio.nsfw,
                                onCheckedChange = vm::updateNsfw,
                                testTag = "studio_allow_nsfw_checkbox",
                                modifier = Modifier.weight(1f).alpha(fieldAlpha("nsfw", 1f)),
                            )
                            HordeCheckboxRow(
                                label = "Censor NSFW",
                                checked = studio.censorNsfw,
                                onCheckedChange = vm::updateCensorNsfw,
                                testTag = "studio_censor_nsfw_checkbox",
                                modifier = Modifier.weight(1f).alpha(fieldAlpha("censor_nsfw", 1f)),
                            )
                        }
                        if (supportsHiresFix || supportsTransparent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (supportsHiresFix) {
                                    HordeCheckboxRow(
                                        label = "Hires-Fix",
                                        checked = studio.hiresFix,
                                        onCheckedChange = vm::updateHiresFix,
                                        testTag = "studio_hires_fix_checkbox",
                                        modifier = Modifier.weight(1f).alpha(fieldAlpha("hires_fix", 1f)),
                                    )
                                }
                                // TODO: Move Transparent generation to a dedicated Workflows section with QR codes.
                                if (supportsTransparent) {
                                    HordeCheckboxRow(
                                        label = "Transparent",
                                        checked = studio.transparent,
                                        onCheckedChange = vm::updateTransparent,
                                        testTag = "studio_transparent_checkbox_row",
                                        modifier = Modifier.weight(1f),
                                    )
                                } else if (supportsHiresFix) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                    }
                    // Locked settings belong to Sampling, immediately below Advanced.
                    if (lockedStudioFields.isNotEmpty()) {
                        HorizontalDivider(
                            color = HordeColors.BorderSubtle,
                            modifier = Modifier.testTag("studio_advanced_locked_settings_divider"),
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().testTag("studio_section_locked_settings"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CollapsibleSectionHeader(
                                title = "Locked Settings",
                                collapsed = sections.studioLockedSettingsCollapsed,
                                onToggle = {
                                    vm.updateCollapsibleSections {
                                        it.copy(studioLockedSettingsCollapsed = !it.studioLockedSettingsCollapsed)
                                    }
                                },
                                headerTestTag = "studio_header_locked_settings",
                                iconAtEnd = true,
                                collapsedSummary = buildList {
                                    add(
                                        SummaryIndicator(
                                            text = "${lockedStudioFields.size} locked",
                                            tone = SummaryIndicatorTone.DISABLED,
                                        ),
                                    )
                                    lockedStudioFields.forEach { field ->
                                        add(SummaryIndicator(text = field.summaryTitle, tone = SummaryIndicatorTone.DISABLED))
                                    }
                                },
                            )
                            if (!sections.studioLockedSettingsCollapsed) {
                                if (isWideLayout) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("studio_wide_locked_settings_grid"),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        lockedStudioFields.chunked(2).forEachIndexed { rowIndex, rowFields ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("studio_wide_locked_settings_row_$rowIndex"),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                rowFields.forEach { field ->
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        LockedSettingReadOnlyRow(field = field)
                                                    }
                                                }
                                                if (rowFields.size == 1) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        lockedStudioFields.forEach { field ->
                                            LockedSettingReadOnlyRow(field = field)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = HordeColors.BorderSubtle)
                    val postProcessingSummary = remember(
                        studio.faceFixer,
                        studio.faceFixerStrength,
                        studio.upscaler,
                        studio.stripBackground,
                    ) {
                        StudioSectionSummaryFormatter.formatPostProcessing(
                            faceFixer = studio.faceFixer,
                            faceFixerStrength = studio.faceFixerStrength,
                            upscaler = studio.upscaler,
                            stripBackground = studio.stripBackground,
                        )
                    }
                    // Collapsible Post-Processing Section
                    CollapsibleSectionHeader(
                        title = "Post-Processing",
                        collapsed = sections.studioPostProcessingCollapsed,
                        onToggle = {
                            vm.updateCollapsibleSections {
                                it.copy(studioPostProcessingCollapsed = !it.studioPostProcessingCollapsed)
                            }
                        },
                        headerTestTag = "studio_header_post_processing",
                        iconAtEnd = true,
                        collapsedSummary = postProcessingSummary,
                    )
                    if (!sections.studioPostProcessingCollapsed) {
                        val renderFaceFixer: @Composable () -> Unit = {
                            Box(modifier = Modifier.alpha(fieldAlpha("post_processing", 1f))) {
                                DropdownFieldRow(
                                    label = "Face Fixer",
                                    selected = studio.faceFixer ?: "None",
                                    options = listOf("None") + HordeConstants.FACE_FIXER_POST_PROCESSORS,
                                    enabled = true,
                                    onSelect = { selected ->
                                        vm.updateFaceFixer(if (selected == "None") null else selected)
                                    },
                                )
                            }
                        }
                        val renderFaceFixerStrength: @Composable () -> Unit = {
                            Box(modifier = Modifier.alpha(fieldAlpha("facefixer_strength", 1f))) {
                                LinearFloatSliderRow(
                                    label = "Face Fixer Strength",
                                    value = studio.faceFixerStrength,
                                    minVal = 0f,
                                    maxVal = 1f,
                                    step = 0.05f,
                                    onValueChange = vm::updateFaceFixerStrength,
                                    decimals = 2,
                                    zone = SliderZone.NORMAL,
                                    enabled = true,
                                )
                            }
                        }
                        val renderUpscaler: @Composable () -> Unit = {
                            Box(modifier = Modifier.alpha(fieldAlpha("post_processing", 1f))) {
                                DropdownFieldRow(
                                    label = "Upscaler",
                                    selected = studio.upscaler ?: "None",
                                    options = listOf("None") + HordeConstants.UPSCALER_POST_PROCESSORS,
                                    enabled = true,
                                    onSelect = { selected ->
                                        vm.updateUpscaler(if (selected == "None") null else selected)
                                    },
                                )
                            }
                        }
                        val renderStripBackground: @Composable () -> Unit = {
                            HordeCheckboxRow(
                                label = "Strip Background",
                                checked = studio.stripBackground,
                                onCheckedChange = vm::updateStripBackground,
                                testTag = "studio_strip_background_row",
                                modifier = Modifier.fillMaxWidth().alpha(fieldAlpha("post_processing", 1f)),
                            )
                        }
                        if (isWideLayout) {
                            Column(
                                modifier = Modifier.fillMaxWidth().testTag("studio_wide_post_processing_row"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().testTag("studio_wide_post_processing_face_row"),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { renderFaceFixer() }
                                    Box(modifier = Modifier.weight(1f)) { renderFaceFixerStrength() }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().testTag("studio_wide_post_processing_upscale_row"),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { renderUpscaler() }
                                    Box(modifier = Modifier.weight(1f)) { renderStripBackground() }
                                }
                            }
                        } else {
                            renderFaceFixer()
                            renderFaceFixerStrength()
                            renderUpscaler()
                            renderStripBackground()
                        }
                    }
                    HorizontalDivider(color = HordeColors.BorderSubtle)
                    val hordeSettingsSummary = remember(
                        studio.trustedWorkers,
                        studio.slowWorkers,
                        studio.extraSlowWorkers,
                        studio.allowDowngrade,
                        studio.replacementFilter,
                    ) {
                        StudioSectionSummaryFormatter.formatHordeSettings(
                            trustedWorkers = studio.trustedWorkers,
                            slowWorkers = studio.slowWorkers,
                            extraSlowWorkers = studio.extraSlowWorkers,
                            allowDowngrade = studio.allowDowngrade,
                            replacementFilter = studio.replacementFilter,
                        )
                    }
                    // Collapsible Horde Settings Section
                    CollapsibleSectionHeader(
                        title = "Horde Settings",
                        collapsed = sections.studioHordeSettingsCollapsed,
                        onToggle = {
                            vm.updateCollapsibleSections {
                                it.copy(studioHordeSettingsCollapsed = !it.studioHordeSettingsCollapsed)
                            }
                        },
                        headerTestTag = "studio_header_horde_settings",
                        iconAtEnd = true,
                        collapsedSummary = hordeSettingsSummary,
                    )
                    if (!sections.studioHordeSettingsCollapsed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HordeCheckboxRow(
                                label = "Trusted Workers Only",
                                checked = studio.trustedWorkers,
                                onCheckedChange = vm::updateTrustedWorkers,
                                testTag = "studio_trusted_workers_row",
                                modifier = Modifier.weight(1f),
                            )
                            HordeCheckboxRow(
                                label = "Allow Slow Workers",
                                checked = studio.slowWorkers,
                                onCheckedChange = vm::updateSlowWorkers,
                                testTag = "studio_slow_workers_row",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HordeCheckboxRow(
                                label = "Allow Extra Slow Workers",
                                checked = studio.extraSlowWorkers,
                                onCheckedChange = vm::updateExtraSlowWorkers,
                                testTag = "studio_extra_slow_workers_row",
                                modifier = Modifier.weight(1f),
                            )
                            HordeCheckboxRow(
                                label = "Allow Downgrade",
                                checked = studio.allowDowngrade,
                                onCheckedChange = vm::updateAllowDowngrade,
                                testTag = "studio_allow_downgrade_row",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HordeCheckboxRow(
                            label = "Prompt Filter",
                            checked = studio.replacementFilter,
                            onCheckedChange = vm::updateReplacementFilter,
                            testTag = "studio_prompt_filter_row",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 4. Ordered LoRAs & Embeddings
            StudioCard(modifier = Modifier.testTag("studio_section_loras")) {
                CollapsibleSectionHeader(
                    title = StudioSectionSummaryFormatter.formatLorasTitle(studio.loras.size, HordeConstants.MAX_ATTACHED_LORAS, studio.tis.size, HordeConstants.MAX_ATTACHED_TIS),
                    collapsed = sections.studioLorasCollapsed,
                    onToggle = {
                        vm.updateCollapsibleSections { it.copy(studioLorasCollapsed = !it.studioLorasCollapsed) }
                    },
                    headerTestTag = "studio_header_loras",
                    trailing = {
                        SmallHeaderChip(
                            label = "Favorites (${assetFavorites.size})",
                            icon = {
                                Icon(
                                    Icons.Outlined.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = HordeColors.AmberText,
                                )
                            },
                            onClick = { openCivitaiBrowser("favorites") },
                        )
                    },
                )
                if (!sections.studioLorasCollapsed) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { openCivitaiBrowser("lora") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add LoRA", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { openCivitaiBrowser("ti") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Embedding", fontSize = 12.sp)
                        }
                    }

                    if (assetFavorites.isNotEmpty()) {
                        val filteredInlineFavorites = remember(assetFavorites, sharedFavNsfwFilter) {
                            AssetFavoritePolicy.filterFavorites(
                                favorites = assetFavorites,
                                nsfwFilter = sharedFavNsfwFilter,
                                displayInStudioOnly = true,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        vm.updateCollapsibleSections {
                                            it.copy(studioInlineFavoritesCollapsed = !it.studioInlineFavoritesCollapsed)
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                                    .testTag("studio_inline_favorites_toggle"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Favorites (${filteredInlineFavorites.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = HordeColors.TextSecondary,
                                )
                                Icon(
                                    imageVector = if (sections.studioInlineFavoritesCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                                    contentDescription = if (sections.studioInlineFavoritesCollapsed) "Expand Favorites" else "Collapse Favorites",
                                    tint = HordeColors.TextMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            if (!sections.studioInlineFavoritesCollapsed) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TriStateNsfwFilter.entries.forEach { nsfwOpt ->
                                        ToggleChipButton(
                                            text = nsfwOpt.label,
                                            selected = sharedFavNsfwFilter == nsfwOpt,
                                            modifier = Modifier.testTag("studio_inline_fav_nsfw_${nsfwOpt.storageKey}"),
                                            onClick = { sharedFavNsfwFilter = nsfwOpt },
                                        )
                                    }
                                }
                                if (filteredInlineFavorites.isEmpty()) {
                                    Text(
                                        text = "No displayed favorites match the current safety filter.",
                                        fontSize = 11.sp,
                                        color = HordeColors.TextMuted,
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        filteredInlineFavorites.forEach { fav ->
                                            val available = AssetFavoritePolicy.isAvailableInCatalog(
                                                favorite = fav,
                                                catalogLoras = studio.civitaiResultsLoras,
                                                catalogTis = studio.civitaiResultsTis,
                                            )
                                            val isSelected = when (fav) {
                                                is AssetFavorite.Lora -> studio.loras.any {
                                                    it.modelId == fav.modelId && it.modelVersionId == fav.modelVersionId
                                                }
                                                is AssetFavorite.TextualInversion -> studio.tis.any {
                                                    it.modelId == fav.modelId && it.modelVersionId == fav.modelVersionId
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isSelected) HordeColors.TealContainer else HordeColors.SubCardSurface)
                                                    .border(
                                                        1.dp,
                                                        when {
                                                            !available -> HordeColors.RoseText.copy(alpha = 0.6f)
                                                            isSelected -> HordeColors.TealPrimary
                                                            else -> HordeColors.BorderSubtle
                                                        },
                                                        RoundedCornerShape(8.dp),
                                                    )
                                                    .clickable(enabled = available) {
                                                        vm.applyAssetFavorite(fav)
                                                    }
                                                    .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = if (available) fav.name else "${fav.name} (Unavailable)",
                                                    fontSize = 11.sp,
                                                    color = when {
                                                        !available -> HordeColors.RoseText
                                                        isSelected -> HordeColors.TealSoft
                                                        else -> HordeColors.TextPrimary
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (fav.modelId > 0L || fav.modelVersionId > 0L) {
                                                    IconButton(
                                                        onClick = { openFavoriteDetails(fav) },
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .testTag("studio_inline_fav_view_details_${fav.id}"),
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.Info,
                                                            contentDescription = "View ${fav.name} details",
                                                            tint = HordeColors.TextMuted,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { editingFavorite = fav },
                                                    modifier = Modifier.size(20.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.Edit,
                                                        contentDescription = "Edit favorite",
                                                        tint = HordeColors.TextMuted,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Ordered LoRAs
                    studio.loras.forEachIndexed { idx, lora ->
                        val collapsed = lora.id in sections.collapsedLoraIds
                        val tagKey = if (lora.modelId > 0L) lora.modelId.toString() else lora.id
                        val isLoraFavorite = assetFavorites.any {
                            it.type == AssetFavoriteType.LORA &&
                                it.modelId == lora.modelId &&
                                it.modelVersionId == lora.modelVersionId
                        }
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = lora.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TealSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("attached_lora_name_$tagKey")
                                            .clickable {
                                                loraDetailTarget = lora
                                            },
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { vm.toggleLoraFavorite(lora) }, modifier = Modifier.size(28.dp)) {
                                            Icon(
                                                imageVector = if (isLoraFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                                contentDescription = if (isLoraFavorite) "Remove favorite" else "Add to favorites",
                                                tint = if (isLoraFavorite) HordeColors.AmberZone else HordeColors.TextMuted,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                        IconButton(onClick = { vm.moveLora(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.ArrowUpward, "Up", modifier = Modifier.size(15.dp))
                                        }
                                        IconButton(onClick = { vm.moveLora(idx, 1) }, enabled = idx < studio.loras.lastIndex, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.ArrowDownward, "Down", modifier = Modifier.size(15.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                vm.updateCollapsibleSections { it.toggleLoraCollapsed(lora.id) }
                                            },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .testTag("studio_lora_collapse_$tagKey"),
                                        ) {
                                            Icon(if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess, null, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { vm.removeLora(lora.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.Clear, "Remove", tint = HordeColors.RoseText, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }

                                if (!collapsed) {
                                    if (isTablet) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Box(Modifier.weight(1f)) {
                                                LogFloatSliderRow(
                                                    label = "Model",
                                                    value = lora.strengthModel,
                                                    sliderPosition = SliderMath.strengthToSlider(
                                                        value = lora.strengthModel,
                                                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                    ),
                                                    onSliderChange = { pos ->
                                                        vm.updateLoraItem(lora.id) {
                                                            it.copy(
                                                                strengthModel = SliderMath.sliderToStrength(
                                                                    t = pos,
                                                                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                                ),
                                                            )
                                                        }
                                                    },
                                                    onManualChange = { v ->
                                                        vm.updateLoraItem(lora.id) { it.copy(strengthModel = v) }
                                                    },
                                                    decimals = 2,
                                                    zone = SliderMath.strengthZone(
                                                        value = lora.strengthModel,
                                                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                    ),
                                                    enabled = true,
                                                )
                                            }
                                            Box(Modifier.weight(1f)) {
                                                LogFloatSliderRow(
                                                    label = "Clip",
                                                    value = lora.strengthClip,
                                                    sliderPosition = SliderMath.strengthToSlider(
                                                        value = lora.strengthClip,
                                                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                    ),
                                                    onSliderChange = { pos ->
                                                        vm.updateLoraItem(lora.id) {
                                                            it.copy(
                                                                strengthClip = SliderMath.sliderToStrength(
                                                                    t = pos,
                                                                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                                ),
                                                            )
                                                        }
                                                    },
                                                    onManualChange = { v ->
                                                        vm.updateLoraItem(lora.id) { it.copy(strengthClip = v) }
                                                    },
                                                    decimals = 2,
                                                    zone = SliderMath.strengthZone(
                                                        value = lora.strengthClip,
                                                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                    ),
                                                    enabled = true,
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val versionSuffix = when {
                                                lora.useModelId && lora.modelId > 0L -> "Model ID ${lora.modelId}"
                                                lora.modelVersionId > 0L -> "v${lora.modelVersionId}"
                                                else -> lora.versionName
                                            }
                                            Text(
                                                text = "${lora.baseModel} · $versionSuffix",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HordeColors.TextMuted,
                                            )
                                            Text(
                                                text = "Edit",
                                                fontSize = 12.sp,
                                                color = HordeColors.TealSoft,
                                                modifier = Modifier
                                                    .testTag("studio_edit_lora_$tagKey")
                                                    .clickable { loraDetailTarget = lora },
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val versionSuffix = when {
                                                lora.useModelId && lora.modelId > 0L -> " · Model ID ${lora.modelId}"
                                                lora.modelVersionId > 0L -> " · v${lora.modelVersionId}"
                                                else -> ""
                                            }
                                            Text(
                                                text = "Model ${NumberFormatters.formatFixed(lora.strengthModel, 2)} · Clip ${NumberFormatters.formatFixed(lora.strengthClip, 2)}$versionSuffix",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HordeColors.TextMuted,
                                            )
                                            Text(
                                                text = "Edit",
                                                fontSize = 12.sp,
                                                color = HordeColors.TealSoft,
                                                modifier = Modifier
                                                    .testTag("studio_edit_lora_$tagKey")
                                                    .clickable { loraDetailTarget = lora },
                                            )
                                        }
                                    }

                                    if (lora.trainedWords.isNotEmpty()) {
                                        LoraTriggerControls(
                                            lora = lora,
                                            selectedModels = studio.selectedModels,
                                            onUpdateLora = { transform -> vm.updateLoraItem(lora.id, transform) },
                                            onInsertPrompt = { tokens ->
                                                vm.updatePrompt(TemplatePrompts.appendToken(studio.prompt, tokens.joinToString(", ")))
                                                vm.showToast("Added triggers to prompt")
                                            },
                                            onInsertNegative = { tokens ->
                                                vm.updateNegativePrompt(TemplatePrompts.appendToken(studio.negativePrompt, tokens.joinToString(", ")))
                                                vm.showToast("Added triggers to negative")
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Embeddings / TIs
                    studio.tis.forEach { ti ->
                        val collapsed = ti.id in sections.collapsedTiIds
                        val isTiFavorite = assetFavorites.any {
                            it.type == AssetFavoriteType.TEXTUAL_INVERSION &&
                                it.modelId == ti.modelId &&
                                it.modelVersionId == ti.modelVersionId
                        }
                        val snippet = TemplatePrompts.formatEmbeddingSnippet(ti.modelId, ti.strength)
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = ti.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TealSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("attached_ti_name_${ti.modelId}")
                                            .clickable {
                                                openCivitaiBrowser("ti")
                                            },
                                    )
                                    Row {
                                        IconButton(onClick = { vm.toggleTiFavorite(ti) }, modifier = Modifier.size(28.dp)) {
                                            Icon(
                                                imageVector = if (isTiFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                                contentDescription = if (isTiFavorite) "Remove favorite" else "Add to favorites",
                                                tint = if (isTiFavorite) HordeColors.AmberZone else HordeColors.TextMuted,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                vm.updateCollapsibleSections { it.toggleTiCollapsed(ti.id) }
                                            },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .testTag("studio_ti_collapse_${ti.modelId}"),
                                        ) {
                                            Icon(if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess, null, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { vm.removeTi(ti.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.Clear, "Remove", tint = HordeColors.RoseText, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }

                                if (!collapsed) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = snippet,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = HordeColors.TealSoft,
                                        )
                                        Text(
                                            text = "Edit",
                                            fontSize = 12.sp,
                                            color = HordeColors.TealSoft,
                                            modifier = Modifier
                                                .testTag("studio_edit_ti_${ti.modelId}")
                                                .clickable { tiDetailTarget = ti },
                                        )
                                    }
                                    LogFloatSliderRow(
                                        label = "Weight",
                                        value = ti.strength,
                                        sliderPosition = SliderMath.strengthToSlider(
                                            value = ti.strength,
                                            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                        ),
                                        onSliderChange = { pos ->
                                            vm.updateTiItem(ti.id) {
                                                it.copy(
                                                    strength = SliderMath.sliderToStrength(
                                                        t = pos,
                                                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                                    ),
                                                )
                                            }
                                        },
                                        onManualChange = { v ->
                                            vm.updateTiItem(ti.id) { it.copy(strength = v) }
                                        },
                                        decimals = 2,
                                        zone = SliderMath.strengthZone(
                                            value = ti.strength,
                                            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                                            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                                        ),
                                        enabled = true,
                                    )

                                    val apiActive = ti.injectTi != TiInjectMode.NONE
                                    PromptInjectionTriad(
                                        apiActive = apiActive,
                                        promptSelected = apiActive && ti.injectTi == TiInjectMode.PROMPT,
                                        negSelected = apiActive && ti.injectTi == TiInjectMode.NEGPROMPT,
                                        onToggleApi = {
                                            vm.updateTiItem(ti.id) {
                                                if (it.injectTi == TiInjectMode.NONE) {
                                                    it.copy(
                                                        injectTi = if (it.lastTarget == PromptTarget.PROMPT) TiInjectMode.PROMPT else TiInjectMode.NEGPROMPT,
                                                    )
                                                } else {
                                                    it.copy(injectTi = TiInjectMode.NONE)
                                                }
                                            }
                                        },
                                        onSelectPrompt = {
                                            if (apiActive) {
                                                vm.updateTiItem(ti.id) { it.copy(injectTi = TiInjectMode.PROMPT, lastTarget = PromptTarget.PROMPT) }
                                            } else {
                                                vm.updatePrompt(TemplatePrompts.appendToken(studio.prompt, snippet))
                                                vm.showToast("Added embedding to prompt")
                                            }
                                        },
                                        onSelectNeg = {
                                            if (apiActive) {
                                                vm.updateTiItem(ti.id) { it.copy(injectTi = TiInjectMode.NEGPROMPT, lastTarget = PromptTarget.NEGPROMPT) }
                                            } else {
                                                vm.updateNegativePrompt(TemplatePrompts.appendToken(studio.negativePrompt, snippet))
                                                vm.showToast("Added embedding to negative")
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Generate Bar Below Sampling & LoRAs when Inline/Scrolling
            if (settings.generateButtonPlacement == GenerateButtonPlacement.SCROLLING) {
                renderGenerateBlock(false)
            }

            // 6. Active & Recent Jobs Queue
            if (jobs.isNotEmpty()) {
                val hasActive = jobs.any { it.status.isActiveInQueue }
                val hasClearable = jobs.any { it.status.isTerminal }
                StudioCard(modifier = Modifier.testTag("studio_section_queue")) {
                    CollapsibleSectionHeader(
                        title = "Queue (${jobs.size})",
                        collapsed = sections.studioQueueCollapsed,
                        onToggle = {
                            vm.updateCollapsibleSections { it.copy(studioQueueCollapsed = !it.studioQueueCollapsed) }
                        },
                        headerTestTag = "studio_header_queue",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (hasClearable) {
                                    OutlinedButton(
                                        onClick = vm::clearCompletedJobs,
                                        modifier = Modifier.testTag("studio_clear_done_button"),
                                    ) {
                                        Text("Clear done", fontSize = 11.sp)
                                    }
                                }
                                if (hasActive) {
                                    OutlinedButton(onClick = vm::toggleQueuePause) {
                                        Icon(
                                            if (studio.queuePaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                            null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (studio.queuePaused) "Resume" else "Pause", fontSize = 11.sp)
                                    }
                                }
                            }
                        },
                    )
                    if (!sections.studioQueueCollapsed) {
                        jobs.take(12).forEach { job ->
                            StudioQueueJobCard(
                                job = job,
                                onViewInGallery = {
                                    vm.openRequestInGallery(job.requestId)
                                    launchActivityForDestination(context, ActivityDestination.GALLERY)
                                },
                                onCancel = { vm.cancelJob(job.id) },
                                onClear = { vm.dismissJobFromStudio(job.id) },
                                onRetry = { vm.resubmitJob(job, keepSameSeed = false) },
                                onLoadSettings = { vm.applyJobParametersToStudio(job) },
                            )
                        }
                    }
                }
            }
        }

        if (settings.generateButtonPlacement == GenerateButtonPlacement.BOTTOM) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HordeColors.BarSurface)
                    .border(1.dp, HordeColors.BorderSubtle)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                renderGenerateBlock(false)
            }
        }
    }

    // Modals
    showHistoryModalMode?.let { mode ->
        HistoryFavoritesDialog(
            mode = mode,
            records = history,
            onSelect = {
                val appliedMessage = if (mode == "favorites") {
                    "Applied prompt from favorites"
                } else {
                    "Applied prompt from history"
                }
                vm.applyHistoryRecord(it, toastMessage = appliedMessage)
                showHistoryModalMode = null
            },
            onToggleFavorite = vm::toggleHistoryFavorite,
            onDismiss = { showHistoryModalMode = null },
        )
    }

    if (showPasteUrlDialog) {
        PasteGenerationUrlDialog(
            initialUrl = pasteUrlInitialText,
            allowPasteAsRawText = pasteUrlAllowRawText,
            onPasteAsRawText = { raw ->
                vm.updatePrompt(raw)
                showPasteUrlDialog = false
            },
            onApplyMetadata = { meta ->
                vm.applyParsedImageMetadata(
                    meta,
                    toastOverride = "Applied settings from ${meta.generatorSource} link",
                )
                showPasteUrlDialog = false
            },
            onDismiss = { showPasteUrlDialog = false },
        )
    }

    if (showSizeModal) {
        SizePickerDialog(
            width = sizeResolution.width,
            height = sizeResolution.height,
            widthPolicy = sizeResolution.widthPolicy,
            heightPolicy = sizeResolution.heightPolicy,
            aspectRatioLocked = studio.aspectRatioLocked,
            onAspectRatioLockedChange = vm::setAspectRatioLocked,
            targetResolutionLocked = studio.targetResolutionLocked,
            onTargetResolutionLockedChange = vm::setTargetResolutionLocked,
            lockedAspectRatio = studio.lockedAspectRatio,
            onLockedAspectRatioChange = vm::setLockedAspectRatio,
            lockedTargetMp = studio.lockedTargetMp,
            onLockedTargetMpChange = vm::setLockedTargetMp,
            onApply = { w, h ->
                vm.updateSize(w, h)
                showSizeModal = false
            },
            onDismiss = { showSizeModal = false },
        )
    }

    if (showModelModal) {
        ModelPickerDialog(
            models = studio.models,
            selectedModels = studio.selectedModels,
            multiModelEnabled = studio.multiModelEnabled,
            dispatchMode = studio.dispatchMode,
            showModelPreviews = settings.showModelPreviews,
            currentSteps = studio.steps,
            currentSampler = studio.sampler,
            currentScheduler = studio.scheduler,
            currentClipSkip = studio.clipSkip,
            onToggleMultiModel = vm::setMultiModelEnabled,
            onToggleModel = { modelName ->
                val wasMultiModel = studio.multiModelEnabled
                vm.toggleModelSelection(modelName)
                if (!wasMultiModel) {
                    showModelModal = false
                }
            },
            onChangeDispatchMode = vm::updateDispatchMode,
            onSaveDefaults = vm::saveDefaultsForModel,
            onResetDefaults = vm::resetDefaultsForModel,
            onApplyModel = { m ->
                vm.applyPrimaryModelDefaults(m)
                showModelModal = false
            },
            onDismiss = { showModelModal = false },
            filterState = modelsPickerFilter,
            onFilterStateChange = { next -> vm.updateModelsPickerFilter { next } },
            pinNonSdModels = settings.pinNonSdModels,
            modelsAvailabilityStale = studio.modelsAvailabilityStale,
            modelsFetchError = studio.modelsFetchError,
            onRefreshModels = { vm.refreshCatalogs(force = true) },
            defaultPagedMode = settings.listDisplayMode.isPaged,
            currentCfg = studio.cfg,
            currentWidth = sizeResolution.width,
            currentHeight = sizeResolution.height,
            modelPresets = settings.modelPresets,
            categoryPresets = settings.categoryPresets,
            modelSelectionDispatchMode = settings.modelSelectionDispatchMode,
            isModelOverride = activeNonEmptyStyles.isNotEmpty(),
            modelOverrideCompatibility = ModelStyleBrowserEngine.activeStyleModelOverrideCompatibility(studio.activeStyles),
        )
    }

    if (showStylesModal) {
        StylesPickerDialog(
            styles = studio.styles,
            selectedStyleIds = studio.selectedStyleIds,
            multiStyleEnabled = studio.multiStyleEnabled,
            onToggleMultiStyle = vm::setMultiStyleEnabled,
            onSelect = {
                vm.toggleStyleSelection(it)
                if (!studio.multiStyleEnabled) {
                    showStylesModal = false
                }
            },
            onDismiss = { showStylesModal = false },
            filterState = stylesPickerFilter,
            onFilterStateChange = { next -> vm.updateStylesPickerFilter { next } },
            defaultPagedMode = settings.listDisplayMode.isPaged,
            onInspectCreator = vm::openUserProfileByOwner,
            onApplyStyleSettings = vm::applyStyleSettingsWithoutActivation,
            repositoryNameForStyle = { style ->
                RepositoryNames.labelForStyle(style, settings.stylesRepoUrls, settings.stylesRepoNames)
            },
            attachedLoras = studio.loras,
            catalogLoras = studio.civitaiResultsLoras,
            attachedTis = studio.tis,
            catalogTis = studio.civitaiResultsTis,
            onInspectLora = { inspectedStyleLora = it },
            onInspectTi = { inspectedStyleTi = it },
        )
    }

    StyleAssetInspectionHost(
        inspectedLora = inspectedStyleLora,
        inspectedTi = inspectedStyleTi,
        onUpdateLora = { inspectedStyleLora = it },
        onUpdateTi = { inspectedStyleTi = it },
        onDismissLora = { inspectedStyleLora = null },
        onDismissTi = { inspectedStyleTi = null },
        selectedModels = studio.selectedModels,
        initialPreviewDisplayMode = settings.civitaiPreviewNsfwDisplayMode,
        civitaiLinkPreference = settings.civitaiLinkPreference,
        onSetCivitaiLinkPreference = vm::setCivitaiLinkPreference,
        onHydrateLora = vm::hydrateLoraDetails,
        onHydrateTi = vm::hydrateTiDetails,
        onResolvePreviewMetadataResult = vm::resolveCivitaiPreviewMetadataResult,
        onCopyText = vm::copyText,
        onShowToast = vm::showToast,
    )


    civitaiSearchTab?.let { tab ->
        CivitaiSearchDialog(
            tab = tab,
            loras = studio.civitaiResultsLoras,
            tis = studio.civitaiResultsTis,
            favorites = assetFavorites,
            attachedLoraIds = studio.loras.map { it.modelId }.toSet(),
            attachedTiIds = studio.tis.map { it.modelId }.toSet(),
            loading = studio.civitaiLoading,
            canLoadMoreLoras = studio.civitaiLoraNextToken != null,
            canLoadMoreTis = studio.civitaiTiNextToken != null,
            loadingMoreLoras = studio.civitaiLoraLoadingMore,
            loadingMoreTis = studio.civitaiTiLoadingMore,
            loraError = studio.civitaiLoraError,
            tiError = studio.civitaiTiError,
            loraFilterState = loraFilterState,
            onLoraFilterStateChange = { loraFilterState = it },
            tiFilterState = tiFilterState,
            onTiFilterStateChange = { tiFilterState = it },
            favNsfwFilter = sharedFavNsfwFilter,
            onFavNsfwFilterChange = { sharedFavNsfwFilter = it },
            previewNsfwDisplayMode = settings.civitaiPreviewNsfwDisplayMode,
            onPreviewNsfwDisplayModeChange = vm::setCivitaiPreviewNsfwDisplayMode,
            favoritePreviews = favoritePreviews,
            revealedPreviewUrls = revealedCivitaiPreviewUrls,
            onRevealPreview = ::revealCivitaiPreview,
            onToggleFavoriteDisplay = { favorite, display ->
                val updated = when (favorite) {
                    is AssetFavorite.Lora -> favorite.copy(displayInStudio = display)
                    is AssetFavorite.TextualInversion -> favorite.copy(displayInStudio = display)
                }
                vm.updateAssetFavorite(updated)
            },
            onHydrateFavorites = vm::hydrateFavoritePreviews,
            onSearchLoras = vm::searchCivitaiLoras,
            onSearchTis = vm::searchCivitaiTis,
            onLoadMoreLoras = vm::loadMoreCivitaiLoras,
            onLoadMoreTis = vm::loadMoreCivitaiTis,
            onSelectLora = { item ->
                loraDetailTarget = item
            },
            onSelectTi = { item ->
                tiDetailTarget = item
            },
            onToggleFavoriteLora = vm::toggleLoraFavorite,
            onToggleFavoriteTi = vm::toggleTiFavorite,
            onApplyFavorite = { fav ->
                vm.applyAssetFavorite(fav)
                civitaiSearchTab = null
            },
            onViewFavoriteDetails = ::openFavoriteDetails,
            onEditFavorite = { fav -> editingFavorite = fav },
            onRemoveFavorite = { fav -> pendingRemoveFavorite = fav },
            onMoveFavorite = vm::moveAssetFavorite,
            onOpenPreview = { previewDetailTarget = it },
            onOpenCivitaiUrl = ::openCivitaiUrl,
            onDismiss = { civitaiSearchTab = null },
        )
    }

    loraDetailTarget?.let { target ->
        LaunchedEffect(target.id, target.modelId, target.modelVersionId) {
            if (target.versions.size <= 1 && (target.modelVersionId > 0L || target.modelId > 0L)) {
                val hydrated = vm.hydrateLoraDetails(target)
                if (hydrated != target && loraDetailTarget?.id == target.id) {
                    loraDetailTarget = hydrated
                }
            }
        }
        val isDetailFavorite = assetFavorites.any {
            it.type == AssetFavoriteType.LORA &&
                it.modelId == target.modelId &&
                it.modelVersionId == target.modelVersionId
        }
        val isAlreadyAttached = studio.loras.any {
            it.id == target.id ||
                (target.modelId > 0L && it.modelId == target.modelId && it.useModelId == target.useModelId) ||
                (target.modelVersionId > 0L && it.modelVersionId == target.modelVersionId && !target.useModelId)
        }
        LoraDetailDialog(
            lora = target,
            selectedModels = studio.selectedModels,
            isFavorite = isDetailFavorite,
            confirmLabel = if (isAlreadyAttached) "Save" else "Add LoRA",
            previewDisplayMode = settings.civitaiPreviewNsfwDisplayMode,
            onPreviewDisplayModeChange = vm::setCivitaiPreviewNsfwDisplayMode,
            revealedPreviewUrls = revealedCivitaiPreviewUrls,
            onRevealPreview = ::revealCivitaiPreview,
            onToggleFavorite = vm::toggleLoraFavorite,
            onAttachOrSave = { updated ->
                vm.upsertLora(updated)
                loraDetailTarget = null
            },
            onInsertPrompt = { tokens ->
                vm.updatePrompt(TemplatePrompts.appendToken(studio.prompt, tokens.joinToString(", ")))
                vm.showToast("Added triggers to prompt")
            },
            onInsertNegative = { tokens ->
                vm.updateNegativePrompt(TemplatePrompts.appendToken(studio.negativePrompt, tokens.joinToString(", ")))
                vm.showToast("Added triggers to negative")
            },
            onOpenPreview = { previewDetailTarget = it },
            onOpenCivitaiUrl = ::openCivitaiUrl,
            onDismiss = { loraDetailTarget = null },
        )
    }

    tiDetailTarget?.let { target ->
        LaunchedEffect(target.id, target.modelId, target.modelVersionId) {
            if ((target.versions.size <= 1 || target.description.isBlank() || target.previews.isEmpty()) &&
                (target.modelId > 0L || target.modelVersionId > 0L)
            ) {
                val hydrated = vm.hydrateTiDetails(target)
                if (hydrated != target && tiDetailTarget?.id == target.id) {
                    tiDetailTarget = hydrated
                }
            }
        }
        val isDetailFavorite = assetFavorites.any {
            it.type == AssetFavoriteType.TEXTUAL_INVERSION &&
                it.modelId == target.modelId &&
                it.modelVersionId == target.modelVersionId
        }
        val isAlreadyAttached = studio.tis.any { it.modelId == target.modelId }
        TiDetailDialog(
            ti = target,
            isFavorite = isDetailFavorite,
            confirmLabel = if (isAlreadyAttached) "Save" else "Add Embedding",
            previewDisplayMode = settings.civitaiPreviewNsfwDisplayMode,
            onPreviewDisplayModeChange = vm::setCivitaiPreviewNsfwDisplayMode,
            revealedPreviewUrls = revealedCivitaiPreviewUrls,
            onRevealPreview = ::revealCivitaiPreview,
            onToggleFavorite = vm::toggleTiFavorite,
            onAttachOrSave = { updated ->
                vm.upsertTi(updated)
                tiDetailTarget = null
            },
            onInsertPrompt = { snippet ->
                vm.updatePrompt(TemplatePrompts.appendToken(studio.prompt, snippet))
                vm.showToast("Added embedding to prompt")
            },
            onInsertNegative = { snippet ->
                vm.updateNegativePrompt(TemplatePrompts.appendToken(studio.negativePrompt, snippet))
                vm.showToast("Added embedding to negative")
            },
            onOpenPreview = { previewDetailTarget = it },
            onOpenCivitaiUrl = ::openCivitaiUrl,
            onDismiss = { tiDetailTarget = null },
        )
    }

    previewDetailTarget?.let { target ->
        CivitaiPreviewDetailDialog(
            target = target,
            onResolveMetadata = vm::resolveCivitaiPreviewMetadata,
            onResolveMetadataResult = { preview, versionId ->
                val result = vm.resolveCivitaiPreviewMetadataResult(preview, versionId)
                val updatedPreview: CivitaiPreview? = when (result) {
                    is CivitaiMetadataFetchResult.Found -> result.preview
                    CivitaiMetadataFetchResult.NotAvailable -> preview.copy(metaUnavailable = true)
                    is CivitaiMetadataFetchResult.Error -> null
                }
                if (updatedPreview != null) {
                    fun updatePreviews(list: List<CivitaiPreview>): List<CivitaiPreview> =
                        list.map { p -> if (CivitaiModelHelper.previewMatches(p, preview)) updatedPreview else p }
                    loraDetailTarget = loraDetailTarget?.let { lora ->
                        lora.copy(
                            previews = updatePreviews(lora.previews),
                            versions = lora.versions.map { v -> v.copy(previews = updatePreviews(v.previews)) },
                        )
                    }
                    tiDetailTarget = tiDetailTarget?.let { ti ->
                        ti.copy(
                            previews = updatePreviews(ti.previews),
                            versions = ti.versions.map { v -> v.copy(previews = updatePreviews(v.previews)) },
                        )
                    }
                    previewDetailTarget = previewDetailTarget?.let { current ->
                        val nextPreviews = updatePreviews(current.effectivePreviews)
                        val nextPrimary = if (CivitaiModelHelper.previewMatches(current.preview, preview)) {
                            updatedPreview
                        } else {
                            current.preview
                        }
                        if (nextPrimary != current.preview || nextPreviews != current.previews) {
                            current.copy(preview = nextPrimary, previews = nextPreviews)
                        } else {
                            current
                        }
                    }
                }
                result
            },
            onCopyText = vm::copyText,
            onOpenCivitaiUrl = ::openCivitaiUrl,
            onDismiss = { previewDetailTarget = null },
        )
    }

    pendingCivitaiLinkUrl?.let { url ->
        CivitaiLinkChooserDialog(
            url = url,
            onChooseWebView = {
                vm.setCivitaiLinkPreference(CivitaiLinkOpenPreference.WEBVIEW)
                pendingCivitaiLinkUrl = null
                activeCivitaiWebViewUrl = url
            },
            onChooseBrowser = {
                vm.setCivitaiLinkPreference(CivitaiLinkOpenPreference.BROWSER)
                pendingCivitaiLinkUrl = null
                if (!GenerationUrlParser.forwardToBrowser(context, url)) {
                    vm.showToast("No external browser available")
                }
            },
            onDismiss = { pendingCivitaiLinkUrl = null },
        )
    }

    activeCivitaiWebViewUrl?.let { url ->
        CivitaiWebViewDialog(
            url = url,
            onApplyParsedMetadata = { meta, msg ->
                vm.applyParsedImageMetadata(meta, toastOverride = msg)
                activeCivitaiWebViewUrl = null
            },
            onShowMessage = vm::showToast,
            onDismiss = { activeCivitaiWebViewUrl = null },
        )
    }

    editingFavorite?.let { fav ->
        val available = AssetFavoritePolicy.isAvailableInCatalog(
            favorite = fav,
            catalogLoras = studio.civitaiResultsLoras,
            catalogTis = studio.civitaiResultsTis,
        )
        EditAssetFavoriteDialog(
            favorite = fav,
            isAvailable = available,
            onViewDetails = { target ->
                editingFavorite = null
                openFavoriteDetails(target)
            },
            onSave = { updated ->
                vm.updateAssetFavorite(updated)
                editingFavorite = null
            },
            onRemove = { target ->
                editingFavorite = null
                pendingRemoveFavorite = target
            },
            onDismiss = { editingFavorite = null },
        )
    }

    pendingRemoveFavorite?.let { fav ->
        ConfirmDeleteDialog(
            title = "Remove favorite?",
            message = "Remove '${fav.name}' from saved LoRA and embedding favorites? The asset won't be removed from any currently attached items.",
            confirmLabel = "Remove",
            confirmTooltip = "Remove favorite",
            dismissTooltip = "Cancel",
            onConfirm = {
                vm.removeAssetFavorite(fav.id)
                pendingRemoveFavorite = null
            },
            onDismiss = { pendingRemoveFavorite = null },
        )
    }

    pendingRawReviewPayloads?.let { initialChunks ->
        RawRequestReviewDialog(
            initialPayloads = initialChunks,
            isInspectMode = false,
            onCopyJson = { text -> vm.copyText("request JSON", text) },
            onCopyCurl = vm::copyJsonRequestAsCurl,
            onConfirmSend = { editedChunks ->
                pendingRawReviewPayloads = null
                requestNotificationPermissionIfNeeded()
                vm.submitRawGenerationPayloads(editedChunks)
            },
            onDismiss = { pendingRawReviewPayloads = null },
        )
    }

    viewOnlyRawJsonPayloads?.let { currentChunks ->
        RawRequestReviewDialog(
            initialPayloads = currentChunks,
            isInspectMode = true,
            onCopyJson = { text -> vm.copyText("request JSON", text) },
            onCopyCurl = vm::copyJsonRequestAsCurl,
            onConfirmSend = { _ -> },
            onApplyInspectEdits = { editedChunks, activeIdx ->
                val modifiedChunks = editedChunks.indices
                    .filter { idx -> editedChunks[idx] != currentChunks.getOrNull(idx) }
                    .map { editedChunks[it] }
                val targets = if (modifiedChunks.isNotEmpty()) {
                    modifiedChunks
                } else {
                    listOfNotNull(editedChunks.getOrNull(activeIdx))
                }
                var firstError: String? = null
                for (chunk in targets) {
                    val err = vm.applyEditedRequestJson(chunk)
                    if (err != null) {
                        firstError = err
                        break
                    }
                }
                if (firstError == null) {
                    viewOnlyRawJsonPayloads = null
                    vm.showToast("Applied request JSON edits to Studio")
                }
                firstError
            },
            onDismiss = { viewOnlyRawJsonPayloads = null },
        )
    }
}

@Composable
private fun RawRequestReviewDialog(
    initialPayloads: List<String>,
    isInspectMode: Boolean,
    onCopyJson: (String) -> Unit,
    onCopyCurl: (String) -> Unit,
    onConfirmSend: (List<String>) -> Unit,
    onApplyInspectEdits: ((List<String>, Int) -> String?)? = null,
    onDismiss: () -> Unit,
) {
    var drafts by remember(initialPayloads) { mutableStateOf(initialPayloads) }
    var activeIdx by remember(initialPayloads) { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val safeIdx = activeIdx.coerceIn(0, (drafts.size - 1).coerceAtLeast(0))
    val currentText = drafts.getOrElse(safeIdx) { "{}" }
    val hasPendingEdits = drafts != initialPayloads

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 680.dp,
        minVerticalMargin = 28.dp,
        hasUnsavedChanges = isInspectMode && hasPendingEdits,
        unsavedChangesTitle = "Discard JSON edits?",
        unsavedChangesMessage = "You have unapplied request JSON edits. Keep editing or discard them?",
        modifier = Modifier.testTag("raw_request_review_dialog"),
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isInspectMode) "Inspect Request JSON" else "Review API Request JSON",
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (drafts.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        drafts.indices.forEach { idx ->
                            ToggleChipButton(
                                text = "Request ${idx + 1}",
                                selected = idx == safeIdx,
                                onClick = { activeIdx = idx },
                            )
                        }
                    }
                }
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HordeOutlinedButton(tooltip = "Copy request JSON", onClick = { onCopyJson(currentText) }) {
                        Text("Copy")
                    }
                    HordeOutlinedButton(tooltip = "Copy request as curl", onClick = { onCopyCurl(currentText) }) {
                        Text("curl")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isInspectMode && !hasPendingEdits) {
                        HordeButton(
                            tooltip = "Close request JSON inspector",
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                            onClick = onDismiss,
                            modifier = Modifier.testTag("raw_json_close_button"),
                        ) {
                            Text("Close", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        HordeTextButton(
                            tooltip = "Discard edits",
                            onClick = onDismiss,
                            modifier = Modifier.testTag("raw_json_cancel_button"),
                        ) {
                            Text("Cancel")
                        }
                        HordeButton(
                            tooltip = if (isInspectMode) "Apply edits to Studio" else "Send request",
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                            modifier = Modifier.testTag(if (isInspectMode) "raw_json_apply_button" else "raw_json_send_button"),
                            onClick = {
                                val invalidIdx = drafts.indexOfFirst { raw ->
                                    runCatching {
                                        HordeJson.pretty.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject
                                    }.isFailure
                                }
                                if (invalidIdx >= 0) {
                                    activeIdx = invalidIdx
                                    errorMessage = "Request ${invalidIdx + 1} must be valid JSON object"
                                } else if (isInspectMode && onApplyInspectEdits != null) {
                                    val applyErr = onApplyInspectEdits(drafts, safeIdx)
                                    if (applyErr != null) {
                                        errorMessage = applyErr
                                    }
                                } else {
                                    onConfirmSend(drafts)
                                }
                            },
                        ) {
                            Text(
                                text = if (isInspectMode) "Apply" else "Send",
                                color = HordeColors.OnPrimaryInk,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = currentText,
                onValueChange = { next ->
                    errorMessage = null
                    drafts = drafts.toMutableList().apply { set(safeIdx, next) }
                },
                minLines = 12,
                maxLines = Int.MAX_VALUE,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = HordeColors.TextPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("raw_json_editor_input"),
            )
            errorMessage?.let { err ->
                Text(err, fontSize = 11.sp, color = HordeColors.RoseText)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoraTriggerControls(
    lora: AttachedLora,
    selectedModels: List<String>,
    onUpdateLora: ((AttachedLora) -> AttachedLora) -> Unit,
    onInsertPrompt: (List<String>) -> Unit,
    onInsertNegative: (List<String>) -> Unit,
) {
    val useApi = lora.useApiTrigger
    val picked = lora.selectedTriggers.ifEmpty { lora.trainedWords.firstOrNull()?.let(::listOf) ?: emptyList() }
    val plain = TemplatePrompts.shouldUsePlainTrigger(selectedModels, lora.baseModel)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PromptInjectionTriad(
            apiActive = useApi,
            promptSelected = useApi && lora.triggerTarget == PromptTarget.PROMPT,
            negSelected = useApi && lora.triggerTarget == PromptTarget.NEGPROMPT,
            horizontalSpacing = 4.dp,
            modifier = Modifier.fillMaxWidth(),
            onToggleApi = { onUpdateLora { it.copy(useApiTrigger = !useApi) } },
            onSelectPrompt = {
                if (useApi) {
                    onUpdateLora { it.copy(triggerTarget = PromptTarget.PROMPT) }
                } else {
                    val tokens = TemplatePrompts.resolveLoraPromptInsertTokens(
                        lora.trainedWords,
                        lora.triggerMode,
                        picked,
                        plain,
                    )
                    if (tokens.isNotEmpty()) onInsertPrompt(tokens)
                }
            },
            onSelectNeg = {
                if (useApi) {
                    onUpdateLora { it.copy(triggerTarget = PromptTarget.NEGPROMPT) }
                } else {
                    val tokens = TemplatePrompts.resolveLoraPromptInsertTokens(
                        lora.trainedWords,
                        lora.triggerMode,
                        picked,
                        plain,
                    )
                    if (tokens.isNotEmpty()) onInsertNegative(tokens)
                }
            },
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (lora.trainedWords.size > 1) {
                ToggleChipButton(
                    text = "All Triggers",
                    italic = true,
                    selected = lora.triggerMode == LoraTriggerMode.ALL,
                    onClick = { onUpdateLora { it.copy(triggerMode = LoraTriggerMode.ALL) } },
                )
                ToggleChipButton(
                    text = "random",
                    italic = true,
                    selected = lora.triggerMode == LoraTriggerMode.RANDOM,
                    onClick = { onUpdateLora { it.copy(triggerMode = LoraTriggerMode.RANDOM) } },
                )
            }
            lora.trainedWords.forEach { kw ->
                val selected = lora.triggerMode == LoraTriggerMode.CUSTOM && kw in picked
                ToggleChipButton(
                    text = kw,
                    selected = selected,
                    onClick = {
                        onUpdateLora { cur ->
                            val currentPicked = cur.selectedTriggers.ifEmpty {
                                cur.trainedWords.firstOrNull()?.let(::listOf) ?: emptyList()
                            }
                            val next = if (cur.triggerMode != LoraTriggerMode.CUSTOM) {
                                listOf(kw)
                            } else if (kw in currentPicked) {
                                currentPicked - kw
                            } else {
                                currentPicked + kw
                            }
                            cur.copy(triggerMode = LoraTriggerMode.CUSTOM, selectedTriggers = next)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun GenerateActionBar(
    imageCount: Int,
    onChangeCount: (Int) -> Unit,
    onResetAll: () -> Unit,
    onViewJson: () -> Unit,
    onGenerate: () -> Unit,
    isWideLayout: Boolean,
    isPinnedTop: Boolean,
) {
    val genLabel = if (imageCount > 1) "Generate ($imageCount)" else "Generate"
    val countBox: @Composable (Modifier) -> Unit = { mod ->
        val countDraftState = rememberFocusGuardedDraftState(
            externalValue = imageCount.toString(),
            normalizeBeforeCommit = { raw ->
                val resolved = raw.toIntOrNull()?.coerceIn(1, 100) ?: imageCount.coerceIn(1, 100)
                resolved.toString()
            },
            onCommit = { resolved ->
                resolved.toIntOrNull()?.let { onChangeCount(it.coerceIn(1, 100)) }
            },
        )

        Row(
            modifier = mod
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(HordeColors.CardSurface)
                .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(12.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    val next = (imageCount - 1).coerceAtLeast(1)
                    countDraftState.text = next.toString()
                    onChangeCount(next)
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Outlined.ChevronLeft, "Decrease count", tint = HordeColors.TextPrimary)
            }
            BasicTextField(
                value = countDraftState.text,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }
                    countDraftState.text = digits
                    digits.toIntOrNull()?.let { parsed ->
                        onChangeCount(parsed.coerceIn(1, 100))
                    }
                },
                singleLine = true,
                cursorBrush = SolidColor(HordeColors.TextPrimary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        countDraftState.commit(clearFocus = true)
                    },
                ),
                textStyle = TextStyle(
                    color = HordeColors.TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier
                    .width(38.dp)
                    .onFocusChanged { focusState ->
                        countDraftState.onFocusChanged(focusState.isFocused)
                    }
                    .testTag("generate_count_input"),
            )
            IconButton(
                onClick = {
                    val next = (imageCount + 1).coerceAtMost(100)
                    countDraftState.text = next.toString()
                    onChangeCount(next)
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Outlined.ChevronRight, "Increase count", tint = HordeColors.TextPrimary)
            }
        }
    }

    val trashBtn: @Composable () -> Unit = {
        IconButton(
            onClick = onResetAll,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(HordeColors.CardSurface)
                .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(12.dp)),
        ) {
            Icon(Icons.Outlined.DeleteOutline, "Reset all fields", tint = HordeColors.TextSecondary)
        }
    }

    val viewJsonBtn: @Composable () -> Unit = {
        IconButton(
            onClick = onViewJson,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(HordeColors.CardSurface)
                .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(12.dp))
                .testTag("studio_view_json_button"),
        ) {
            Icon(Icons.Outlined.Code, "View request JSON", tint = HordeColors.TextSecondary)
        }
    }

    val generateBtn: @Composable (Modifier) -> Unit = { mod ->
        Button(
            onClick = onGenerate,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
            modifier = mod.height(44.dp),
        ) {
            Text(genLabel, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }

    if (isWideLayout) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            countBox(Modifier)
            generateBtn(Modifier.weight(1f))
            viewJsonBtn()
            trashBtn()
        }
    } else if (isPinnedTop) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                countBox(Modifier.weight(1f))
                trashBtn()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                generateBtn(Modifier.weight(1f))
                viewJsonBtn()
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                generateBtn(Modifier.weight(1f))
                viewJsonBtn()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                countBox(Modifier.weight(1f))
                trashBtn()
            }
        }
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        color = HordeColors.CardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun SmallHeaderChip(
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(HordeColors.ElevatedButton)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon()
        Text(label, fontSize = 11.sp, color = HordeColors.TextPrimary)
    }
}

@Composable
private fun InlineAutoGrowingPromptBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    minLines: Int,
    collapsedMaxLines: Int,
    expandMode: PromptExpandMode,
    focused: Boolean,
    onFocusedChange: (Boolean) -> Unit,
    overflowLineThreshold: Int,
    overflowCharThreshold: Int,
    onOverflowOrToggleTip: () -> Unit,
    onCycleExpandMode: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    inputTestTag: String,
    actionsTestTag: String,
    expandButtonTestTag: String,
    expandButtonDescription: String,
    copyDescription: String,
    pasteDescription: String,
    clearDescription: String,
    modifier: Modifier = Modifier,
    copyButtonTestTag: String? = null,
    pasteButtonTestTag: String? = null,
    clearButtonTestTag: String? = null,
) {
    val maxLines = when (expandMode) {
        PromptExpandMode.ALWAYS -> Int.MAX_VALUE
        PromptExpandMode.NEVER -> collapsedMaxLines
        PromptExpandMode.WHEN_FOCUSED -> if (focused) Int.MAX_VALUE else collapsedMaxLines
    }
    val expandIcon = when (expandMode) {
        PromptExpandMode.ALWAYS -> Icons.Outlined.UnfoldLess
        PromptExpandMode.NEVER -> Icons.Outlined.Fullscreen
        PromptExpandMode.WHEN_FOCUSED -> Icons.Outlined.UnfoldMore
    }
    Surface(
        color = HordeColors.BgCanvas.copy(alpha = 0.35f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (focused) HordeColors.TealPrimary else HordeColors.BorderStrong,
                shape = RoundedCornerShape(8.dp),
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    if (next.count { it == '\n' } >= overflowLineThreshold || next.length > overflowCharThreshold) {
                        onOverflowOrToggleTip()
                    }
                    onValueChange(next)
                },
                minLines = minLines,
                maxLines = maxLines,
                textStyle = TextStyle(
                    color = HordeColors.TextPrimary,
                    fontSize = 14.sp,
                ),
                cursorBrush = SolidColor(HordeColors.TealSoft),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                fontSize = 13.sp,
                                color = HordeColors.TextMuted,
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onFocusedChange(it.isFocused) }
                    .testTag(inputTestTag),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp, bottom = 4.dp)
                    .testTag(actionsTestTag),
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TinySquareAction(
                    icon = expandIcon,
                    description = expandButtonDescription,
                    modifier = Modifier.testTag(expandButtonTestTag),
                ) {
                    onOverflowOrToggleTip()
                    onCycleExpandMode()
                }
                TinySquareAction(
                    icon = Icons.Outlined.ContentCopy,
                    description = copyDescription,
                    modifier = if (copyButtonTestTag != null) Modifier.testTag(copyButtonTestTag) else Modifier,
                    onClick = onCopy,
                )
                TinySquareAction(
                    icon = Icons.Outlined.ContentPaste,
                    description = pasteDescription,
                    modifier = if (pasteButtonTestTag != null) Modifier.testTag(pasteButtonTestTag) else Modifier,
                    onClick = onPaste,
                )
                TinySquareAction(
                    icon = Icons.Outlined.Clear,
                    description = clearDescription,
                    modifier = if (clearButtonTestTag != null) Modifier.testTag(clearButtonTestTag) else Modifier,
                    onClick = onClear,
                )
            }
        }
    }
}

@Composable
private fun TinySquareAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(HordeColors.ElevatedButton),
    ) {
        Icon(icon, contentDescription = description, tint = HordeColors.TextSecondary, modifier = Modifier.size(15.dp))
    }
}

private data class LockedStudioField(
    val key: String,
    val label: String,
    val value: String,
    val reason: String,
)

private val LockedStudioField.summaryTitle: String
    get() = when (key) {
        "cfg" -> "CFG"
        "clip_skip" -> "Clip"
        "scheduler" -> "Sched"
        else -> label
    }

private fun resolveStyleLockReason(studio: StudioUiState, lock: StyleFieldLock): String {
    val styleNames = studio.activeStyles
        .filter { it.id != "none" && !PseudoModels.isPseudoStyle(it) && lock in it.lockedFields }
        .map { it.name }
        .distinct()
    return if (styleNames.isEmpty()) {
        "Locked by active style"
    } else {
        "Style: ${styleNames.joinToString(", ")}"
    }
}

private fun resolveSizeLockReason(
    studio: StudioUiState,
    sizeResolution: StyleSizeResolution,
    styleIds: List<String?>,
): String {
    val styleNames = styleIds
        .filterNotNull()
        .mapNotNull { id -> studio.activeStyles.firstOrNull { it.id == id }?.name }
        .distinct()
    val styleSuffix = if (styleNames.isNotEmpty()) styleNames.joinToString(", ") else null
    return when {
        sizeResolution.isLockedByStylePolicy && sizeResolution.isLockedBySetting ->
            if (styleSuffix != null) "Style: $styleSuffix (Size Lock)" else "Locked by Style & Size Lock"
        sizeResolution.isLockedBySetting ->
            if (styleSuffix != null) "Size Lock setting ($styleSuffix)" else "Size Lock setting"
        else ->
            if (styleSuffix != null) "Style: $styleSuffix" else "Locked by active style"
    }
}

private fun resolveLockedStudioFields(
    studio: StudioUiState,
    sizeResolution: StyleSizeResolution,
    supportsClipSkip: Boolean,
    modelLocked: Boolean,
    stepsLocked: Boolean,
    cfgLocked: Boolean,
    clipSkipLocked: Boolean,
    samplerLocked: Boolean,
    schedulerLocked: Boolean,
): List<LockedStudioField> = buildList {
    if (modelLocked) {
        val modelValue = if (studio.selectedModels.size == 1) {
            studio.selectedModels.first()
        } else {
            "${studio.selectedModels.first()} +${studio.selectedModels.size - 1}"
        }
        add(
            LockedStudioField(
                key = "model",
                label = "Models",
                value = modelValue,
                reason = resolveStyleLockReason(studio, StyleFieldLock.MODEL),
            ),
        )
    }
    when {
        sizeResolution.isLocked -> {
            add(
                LockedStudioField(
                    key = "size",
                    label = "Size",
                    value = "${sizeResolution.width} × ${sizeResolution.height} · ${SizeMathEngine.formatAspectRatioLabel(sizeResolution.width, sizeResolution.height)} · ${SizeMathEngine.formatMegapixels(sizeResolution.width, sizeResolution.height)}",
                    reason = resolveSizeLockReason(
                        studio = studio,
                        sizeResolution = sizeResolution,
                        styleIds = listOf(sizeResolution.winningWidthStyleId, sizeResolution.winningHeightStyleId),
                    ),
                ),
            )
        }
        sizeResolution.isWidthLocked -> {
            add(
                LockedStudioField(
                    key = "width",
                    label = "Width",
                    value = "${sizeResolution.width} px",
                    reason = resolveSizeLockReason(
                        studio = studio,
                        sizeResolution = sizeResolution,
                        styleIds = listOf(sizeResolution.winningWidthStyleId),
                    ),
                ),
            )
        }
        sizeResolution.isHeightLocked -> {
            add(
                LockedStudioField(
                    key = "height",
                    label = "Height",
                    value = "${sizeResolution.height} px",
                    reason = resolveSizeLockReason(
                        studio = studio,
                        sizeResolution = sizeResolution,
                        styleIds = listOf(sizeResolution.winningHeightStyleId),
                    ),
                ),
            )
        }
    }
    if (stepsLocked) {
        add(
            LockedStudioField(
                key = "steps",
                label = "Steps",
                value = "${studio.steps}",
                reason = resolveStyleLockReason(studio, StyleFieldLock.STEPS),
            ),
        )
    }
    if (cfgLocked) {
        add(
            LockedStudioField(
                key = "cfg",
                label = "CFG Scale",
                value = NumberFormatters.formatFixed(studio.cfg, 1),
                reason = resolveStyleLockReason(studio, StyleFieldLock.CFG),
            ),
        )
    }
    if (supportsClipSkip && clipSkipLocked) {
        add(
            LockedStudioField(
                key = "clip_skip",
                label = "Clip Skip",
                value = "${studio.clipSkip}",
                reason = resolveStyleLockReason(studio, StyleFieldLock.CLIP_SKIP),
            ),
        )
    }
    if (samplerLocked) {
        add(
            LockedStudioField(
                key = "sampler",
                label = "Sampler",
                value = studio.sampler,
                reason = resolveStyleLockReason(studio, StyleFieldLock.SAMPLER),
            ),
        )
    }
    if (schedulerLocked) {
        add(
            LockedStudioField(
                key = "scheduler",
                label = "Scheduler",
                value = studio.scheduler,
                reason = resolveStyleLockReason(studio, StyleFieldLock.SCHEDULER),
            ),
        )
    }
}

@Composable
private fun LockedSettingReadOnlyRow(
    field: LockedStudioField,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_locked_field_${field.key}")
            .alpha(0.78f)
            .clip(RoundedCornerShape(10.dp))
            .background(HordeColors.SubCardSurface.copy(alpha = 0.7f))
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = "Locked",
            tint = HordeColors.TextMuted,
            modifier = Modifier.size(16.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = field.label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = field.reason,
                fontSize = 11.sp,
                color = HordeColors.TextMuted.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = field.value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = HordeColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun PickerRowButton(
    label: String,
    value: String,
    locked: Boolean,
    lockIcon: Boolean = locked,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(HordeColors.SubCardSurface)
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
            .clickable(enabled = !locked, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 12.sp, color = HordeColors.TextMuted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (locked) HordeColors.TextMuted else HordeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (lockIcon) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = "Locked",
                    tint = HordeColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (!locked) {
                Icon(Icons.Outlined.ChevronRight, null, tint = HordeColors.TextMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun CompactSliderInputLayout(
    label: String,
    draft: String,
    onDraftChange: (String) -> Unit,
    onCommit: (() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    keyboardType: KeyboardType,
    inputWidthDp: androidx.compose.ui.unit.Dp,
    accent: Color,
    enabled: Boolean,
    inputTestTag: String? = null,
    sliderContent: @Composable (Modifier) -> Unit,
) {
    val focusGuard = rememberFocusGuard(
        onCommit = onCommit,
        onFocusChanged = onFocusChanged,
    )
    val numberInput: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(inputWidthDp)
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(HordeColors.SubCardSurface)
                .border(1.dp, accent.copy(alpha = if (enabled) 0.65f else 0.3f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            val baseModifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    focusGuard.onFocusChanged(focusState.isFocused)
                }
            val fieldModifier = if (inputTestTag != null) {
                baseModifier.testTag(inputTestTag)
            } else {
                baseModifier
            }

            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                enabled = enabled,
                singleLine = true,
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = if (onCommit != null) ImeAction.Done else ImeAction.Default,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusGuard.commit(clearFocus = true)
                    },
                ),
                textStyle = TextStyle(
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (enabled) accent else HordeColors.TextMuted,
                    textAlign = TextAlign.Center,
                ),
                modifier = fieldModifier,
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val inlineWithSlider = maxWidth >= 195.dp
        if (inlineWithSlider) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, fontSize = 12.sp, color = HordeColors.TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sliderContent(Modifier.weight(1f))
                    numberInput()
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, fontSize = 12.sp, color = HordeColors.TextSecondary)
                    numberInput()
                }
                sliderContent(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun LogIntSliderRow(
    label: String,
    value: Int,
    sliderPosition: Float,
    onSliderChange: (Float) -> Unit,
    onManualChange: (Int) -> Unit,
    minVal: Int,
    maxVal: Int,
    zone: SliderZone,
    enabled: Boolean,
) {
    val accent = sliderZoneColor(zone)
    var lastCommittedValue by remember { mutableIntStateOf(value) }
    var draft by remember { mutableStateOf(value.toString()) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        val userIsDrafting = isFocused && (draft.isBlank() || (draft.toIntOrNull() ?: lastCommittedValue) != lastCommittedValue)
        if (!userIsDrafting && lastCommittedValue != value) {
            lastCommittedValue = value
            draft = value.toString()
        }
    }

    val commit: () -> Unit = {
        val parsed = draft.toIntOrNull()
        val resolved = if (parsed != null) parsed.coerceIn(minVal, maxVal) else lastCommittedValue
        lastCommittedValue = resolved
        draft = resolved.toString()
        onManualChange(resolved)
    }

    CompactSliderInputLayout(
        label = label,
        draft = draft,
        onDraftChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            draft = digits
            digits.toIntOrNull()?.let { parsed ->
                val clamped = parsed.coerceIn(minVal, maxVal)
                lastCommittedValue = clamped
                onManualChange(clamped)
            }
        },
        onCommit = commit,
        onFocusChanged = { focused -> isFocused = focused },
        keyboardType = KeyboardType.Number,
        inputWidthDp = 56.dp,
        accent = accent,
        enabled = enabled,
        inputTestTag = "${label.lowercase().replace(' ', '_')}_input",
    ) { mod ->
        Slider(
            value = sliderPosition,
            onValueChange = { pos ->
                isFocused = false
                onSliderChange(pos)
            },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
            modifier = mod,
        )
    }
}

@Composable
fun LogFloatSliderRow(
    label: String,
    value: Float,
    sliderPosition: Float,
    onSliderChange: (Float) -> Unit,
    onManualChange: (Float) -> Unit,
    decimals: Int,
    zone: SliderZone,
    enabled: Boolean,
) {
    val accent = sliderZoneColor(zone)
    var lastCommittedValue by remember { mutableFloatStateOf(value) }
    var draft by remember { mutableStateOf(NumberFormatters.formatFixed(value, decimals)) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            val formattedValue = NumberFormatters.formatFixed(value, decimals)
            if (abs(value - lastCommittedValue) > 1e-4f || draft != formattedValue) {
                lastCommittedValue = value
                draft = formattedValue
            }
        }
    }

    val commit: () -> Unit = {
        val parsed = draft.toFloatOrNull()
        val resolved = parsed ?: lastCommittedValue
        lastCommittedValue = resolved
        draft = NumberFormatters.formatFixed(resolved, decimals)
        onManualChange(resolved)
    }

    CompactSliderInputLayout(
        label = label,
        draft = draft,
        onDraftChange = { raw ->
            val filtered = raw.filterIndexed { index, c ->
                c.isDigit() || (c == '.' && raw.indexOf('.') == index) || (c == '-' && index == 0)
            }
            draft = filtered
            filtered.toFloatOrNull()?.let { parsed ->
                lastCommittedValue = parsed
                onManualChange(parsed)
            }
        },
        onCommit = commit,
        onFocusChanged = { focused -> isFocused = focused },
        keyboardType = KeyboardType.Decimal,
        inputWidthDp = 62.dp,
        accent = accent,
        enabled = enabled,
        inputTestTag = "${label.lowercase().replace(' ', '_')}_input",
    ) { mod ->
        Slider(
            value = sliderPosition,
            onValueChange = { pos ->
                isFocused = false
                onSliderChange(pos)
            },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
            modifier = mod,
        )
    }
}

@Composable
fun LinearFloatSliderRow(
    label: String,
    value: Float,
    minVal: Float,
    maxVal: Float,
    step: Float,
    onValueChange: (Float) -> Unit,
    decimals: Int,
    zone: SliderZone,
    enabled: Boolean,
) {
    val accent = sliderZoneColor(zone)
    var lastCommittedValue by remember { mutableFloatStateOf(value) }
    var draft by remember { mutableStateOf(NumberFormatters.formatFixed(value, decimals)) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            val formattedValue = NumberFormatters.formatFixed(value, decimals)
            if (abs(value - lastCommittedValue) > 1e-4f || draft != formattedValue) {
                lastCommittedValue = value
                draft = formattedValue
            }
        }
    }

    val commit: () -> Unit = {
        val parsed = draft.toFloatOrNull()
        val resolved = (parsed ?: lastCommittedValue).coerceIn(minVal, maxVal)
        lastCommittedValue = resolved
        draft = NumberFormatters.formatFixed(resolved, decimals)
        onValueChange(resolved)
    }

    CompactSliderInputLayout(
        label = label,
        draft = draft,
        onDraftChange = { raw ->
            val filtered = raw.filterIndexed { index, c ->
                c.isDigit() || (c == '.' && raw.indexOf('.') == index) || (c == '-' && index == 0 && minVal < 0f)
            }
            draft = filtered
            filtered.toFloatOrNull()?.let { parsed ->
                val clamped = parsed.coerceIn(minVal, maxVal)
                lastCommittedValue = clamped
                onValueChange(clamped)
            }
        },
        onCommit = commit,
        onFocusChanged = { focused -> isFocused = focused },
        keyboardType = KeyboardType.Decimal,
        inputWidthDp = 62.dp,
        accent = accent,
        enabled = enabled,
        inputTestTag = "${label.lowercase().replace(' ', '_')}_input",
    ) { mod ->
        Slider(
            value = value.coerceIn(minVal, maxVal),
            valueRange = minVal..maxVal,
            onValueChange = { pos ->
                isFocused = false
                val snapped = if (step > 0f) {
                    (minVal + ((pos - minVal) / step).roundToInt().toDouble() * step.toDouble())
                        .toFloat()
                        .coerceIn(minVal, maxVal)
                } else {
                    pos.coerceIn(minVal, maxVal)
                }
                lastCommittedValue = snapped
                draft = NumberFormatters.formatFixed(snapped, decimals)
                onValueChange(snapped)
            },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
            modifier = mod,
        )
    }
}

@Composable
fun LinearIntSliderRow(
    label: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    onValueChange: (Int) -> Unit,
    zone: SliderZone,
    enabled: Boolean,
) {
    val accent = sliderZoneColor(zone)
    var lastCommittedValue by remember { mutableIntStateOf(value) }
    var draft by remember { mutableStateOf(value.toString()) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        val userIsDrafting = isFocused && (draft.isBlank() || (draft.toIntOrNull() ?: lastCommittedValue) != lastCommittedValue)
        if (!userIsDrafting && lastCommittedValue != value) {
            lastCommittedValue = value
            draft = value.toString()
        }
    }

    val commit: () -> Unit = {
        val parsed = draft.toIntOrNull()
        val resolved = if (parsed != null) parsed.coerceIn(minVal, maxVal) else lastCommittedValue
        lastCommittedValue = resolved
        draft = resolved.toString()
        onValueChange(resolved)
    }

    CompactSliderInputLayout(
        label = label,
        draft = draft,
        onDraftChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            draft = digits
            digits.toIntOrNull()?.let { parsed ->
                val clamped = parsed.coerceIn(minVal, maxVal)
                lastCommittedValue = clamped
                onValueChange(clamped)
            }
        },
        onCommit = commit,
        onFocusChanged = { focused -> isFocused = focused },
        keyboardType = KeyboardType.Number,
        inputWidthDp = 56.dp,
        accent = accent,
        enabled = enabled,
        inputTestTag = "${label.lowercase().replace(' ', '_')}_input",
    ) { mod ->
        Slider(
            value = value.toFloat(),
            valueRange = minVal.toFloat()..maxVal.toFloat(),
            steps = (maxVal - minVal - 1).coerceAtLeast(0),
            onValueChange = { pos ->
                isFocused = false
                val rounded = pos.roundToInt()
                lastCommittedValue = rounded
                draft = rounded.toString()
                onValueChange(rounded)
            },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
            modifier = mod,
        )
    }
}

@Composable
private fun DropdownFieldRow(
    label: String,
    selected: String,
    options: List<String>,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    trailingHeaderAction: (@Composable () -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 12.sp, color = HordeColors.TextSecondary)
            trailingHeaderAction?.invoke()
        }
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(HordeColors.SubCardSurface)
                    .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selected,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (enabled) HordeColors.TextPrimary else HordeColors.TextMuted,
                )
                Icon(Icons.Outlined.ExpandMore, null, tint = HordeColors.TextMuted, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                        onClick = {
                            onSelect(opt)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ToggleChipButton(
    text: String,
    selected: Boolean,
    italic: Boolean = false,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
    square: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) HordeColors.TealContainer else HordeColors.ElevatedButton)
            .border(
                1.dp,
                if (selected) HordeColors.TealPrimary.copy(alpha = 0.6f) else HordeColors.BorderSubtle,
                RoundedCornerShape(8.dp),
            )
            .alpha(if (enabled) 1.0f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.selected = selected }
            .then(if (square) Modifier else Modifier.padding(contentPadding)),
        contentAlignment = Alignment.Center,
    ) {
        if (square) {
            Layout(
                content = {
                    Box(
                        modifier = Modifier.padding(contentPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = text,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                            color = if (selected) HordeColors.TealSoft else HordeColors.TextSecondary,
                        )
                    }
                },
            ) { measurables, constraints ->
                val placeable = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
                val side = maxOf(
                    placeable.width,
                    placeable.height,
                    constraints.minWidth,
                    constraints.minHeight,
                ).let { target -> minOf(target, constraints.maxWidth, constraints.maxHeight) }
                layout(side, side) {
                    placeable.placeRelative(
                        x = (side - placeable.width) / 2,
                        y = (side - placeable.height) / 2,
                    )
                }
            }
        } else {
            Text(
                text = text,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                color = if (selected) HordeColors.TealSoft else HordeColors.TextSecondary,
            )
        }
    }
}

@Composable
internal fun SeedInputField(
    seed: String,
    enabled: Boolean,
    onSeedChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = seed,
        onValueChange = onSeedChange,
        enabled = enabled,
        singleLine = true,
        label = { Text("Seed", fontSize = 12.sp) },
        placeholder = { Text("Blank = random") },
        trailingIcon = {
            HordeIconButton(
                tooltip = "Clear seed",
                onClick = { onSeedChange("") },
                enabled = enabled,
                modifier = Modifier.testTag("studio_seed_clear_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Clear,
                    contentDescription = "Clear seed",
                    tint = if (enabled) HordeColors.TextSecondary else HordeColors.TextMuted,
                )
            }
        },
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .testTag("studio_seed_input"),
    )
}



@Composable
internal fun SharedKeyLimitWarningBanner(
    violation: SharedKeyLimitViolation,
    autoOverflowEnabled: Boolean,
    onSwitchToPersonalKey: () -> Unit,
    modifier: Modifier = Modifier,
    switchActionLabel: String = "Use personal/anonymous key",
) {
    Surface(
        color = HordeColors.CardSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.dp, HordeColors.AmberText.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .testTag("studio_shared_key_limit_banner"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                )
                Text(
                    text = violation.message,
                    fontSize = 12.sp,
                    color = HordeColors.AmberText,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = if (autoOverflowEnabled) {
                    "Auto-overflow is enabled: this request will submit using your personal/anonymous key."
                } else {
                    "This request will stay queued locally instead of spending personal kudos."
                },
                fontSize = 11.sp,
                color = HordeColors.TextSecondary,
            )
            HordeTextButton(
                tooltip = "Switch generation to your personal or anonymous key",
                onClick = onSwitchToPersonalKey,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("studio_shared_key_switch_button"),
            ) {
                Text(
                    text = switchActionLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TealSoft,
                )
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioQueueJobCard(
    job: HordeJob,
    onViewInGallery: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    onLoadSettings: () -> Unit,
) {
    val lifecycle = GenerationLifecycleClassifier.classifyUi(job)
    val isActive = lifecycle.isActive
    val statusText = lifecycle.shortStatusText
    val canRestoreOrRetry = LiveGenerationParser.hasResubmittableMetadata(job)

    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .testTag("studio_queue_card_${job.id}")
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${job.models.joinToString(", ")} · ${job.finished}/${job.total}",
                        fontSize = 12.sp,
                        color = HordeColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (job.finished > 0) {
                        Row(
                            modifier = Modifier
                                .testTag("studio_queue_view_${job.id}")
                                .clip(RoundedCornerShape(8.dp))
                                .background(HordeColors.TealContainer)
                                .clickable(onClick = onViewInGallery)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Collections,
                                contentDescription = "View in gallery",
                                tint = HordeColors.TealSoft,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("View", fontSize = 11.sp, color = HordeColors.TealSoft)
                        }
                    }
                    if (isActive) {
                        HordeIconButton(
                            tooltip = "Cancel job",
                            onClick = onCancel,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("studio_queue_cancel_${job.id}"),
                        ) {
                            Icon(Icons.Outlined.Stop, "Cancel", tint = HordeColors.RoseText, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        HordeIconButton(
                            tooltip = "Clear job from Studio list",
                            onClick = onClear,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("studio_queue_clear_${job.id}"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, "Clear", tint = HordeColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (!isActive) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HordeOutlinedButton(
                        tooltip = if (canRestoreOrRetry) "Retry job with a new seed" else "Saved metadata unavailable to retry",
                        onClick = onRetry,
                        enabled = canRestoreOrRetry,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_queue_retry_${job.id}"),
                    ) {
                        Icon(
                            Icons.Outlined.RestartAlt,
                            contentDescription = "Retry",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", fontSize = 11.sp)
                    }
                    HordeOutlinedButton(
                        tooltip = if (canRestoreOrRetry) "Load job settings into Studio" else "Saved metadata unavailable to load settings",
                        onClick = onLoadSettings,
                        enabled = canRestoreOrRetry,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_queue_load_settings_${job.id}"),
                    ) {
                        Icon(
                            Icons.Outlined.Tune,
                            contentDescription = "Load Settings",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Load Settings", fontSize = 11.sp)
                    }
                }
            }
            if (lifecycle.isRunnable) {
                val progress = if (job.total > 0) job.finished.toFloat() / job.total else 0f
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
