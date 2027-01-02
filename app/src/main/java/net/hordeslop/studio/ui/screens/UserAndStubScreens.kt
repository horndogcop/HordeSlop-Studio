package net.hordeslop.studio.ui.screens

import net.hordeslop.studio.data.remote.StylesRepositoryNames as RepositoryNames
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import net.hordeslop.studio.service.NotificationPermissionHelper
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import net.hordeslop.studio.domain.EmbeddedSharedKeyLimits
import net.hordeslop.studio.domain.SharedKeyMetadata
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeSwitch
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.ModelStyleBrowserEngine
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.HordeFormatters
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.domain.HordePerformanceSummary
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.LiveGenerationParser
import net.hordeslop.studio.domain.LiveRemoteGeneration
import net.hordeslop.studio.domain.NewsUiState
import net.hordeslop.studio.domain.PickerFilterState
import net.hordeslop.studio.domain.UserModerationPatch
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.components.AiHordeWebViewPane
import net.hordeslop.studio.ui.components.CollapsibleSectionHeader
import net.hordeslop.studio.ui.components.DetailRow
import net.hordeslop.studio.ui.components.HordeToastBanner
import net.hordeslop.studio.ui.components.ModeratorModeActiveBanner
import net.hordeslop.studio.ui.components.ModeratorModeToggleButton
import net.hordeslop.studio.ui.components.ResponsiveTwoColumnGrid
import net.hordeslop.studio.ui.components.StatTile
import net.hordeslop.studio.ui.components.launchActivityForDestination
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
fun MainHubScreen(
    userStats: UserStatsSummary,
    activeJobs: List<HordeJob>,
    savedImageCount: Int,
    apiBaseUrl: String,
    onOpenDestination: (ActivityDestination) -> Unit,
    newsState: NewsUiState = NewsUiState(),
    dismissedNewsItemId: String = "",
    openNewsModalOnLaunch: Boolean = false,
    onNewsModalHandled: () -> Unit = {},
    onRefreshNews: (force: Boolean) -> Unit = {},
    onDismissNewsItem: (itemId: String) -> Unit = {},
    onShowToast: (String) -> Unit = {},
) {
    val pendingJobs = activeJobs.count { it.status.isActiveInQueue }
    val authSubtitle = when (userStats.authMode) {
        AuthMode.USER_KEY -> "${userStats.username ?: "Signed in"} · ${userStats.kudos.toInt()} kudos"
        AuthMode.SHARED_KEY -> "Shared key · ${userStats.sharedKeyRemainingKudos ?: 0} kudos"
        AuthMode.ANONYMOUS -> "Anonymous · Tap to inspect Horde stats"
    }
    val primaryCards = listOf(
        Triple(
            ActivityDestination.IMAGE_GEN,
            Icons.Outlined.Image,
            if (pendingJobs > 0) "$pendingJobs active in queue" else "Generate Images",
        ),
        Triple(
            ActivityDestination.GALLERY,
            Icons.Outlined.Collections,
            "$savedImageCount saved WebP image(s)",
        ),
        Triple(
            ActivityDestination.USER,
            Icons.Outlined.Public,
            authSubtitle,
        ),
        Triple(
            ActivityDestination.SETTINGS,
            Icons.Outlined.Settings,
            apiBaseUrl.removePrefix("https://").removeSuffix("/"),
        ),
    )
    val moreToolsCards = listOf(
        Triple(ActivityDestination.MODELS, Icons.Outlined.Memory, "Browse active AI Horde models"),
        Triple(ActivityDestination.STYLES, Icons.Outlined.Palette, "Browse AI Horde styles & templates"),
        Triple(ActivityDestination.WORKERS, Icons.Outlined.Dns, "Browse & manage AI Horde workers"),
        Triple(ActivityDestination.USER_LOOKUP, Icons.Outlined.PersonSearch, "Look up AI Horde users by ID"),
    )
    val plannedTools = listOf(
        PlannedHubTool(
            title = "Text Styles",
            icon = Icons.Outlined.Style,
            subtitle = "Text styles (Planned)",
            testTag = "main_hub_planned_text_styles",
        ),
        PlannedHubTool(
            title = "Text",
            icon = Icons.Outlined.Description,
            subtitle = "Text & chat generation (Planned)",
            testTag = "main_hub_planned_text",
        ),
        PlannedHubTool(
            title = "Alchemist",
            icon = Icons.Outlined.AutoAwesome,
            subtitle = "Interrogation & post-processing (Planned)",
            testTag = "main_hub_planned_alchemist",
        ),
    )
    var plannedCollapsed by rememberSaveable { mutableStateOf(true) }
    var showNewsModal by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openNewsModalOnLaunch) {
        if (openNewsModalOnLaunch) {
            showNewsModal = true
            onNewsModalHandled()
        }
    }

    val scrollState = rememberScrollState()
    val scrollContentPadding = 12.dp
    val scrollTopPaddingPx = with(LocalDensity.current) { scrollContentPadding.toPx() }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var newsCardTopPx by remember { mutableStateOf<Float?>(null) }
    var newsCardBottomPx by remember { mutableStateOf<Float?>(null) }
    val isNewsCardVisible by remember(scrollTopPaddingPx) {
        derivedStateOf {
            val top = newsCardTopPx ?: return@derivedStateOf true
            val bottom = newsCardBottomPx ?: return@derivedStateOf true
            if (viewportHeightPx <= 0) return@derivedStateOf true
            val visibleTop = scrollState.value.toFloat()
            val visibleBottom = visibleTop + viewportHeightPx.toFloat()
            bottom > visibleTop && top < visibleBottom
        }
    }
    val latestNews = newsState.latestItem
    val showTopBanner = latestNews != null &&
        !isNewsCardVisible &&
        latestNews.id != dismissedNewsItemId

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showTopBanner,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            if (latestNews != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp),
                ) {
                    NewsNotificationBanner(
                        item = latestNews,
                        onOpenNews = { showNewsModal = true },
                        onDismiss = { onDismissNewsItem(latestNews.id) },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewportHeightPx = it.height }
                .verticalScroll(scrollState)
                .padding(scrollContentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioCard {
                val appTitle = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
                    "HordeSlop Studio v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODENAME})"
                } else {
                    "HordeSlop Studio v${BuildConfig.VERSION_NAME}"
                }
                Text(
                    text = appTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
                Text(
                    "Choose a workspace to open. Each screen can run in its own window or inside Home.",
                    fontSize = 12.sp,
                    color = HordeColors.TextMuted,
                )
                ResponsiveTwoColumnGrid(
                    items = primaryCards.map { (dest, icon, subtitle) ->
                        {
                            HubDestinationButton(
                                title = dest.label,
                                subtitle = subtitle,
                                icon = icon,
                                accent = dest == ActivityDestination.IMAGE_GEN,
                                onClick = { onOpenDestination(dest) },
                            )
                        }
                    },
                )
            }

            StudioCard {
                Text("More Tools", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                ResponsiveTwoColumnGrid(
                    items = moreToolsCards.map { (dest, icon, subtitle) ->
                        {
                            HubDestinationButton(
                                title = dest.label,
                                subtitle = subtitle,
                                icon = icon,
                                accent = false,
                                onClick = { onOpenDestination(dest) },
                            )
                        }
                    },
                )
            }

            MainHubNewsCard(
                newsState = newsState,
                onOpenModal = { showNewsModal = true },
                onRetry = { onRefreshNews(true) },
                modifier = Modifier.onGloballyPositioned { coords ->
                    val bounds = coords.boundsInParent()
                    newsCardTopPx = bounds.top + scrollTopPaddingPx
                    newsCardBottomPx = bounds.bottom + scrollTopPaddingPx
                },
            )

            StudioCard(modifier = Modifier.testTag("main_hub_planned_section")) {
                CollapsibleSectionHeader(
                    title = "Planned",
                    collapsed = plannedCollapsed,
                    onToggle = { plannedCollapsed = !plannedCollapsed },
                    headerTestTag = "main_hub_planned_header",
                    iconAtEnd = true,
                    fontSize = 13.sp,
                )
                if (!plannedCollapsed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("main_hub_planned_body"),
                    ) {
                        ResponsiveTwoColumnGrid(
                            items = plannedTools.map { item ->
                                {
                                    PlannedToolCard(
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        icon = item.icon,
                                        modifier = Modifier.testTag(item.testTag),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showNewsModal) {
        NewsFeedModalSheet(
            newsState = newsState,
            onRefresh = onRefreshNews,
            onDismiss = { showNewsModal = false },
            onShowToast = onShowToast,
        )
    }
}

private data class PlannedHubTool(
    val title: String,
    val icon: ImageVector,
    val subtitle: String,
    val testTag: String,
)

@Composable
private fun PlannedToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .alpha(0.55f)
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = HordeColors.TextMuted,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextSecondary)
                Text(subtitle, fontSize = 11.sp, color = HordeColors.TextMuted)
            }
        }
    }
}

@Composable
private fun HubDestinationButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit,
) {
    HordeTooltipBox(tooltip = "Open $title") {
        Surface(
            color = if (accent) HordeColors.TealContainer else HordeColors.SubCardSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (accent) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                    RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onClick),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (accent) HordeColors.TealSoft else HordeColors.TextSecondary,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                    Text(subtitle, fontSize = 11.sp, color = HordeColors.TextMuted)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = HordeColors.TextMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserScreen(
    vm: MainViewModel,
    studio: StudioUiState,
    settings: AppSettings,
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* handled */ },
    )
    val toggleCollector: (Boolean) -> Unit = { enabled ->
        if (enabled &&
            !settings.notificationPromptShown &&
            NotificationPermissionHelper.isPermissionRequired() &&
            !NotificationPermissionHelper.hasRuntimePermission(context)
        ) {
            vm.setNotificationPromptShown(true)
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.setBackgroundCollectorEnabled(enabled)
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var webViewVisited by rememberSaveable { mutableStateOf(selectedTab == 1) }
    val hordeTabScrollState = rememberScrollState()
    var inspectedItem by remember { mutableStateOf<LiveRemoteGeneration?>(null) }
    var showSharedKeyDialog by remember { mutableStateOf(false) }

    val stats = studio.userStats
    val performance = studio.hordePerformance
    val authMode = AuthMode.inferFromKey(settings.hordeApiKey)
    val collectorEnabled by vm.backgroundCollectorEnabled.collectAsState()
    val sharedKeyStatus by vm.sharedKeyStatus.collectAsStateWithLifecycle()

    LaunchedEffect(settings.hordeApiKey) {
        vm.refreshLiveRemoteGenerations()
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            webViewVisited = true
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = HordeColors.BarSurface,
            contentColor = HordeColors.TealSoft,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = HordeColors.TealPrimary,
                )
            },
        ) {
            listOf("Horde & Live", "aihorde.net").forEachIndexed { index, title ->
                Tab(
                    modifier = Modifier.testTag(
                        if (index == 0) "user_tab_horde_live" else "user_tab_aihorde_web",
                    ),
                    selected = selectedTab == index,
                    onClick = {
                        if (index == 1) {
                            webViewVisited = true
                        }
                        selectedTab = index
                    },
                    text = {
                        HordeTooltipBox(tooltip = "Switch to $title tab") {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (selectedTab == index) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selectedTab == index) HordeColors.TealSoft else HordeColors.TextMuted,
                            )
                        }
                    },
                )
            }
        }

        HordeToastBanner(
            message = studio.toastMessage,
            onClear = vm::clearToast,
            autoDismissMillis = 2_800L,
            borderColor = null,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        ) {
            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(hordeTabScrollState)
                        .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val eligibleStylesCount = studio.styles.count { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
                HordeStatusCard(
                    performance = performance,
                    stylesCount = eligibleStylesCount,
                    teamsCount = studio.teamsList.size,
                    onRefresh = vm::refreshUserStats,
                    onOpenStyles = { launchActivityForDestination(context, ActivityDestination.STYLES) },
                    onOpenTeams = { vm.setTeamsModalVisible(true) },
                    onOpenImageWorkers = {
                        vm.prepareWorkersBrowser(
                            scope = WorkerDirectoryScope.ALL_WORKERS,
                            typeFilter = WorkerTypeFilter.IMAGE,
                        )
                        launchActivityForDestination(context, ActivityDestination.WORKERS)
                    },
                    onOpenTextWorkers = {
                        vm.prepareWorkersBrowser(
                            scope = WorkerDirectoryScope.ALL_WORKERS,
                            typeFilter = WorkerTypeFilter.TEXT,
                        )
                        launchActivityForDestination(context, ActivityDestination.WORKERS)
                    },
                )

                if (sharedKeyStatus.isActiveForGeneration) {
                    SharedKeyStatusCard(
                        metadata = sharedKeyStatus.metadata,
                        embeddedLimits = if (sharedKeyStatus.isEmbeddedActive) sharedKeyStatus.embeddedLimits else null,
                        embeddedUsesCount = sharedKeyStatus.embeddedUsesCount,
                        onManageClick = { showSharedKeyDialog = true },
                        onInspectOwner = vm::openUserProfileByOwner,
                    )
                } else {
                    GenerationSharedKeyEntryCard(
                        status = sharedKeyStatus,
                        onOpenConfigure = { showSharedKeyDialog = true },
                    )
                }

                AccountSectionCard(
                    stats = stats,
                    authMode = authMode,
                    onOpenProfile = { vm.setProfileModalVisible(true) },
                    onOpenKudos = { vm.setKudosModalVisible(true) },
                    onOpenWorkers = {
                        if (authMode == AuthMode.USER_KEY) {
                            vm.setWorkersModalVisible(true, scope = WorkerDirectoryScope.MY_WORKERS)
                        } else {
                            vm.showToast("Add a personal API key in Settings to manage workers")
                        }
                    },
                    onOpenSharedKeys = {
                        if (authMode == AuthMode.USER_KEY) {
                            vm.setSharedKeysModalVisible(true)
                        } else {
                            vm.showToast("Add a personal API key in Settings to manage shared keys")
                        }
                    },
                    onQuickCreateSharedKey = {
                        vm.setSharedKeysModalVisible(true, openCreateImmediately = true)
                    },
                )

                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.CloudQueue, null, tint = HordeColors.TealSoft)
                            Text(
                                "Live Client Generations",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                            )
                        }
                        HordeIconButton(
                            tooltip = "Refresh live generations",
                            onClick = vm::refreshLiveRemoteGenerations,
                            enabled = !studio.liveRemoteLoading,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                "Refresh live generations",
                                tint = HordeColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Text(
                        "Inspect ongoing image requests submitted under your personal API key across any AI Horde client.",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                    Text(
                        "Note: Generations made on a shared key will not show up in this list.",
                        fontSize = 11.sp,
                        color = HordeColors.AmberText,
                        modifier = Modifier.testTag("live_generations_shared_key_notice"),
                    )

                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (collectorEnabled) HordeColors.TealPrimary.copy(alpha = 0.5f) else HordeColors.BorderSubtle,
                                RoundedCornerShape(10.dp),
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { toggleCollector(!collectorEnabled) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                    text = "Background Collector (30s)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = HordeColors.TextPrimary,
                                    )
                                Text(
                                    text = when {
                                        collectorEnabled && authMode != AuthMode.USER_KEY ->
                                            "Active, waiting for a personal API key in Settings"
                                        collectorEnabled ->
                                            "Polling every 30s on Other App Checks channel"
                                        else ->
                                            "Automatically collect outside-client results in the background"
                                    },
                                    fontSize = 11.sp,
                                    color = if (collectorEnabled) HordeColors.TealSoft else HordeColors.TextMuted,
                                )
                            }
                            HordeSwitch(
                                checked = collectorEnabled,
                                onCheckedChange = toggleCollector,
                            )
                        }
                    }

                    if (studio.liveRemoteLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = HordeColors.TealPrimary,
                            trackColor = HordeColors.SubCardSurface,
                        )
                    }

                    when {
                        authMode != AuthMode.USER_KEY -> {
                            Surface(
                                color = HordeColors.SubCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "A personal AI Horde API key is required to list active generations across clients. Shared and anonymous keys are not exposed by /v2/find_user.",
                                        fontSize = 12.sp,
                                        color = HordeColors.TextMuted,
                                    )
                                    HordeOutlinedButton(
                                        tooltip = "Configure personal API key in Settings",
                                        onClick = { launchActivityForDestination(context, ActivityDestination.SETTINGS) },
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text("Configure API Key", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        studio.liveRemoteError != null -> {
                            Surface(
                                color = HordeColors.SubCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.RoseZone.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        studio.liveRemoteError,
                                        fontSize = 12.sp,
                                        color = HordeColors.RoseText,
                                    )
                                    HordeOutlinedButton(
                                        tooltip = "Retry fetching live generations",
                                        onClick = vm::refreshLiveRemoteGenerations,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text("Retry", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        !studio.liveRemoteLoading && studio.liveRemoteGenerations.isEmpty() -> {
                            Text(
                                "No active image requests found on Horde for this API key. Note that requests created via shared keys or styled endpoints may not appear.",
                                fontSize = 12.sp,
                                color = HordeColors.TextMuted,
                            )
                        }

                        else -> {
                            studio.liveRemoteGenerations.forEach { item ->
                                LiveRemoteGenerationCard(
                                    item = item,
                                    onInspect = { inspectedItem = item },
                                    onApply = {
                                        vm.applyLiveGenerationParameters(item)
                                    },
                                    onTrack = { vm.adoptRemoteGeneration(item) },
                                )
                            }
                        }
                    }

                    if (studio.liveRemoteTextIds.isNotEmpty() || studio.liveRemoteAlchemyIds.isNotEmpty()) {
                        Text(
                            "Other active requests: ${studio.liveRemoteTextIds.size} text · ${studio.liveRemoteAlchemyIds.size} alchemy",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HordeColors.TextMuted,
                        )
                    }
                }
            }
            }
            if (webViewVisited) {
                val isWebTabActive = selectedTab == 1
                Box(
                    modifier = Modifier
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            if (isWebTabActive) {
                                layout(placeable.width, placeable.height) {
                                    placeable.placeRelative(0, 0)
                                }
                            } else {
                                layout(0, 0) {
                                    // Keep placeable placed offscreen so AndroidViewHolder remains attached across tab switches.
                                    placeable.placeRelative(-placeable.width - 100, 0)
                                }
                            }
                        },
                ) {
                    AiHordeWebViewPane(
                        onApplyParsedMetadata = { meta, msg ->
                            vm.applyParsedImageMetadata(meta, toastOverride = msg)
                            launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
                        },
                        onShowMessage = vm::showToast,
                        apiKey = settings.hordeApiKey,
                        isActive = isWebTabActive,
                        onBackAtRoot = { selectedTab = 0 },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    inspectedItem?.let { item ->
        LiveGenerationInspectDialog(
            item = item,
            onDismiss = { inspectedItem = null },
            onCopyJson = { vm.copyText("request JSON", item.rawRequestJson) },
            onCopyCurl = { vm.copyJsonRequestAsCurl(item.rawRequestJson) },
            onApply = {
                vm.applyLiveGenerationParameters(item)
                inspectedItem = null
            },
            onTrack = {
                vm.adoptRemoteGeneration(item)
                inspectedItem = item.copy(isTrackedLocally = true)
            },
            onCancelRequest = {
                vm.cancelRemoteGeneration(item.requestId)
                inspectedItem = null
            },
        )
    }

    if (studio.showKudosModal) {
        KudosTransferModal(studio = studio, vm = vm)
    }
    if (studio.showProfileModal) {
        UserProfileModal(
            studio = studio,
            vm = vm,
            onOpenAppSettings = { launchActivityForDestination(context, ActivityDestination.SETTINGS) },
            onOpenStyles = { creatorQuery ->
                if (!creatorQuery.isNullOrBlank()) {
                    vm.updateStylesPickerFilter { current ->
                        current.copy(
                            query = creatorQuery,
                            filterApi = true,
                            filterRepo = false,
                            selectedCategory = PickerFilterState.ALL_CATEGORY,
                        )
                    }
                }
                launchActivityForDestination(context, ActivityDestination.STYLES)
            },
        )
    }
    if (studio.showWorkersModal) {
        WorkersManagementModal(
            studio = studio,
            vm = vm,
            onOpenFullscreen = {
                vm.setWorkersModalVisible(false)
                launchActivityForDestination(context, ActivityDestination.WORKERS)
            },
        )
    }
    if (showSharedKeyDialog) {
        SharedKeySettingsDialog(
            status = sharedKeyStatus,
            onSaveKey = vm::saveUserSharedKey,
            onClearKey = vm::clearUserSharedKey,
            onSetEnabled = vm::setSharedKeyEnabled,
            onSetAutoOverflow = vm::setSharedKeyAutoOverflow,
            onRefresh = vm::refreshSharedKeyStatus,
            onEnableEmbeddedKey = vm::optInEmbeddedSharedKey,
            onInspectOwner = vm::openUserProfileByOwner,
            onDismiss = { showSharedKeyDialog = false },
        )
    }
    if (studio.showSharedKeysModal) {
        SharedKeysModal(studio = studio, vm = vm)
    }
    if (studio.showTeamsModal) {
        TeamsManagementModal(studio = studio, vm = vm)
    }
    if (studio.showUserLookupModal) {
        UserLookupModal(
            studio = studio,
            vm = vm,
            onOpenAppSettings = { launchActivityForDestination(context, ActivityDestination.SETTINGS) },
            onOpenStyles = { creatorQuery ->
                if (!creatorQuery.isNullOrBlank()) {
                    vm.updateStylesPickerFilter { current ->
                        current.copy(
                            query = creatorQuery,
                            filterApi = true,
                            filterRepo = false,
                            selectedCategory = PickerFilterState.ALL_CATEGORY,
                        )
                    }
                }
                launchActivityForDestination(context, ActivityDestination.STYLES)
            },
        )
    }
}

@Composable
fun HordeStatusCard(
    performance: HordePerformanceSummary?,
    stylesCount: Int = 0,
    teamsCount: Int = 0,
    onRefresh: () -> Unit,
    onOpenStyles: () -> Unit,
    onOpenTeams: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenImageWorkers: () -> Unit = {},
    onOpenTextWorkers: () -> Unit = {},
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Dns, null, tint = HordeColors.TealSoft)
                Text("Horde Status", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
            }
            HordeIconButton(
                tooltip = "Refresh user stats",
                onClick = onRefresh,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(Icons.Outlined.Refresh, "Refresh", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
        if (performance == null) {
            Text(
                text = "Loading Horde performance stats...",
                fontSize = 12.sp,
                color = HordeColors.TextMuted,
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    label = "Image Workers",
                    value = "${performance.workerCount} (${performance.threadCount} threads)",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenImageWorkers,
                    tooltip = "Browse active image workers on AI Horde",
                    surfaceModifier = Modifier.testTag("horde_status_image_workers_tile"),
                )
                StatTile(
                    "Queued Image",
                    "${performance.queuedRequests} reqs",
                    Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    "Queued Work",
                    "${HordeFormatters.formatWhole(performance.queuedMegapixelsteps)} MPsteps",
                    Modifier.weight(1f),
                )
                StatTile(
                    "Speed (1m)",
                    "${HordeFormatters.formatWhole(performance.pastMinuteMegapixelsteps)} MPsteps",
                    Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    label = "Text Workers",
                    value = "${performance.textWorkerCount} (${performance.textThreadCount} threads)",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTextWorkers,
                    tooltip = "Browse active text workers on AI Horde",
                    surfaceModifier = Modifier.testTag("horde_status_text_workers_tile"),
                )
                StatTile(
                    "Text Queue",
                    "${performance.queuedTextRequests} reqs · ${HordeFormatters.formatWhole(performance.pastMinuteTokens)} tok/m",
                    Modifier.weight(1f),
                )
            }
        }
        val stylesValue = if (stylesCount > 0) "$stylesCount" else "Browse"
        val teamsValue = if (teamsCount > 0) "$teamsCount" else "Browse"
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = "Styles",
                value = stylesValue,
                modifier = Modifier.weight(1f),
                onClick = onOpenStyles,
                tooltip = "Browse AI Horde styles & templates",
                surfaceModifier = Modifier.testTag("horde_status_styles_tile"),
            )
            StatTile(
                label = "Teams",
                value = teamsValue,
                modifier = Modifier.weight(1f),
                onClick = onOpenTeams,
                tooltip = "Browse, create, and manage AI Horde teams",
                surfaceModifier = Modifier.testTag("horde_status_teams_tile"),
            )
        }
    }
}

@Composable
fun AccountSectionCard(
    stats: UserStatsSummary,
    authMode: AuthMode,
    onOpenProfile: () -> Unit,
    onOpenKudos: () -> Unit,
    onOpenWorkers: () -> Unit,
    onOpenSharedKeys: () -> Unit,
    onQuickCreateSharedKey: () -> Unit,
) {
    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Person, null, tint = HordeColors.TealSoft)
                Text("Account", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
            }
            if (stats.authMode == AuthMode.USER_KEY) {
                HordeTooltipBox(tooltip = "Transfer kudos to another user") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenKudos)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("transfer_kudos_trigger"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Toll,
                            contentDescription = null,
                            tint = HordeColors.TealSoft,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Transfer Kudos",
                            fontSize = 12.sp,
                            color = HordeColors.TealSoft,
                        )
                    }
                }
            } else {
                HordeTooltipBox(tooltip = "Inspect profile and manage account settings") {
                    Text(
                        text = "Profile & Settings",
                        fontSize = 12.sp,
                        color = HordeColors.TealSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenProfile)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("profile_settings_trigger"),
                    )
                }
            }
        }
        when (stats.authMode) {
            AuthMode.USER_KEY -> {
                StatTile(
                    label = stats.username ?: "AI Horde User",
                    value = "${HordeFormatters.formatWhole(stats.kudos)} Kudos",
                    modifier = Modifier.fillMaxWidth(),
                    valueColor = HordeColors.TealSoft,
                    onClick = onOpenProfile,
                    tooltip = "Inspect profile and manage account settings",
                    surfaceModifier = Modifier.testTag("profile_card_trigger"),
                    labelColor = HordeColors.TextPrimary,
                    labelFontSize = 14.sp,
                    labelFontWeight = FontWeight.SemiBold,
                    valueFontSize = 15.sp,
                    badgeText = if (stats.trusted) "Trusted" else null,
                    trailingValueText = "Tap to view profile",
                    showChevron = false,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Requests", "${stats.recordsRequests}", Modifier.weight(1f))
                    StatTile(
                        "Usage MPsteps",
                        HordeFormatters.formatDecimal1(stats.recordsMegapixelsteps),
                        Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(
                        label = "Workers",
                        value = "${stats.workerCount}",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenWorkers,
                        tooltip = "Manage your AI Horde workers, maintenance, and messages",
                        surfaceModifier = Modifier.testTag("account_workers_tile"),
                    )
                    StatTile(
                        "Contributed MPsteps",
                        HordeFormatters.formatDecimal1(stats.contributedMegapixelsteps),
                        Modifier.weight(1f),
                    )
                }
            }
            AuthMode.SHARED_KEY -> {
                StatTile(
                    label = "Shared Key: ${stats.sharedKeyName ?: "Active"}",
                    value = "${stats.sharedKeyRemainingKudos ?: 0} Kudos left",
                    modifier = Modifier.fillMaxWidth(),
                    valueColor = HordeColors.AmberText,
                    surfaceModifier = Modifier.testTag("account_shared_key_tile"),
                    labelColor = HordeColors.TextPrimary,
                    labelFontSize = 14.sp,
                    labelFontWeight = FontWeight.Medium,
                    supportingText = "Max steps: ${stats.sharedKeyMaxSteps ?: "-"} · Expiry: ${stats.sharedKeyExpiry ?: "None"}",
                )
            }
            AuthMode.ANONYMOUS -> {
                StatTile(
                    label = "Auth Mode",
                    value = "Anonymous",
                    modifier = Modifier.fillMaxWidth(),
                    valueColor = HordeColors.TextPrimary,
                    surfaceModifier = Modifier.testTag("account_anonymous_tile"),
                    supportingText = "Add an API key in Settings to track kudos, workers, and higher priority.",
                )
            }
        }
        Surface(
            color = HordeColors.SubCardSurface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
        ) {
            HordeTooltipBox(tooltip = "Manage your AI Horde shared API keys") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSharedKeys)
                        .padding(10.dp)
                        .testTag("shared_keys_card_trigger"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Key, null, tint = HordeColors.TealSoft)
                        Column {
                            Text(
                                text = "Shared Keys",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                            )
                            Text(
                                text = if (authMode == AuthMode.USER_KEY) {
                                    "${stats.sharedKeyIds.size} configured shared key(s)"
                                } else {
                                    "Create & manage keys you own (requires personal API key)"
                                },
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (authMode == AuthMode.USER_KEY) {
                            HordeButton(
                                tooltip = "Quick-create a new shared key",
                                onClick = onQuickCreateSharedKey,
                                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("shared_keys_quick_create_button"),
                            ) {
                                Icon(Icons.Outlined.Add, null, tint = HordeColors.OnPrimaryInk, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Create", fontSize = 11.sp, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Icon(Icons.Outlined.ChevronRight, "Open shared keys", tint = HordeColors.TextMuted)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveRemoteGenerationCard(
    item: LiveRemoteGeneration,
    onInspect: () -> Unit,
    onApply: () -> Unit,
    onTrack: () -> Unit,
) {
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.requestId.take(12),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TealSoft,
                )
                Text(
                    text = LiveGenerationParser.summarizeStatus(item),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = when {
                        item.faulted -> HordeColors.RoseText
                        !item.isPossible -> HordeColors.AmberText
                        item.done -> HordeColors.TealSoft
                        else -> HordeColors.TextSecondary
                    },
                )
            }

            Text(
                text = item.models.joinToString(", ").ifBlank { "Model unavailable" },
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            when {
                item.prompt.isNotBlank() -> Text(
                    text = item.prompt,
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                item.promptOmittedLegacy -> Text(
                    text = "Prompt omitted by API (legacy request)",
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic,
                    color = HordeColors.TextMuted,
                )
                item.requestLookupError != null -> Text(
                    text = item.requestLookupError,
                    fontSize = 11.sp,
                    color = HordeColors.AmberText,
                )
            }

            Text(
                text = LiveGenerationParser.summarizeParams(item),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextMuted,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HordeOutlinedButton(
                    tooltip = "Inspect live generation details",
                    onClick = onInspect,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Inspect", fontSize = 11.sp)
                }
                HordeOutlinedButton(
                    tooltip = "Apply live generation parameters to Studio",
                    onClick = onApply,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Apply to Studio", fontSize = 11.sp)
                }
                if (item.isTrackedLocally) {
                    HordeTextButton(
                        tooltip = "Already tracked in local queue",
                        onClick = {},
                        enabled = false,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("Tracked in Queue", fontSize = 11.sp, color = HordeColors.TealSoft)
                    }
                } else {
                    HordeButton(
                        tooltip = "Track generation in local queue",
                        onClick = onTrack,
                        colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "Track in Queue",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.OnPrimaryInk,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveGenerationInspectDialog(
    item: LiveRemoteGeneration,
    onDismiss: () -> Unit,
    onCopyJson: () -> Unit,
    onCopyCurl: () -> Unit,
    onApply: () -> Unit,
    onTrack: () -> Unit,
    onCancelRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Live Request Details",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
                Text(
                    text = item.requestId,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TealSoft,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.requestLookupError != null) {
                    Text(
                        text = "Request detail note: ${item.requestLookupError}",
                        fontSize = 11.sp,
                        color = HordeColors.AmberText,
                    )
                }

                DetailRow("Status", LiveGenerationParser.summarizeStatus(item))
                DetailRow("Models", item.models.joinToString(", ").ifBlank { "Unknown" })
                DetailRow(
                    "Prompt",
                    when {
                        item.prompt.isNotBlank() -> item.prompt
                        item.promptOmittedLegacy -> "(Omitted on legacy request)"
                        else -> "(Empty)"
                    },
                )
                if (item.negativePrompt.isNotBlank()) {
                    DetailRow("Negative Prompt", item.negativePrompt)
                }
                DetailRow(
                    "Sampling",
                    listOfNotNull(
                        item.width?.let { w -> item.height?.let { h -> "${w}x$h" } },
                        item.steps?.let { "$it steps" },
                        item.cfg?.let { "CFG $it" },
                        item.clipSkip?.let { "Clip Skip $it" },
                        item.sampler,
                        item.scheduler,
                        item.seed?.let { "Seed $it" },
                        "Count ${item.imageCount}",
                        item.hiresFix?.let { "Hires Fix: $it" },
                    ).joinToString(" · "),
                )
                val flags = listOfNotNull(
                    item.nsfw?.let { "nsfw=$it" },
                    item.censorNsfw?.let { "censor_nsfw=$it" },
                    item.shared?.let { "shared=$it" },
                    item.r2?.let { "r2=$it" },
                    item.trustedWorkers?.let { "trusted=$it" },
                    item.slowWorkers?.let { "slow=$it" },
                    item.sourceProcessing?.let { "source=$it" },
                ).joinToString(", ")
                if (flags.isNotBlank()) {
                    DetailRow("Flags", flags)
                }
                if (item.loraNames.isNotEmpty()) {
                    DetailRow("LoRAs", item.loraNames.joinToString(", "))
                }
                if (item.tiNames.isNotEmpty()) {
                    DetailRow("TIs", item.tiNames.joinToString(", "))
                }

                Text(
                    "Raw Request Payload",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextSecondary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HordeColors.SubCardSurface, RoundedCornerShape(8.dp))
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                ) {
                    Text(
                        text = item.rawRequestJson,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextSecondary,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HordeOutlinedButton(
                        tooltip = "Copy raw request JSON to clipboard",
                        onClick = onCopyJson,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Copy JSON", fontSize = 11.sp)
                    }
                    HordeOutlinedButton(
                        tooltip = "Copy request as curl command",
                        onClick = onCopyCurl,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Copy cURL", fontSize = 11.sp)
                    }
                    HordeOutlinedButton(
                        tooltip = "Apply request parameters to Studio",
                        onClick = onApply,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Apply to Studio", fontSize = 11.sp)
                    }
                    if (!item.isTrackedLocally) {
                        HordeButton(
                            tooltip = "Track generation in local queue",
                            onClick = onTrack,
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Track in Queue", fontSize = 11.sp, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (!item.done && !item.faulted) {
                        HordeTextButton(
                            tooltip = "Cancel remote generation on AI Horde",
                            onClick = onCancelRequest,
                        ) {
                            Text("Cancel Request", fontSize = 11.sp, color = HordeColors.RoseText)
                        }
                    }
                }
            }
        },
        confirmButton = {
            HordeTextButton(
                tooltip = "Close inspect dialog",
                onClick = onDismiss,
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    )
}

@Composable
fun FutureStubScreen(
    title: String,
    description: String,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Outlined.Schedule, null, tint = HordeColors.TealSoft, modifier = Modifier.size(36.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
            Text("Coming later", fontSize = 12.sp, color = HordeColors.AmberText)
            Text(description, fontSize = 13.sp, color = HordeColors.TextMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.size(4.dp))
            HordeButton(
                tooltip = "Return to Image Generation screen",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = { launchActivityForDestination(context, ActivityDestination.IMAGE_GEN) },
            ) {
                Text("Back to Image", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ModelsScreen(
    vm: MainViewModel,
    studio: StudioUiState,
    settings: AppSettings,
) {
    val context = LocalContext.current
    val modelsPickerFilter by vm.modelsPickerFilter.collectAsStateWithLifecycle()
    val hasActiveRealStyle = studio.activeStyles.any { it.id != "none" && !PseudoModels.isPseudoStyle(it) }
    val overrideCompatibility = ModelStyleBrowserEngine.activeStyleModelOverrideCompatibility(studio.activeStyles)
    ModelBrowserContent(
        models = studio.models,
        showModelPreviews = settings.showModelPreviews,
        selectable = false,
        filterState = modelsPickerFilter,
        onFilterStateChange = { next -> vm.updateModelsPickerFilter { next } },
        pinNonSdModels = settings.pinNonSdModels,
        onViewModelWorkers = { model ->
            vm.prepareWorkersBrowser(
                scope = WorkerDirectoryScope.ALL_WORKERS,
                typeFilter = WorkerTypeFilter.IMAGE,
                modelFilter = model.name,
            )
            launchActivityForDestination(context, ActivityDestination.WORKERS)
        },
        modelsAvailabilityStale = studio.modelsAvailabilityStale,
        modelsFetchError = studio.modelsFetchError,
        onRefreshModels = { vm.refreshCatalogs(force = true) },
        defaultPagedMode = settings.listDisplayMode.isPaged,
        isModelOverride = hasActiveRealStyle,
        modelOverrideCompatibility = overrideCompatibility,
        onUseModel = { model ->
            vm.useModelOnly(model)
            launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
        },
        onUsePseudoModel = { pseudo ->
            vm.toggleModelSelection(pseudo.displayName)
            launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
        },
        onFilterGalleryModel = { model ->
            vm.filterGalleryByModel(model.name)
            launchActivityForDestination(context, ActivityDestination.GALLERY)
        },
    )
}

@Composable
fun StylesScreen(
    vm: MainViewModel,
    studio: StudioUiState,
    settings: AppSettings = AppSettings(),
) {
    val context = LocalContext.current
    val stylesPickerFilter by vm.stylesPickerFilter.collectAsStateWithLifecycle()
    var inspectedStyleLora by remember { mutableStateOf<AttachedLora?>(null) }
    var inspectedStyleTi by remember { mutableStateOf<AttachedTi?>(null) }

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

    StylesBrowserContent(
        styles = studio.styles,
        selectable = false,
        filterState = stylesPickerFilter,
        onFilterStateChange = { next -> vm.updateStylesPickerFilter { next } },
        defaultPagedMode = settings.listDisplayMode.isPaged,
        repositoryNameForStyle = { style ->
            RepositoryNames.labelForStyle(style, settings.stylesRepoUrls, settings.stylesRepoNames)
        },
        onInspectCreator = vm::openUserProfileByOwner,
        onUseStyle = { style ->
            vm.selectStyle(style)
            launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
        },
        onApplyStyleSettings = vm::applyStyleSettingsWithoutActivation,
        onFilterGalleryStyle = { style ->
            vm.filterGalleryByStyle(style)
            launchActivityForDestination(context, ActivityDestination.GALLERY)
        },
        attachedLoras = studio.loras,
        catalogLoras = studio.civitaiResultsLoras,
        attachedTis = studio.tis,
        catalogTis = studio.civitaiResultsTis,
        onInspectLora = { inspectedStyleLora = it },
        onInspectTi = { inspectedStyleTi = it },
    )
}

@Composable
fun WorkersScreen(
    vm: MainViewModel,
    studio: StudioUiState,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        vm.ensureWorkersLoadedForFullscreen()
    }

    val activeWorkers = when {
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS && studio.workersUserLookupResult != null ->
            studio.workersUserLookupResult.workers
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS ->
            studio.workersDirectoryList
        else ->
            studio.workersList
    }
    val myWorkerIds = remember(studio.workersList) {
        studio.workersList.map { it.id }.toSet()
    }
    val activeTotalCount = when {
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS && studio.workersUserLookupResult != null ->
            studio.workersUserLookupResult.workers.size
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS && studio.workersFilter == WorkerFilterChip.MAINTENANCE ->
            HordeManagementPolicy.filterWorkers(
                workers = studio.workersDirectoryList,
                statusChip = studio.workersFilter,
                typeFilter = studio.workersTypeFilter,
                searchQuery = studio.workersSearchQuery,
                modelFilter = studio.workersModelFilter,
                teamIdFilter = studio.workersTeamIdFilter,
                ownerIdFilter = studio.workersOwnerIdFilter,
            ).size
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS ->
            studio.workersTotalCount
        else ->
            activeWorkers.size
    }
    val availableModelNames = remember(studio.models) {
        studio.models
            .filterNot { PseudoModels.isPseudoModelName(it.name) }
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val workersListScrollState = rememberScrollState()
    var moderatorModeEnabled by remember { mutableStateOf(false) }
    val isModerator = HordeManagementPolicy.isModeratorCapable(studio.userStats)
    WorkersBrowserContent(
        workers = activeWorkers,
        teams = studio.teamsList,
        loading = studio.workersLoading,
        selectedFilter = studio.workersFilter,
        selectedInspectionWorker = studio.selectedInspectionWorker,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onSelectFilter = vm::setWorkersFilter,
        onRefresh = vm::refreshActiveWorkers,
        onOpenTeams = { vm.setTeamsModalVisible(true) },
        onBulkMaintenance = vm::bulkWorkerMaintenance,
        onToggleMaintenance = vm::toggleWorkerMaintenance,
        onInspectWorker = vm::setSelectedInspectionWorker,
        onInspectOwner = vm::openUserProfileByOwner,
        onRefreshWorkerDetail = vm::refreshWorkerDetail,
        onUpdateWorker = { worker, newName, maint, msg, teamId, info, onDone ->
            vm.updateWorkerSettings(worker, newName, maint, msg, teamId, info, onDone)
        },
        onDeleteWorker = vm::deleteWorker,
        onPostMessage = vm::postWorkerMessage,
        onDeleteMessage = vm::deleteWorkerMessage,
        onCopyText = vm::copyText,
        authMode = studio.userStats.authMode,
        selectedScope = studio.workersScope,
        selectedTypeFilter = studio.workersTypeFilter,
        searchQuery = studio.workersSearchQuery,
        selectedSortOption = studio.workersSort,
        modelFilter = studio.workersModelFilter,
        availableModelNames = availableModelNames,
        selectedTeamId = studio.workersTeamIdFilter,
        selectedTeamName = studio.workersTeamNameFilter,
        ownerIdFilter = studio.workersOwnerIdFilter,
        totalCount = activeTotalCount,
        hasMorePages = studio.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            !studio.workersNextCursor.isNullOrBlank() &&
            studio.workersUserLookupResult == null,
        loadingMore = studio.workersLoadingMore,
        userLookupResult = studio.workersUserLookupResult,
        onSelectScope = vm::setWorkersScope,
        onSelectTypeFilter = vm::setWorkersTypeFilter,
        onSearchQueryChange = vm::setWorkersSearchQuery,
        onSubmitSearch = vm::submitWorkersSearch,
        onLookupUserId = vm::lookupWorkersByUserId,
        onClearUserLookup = vm::clearWorkersUserLookup,
        onSelectSortOption = vm::setWorkersSort,
        onApplyModelFilter = vm::setWorkersModelFilter,
        onSelectTeamFilter = vm::setWorkersTeamFilter,
        onApplyOwnerIdFilter = vm::setWorkersOwnerIdFilter,
        onClearAllFilters = vm::clearWorkersDirectoryFilters,
        onLoadMore = vm::loadMoreAllWorkers,
        pagedMode = settings.workersPagedMode,
        pageNumber = studio.workersPager.pageNumber,
        pageRangeStart = studio.workersPager.pageRangeStart(),
        hasPreviousPage = studio.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            studio.workersUserLookupResult == null &&
            studio.workersPager.hasPrevious,
        onTogglePagedMode = vm::setWorkersPagedMode,
        onPreviousPage = vm::goToPreviousWorkersPage,
        onNextPage = vm::goToNextWorkersPage,
        isModerator = isModerator,
        moderatorModeEnabled = moderatorModeEnabled,
        onModeratorModeChange = { moderatorModeEnabled = it },
        isWorkerOwned = { worker ->
            HordeManagementPolicy.isWorkerOwnedByUser(worker, studio.userStats, myWorkerIds)
        },
        canManageWorker = { worker ->
            HordeManagementPolicy.canManageWorker(
                worker = worker,
                userStats = studio.userStats,
                myWorkerIds = myWorkerIds,
                moderatorModeActive = moderatorModeEnabled,
            )
        },
        showHeader = true,
        fillListHeight = true,
        listScrollState = workersListScrollState,
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("workers_fullscreen_browser"),
    )

    if (studio.showTeamsModal) {
        TeamsManagementModal(studio = studio, vm = vm)
    }
    if (studio.showUserLookupModal) {
        UserLookupModal(
            studio = studio,
            vm = vm,
            onOpenAppSettings = { launchActivityForDestination(context, ActivityDestination.SETTINGS) },
            onOpenStyles = { creatorQuery ->
                if (!creatorQuery.isNullOrBlank()) {
                    vm.updateStylesPickerFilter { current ->
                        current.copy(
                            query = creatorQuery,
                            filterApi = true,
                            filterRepo = false,
                            selectedCategory = PickerFilterState.ALL_CATEGORY,
                        )
                    }
                }
                launchActivityForDestination(context, ActivityDestination.STYLES)
            },
            openWorkersModal = false,
        )
    }
    if (studio.showKudosModal) {
        KudosTransferModal(studio = studio, vm = vm)
    }
    if (studio.showSharedKeysModal) {
        SharedKeysModal(studio = studio, vm = vm)
    }
}

@Composable
fun UserLookupScreen(
    vm: MainViewModel,
    studio: StudioUiState,
) {
    val context = LocalContext.current
    UserLookupScreenContent(
        query = studio.inspectedUserLookupQuery,
        loading = studio.inspectedUserLookupLoading,
        error = studio.inspectedUserLookupError,
        profile = studio.inspectedUserProfile,
        viewerStats = studio.userStats,
        moderationSaving = studio.inspectedUserModSaving,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onQueryChange = vm::setInspectedUserLookupQuery,
        onSubmitLookup = vm::lookupUserProfileByQuery,
        onClear = vm::clearInspectedUserProfile,
        onTransferKudos = { recipient -> vm.openKudosTransferFor(recipient) },
        onRequirePersonalKeyForKudos = {
            vm.showToast("Add a personal AI Horde API key in Settings to transfer kudos")
        },
        onOpenWorkers = { profile -> vm.openWorkersForUser(profile.userId, openModal = true) },
        onOpenStyles = { creatorQuery ->
            if (!creatorQuery.isNullOrBlank()) {
                vm.updateStylesPickerFilter { current ->
                    current.copy(
                        query = creatorQuery,
                        filterApi = true,
                        filterRepo = false,
                        selectedCategory = PickerFilterState.ALL_CATEGORY,
                    )
                }
            }
            launchActivityForDestination(context, ActivityDestination.STYLES)
        },
        onOpenSharedKeys = { vm.setSharedKeysModalVisible(true) },
        onOpenAppSettings = { launchActivityForDestination(context, ActivityDestination.SETTINGS) },
        onUpdateOwnFields = vm::updateUserProfileFields,
        onModerateUser = vm::moderateInspectedUser,
    )

    if (studio.showKudosModal) {
        KudosTransferModal(studio = studio, vm = vm)
    }
    if (studio.showWorkersModal) {
        WorkersManagementModal(
            studio = studio,
            vm = vm,
            onOpenFullscreen = {
                vm.setWorkersModalVisible(false)
                launchActivityForDestination(context, ActivityDestination.WORKERS)
            },
        )
    }
    if (studio.showSharedKeysModal) {
        SharedKeysModal(studio = studio, vm = vm)
    }
}

@Composable
fun UserLookupScreenContent(
    query: String,
    loading: Boolean,
    error: String?,
    profile: UserStatsSummary?,
    viewerStats: UserStatsSummary,
    moderationSaving: Boolean = false,
    toastMessage: String? = null,
    onDismissToast: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onSubmitLookup: (String) -> Unit,
    onClear: () -> Unit,
    onTransferKudos: (String) -> Unit,
    onRequirePersonalKeyForKudos: (() -> Unit)? = null,
    onOpenWorkers: (UserStatsSummary) -> Unit,
    onOpenStyles: (String?) -> Unit,
    onOpenSharedKeys: () -> Unit = {},
    onOpenAppSettings: () -> Unit,
    onUpdateOwnFields: (username: String?, contact: String?, publicWorkers: Boolean?) -> Unit = { _, _, _ -> },
    onModerateUser: ((userId: Long, patch: UserModerationPatch, onComplete: (Boolean) -> Unit) -> Unit)? = null,
) {
    var moderatorModeEnabled by remember { mutableStateOf(false) }
    val isModerator = HordeManagementPolicy.isModeratorCapable(viewerStats)
    val canModerateProfile = HordeManagementPolicy.canModerateUser(
        viewerStats = viewerStats,
        targetProfile = profile,
        moderatorModeActive = moderatorModeEnabled,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("user_lookup_fullscreen"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val headerTitle: @Composable (Modifier) -> Unit = { titleMod ->
            Row(
                modifier = titleMod,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonSearch,
                    contentDescription = null,
                    tint = HordeColors.TealSoft,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "User Lookup",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!isModerator) {
            headerTitle(Modifier.fillMaxWidth())
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 420.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        headerTitle(Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            ModeratorModeToggleButton(
                                isModerator = true,
                                active = moderatorModeEnabled,
                                onActiveChange = { moderatorModeEnabled = it },
                                screenLabel = "User Lookup",
                                scopeDescription = "looked-up user accounts you do not own",
                                testTagPrefix = "user_lookup_mod_mode",
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        headerTitle(Modifier.weight(1f))
                        ModeratorModeToggleButton(
                            isModerator = true,
                            active = moderatorModeEnabled,
                            onActiveChange = { moderatorModeEnabled = it },
                            screenLabel = "User Lookup",
                            scopeDescription = "looked-up user accounts you do not own",
                            testTagPrefix = "user_lookup_mod_mode",
                        )
                    }
                }
            }
        }
        HordeToastBanner(
            message = toastMessage,
            onClear = onDismissToast,
            autoDismissMillis = null,
            showDismissButton = true,
        )
        ModeratorModeActiveBanner(
            visible = isModerator && moderatorModeEnabled,
            screenLabel = "User Lookup",
            onDeactivate = { moderatorModeEnabled = false },
            testTag = "user_lookup_mod_mode_active_banner",
        )
        UserLookupPanel(
            query = query,
            loading = loading,
            error = error,
            profile = profile,
            viewerAuthMode = viewerStats.authMode,
            onQueryChange = onQueryChange,
            onSubmitLookup = onSubmitLookup,
            onClear = onClear,
            onTransferKudos = onTransferKudos,
            onRequirePersonalKeyForKudos = onRequirePersonalKeyForKudos,
            onOpenWorkers = onOpenWorkers,
            onOpenStyles = onOpenStyles,
            onOpenSharedKeys = onOpenSharedKeys,
            onOpenAppSettings = onOpenAppSettings,
            onUpdateOwnFields = onUpdateOwnFields,
            canModerateProfile = canModerateProfile,
            moderationSaving = moderationSaving,
            viewerUserId = viewerStats.userId,
            onModerateUser = onModerateUser,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun GenerationSharedKeyEntryCard(
    status: net.hordeslop.studio.domain.ActiveSharedKeyStatus,
    onOpenConfigure: () -> Unit,
) {
    StudioCard(
        modifier = Modifier.testTag("user_shared_key_setup_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = HordeColors.TealSoft)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Generation Shared Key",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    Text(
                        text = when {
                            !status.isOfficialEndpoint ->
                                "Shared keys only run on the official AI Horde server (aihorde.net)."
                            status.hasUserSharedKey && !status.enabled ->
                                "A saved shared key is currently disabled."
                            status.hasBundledEmbeddedKey && !status.embeddedRemoved ->
                                "Use the included shared key or enter a shared key ID for image generation."
                            else ->
                                "Enter a shared key ID to generate images without spending personal kudos."
                        },
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }
            HordeOutlinedButton(
                tooltip = "Enter or manage a shared key for image generation",
                onClick = onOpenConfigure,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("user_enter_shared_key_button"),
            ) {
                Text(
                    text = if (status.hasUserSharedKey || status.hasBundledEmbeddedKey) "Manage" else "Enter Key",
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
internal fun SharedKeyStatusCard(
    metadata: SharedKeyMetadata?,
    nowMillis: Long = System.currentTimeMillis(),
    embeddedLimits: EmbeddedSharedKeyLimits? = null,
    embeddedUsesCount: Int = 0,
    onManageClick: (() -> Unit)? = null,
    onInspectOwner: ((String) -> Unit)? = null,
) {
    StudioCard(
        modifier = Modifier.testTag("user_shared_key_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = HordeColors.TealSoft)
                Text(
                    text = "Shared Key",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
            }
            if (onManageClick != null) {
                HordeTextButton(
                    tooltip = "Manage or replace shared key",
                    onClick = onManageClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_shared_key_manage_button"),
                ) {
                    Text("Manage", fontSize = 12.sp, color = HordeColors.TealSoft)
                }
            }
        }

        // Required order: name, ownership/creator, remaining kudos (or unlimited), limitations.
        // Never display the shared key secret itself.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("user_shared_key_details"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = metadata?.displayName ?: "Active Shared Key",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
                modifier = Modifier.testTag("user_shared_key_name"),
            )
            val ownerRaw = metadata?.username?.trim()?.takeIf { it.isNotEmpty() }
            val ownerId = ownerRaw?.let { HordeManagementPolicy.parseUserIdLookupQuery(it) }
            if (ownerRaw != null && ownerId != null && onInspectOwner != null) {
                HordeTooltipBox(tooltip = "Inspect profile for $ownerRaw") {
                    Text(
                        text = "Owner: ${metadata?.displayOwner ?: ownerRaw}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = HordeColors.TealSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Inspect profile for $ownerRaw",
                                onClick = { onInspectOwner(ownerRaw) },
                            )
                            .padding(vertical = 4.dp)
                            .testTag("user_shared_key_owner"),
                    )
                }
            } else {
                Text(
                    text = "Owner: ${metadata?.displayOwner ?: "Unknown owner"}",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                    modifier = Modifier.testTag("user_shared_key_owner"),
                )
            }
            Text(
                text = "Remaining kudos: ${metadata?.remainingKudosDisplay() ?: "Checking…"}",
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TealSoft,
                modifier = Modifier.testTag("user_shared_key_kudos"),
            )
            val serverLines = metadata?.limitationSummaryLines(nowMillis)
                ?: listOf("Limitations: Pending validation")
            val lines = serverLines + (embeddedLimits?.summaryLines(embeddedUsesCount).orEmpty())
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.testTag("user_shared_key_limits"),
            ) {
                lines.forEach { line ->
                    Text(
                        text = line,
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }
        }
    }
}
