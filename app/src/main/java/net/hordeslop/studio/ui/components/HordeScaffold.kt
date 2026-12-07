package net.hordeslop.studio.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import net.hordeslop.studio.HordecraftApp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import android.content.ClipboardManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.ui.activities.AlchemistActivity
import net.hordeslop.studio.ui.activities.GalleryActivity
import net.hordeslop.studio.ui.activities.ImageGenActivity
import net.hordeslop.studio.ui.activities.MainActivity
import net.hordeslop.studio.ui.activities.ModelsActivity
import net.hordeslop.studio.ui.activities.SettingsActivity
import net.hordeslop.studio.ui.activities.TextGenActivity
import net.hordeslop.studio.ui.activities.UserActivity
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
    NavEntry(ActivityDestination.MODELS_STUB, Icons.Outlined.Memory, false),
    NavEntry(ActivityDestination.TEXT_GEN_STUB, Icons.Outlined.Description, false),
    NavEntry(ActivityDestination.ALCHEMIST_STUB, Icons.Outlined.AutoAwesome, false),
)

const val EXTRA_SINGLE_ACTIVITY_DEST = "single_activity_dest"

fun buildIntentForDestination(context: Context, destination: ActivityDestination): Intent {
    val container = (context.applicationContext as? HordecraftApp)?.container
    val useSeparate = container?.currentSettings?.get()?.useSeparateActivities ?: true
    if (!useSeparate) {
        return Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_SINGLE_ACTIVITY_DEST, destination.routeKey)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
    }
    val cls = when (destination) {
        ActivityDestination.MAIN -> MainActivity::class.java
        ActivityDestination.IMAGE_GEN -> ImageGenActivity::class.java
        ActivityDestination.GALLERY -> GalleryActivity::class.java
        ActivityDestination.USER -> UserActivity::class.java
        ActivityDestination.SETTINGS -> SettingsActivity::class.java
        ActivityDestination.MODELS_STUB -> ModelsActivity::class.java
        ActivityDestination.TEXT_GEN_STUB -> TextGenActivity::class.java
        ActivityDestination.ALCHEMIST_STUB -> AlchemistActivity::class.java
    }
    return Intent(context, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

fun launchActivityForDestination(context: Context, destination: ActivityDestination) {
    val container = (context.applicationContext as? HordecraftApp)?.container
    val useSeparate = container?.currentSettings?.get()?.useSeparateActivities ?: true
    if (!useSeparate) {
        container.pushSingleActivityDestination(destination)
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

    val mvpEntries = remember { NAV_ENTRIES.filter { it.isMvpTab } }
    val activeCount = activeJobs.count {
        it.status == JobStatus.LOCAL_QUEUED ||
            it.status == JobStatus.QUEUED ||
            it.status == JobStatus.PROCESSING ||
            it.status == JobStatus.PAUSED
    }

    val authLabel = when (userStats.authMode) {
        AuthMode.USER_KEY -> "${userStats.kudos.toInt()} kudos"
        AuthMode.SHARED_KEY -> "Shared key · ${userStats.sharedKeyRemainingKudos ?: 0} kudos"
        AuthMode.ANONYMOUS -> "Anonymous"
    }
    val cleanHost = settings.apiBaseUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .removeSuffix("/")
        .removeSuffix("/api/v2")

    val innerContent: @Composable () -> Unit = {
        Scaffold(
            containerColor = HordeColors.BgCanvas,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = HordeColors.BarSurface,
                        titleContentColor = HordeColors.TextPrimary,
                    ),
                    navigationIcon = {
                        if (settings.navLayout == NavLayoutMode.MENU) {
                            HordeIconButton(
                                tooltip = "Open navigation menu",
                                onClick = { scope.launch { drawerState.open() } },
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
                                    text = currentDestination.label,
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
                                    Text(
                                        text = "${BuildConfig.GIT_TAG} · ${BuildConfig.GIT_BRANCH}",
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
                    NavigationBar(containerColor = HordeColors.BarSurface) {
                        mvpEntries.forEach { entry ->
                            val selected = entry.dest == currentDestination
                            HordeTooltipBox(
                                tooltip = "Open ${entry.dest.label}",
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) launchActivityForDestination(context, entry.dest)
                                        },
                                        icon = {
                                            Icon(entry.icon, contentDescription = entry.dest.label)
                                        },
                                        label = { Text(entry.dest.label, fontSize = 11.sp) },
                                    )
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
                    .padding(paddingValues),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF131821),
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        mvpEntries.forEach { entry ->
                            val selected = entry.dest == currentDestination
                            HordeTooltipBox(tooltip = "Open ${entry.dest.label}") {
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) launchActivityForDestination(context, entry.dest)
                                    },
                                    icon = { Icon(entry.icon, contentDescription = entry.dest.label) },
                                    label = { Text(entry.dest.label, fontSize = 10.sp) },
                                )
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    content()
                }
            }
        }
    }

    if (settings.navLayout == NavLayoutMode.MENU) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = HordeColors.BarSurface) {
                    Text(
                        text = "HordeSlop Studio v${BuildConfig.VERSION_NAME}",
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
                                label = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(entry.dest.label)
                                        if (!entry.isMvpTab) {
                                            Text("Soon", fontSize = 11.sp, color = HordeColors.TextMuted)
                                        }
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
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

    if (!settings.onboardingCompleted) {
        FirstRunOnboardingDialog(onComplete = onDismissOnboarding)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FirstRunOnboardingDialog(onComplete: (String) -> Unit) {
    var keyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val mode = AuthMode.inferFromKey(keyDraft)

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

                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    singleLine = true,
                    label = { Text("AI Horde API Key") },
                    placeholder = { Text("Paste key or leave blank") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrect = false,
                        keyboardType = KeyboardType.Password,
                    ),
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            HordeIconButton(
                                tooltip = "Paste from clipboard",
                                onClick = {
                                    val pasted = clipboardManager.getText()?.text
                                        ?: run {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            if (cm != null && cm.hasPrimaryClip() && (cm.primaryClip?.itemCount ?: 0) > 0) {
                                                cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                            } else null
                                        }
                                    if (!pasted.isNullOrBlank()) {
                                        keyDraft = pasted.trim()
                                    }
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("onboarding_api_key_paste_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "Paste from clipboard",
                                    tint = HordeColors.TealSoft,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            HordeIconButton(
                                tooltip = if (showKey) "Hide API Key" else "Show API Key",
                                onClick = { showKey = !showKey },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("onboarding_api_key_visibility_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showKey) "Hide API Key" else "Show API Key",
                                    tint = HordeColors.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_api_key_input")
                        .semantics {
                            password()
                            contentType = ContentType.Password
                        },
                )

                Text(
                    text = when {
                        keyDraft.isBlank() -> "Optional. Leave blank to start anonymously."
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
                tooltip = "Start anonymously without an API key",
                onClick = { onComplete(HordeConstants.ANONYMOUS_KEY) },
            ) {
                Text("Skip")
            }
        },
        confirmButton = {
            HordeButton(
                tooltip = if (keyDraft.isNotBlank()) "Save API key and continue" else "Continue anonymously",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = { onComplete(keyDraft.trim().ifBlank { HordeConstants.ANONYMOUS_KEY }) },
            ) {
                Text(
                    text = if (keyDraft.isNotBlank()) "Save Key" else "Continue",
                    color = androidx.compose.ui.graphics.Color(0xFF020617),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}
