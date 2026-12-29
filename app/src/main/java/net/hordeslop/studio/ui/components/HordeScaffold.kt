package net.hordeslop.studio.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import net.hordeslop.studio.HordecraftApp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import net.hordeslop.studio.domain.SharedKeyNotice
import net.hordeslop.studio.domain.EmbeddedSharedKeyOptInPrompt
import net.hordeslop.studio.domain.SharedKeyNoticeType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActiveSharedKeyStatus
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import androidx.compose.foundation.horizontalScroll
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.NavigationBarPolicy
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.service.NotificationPermissionHelper
import net.hordeslop.studio.ui.activities.AlchemistActivity
import net.hordeslop.studio.ui.activities.GalleryActivity
import net.hordeslop.studio.ui.activities.ImageGenActivity
import net.hordeslop.studio.ui.activities.MainActivity
import net.hordeslop.studio.ui.activities.ModelsActivity
import net.hordeslop.studio.ui.activities.SettingsActivity
import net.hordeslop.studio.ui.activities.StylesActivity
import net.hordeslop.studio.ui.activities.TextGenActivity
import net.hordeslop.studio.ui.activities.TextStylesActivity
import net.hordeslop.studio.ui.activities.UserActivity
import net.hordeslop.studio.ui.activities.UserLookupActivity
import net.hordeslop.studio.ui.activities.WorkersActivity
import net.hordeslop.studio.ui.theme.HordeColors

private data class NavEntry(
    val dest: ActivityDestination,
    val icon: ImageVector,
    val isMvpTab: Boolean,
)

private val NAV_ENTRIES = listOf(
    NavEntry(ActivityDestination.MAIN, Icons.Outlined.Home, true),
    NavEntry(ActivityDestination.IMAGE_GEN, Icons.Outlined.Image, true),
    NavEntry(ActivityDestination.GALLERY, Icons.Outlined.Collections, true),
    NavEntry(ActivityDestination.USER, Icons.Outlined.Public, true),
    NavEntry(ActivityDestination.SETTINGS, Icons.Outlined.Settings, true),
    NavEntry(ActivityDestination.MODELS, Icons.Outlined.Memory, false),
    NavEntry(ActivityDestination.STYLES, Icons.Outlined.Palette, false),
    NavEntry(ActivityDestination.WORKERS, Icons.Outlined.Dns, false),
    NavEntry(ActivityDestination.USER_LOOKUP, Icons.Outlined.PersonSearch, false),
)

const val EXTRA_SINGLE_ACTIVITY_DEST = "single_activity_dest"

fun buildSingleActivityIntent(context: Context, destination: ActivityDestination): Intent =
    Intent(context, MainActivity::class.java).apply {
        putExtra(EXTRA_SINGLE_ACTIVITY_DEST, destination.routeKey)
        addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP,
        )
    }

fun buildIntentForDestination(context: Context, destination: ActivityDestination): Intent {
    val container = (context.applicationContext as? HordecraftApp)?.container
    val useSeparate = container?.currentSettings?.get()?.useSeparateActivities ?: false
    if (!useSeparate) {
        return buildSingleActivityIntent(context, destination)
    }
    val cls = when (destination) {
        ActivityDestination.MAIN -> MainActivity::class.java
        ActivityDestination.IMAGE_GEN -> ImageGenActivity::class.java
        ActivityDestination.GALLERY -> GalleryActivity::class.java
        ActivityDestination.USER -> UserActivity::class.java
        ActivityDestination.SETTINGS -> SettingsActivity::class.java
        ActivityDestination.MODELS -> ModelsActivity::class.java
        ActivityDestination.STYLES -> StylesActivity::class.java
        ActivityDestination.WORKERS -> WorkersActivity::class.java
        ActivityDestination.USER_LOOKUP -> UserLookupActivity::class.java
        ActivityDestination.TEXT_STYLES_STUB -> TextStylesActivity::class.java
        ActivityDestination.TEXT_GEN_STUB -> TextGenActivity::class.java
        ActivityDestination.ALCHEMIST_STUB -> AlchemistActivity::class.java
    }
    return Intent(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

fun launchActivityForDestination(context: Context, destination: ActivityDestination) {
    val container = (context.applicationContext as? HordecraftApp)?.container
    val useSeparate = container?.currentSettings?.get()?.useSeparateActivities ?: false
    if (!useSeparate) {
        container?.pushSingleActivityDestination(destination)
        if (context is MainActivity) {
            return
        }
        context.startActivity(buildIntentForDestination(context, destination))
        (context as? Activity)?.finishAndRemoveTask()
        return
    }
    context.startActivity(buildIntentForDestination(context, destination))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HordeModeScaffold(
    currentDestination: ActivityDestination,
    settings: AppSettings,
    userStats: UserStatsSummary,
    activeJobs: List<HordeJob>,
    queuePaused: Boolean,
    onDismissOnboarding: (String) -> Unit,
    onMarkNotificationPromptShown: (() -> Unit)? = null,
    sharedKeyNotice: SharedKeyNotice? = null,
    onDismissSharedKeyNotice: (() -> Unit)? = null,
    embeddedSharedKeyOptIn: EmbeddedSharedKeyOptInPrompt? = null,
    onRespondEmbeddedSharedKeyOptIn: ((Boolean) -> Unit)? = null,
    sharedKeyRoutineNotice: String? = null,
    onDismissSharedKeyRoutineNotice: (() -> Unit)? = null,
    sharedKeyStatus: ActiveSharedKeyStatus = ActiveSharedKeyStatus(),
    settingsLoaded: Boolean = true,
    systemBarInsetsOverride: WindowInsets? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val isWideScreen = config.screenWidthDp >= 600
    val useRail = settings.navLayout == NavLayoutMode.ADAPTIVE && isWideScreen
    val useBottomBar = settings.navLayout == NavLayoutMode.BOTTOM ||
        (settings.navLayout == NavLayoutMode.ADAPTIVE && !isWideScreen)

    val navByDest = remember { NAV_ENTRIES.associateBy { it.dest } }
    val barEntries = remember(settings.navDestinations) {
        NavigationBarPolicy.normalizeDestinations(settings.navDestinations)
            .mapNotNull { navByDest[it] }
            .ifEmpty { NAV_ENTRIES.filter { it.isMvpTab } }
    }
    val itemStyle = settings.navItemStyle
    val activeCount = activeJobs.count {
        it.status == JobStatus.LOCAL_QUEUED ||
            it.status == JobStatus.QUEUED ||
            it.status == JobStatus.PROCESSING ||
            it.status == JobStatus.PAUSED
    }

    val authLabel = when {
        userStats.authMode == AuthMode.USER_KEY && sharedKeyStatus.isActiveForGeneration ->
            "${userStats.kudos.toInt()} kudos · Shared key"
        sharedKeyStatus.isActiveForGeneration -> {
            val metaKudos = sharedKeyStatus.metadata?.remainingKudosDisplay()
                ?: "${userStats.sharedKeyRemainingKudos ?: 0} kudos"
            "Shared key · $metaKudos"
        }
        userStats.authMode == AuthMode.USER_KEY -> "${userStats.kudos.toInt()} kudos"
        userStats.authMode == AuthMode.SHARED_KEY -> "Shared key · ${userStats.sharedKeyRemainingKudos ?: 0} kudos"
        else -> "Anonymous"
    }
    val cleanHost = settings.apiBaseUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .removeSuffix("/")
        .removeSuffix("/api/v2")

    val safeSystemInsets = systemBarInsetsOverride
        ?: WindowInsets.systemBars.union(WindowInsets.displayCutout)

    val innerContent: @Composable () -> Unit = {
        Scaffold(
            containerColor = HordeColors.BgCanvas,
            contentWindowInsets = safeSystemInsets,
            topBar = {
                TopAppBar(
                    windowInsets = safeSystemInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = HordeColors.BarSurface,
                        titleContentColor = HordeColors.TextPrimary,
                    ),
                    navigationIcon = {
                        if (settings.navLayout == NavLayoutMode.MENU) {
                            HordeIconButton(
                                tooltip = "Open navigation menu",
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("top_bar_menu_button"),
                            ) {
                                Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = HordeColors.TextSecondary)
                            }
                        }
                    },
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("header_title_column"),
                            ) {
                                Text(
                                    text = if (currentDestination == ActivityDestination.IMAGE_GEN) {
                                        "Image Generation"
                                    } else {
                                        currentDestination.label
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$authLabel · $cleanHost",
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (BuildConfig.DEBUG) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier
                                        .padding(start = 8.dp, end = 4.dp)
                                        .widthIn(max = 185.dp)
                                        .testTag("debug_build_header_info"),
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME} · ${BuildConfig.GIT_COMMIT}",
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HordeColors.TextMuted,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val branchLine = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
                                        "${BuildConfig.VERSION_CODENAME} · ${BuildConfig.GIT_BRANCH}"
                                    } else {
                                        BuildConfig.GIT_BRANCH
                                    }
                                    Text(
                                        text = branchLine,
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HordeColors.TextMuted,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (activeCount > 0) {
                            Text(
                                text = if (queuePaused) "Paused ($activeCount)" else "$activeCount active",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HordeColors.TealSoft,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                        if (settings.navLayout != NavLayoutMode.BOTTOM) {
                            HordeIconButton(
                                tooltip = "Open Settings",
                                onClick = { launchActivityForDestination(context, ActivityDestination.SETTINGS) },
                            ) {
                                Icon(
                                    Icons.Outlined.Settings,
                                    contentDescription = "Settings",
                                    tint = HordeColors.TextSecondary,
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (useBottomBar) {
                    NavigationBar(
                        containerColor = HordeColors.BarSurface,
                        windowInsets = safeSystemInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                        modifier = Modifier.testTag("horde_bottom_navigation_bar"),
                    ) {
                        val density = LocalDensity.current
                        val scrollState = rememberScrollState()
                        val minSlotPx = with(density) { 60.dp.roundToPx() }
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("horde_bottom_navigation_items_container"),
                        ) {
                            val containerWidthPx = if (constraints.hasBoundedWidth) {
                                with(density) { maxWidth.roundToPx() }
                            } else {
                                with(density) { config.screenWidthDp.dp.roundToPx() }
                            }.coerceAtLeast(0)
                            Layout(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(scrollState),
                                content = {
                                    barEntries.forEach { entry ->
                                        val selected = entry.dest == currentDestination
                                        HordeTooltipBox(
                                            tooltip = "Open ${entry.dest.label}",
                                        ) {
                                            val interactionSource = remember { MutableInteractionSource() }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 64.dp)
                                                    .selectable(
                                                        selected = selected,
                                                        interactionSource = interactionSource,
                                                        indication = null,
                                                        role = Role.Tab,
                                                        onClick = {
                                                            if (!selected) launchActivityForDestination(context, entry.dest)
                                                        },
                                                    )
                                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                if (itemStyle != NavItemStyle.TEXT_ONLY) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(56.dp)
                                                            .height(28.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(if (selected) HordeColors.TealContainer else Color.Transparent),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = entry.icon,
                                                            contentDescription = entry.dest.label,
                                                            tint = if (selected) HordeColors.TealSoft else HordeColors.TextSecondary,
                                                        )
                                                    }
                                                }
                                                if (itemStyle == NavItemStyle.IMAGES_AND_TEXT) {
                                                    Spacer(Modifier.height(4.dp))
                                                }
                                                if (itemStyle != NavItemStyle.IMAGES_ONLY) {
                                                    val labelModifier = if (itemStyle == NavItemStyle.TEXT_ONLY) {
                                                        Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(if (selected) HordeColors.TealContainer else Color.Transparent)
                                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    } else {
                                                        Modifier
                                                    }
                                                    Box(modifier = labelModifier, contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = entry.dest.label,
                                                            fontSize = if (itemStyle == NavItemStyle.TEXT_ONLY) 12.sp else 11.sp,
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                            color = if (selected) HordeColors.TealSoft else HordeColors.TextMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                            ) { measurables, layoutConstraints ->
                                val count = measurables.size.coerceAtLeast(1)
                                val maxIntrinsicItemPx = if (count <= 5) {
                                    0
                                } else {
                                    measurables.maxOfOrNull {
                                        it.maxIntrinsicWidth(layoutConstraints.maxHeight)
                                    } ?: 0
                                }
                                val requiredSlotPx = maxOf(minSlotPx, maxIntrinsicItemPx)
                                val needsScroll = count > 5 && requiredSlotPx * count > containerWidthPx
                                val totalWidth = if (needsScroll) {
                                    requiredSlotPx * count
                                } else {
                                    containerWidthPx
                                }
                                val placeables = measurables.mapIndexed { index, measurable ->
                                    val slotWidth = if (needsScroll) {
                                        requiredSlotPx
                                    } else {
                                        val base = containerWidthPx / count
                                        val extra = containerWidthPx % count
                                        base + if (index < extra) 1 else 0
                                    }
                                    measurable.measure(
                                        Constraints(
                                            minWidth = slotWidth,
                                            maxWidth = slotWidth,
                                            minHeight = 0,
                                            maxHeight = layoutConstraints.maxHeight,
                                        ),
                                    )
                                }
                                val layoutHeight = (placeables.maxOfOrNull { it.height } ?: 0)
                                    .coerceIn(layoutConstraints.minHeight, layoutConstraints.maxHeight)
                                layout(totalWidth, layoutHeight) {
                                    var x = 0
                                    placeables.forEach { placeable ->
                                        val y = (layoutHeight - placeable.height) / 2
                                        placeable.placeRelative(x, y)
                                        x += placeable.width
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { paddingValues ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .consumeWindowInsets(paddingValues),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF131821),
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                        Spacer(Modifier.height(8.dp))
                        barEntries.forEach { entry ->
                            val selected = entry.dest == currentDestination
                            HordeTooltipBox(tooltip = "Open ${entry.dest.label}") {
                                if (itemStyle == NavItemStyle.TEXT_ONLY) {
                                    val interactionSource = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) HordeColors.TealContainer else Color.Transparent)
                                            .selectable(
                                                selected = selected,
                                                interactionSource = interactionSource,
                                                indication = null,
                                                role = Role.Tab,
                                                onClick = {
                                                    if (!selected) launchActivityForDestination(context, entry.dest)
                                                },
                                            )
                                            .padding(horizontal = 6.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = entry.dest.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) HordeColors.TealSoft else HordeColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) launchActivityForDestination(context, entry.dest)
                                        },
                                        icon = { Icon(entry.icon, contentDescription = entry.dest.label) },
                                        label = if (itemStyle == NavItemStyle.IMAGES_ONLY) {
                                            null
                                        } else {
                                            { Text(entry.dest.label, fontSize = 10.sp) }
                                        },
                                        alwaysShowLabel = itemStyle == NavItemStyle.IMAGES_AND_TEXT,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .imePadding(),
                ) {
                    if (sharedKeyRoutineNotice != null &&
                        settings.onboardingCompleted &&
                        embeddedSharedKeyOptIn == null &&
                        sharedKeyNotice == null
                    ) {
                        HordeToastBanner(
                            message = sharedKeyRoutineNotice,
                            onClear = { onDismissSharedKeyRoutineNotice?.invoke() },
                            autoDismissMillis = null,
                            showDismissButton = true,
                            borderColor = HordeColors.TealPrimary.copy(alpha = 0.45f),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("shared_key_routine_notice_banner"),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .testTag("horde_scaffold_content"),
                    ) {
                        content()
                    }
                }
            }
        }
    }

    if (settings.navLayout == NavLayoutMode.MENU) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = HordeColors.BarSurface,
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    ) {
                        val navTitle = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
                            "HordeSlop Studio v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODENAME})"
                        } else {
                            "HordeSlop Studio v${BuildConfig.VERSION_NAME}"
                        }
                        Text(
                            text = navTitle,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                            modifier = Modifier.padding(16.dp),
                        )
                        HorizontalDivider(color = HordeColors.BorderSubtle)
                        NAV_ENTRIES.forEach { entry ->
                            HordeTooltipBox(tooltip = "Open ${entry.dest.label}") {
                                NavigationDrawerItem(
                                    selected = entry.dest == currentDestination,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        if (entry.dest != currentDestination) {
                                            launchActivityForDestination(context, entry.dest)
                                        }
                                    },
                                    icon = { Icon(entry.icon, contentDescription = entry.dest.label) },
                                    label = { Text(entry.dest.label) },
                                    modifier = Modifier
                                        .testTag("nav_drawer_item_${entry.dest.routeKey}")
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            },
        ) {
            innerContent()
        }
    } else {
        innerContent()
    }

    val waitingForInitialSetup = !settingsLoaded
    val showingEmbeddedOptIn = settingsLoaded &&
        embeddedSharedKeyOptIn != null &&
        onRespondEmbeddedSharedKeyOptIn != null
    val waitingForFirstRunEmbeddedCheck = settingsLoaded &&
        !settings.onboardingCompleted &&
        !showingEmbeddedOptIn &&
        sharedKeyStatus.awaitingFirstRunEmbeddedCheck

    when {
        waitingForInitialSetup -> Unit
        showingEmbeddedOptIn -> {
            EmbeddedSharedKeyOptInDialog(
                prompt = embeddedSharedKeyOptIn!!,
                onAccept = { onRespondEmbeddedSharedKeyOptIn!!(true) },
                onDecline = { onRespondEmbeddedSharedKeyOptIn!!(false) },
            )
        }
        waitingForFirstRunEmbeddedCheck -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = HordeColors.CardSurface,
                modifier = Modifier.testTag("embedded_shared_key_checking_dialog"),
                title = {
                    Text(
                        text = "Checking Included Shared Key",
                        color = HordeColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Verifying the limited-use shared key bundled with this build…",
                            fontSize = 13.sp,
                            color = HordeColors.TextSecondary,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = HordeColors.TealPrimary,
                            trackColor = HordeColors.SubCardSurface,
                        )
                    }
                },
                confirmButton = {},
            )
        }
        !settings.onboardingCompleted -> {
            FirstRunOnboardingDialog(
                onComplete = onDismissOnboarding,
                sharedKeyStatus = sharedKeyStatus,
            )
        }
    }
    if (settingsLoaded && !waitingForFirstRunEmbeddedCheck && !showingEmbeddedOptIn && onMarkNotificationPromptShown != null) {
        NotificationPermissionOnboardingHost(
            settings = settings,
            onMarkNotificationPromptShown = onMarkNotificationPromptShown,
        )
    }
    val canShowSharedKeyNotice = settingsLoaded &&
        !waitingForFirstRunEmbeddedCheck &&
        !showingEmbeddedOptIn &&
        settings.onboardingCompleted &&
        (onMarkNotificationPromptShown == null || settings.notificationPromptShown)
    if (canShowSharedKeyNotice && sharedKeyNotice != null && onDismissSharedKeyNotice != null) {
        SharedKeyNoticeModal(
            notice = sharedKeyNotice,
            onDismiss = onDismissSharedKeyNotice,
        )
    }
}

@Composable
internal fun EmbeddedSharedKeyOptInDialog(
    prompt: EmbeddedSharedKeyOptInPrompt,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = HordeColors.CardSurface,
        modifier = Modifier.testTag("embedded_shared_key_opt_in_dialog"),
        title = {
            Text(
                text = if (prompt.isUpdateForExistingUser) {
                    "New Shared Key Available"
                } else {
                    "Limited-Use Shared Key Available"
                },
                color = HordeColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (prompt.isUpdateForExistingUser) {
                        "This build includes a new limited-use shared key (\"${prompt.metadata.displayName}\"). Your personal API key remains active for account tasks and optional overflow."
                    } else {
                        "This build includes a limited-use shared key (\"${prompt.metadata.displayName}\") you can use for image generations before setting up your own account. You can still stay anonymous or enter your own API key afterward."
                    },
                    color = HordeColors.TextSecondary,
                    fontSize = 13.sp,
                )
                Text(
                    text = "Expiry: ${prompt.expiryDaysLabel}",
                    color = HordeColors.TealSoft,
                    fontSize = 12.sp,
                )
                Text(
                    text = "Concurrency limit: ${prompt.maxConcurrent} concurrent request${if (prompt.maxConcurrent == 1) "" else "s"}",
                    color = HordeColors.TextMuted,
                    fontSize = 12.sp,
                )
                if (prompt.maxUses > 0 && prompt.remainingUses != null) {
                    Text(
                        text = "Remaining uses: ${prompt.remainingUses} / ${prompt.maxUses}",
                        color = HordeColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
            }
        },
        confirmButton = {
            HordeButton(
                tooltip = "Enable the included shared key for image generations",
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HordeColors.TealPrimary,
                    contentColor = HordeColors.BgCanvas,
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("embedded_shared_key_accept_button"),
            ) {
                Text("Use Shared Key", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            HordeTextButton(
                tooltip = "Continue without the included shared key",
                onClick = onDecline,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("embedded_shared_key_decline_button"),
            ) {
                Text("Don't Use It", color = HordeColors.TextSecondary)
            }
        },
    )
}

@Composable
internal fun SharedKeyNoticeModal(
    notice: SharedKeyNotice,
    onDismiss: () -> Unit,
) {
    val isUrgent = notice.type == SharedKeyNoticeType.EXPIRED ||
        notice.type == SharedKeyNoticeType.INVALIDATED
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        modifier = Modifier.testTag("shared_key_notice_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = if (isUrgent) HordeColors.RoseText else HordeColors.AmberText,
            )
        },
        title = {
            Text(
                text = notice.title,
                color = HordeColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Text(
                text = notice.message,
                color = HordeColors.TextSecondary,
                fontSize = 13.sp,
            )
        },
        confirmButton = {
            HordeButton(
                tooltip = "Acknowledge shared key notice",
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HordeColors.TealPrimary,
                    contentColor = HordeColors.BgCanvas,
                ),
                modifier = Modifier.testTag("shared_key_notice_dismiss_button"),
            ) {
                Text("OK", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun NotificationPermissionOnboardingHost(
    settings: AppSettings,
    onMarkNotificationPromptShown: () -> Unit,
) {
    val context = LocalContext.current
    // Keep launcher registered outside conditional dialog branches so onResult is delivered reliably.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* status is read live from NotificationPermissionHelper */ },
    )
    var notificationPromptHandled by remember(settings.notificationPromptShown) { mutableStateOf(false) }

    val shouldEvaluateNotificationPrompt =
        settings.onboardingCompleted && !settings.notificationPromptShown
    val needsRuntimeNotificationPermission = shouldEvaluateNotificationPrompt &&
        NotificationPermissionHelper.isPermissionRequired() &&
        !NotificationPermissionHelper.hasRuntimePermission(context)

    LaunchedEffect(shouldEvaluateNotificationPrompt, needsRuntimeNotificationPermission) {
        if (shouldEvaluateNotificationPrompt && !needsRuntimeNotificationPermission) {
            onMarkNotificationPromptShown()
        }
    }

    if (needsRuntimeNotificationPermission && !notificationPromptHandled) {
        NotificationPermissionOnboardingDialog(
            onAllow = {
                if (!notificationPromptHandled) {
                    notificationPromptHandled = true
                    onMarkNotificationPromptShown()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = {
                if (!notificationPromptHandled) {
                    notificationPromptHandled = true
                    onMarkNotificationPromptShown()
                }
            },
        )
    }
}

@Composable
internal fun NotificationPermissionOnboardingDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("Enable notifications?", color = HordeColors.TextPrimary, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Allow notifications to see generation progress, completion alerts, and error updates while HordeSlop Studio works in the background.",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(HordeColors.SubCardSurface)
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = "You can change this anytime in Settings → Notifications or Android system settings.",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }
        },
        dismissButton = {
            HordeOutlinedButton(
                tooltip = "Continue without enabling notifications",
                onClick = onDismiss,
                modifier = Modifier.testTag("notification_permission_not_now_button"),
            ) {
                Text("Not now")
            }
        },
        confirmButton = {
            HordeButton(
                tooltip = "Continue to Android notification permission prompt",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = onAllow,
                modifier = Modifier.testTag("notification_permission_allow_button"),
            ) {
                Text(
                    text = "Allow",
                    color = HordeColors.OnPrimaryInk,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

@Composable
internal fun FirstRunOnboardingDialog(
    onComplete: (String) -> Unit,
    sharedKeyStatus: ActiveSharedKeyStatus = ActiveSharedKeyStatus(),
) {
    var keyDraft by remember { mutableStateOf("") }
    var showHordeWebView by remember { mutableStateOf(false) }
    val mode = AuthMode.inferFromKey(keyDraft)

    if (showHordeWebView) {
        val activeKey = keyDraft.trim().ifBlank { null }
        AiHordeWebViewDialog(
            apiKey = activeKey,
            onDismiss = { showHordeWebView = false },
        )
    }

    AlertDialog(
        onDismissRequest = { onComplete(HordeConstants.ANONYMOUS_KEY) },
        containerColor = HordeColors.CardSurface,
        title = { Text("Welcome to HordeSlop Studio", color = HordeColors.TextPrimary, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(HordeColors.SubCardSurface)
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = "All code in HordeSlop Studio is 100% vibeslopped by AI.",
                        fontSize = 12.sp,
                        color = HordeColors.TextSecondary,
                    )
                }

                if (sharedKeyStatus.isEmbeddedActive) {
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.TealPrimary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .testTag("onboarding_embedded_shared_key_badge"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Included Shared Key Active",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TealSoft,
                            )
                            Text(
                                text = "${sharedKeyStatus.metadata?.displayName ?: "Starter Key"} is ready for image generation. Tap Continue to start with it, or enter your own personal or shared key below.",
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                            )
                        }
                    }
                } else if (sharedKeyStatus.hasBundledEmbeddedKey &&
                    !sharedKeyStatus.embeddedRemoved &&
                    !sharedKeyStatus.embeddedOptedIn &&
                    sharedKeyStatus.lastValidationError != null
                ) {
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .testTag("onboarding_embedded_shared_key_pending_badge"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Included Shared Key Available",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.AmberText,
                            )
                            Text(
                                text = "This build includes a limited-use shared key. We couldn't verify it yet (${sharedKeyStatus.lastValidationError}) — we'll prompt once AI Horde is reachable, or you can activate it in Settings.",
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "AI Horde Account",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = HordeColors.TextSecondary,
                    )
                    HordeTextButton(
                        tooltip = "Open aihorde.net in webview",
                        onClick = { showHordeWebView = true },
                        modifier = Modifier.testTag("onboarding_open_aihorde_button"),
                    ) {
                        Text("aihorde.net", fontSize = 12.sp, color = HordeColors.TealSoft)
                    }
                }

                FirstRunOnboardingApiKeyField(
                    keyDraft = keyDraft,
                    onKeyChange = { keyDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = when {
                        keyDraft.isBlank() && sharedKeyStatus.isEmbeddedActive ->
                            "Leave blank to use the active included shared key, or enter your own."
                        keyDraft.isBlank() ->
                            "Optional. Leave blank to start anonymously, or paste a personal or shared key."
                        mode == AuthMode.SHARED_KEY -> "Shared key detected."
                        else -> "Personal API key."
                    },
                    fontSize = 11.sp,
                    color = HordeColors.TextMuted,
                )
            }
        },
        dismissButton = {
            HordeOutlinedButton(
                tooltip = if (sharedKeyStatus.isEmbeddedActive) {
                    "Continue without entering a separate personal API key"
                } else {
                    "Start anonymously without an API key"
                },
                onClick = { onComplete(HordeConstants.ANONYMOUS_KEY) },
            ) {
                Text("Skip")
            }
        },
        confirmButton = {
            HordeButton(
                tooltip = when {
                    keyDraft.isNotBlank() -> "Save API key and continue"
                    sharedKeyStatus.isEmbeddedActive -> "Continue with the active included shared key"
                    else -> "Continue anonymously"
                },
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = { onComplete(keyDraft.trim().ifBlank { HordeConstants.ANONYMOUS_KEY }) },
            ) {
                Text(
                    text = if (keyDraft.isNotBlank()) "Save Key" else "Continue",
                    color = HordeColors.OnPrimaryInk,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

@Composable
internal fun FirstRunOnboardingApiKeyField(
    keyDraft: String,
    onKeyChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showKey by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = keyDraft,
        onValueChange = onKeyChange,
        singleLine = true,
        label = { Text("AI Horde API Key", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("Paste key or leave blank", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = PasswordApiKeyKeyboardOptions,
        trailingIcon = {
            SecretFieldTrailingActions(
                secretVisible = showKey,
                onPaste = onKeyChange,
                onToggleVisibility = { showKey = !showKey },
                visibilityToggleContentDescription = if (showKey) "Hide API Key" else "Show API Key",
                pasteTestTag = "onboarding_api_key_paste_button",
                visibilityTestTag = "onboarding_api_key_visibility_toggle",
            )
        },
        modifier = modifier
            .testTag("onboarding_api_key_input")
            .passwordAutofill(onKeyChange),
    )
}
