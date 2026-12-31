package net.hordeslop.studio.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.LastPage
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.Insets as AndroidXInsets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import net.hordeslop.studio.domain.StudioSectionSummaryFormatter
import net.hordeslop.studio.domain.SummaryIndicator
import net.hordeslop.studio.domain.SummaryIndicatorTone
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
fun PagedScrollToggleChip(
    paged: Boolean,
    pagedTooltip: String,
    scrollTooltip: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = if (paged) HordeColors.AmberText else HordeColors.TealSoft
    val borderColor = if (paged) HordeColors.AmberZone else HordeColors.BorderSubtle
    HordeTooltipBox(
        tooltip = if (paged) pagedTooltip else scrollTooltip,
    ) {
        OutlinedButton(
            onClick = onToggle,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, borderColor),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (paged) HordeColors.AmberZone.copy(alpha = 0.14f) else HordeColors.CardSurface,
                contentColor = accentColor,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = modifier.heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = if (paged) Icons.Outlined.ViewAgenda else Icons.Outlined.ViewStream,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = if (paged) "Paged" else "Scroll",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = accentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun BrowserPaginationBar(
    pageNumber: Int,
    totalPages: Int,
    startIndex: Int,
    endIndex: Int,
    totalItems: Int,
    onFirstPage: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onLastPage: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val hasPrevious = pageNumber > 1
    val hasNext = pageNumber < totalPages
    val rangeText = if (totalItems > 0) {
        "${startIndex + 1}–$endIndex of $totalItems"
    } else {
        "0 of 0"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("${tagPrefix}_pagination_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HordeIconButton(
                tooltip = "First page",
                onClick = onFirstPage,
                enabled = hasPrevious,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("${tagPrefix}_page_first"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FirstPage,
                    contentDescription = "First Page",
                    tint = if (hasPrevious) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }
            HordeIconButton(
                tooltip = "Previous page",
                onClick = onPreviousPage,
                enabled = hasPrevious,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("${tagPrefix}_page_prev"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronLeft,
                    contentDescription = "Previous Page",
                    tint = if (hasPrevious) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
                .testTag("${tagPrefix}_page_indicator"),
        ) {
            Text(
                text = "Page $pageNumber of $totalPages",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = rangeText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HordeIconButton(
                tooltip = "Next page",
                onClick = onNextPage,
                enabled = hasNext,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("${tagPrefix}_page_next"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Next Page",
                    tint = if (hasNext) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }
            HordeIconButton(
                tooltip = "Last page",
                onClick = onLastPage,
                enabled = hasNext,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("${tagPrefix}_page_last"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LastPage,
                    contentDescription = "Last Page",
                    tint = if (hasNext) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun ModeratorModeToggleButton(
    isModerator: Boolean,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    screenLabel: String = "this screen",
    modifier: Modifier = Modifier,
    testTagPrefix: String = "moderator_mode",
    scopeDescription: String = "third-party workers or teams you do not own",
) {
    if (!isModerator) return
    var showConfirmDialog by remember { mutableStateOf(false) }

    val accentColor = if (active) HordeColors.AmberText else HordeColors.TextSecondary
    val borderColor = if (active) HordeColors.AmberZone else HordeColors.BorderSubtle
    val containerColor = if (active) HordeColors.AmberZone.copy(alpha = 0.16f) else HordeColors.CardSurface
    val tooltip = if (active) {
        "Moderator Mode is active on $screenLabel — tap to deactivate"
    } else {
        "Temporarily unlock moderator actions on $screenLabel (resets when leaving)"
    }

    HordeTooltipBox(tooltip = tooltip) {
        OutlinedButton(
            onClick = {
                if (active) {
                    onActiveChange(false)
                } else {
                    showConfirmDialog = true
                }
            },
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, borderColor),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = containerColor,
                contentColor = accentColor,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = modifier
                .heightIn(min = 48.dp)
                .testTag("${testTagPrefix}_toggle_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = if (active) "Mod ON" else "Mod Mode",
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = accentColor,
                maxLines = 1,
            )
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = HordeColors.CardSurface,
            modifier = Modifier.testTag("${testTagPrefix}_confirm_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                )
            },
            title = {
                Text(
                    text = "Enable Moderator Mode?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
            },
            text = {
                Text(
                    text = "Activating Moderator Mode on $screenLabel unlocks privileged actions on $scopeDescription. This applies only to $screenLabel and resets automatically when you leave or close it.",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
            },
            confirmButton = {
                HordeButton(
                    tooltip = "Unlock moderator actions on $screenLabel",
                    onClick = {
                        showConfirmDialog = false
                        onActiveChange(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                    modifier = Modifier.testTag("${testTagPrefix}_confirm_enable_button"),
                ) {
                    Text(
                        text = "Enable Mod Mode",
                        color = HordeColors.OnPrimaryInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                HordeTextButton(
                    tooltip = "Stay in safe non-moderator view",
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.testTag("${testTagPrefix}_cancel_enable_button"),
                ) {
                    Text("Cancel", color = HordeColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
fun ModeratorModeActiveBanner(
    visible: Boolean,
    screenLabel: String,
    onDeactivate: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "moderator_mode_active_banner",
) {
    if (!visible) return
    val shape = RoundedCornerShape(8.dp)
    Surface(
        color = HordeColors.AmberZone.copy(alpha = 0.14f),
        shape = shape,
        border = BorderStroke(1.dp, HordeColors.AmberZone),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                    modifier = Modifier.size(16.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Mod Mode Active",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.AmberText,
                    )
                    Text(
                        text = "Third-party management unlocked on $screenLabel",
                        fontSize = 11.sp,
                        color = HordeColors.TextSecondary,
                    )
                }
            }
            HordeTooltipBox(tooltip = "Deactivate Moderator Mode on $screenLabel") {
                OutlinedButton(
                    onClick = onDeactivate,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HordeColors.AmberZone),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HordeColors.CardSurface,
                        contentColor = HordeColors.AmberText,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTag}_deactivate_button"),
                ) {
                    Text(
                        text = "Turn Off",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.AmberText,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

val ModalTabletMinWidth: Dp = 600.dp
val ModalCompactFullScreenHeight: Dp = 700.dp

data class ModalDialogMetrics(
    val availableWidth: Dp,
    val availableHeight: Dp,
    val supportsTwoColumns: Boolean,
    val twoColumnsActive: Boolean,
)

data class ModalDialogLayout(
    val isTablet: Boolean,
    val targetDialogWidth: Dp,
    val maxDialogHeight: Dp,
    val effectiveHorizontalPadding: Dp,
    val metrics: ModalDialogMetrics,
)

fun shouldUseFullScreenModal(screenWidthDp: Int, screenHeightDp: Int): Boolean =
    screenWidthDp.dp < ModalTabletMinWidth || screenHeightDp.dp < ModalCompactFullScreenHeight

fun computeModalDialogLayout(
    availableWidth: Dp,
    availableHeight: Dp,
    minWidth: Dp = 0.dp,
    maxWidth: Dp = 640.dp,
    widthFraction: Float = 0.94f,
    horizontalPadding: Dp = 16.dp,
    maxHeightFraction: Float = 0.90f,
    minVerticalMargin: Dp = 32.dp,
    twoColumnsRequested: Boolean = false,
    twoColumnMinWidth: Dp = 520.dp,
): ModalDialogLayout {
    val supportsTwoColumns = availableWidth >= twoColumnMinWidth
    val twoColumnsActive = twoColumnsRequested && supportsTwoColumns
    val isTablet = availableWidth >= ModalTabletMinWidth

    val effectiveWidthFraction = if (twoColumnsActive) 0.98f else widthFraction
    val effectiveMaxWidth = minOf(
        if (twoColumnsActive) maxOf(maxWidth, 980.dp) else maxWidth,
        availableWidth,
    )
    val maxSafeMinWidth = (availableWidth * 0.94f).coerceAtLeast(minOf(availableWidth, 180.dp))
    val effectiveMinWidth = minOf(minWidth.coerceAtLeast(0.dp), effectiveMaxWidth, maxSafeMinWidth)
    val targetDialogWidth = (availableWidth * effectiveWidthFraction)
        .coerceIn(effectiveMinWidth, effectiveMaxWidth)
    val effectiveHorizontalPadding = if (twoColumnsActive) 8.dp else horizontalPadding
    val effectiveVerticalMargin = if (isTablet) maxOf(minVerticalMargin, 56.dp) else minVerticalMargin
    val effectiveMaxHeightFraction = if (isTablet) minOf(maxHeightFraction, 0.80f) else maxHeightFraction

    val minDialogHeight = minOf(availableHeight, 180.dp)
    val maxDialogHeight = minOf(
        availableHeight * effectiveMaxHeightFraction,
        (availableHeight - effectiveVerticalMargin * 2).coerceAtLeast(minDialogHeight),
    )

    return ModalDialogLayout(
        isTablet = isTablet,
        targetDialogWidth = targetDialogWidth,
        maxDialogHeight = maxDialogHeight,
        effectiveHorizontalPadding = effectiveHorizontalPadding,
        metrics = ModalDialogMetrics(
            availableWidth = availableWidth,
            availableHeight = availableHeight,
            supportsTwoColumns = supportsTwoColumns,
            twoColumnsActive = twoColumnsActive,
        ),
    )
}

/**
 * Dynamic-height modal wrapper: shrinks tightly to content height and only scrolls
 * inside [content] if the screen cannot fit everything.
 */
@Composable
fun HordeModalDialog(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    maxWidth: Dp = 640.dp,
    widthFraction: Float = 0.94f,
    maxHeightFraction: Float = 0.90f,
    minVerticalMargin: Dp = 32.dp,
    dismissOnClickOutside: Boolean = true,
    hasUnsavedChanges: Boolean = false,
    unsavedChangesTitle: String = "Discard changes?",
    unsavedChangesMessage: String = "You have unsaved changes. Keep editing or discard them?",
    unsavedChangesKeepLabel: String = "Keep editing",
    unsavedChangesDiscardLabel: String = "Discard",
    content: @Composable ColumnScope.() -> Unit,
) {
    HordeAdaptiveModalDialog(
        onDismiss = onDismiss,
        header = { _ -> header() },
        footer = footer,
        modifier = modifier,
        minWidth = minWidth,
        maxWidth = maxWidth,
        widthFraction = widthFraction,
        maxHeightFraction = maxHeightFraction,
        minVerticalMargin = minVerticalMargin,
        dismissOnClickOutside = dismissOnClickOutside,
        hasUnsavedChanges = hasUnsavedChanges,
        unsavedChangesTitle = unsavedChangesTitle,
        unsavedChangesMessage = unsavedChangesMessage,
        unsavedChangesKeepLabel = unsavedChangesKeepLabel,
        unsavedChangesDiscardLabel = unsavedChangesDiscardLabel,
        content = { _ -> content() },
    )
}

internal val LocalActivityRootWindowInsetsReader =
    staticCompositionLocalOf<(View) -> WindowInsetsCompat?> { ViewCompat::getRootWindowInsets }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun extractSystemBarInsets(rootInsets: WindowInsetsCompat?): AndroidXInsets {
    if (rootInsets == null) return AndroidXInsets.NONE
    var combined = rootInsets.getInsets(
        WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
    )
    if (rootInsets.isVisible(WindowInsetsCompat.Type.navigationBars())) {
        combined = AndroidXInsets.max(
            combined,
            rootInsets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()),
        )
    }
    if (rootInsets.isVisible(WindowInsetsCompat.Type.statusBars())) {
        combined = AndroidXInsets.max(
            combined,
            rootInsets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()),
        )
    }
    return combined
}

/**
 * Reads system bar and display cutout insets from the host Activity's decor view (even when
 * called inside a Compose Dialog or nested Dialog) so edge-to-edge dialogs never lose bottom
 * navigation bar clearance on Android configurations where Dialog windows report zero insets.
 */
@Composable
fun rememberActivitySystemBarInsets(): WindowInsets {
    val context = LocalContext.current
    val localView = LocalView.current
    val rootInsetsReader = LocalActivityRootWindowInsetsReader.current
    val targetView = remember(context, localView) {
        context.findActivity()?.window?.decorView ?: localView
    }
    val readInsets = remember(targetView, localView, rootInsetsReader) {
        {
            val primary = extractSystemBarInsets(rootInsetsReader(targetView))
            if (primary != AndroidXInsets.NONE || targetView === localView) {
                primary
            } else {
                extractSystemBarInsets(rootInsetsReader(localView))
            }
        }
    }
    var resolvedInsets by remember(targetView, readInsets) {
        mutableStateOf(readInsets())
    }
    DisposableEffect(targetView, localView, readInsets) {
        val refresh = {
            val next = readInsets()
            if (next != resolvedInsets) {
                resolvedInsets = next
            }
        }
        refresh()
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            refresh()
        }
        val globalLayoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            refresh()
        }
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                ViewCompat.requestApplyInsets(v)
                refresh()
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        targetView.addOnLayoutChangeListener(layoutListener)
        targetView.viewTreeObserver.addOnGlobalLayoutListener(globalLayoutListener)
        targetView.addOnAttachStateChangeListener(attachListener)
        if (localView !== targetView) {
            localView.addOnLayoutChangeListener(layoutListener)
        }
        onDispose {
            targetView.removeOnLayoutChangeListener(layoutListener)
            if (targetView.viewTreeObserver.isAlive) {
                targetView.viewTreeObserver.removeOnGlobalLayoutListener(globalLayoutListener)
            }
            targetView.removeOnAttachStateChangeListener(attachListener)
            if (localView !== targetView) {
                localView.removeOnLayoutChangeListener(layoutListener)
            }
        }
    }
    return remember(resolvedInsets) {
        WindowInsets(
            left = resolvedInsets.left,
            top = resolvedInsets.top,
            right = resolvedInsets.right,
            bottom = resolvedInsets.bottom,
        )
    }
}

@Composable
fun ConfigureEdgeToEdgeDialogWindow(
    dialogWindow: Window?,
    view: View,
    fillWindowBounds: Boolean = true,
    hideSystemBars: Boolean = false,
    restoreSystemBarsOnDispose: Boolean = false,
) {
    DisposableEffect(dialogWindow, view, fillWindowBounds, hideSystemBars, restoreSystemBarsOnDispose) {
        if (dialogWindow != null) {
            WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
            if (fillWindowBounds) {
                dialogWindow.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
            @Suppress("DEPRECATION")
            dialogWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            @Suppress("DEPRECATION")
            dialogWindow.clearFlags(
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                    WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION,
            )
            dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            dialogWindow.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            dialogWindow.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dialogWindow.isStatusBarContrastEnforced = false
                dialogWindow.isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = dialogWindow.attributes
                if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    dialogWindow.attributes = lp
                }
            }
            val controller = WindowInsetsControllerCompat(dialogWindow, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            if (hideSystemBars || restoreSystemBarsOnDispose) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
            if (hideSystemBars) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else if (restoreSystemBarsOnDispose) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            ViewCompat.requestApplyInsets(dialogWindow.decorView)
            onDispose {
                if (restoreSystemBarsOnDispose) {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        } else {
            onDispose {}
        }
    }
}

@Composable
fun HordeAdaptiveModalDialog(
    onDismiss: () -> Unit,
    header: @Composable (ModalDialogMetrics) -> Unit,
    footer: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    maxWidth: Dp = 640.dp,
    widthFraction: Float = 0.94f,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 16.dp,
    maxHeightFraction: Float = 0.90f,
    minVerticalMargin: Dp = 32.dp,
    twoColumnsRequested: Boolean = false,
    twoColumnMinWidth: Dp = 520.dp,
    dismissOnClickOutside: Boolean = true,
    hasUnsavedChanges: Boolean = false,
    unsavedChangesTitle: String = "Discard changes?",
    unsavedChangesMessage: String = "You have unsaved changes. Keep editing or discard them?",
    unsavedChangesKeepLabel: String = "Keep editing",
    unsavedChangesDiscardLabel: String = "Discard",
    content: @Composable ColumnScope.(ModalDialogMetrics) -> Unit,
) {
    val config = LocalConfiguration.current
    var showDiscardConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(hasUnsavedChanges) {
        if (!hasUnsavedChanges) {
            showDiscardConfirm = false
        }
    }

    val handleDismissRequest: () -> Unit = {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    val activitySystemBarInsets = rememberActivitySystemBarInsets()

    Dialog(
        onDismissRequest = handleDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnClickOutside,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        ConfigureEdgeToEdgeDialogWindow(
            dialogWindow = dialogWindow,
            view = view,
            fillWindowBounds = false,
        )

        val safeSystemInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .union(activitySystemBarInsets)
        BoxWithConstraints(
            modifier = Modifier
                .windowInsetsPadding(safeSystemInsets)
                .consumeWindowInsets(safeSystemInsets)
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            val availableWidth = if (this.maxWidth != Dp.Infinity) this.maxWidth else config.screenWidthDp.dp
            val availableHeight = if (this.maxHeight != Dp.Infinity) this.maxHeight else config.screenHeightDp.dp
            val layout = computeModalDialogLayout(
                availableWidth = availableWidth,
                availableHeight = availableHeight,
                minWidth = minWidth,
                maxWidth = maxWidth,
                widthFraction = widthFraction,
                horizontalPadding = horizontalPadding,
                maxHeightFraction = maxHeightFraction,
                minVerticalMargin = minVerticalMargin,
                twoColumnsRequested = twoColumnsRequested,
                twoColumnMinWidth = twoColumnMinWidth,
            )
            val targetDialogWidth = layout.targetDialogWidth
            val maxDialogHeight = layout.maxDialogHeight
            val effectiveHorizontalPadding = layout.effectiveHorizontalPadding
            val metrics = layout.metrics

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = HordeColors.CardSurface,
                modifier = modifier
                    .width(targetDialogWidth)
                    .heightIn(max = maxDialogHeight)
                    .wrapContentHeight()
                    .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = effectiveHorizontalPadding, vertical = verticalPadding)
                        .wrapContentHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    header(metrics)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = { content(metrics) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        footer()
                    }
                }
            }
        }
    }

    if (showDiscardConfirm && hasUnsavedChanges) {
        ConfirmDeleteDialog(
            title = unsavedChangesTitle,
            message = unsavedChangesMessage,
            confirmLabel = unsavedChangesDiscardLabel,
            dismissLabel = unsavedChangesKeepLabel,
            confirmTooltip = "Discard unsaved changes and close",
            dismissTooltip = "Return and keep editing",
            dialogTestTag = "unsaved_changes_confirm_dialog",
            confirmButtonTestTag = "unsaved_changes_discard_button",
            dismissButtonTestTag = "unsaved_changes_keep_button",
            onConfirm = {
                showDiscardConfirm = false
                onDismiss()
            },
            onDismiss = { showDiscardConfirm = false },
        )
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = HordeColors.TextPrimary,
    monospace: Boolean = false,
    onClick: (() -> Unit)? = null,
    tooltip: String? = null,
    onClickLabel: String? = null,
    valueTestTag: String? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextMuted)
        val baseValueModifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
        if (onClick != null) {
            val clickableValue: @Composable () -> Unit = {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = baseValueModifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = onClickLabel ?: tooltip,
                            onClick = onClick,
                        )
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = value,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                        color = valueColor,
                    )
                }
            }
            if (!tooltip.isNullOrBlank()) {
                HordeTooltipBox(tooltip = tooltip) {
                    clickableValue()
                }
            } else {
                clickableValue()
            }
        } else {
            Text(
                text = value,
                fontSize = 12.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                color = valueColor,
                modifier = baseValueModifier,
            )
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = HordeColors.TextPrimary,
    onClick: (() -> Unit)? = null,
    tooltip: String? = null,
    surfaceModifier: Modifier = Modifier,
    labelColor: Color = HordeColors.TextMuted,
    labelFontSize: TextUnit = 11.sp,
    labelFontWeight: FontWeight = FontWeight.Normal,
    valueFontSize: TextUnit = 13.sp,
    badgeText: String? = null,
    badgeColor: Color = HordeColors.TealSoft,
    trailingValueText: String? = null,
    supportingText: String? = null,
    borderColor: Color = HordeColors.BorderSubtle,
    showChevron: Boolean = onClick != null,
) {
    val tileShape = RoundedCornerShape(10.dp)
    val tileSurface: @Composable (Modifier) -> Unit = { outerModifier ->
        Surface(
            color = HordeColors.SubCardSurface,
            shape = tileShape,
            modifier = outerModifier
                .let { base -> if (onClick != null) base.heightIn(min = 48.dp) else base }
                .clip(tileShape)
                .border(1.dp, borderColor, tileShape)
                .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
                .then(surfaceModifier),
        ) {
            val hasHorizontalExtras = badgeText != null || trailingValueText != null
            val hasRichContent = hasHorizontalExtras || !supportingText.isNullOrBlank()
            Row(
                modifier = Modifier
                    .let { if (onClick != null || hasHorizontalExtras) it.fillMaxWidth() else it }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = hasHorizontalExtras),
                    verticalArrangement = Arrangement.spacedBy(if (hasRichContent) 4.dp else 0.dp),
                ) {
                    if (badgeText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                fontSize = labelFontSize,
                                fontWeight = labelFontWeight,
                                color = labelColor,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(badgeText, fontSize = 11.sp, color = badgeColor)
                        }
                    } else {
                        Text(
                            text = label,
                            fontSize = labelFontSize,
                            fontWeight = labelFontWeight,
                            color = labelColor,
                        )
                    }
                    if (trailingValueText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = value,
                                fontSize = valueFontSize,
                                fontFamily = FontFamily.Monospace,
                                color = valueColor,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(trailingValueText, fontSize = 11.sp, color = HordeColors.TextMuted)
                        }
                    } else {
                        Text(
                            text = value,
                            fontSize = valueFontSize,
                            fontFamily = FontFamily.Monospace,
                            color = valueColor,
                        )
                    }
                    if (!supportingText.isNullOrBlank()) {
                        Text(supportingText, fontSize = 11.sp, color = HordeColors.TextMuted)
                    }
                }
                if (onClick != null && showChevron) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = label,
                        tint = HordeColors.TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
    if (onClick != null && !tooltip.isNullOrBlank()) {
        HordeTooltipBox(tooltip = tooltip, modifier = modifier) {
            tileSurface(Modifier.fillMaxWidth())
        }
    } else {
        tileSurface(modifier)
    }
}

@Composable
fun HordeToastBanner(
    message: String?,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMillis: Long? = 2_400L,
    showDismissButton: Boolean = false,
    politeLiveRegion: Boolean = true,
    borderColor: Color? = HordeColors.TealPrimary.copy(alpha = 0.45f),
) {
    if (message.isNullOrBlank()) return
    if (autoDismissMillis != null) {
        LaunchedEffect(message, autoDismissMillis) {
            delay(autoDismissMillis)
            onClear()
        }
    }
    val bannerShape = RoundedCornerShape(10.dp)
    Surface(
        shape = bannerShape,
        color = HordeColors.TealContainer,
        modifier = modifier
            .fillMaxWidth()
            .let { base ->
                if (borderColor != null) base.border(1.dp, borderColor, bannerShape) else base
            }
            .let { base ->
                if (politeLiveRegion) base.semantics { liveRegion = LiveRegionMode.Polite } else base
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = if (showDismissButton) 4.dp else 12.dp,
                    top = if (showDismissButton) 4.dp else 8.dp,
                    bottom = if (showDismissButton) 4.dp else 8.dp,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                fontSize = 12.sp,
                color = HordeColors.TealSoft,
                modifier = Modifier.weight(1f),
            )
            if (showDismissButton) {
                HordeIconButton(
                    tooltip = "Dismiss notification",
                    onClick = onClear,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss notification",
                        tint = HordeColors.TealSoft,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    confirmLabel: String = "Delete",
    dismissLabel: String = "Cancel",
    confirmTooltip: String = confirmLabel,
    dismissTooltip: String = dismissLabel,
    dialogTestTag: String? = null,
    confirmButtonTestTag: String? = null,
    dismissButtonTestTag: String? = null,
    showWarningIcon: Boolean = true,
    showNeverAskAgain: Boolean = false,
    neverAskAgainChecked: Boolean = false,
    onNeverAskAgainCheckedChange: ((Boolean) -> Unit)? = null,
    neverAskAgainLabel: String = "Never ask again",
    neverAskAgainTestTag: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        modifier = if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier,
        icon = if (showWarningIcon) {
            { Icon(Icons.Outlined.Warning, contentDescription = null, tint = HordeColors.RoseText) }
        } else {
            null
        },
        title = {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
        },
        text = if (message != null || content != null || (showNeverAskAgain && onNeverAskAgainCheckedChange != null)) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (message != null) {
                        Text(
                            text = message,
                            fontSize = 13.sp,
                            color = HordeColors.TextSecondary,
                        )
                    }
                    content?.invoke(this)
                    if (showNeverAskAgain && onNeverAskAgainCheckedChange != null) {
                        HordeCheckboxRow(
                            label = neverAskAgainLabel,
                            checked = neverAskAgainChecked,
                            onCheckedChange = onNeverAskAgainCheckedChange,
                            testTag = neverAskAgainTestTag,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        } else {
            null
        },
        confirmButton = {
            HordeButton(
                tooltip = confirmTooltip,
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.RoseZone),
                modifier = if (confirmButtonTestTag != null) Modifier.testTag(confirmButtonTestTag) else Modifier,
            ) {
                Text(
                    text = confirmLabel,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            HordeTextButton(
                tooltip = dismissTooltip,
                onClick = onDismiss,
                modifier = if (dismissButtonTestTag != null) Modifier.testTag(dismissButtonTestTag) else Modifier,
            ) {
                Text(dismissLabel, color = HordeColors.TextMuted)
            }
        },
    )
}

@Composable
fun HordeCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
    textColor: Color = HordeColors.TextSecondary,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .let { if (testTag != null) it.testTag(testTag) else it }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(end = 6.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (enabled) textColor else HordeColors.TextMuted,
        )
    }
}

@Composable
private fun CollapsedSummaryIndicators(
    indicators: List<SummaryIndicator>,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val summaryDescription = remember(indicators) {
        StudioSectionSummaryFormatter.accessibilityDescription(indicators)
    }
    Box(
        modifier = modifier.let { if (testTag != null) it.testTag(testTag) else it },
        contentAlignment = Alignment.CenterEnd,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val availableWidthDp = maxWidth.value
            val fullTextLength = indicators.sumOf { it.label(compact = false).length } + (indicators.size - 1) * 3
            val compactTextLength = indicators.sumOf { it.label(compact = true).length } + (indicators.size - 1) * 3
            // Conservative width estimate so summaries never clip or collide across font scales.
            val dpPerChar = 6.2f * fontScale
            val mode = when {
                availableWidthDp >= fullTextLength * dpPerChar -> "full"
                availableWidthDp >= compactTextLength * dpPerChar -> "compact"
                else -> "icon"
            }
            if (mode == "icon") {
                val iconTint = when (StudioSectionSummaryFormatter.fallbackTone(indicators)) {
                    SummaryIndicatorTone.ENABLED -> HordeColors.TealSoft
                    SummaryIndicatorTone.DISABLED -> HordeColors.RoseText
                    SummaryIndicatorTone.NEUTRAL -> HordeColors.TextSecondary
                }
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = summaryDescription,
                    tint = iconTint,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                val useCompact = mode == "compact"
                val annotated = buildAnnotatedString {
                    indicators.forEachIndexed { index, indicator ->
                        if (index > 0) {
                            withStyle(SpanStyle(color = HordeColors.TextMuted)) {
                                append(" · ")
                            }
                        }
                        val style = when (indicator.tone) {
                            SummaryIndicatorTone.ENABLED -> SpanStyle(color = HordeColors.TealSoft)
                            SummaryIndicatorTone.DISABLED -> SpanStyle(
                                color = HordeColors.RoseText,
                                textDecoration = TextDecoration.LineThrough,
                            )
                            SummaryIndicatorTone.NEUTRAL -> SpanStyle(color = HordeColors.TextSecondary)
                        }
                        withStyle(style) {
                            append(indicator.label(compact = useCompact))
                        }
                    }
                }
                Text(
                    text = annotated,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics {
                        // Preserve semantic meaning (e.g., "Slow off") when strikethrough is used.
                        contentDescription = summaryDescription
                    },
                )
            }
        }
    }
}
@Composable
fun CollapsibleSectionHeader(
    title: String,
    collapsed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    headerTestTag: String? = null,
    iconAtEnd: Boolean = false,
    fontSize: TextUnit = 14.sp,
    collapsedSummary: List<SummaryIndicator> = emptyList(),
    trailing: (@Composable () -> Unit)? = null,
) {
    val showSummary = collapsed && collapsedSummary.isNotEmpty()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .let { if (headerTestTag != null) it.testTag(headerTestTag) else it }
            .clickable(role = Role.Button, onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val toggleDescription = if (collapsed) "Expand $title" else "Collapse $title"
        val chevronTint = if (showSummary) {
            HordeColors.TealSoft
        } else if (iconAtEnd && trailing == null) {
            HordeColors.TextSecondary
        } else {
            HordeColors.TextMuted
        }
        if (iconAtEnd && trailing == null) {
            Text(
                text = title,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
                maxLines = 1,
            )
            if (showSummary) {
                CollapsedSummaryIndicators(
                    indicators = collapsedSummary,
                    testTag = headerTestTag?.let { "${it}_summary" },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
            }
            Icon(
                imageVector = if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                contentDescription = toggleDescription,
                tint = chevronTint,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
                Icon(
                    imageVector = if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                    contentDescription = toggleDescription,
                    tint = chevronTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (showSummary && trailing == null) {
                CollapsedSummaryIndicators(
                    indicators = collapsedSummary,
                    testTag = headerTestTag?.let { "${it}_summary" },
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                )
            } else {
                trailing?.invoke()
            }
        }
    }
}

@Composable
fun ResponsiveTwoColumnGrid(
    items: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
    gridTestTag: String? = null,
    twoColumnBreakpoint: Dp = 600.dp,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
    singleItemAllowsTwoColumns: Boolean = false,
) {
    if (items.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useTwoColumns = maxWidth >= twoColumnBreakpoint && (singleItemAllowsTwoColumns || items.size > 1)
        if (useTwoColumns) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (gridTestTag != null) it.testTag(gridTestTag) else it },
                verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            ) {
                items.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(modifier = Modifier.weight(1f)) { rowItems[0]() }
                        if (rowItems.size > 1) {
                            Box(modifier = Modifier.weight(1f)) { rowItems[1]() }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            ) {
                items.forEach { item -> item() }
            }
        }
    }
}

/**
 * Standard Material 3 toggle switch using semantic Horde ink contrast tokens.
 */
@Composable
fun HordeSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = HordeColors.TealPrimary,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = HordeColors.OnPrimaryInk,
            checkedTrackColor = checkedTrackColor,
        ),
    )
}
