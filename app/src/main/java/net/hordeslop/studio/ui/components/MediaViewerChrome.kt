package net.hordeslop.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import net.hordeslop.studio.ui.theme.HordeColors

/**
 * Shared windowed/fullscreen viewer dialog scaffolding reused by both Gallery and
 * Civitai preview viewers so edge-to-edge system-bar/cutout insets, fullscreen
 * system-bar hiding, backdrop dismissal, and back-to-modal unwinding stay unified.
 */
@Composable
fun MediaViewerDialogShell(
    isFullscreen: Boolean,
    fullscreenHudVisible: Boolean,
    onDismiss: () -> Unit,
    onExitFullscreen: () -> Unit,
    windowedMaxWidth: Dp = 620.dp,
    windowedMaxHeightFraction: Float = 0.88f,
    windowedFixedHeight: Dp? = null,
    fullscreenContainerModifier: Modifier = Modifier,
    fullscreenTopBarModifier: Modifier = Modifier,
    fullscreenBottomBarModifier: Modifier = Modifier,
    windowedSurfaceModifier: Modifier = Modifier,
    windowedContentModifier: Modifier = Modifier,
    fullscreenContent: @Composable BoxScope.(safeSystemInsets: WindowInsets) -> Unit,
    fullscreenTopBar: @Composable (Modifier) -> Unit,
    fullscreenBottomBar: @Composable (Modifier) -> Unit,
    fullscreenChevrons: @Composable BoxScope.(safeSystemInsets: WindowInsets) -> Unit = {},
    windowedContent: @Composable ColumnScope.(maxModalHeight: Dp, maxPagerHeight: Dp) -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit = {},
) {
    val config = LocalConfiguration.current
    val activitySystemBarInsets = rememberActivitySystemBarInsets()

    Dialog(
        onDismissRequest = if (isFullscreen) onExitFullscreen else onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        ConfigureEdgeToEdgeDialogWindow(
            dialogWindow = dialogWindow,
            view = view,
            fillWindowBounds = true,
            hideSystemBars = isFullscreen,
            restoreSystemBarsOnDispose = true,
        )
        val safeSystemInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .union(activitySystemBarInsets)

        Box(modifier = Modifier.fillMaxSize()) {
            if (isFullscreen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .then(fullscreenContainerModifier),
                ) {
                    fullscreenContent(safeSystemInsets)

                    if (fullscreenHudVisible) {
                        fullscreenTopBar(
                            Modifier
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent),
                                    ),
                                )
                                .windowInsetsPadding(
                                    safeSystemInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                                )
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .then(fullscreenTopBarModifier),
                        )

                        fullscreenChevrons(safeSystemInsets)

                        fullscreenBottomBar(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)),
                                    ),
                                )
                                .windowInsetsPadding(
                                    safeSystemInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                                )
                                .padding(12.dp)
                                .then(fullscreenBottomBarModifier),
                        )
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .clickable(onClick = onDismiss)
                        .windowInsetsPadding(safeSystemInsets)
                        .consumeWindowInsets(safeSystemInsets)
                        .imePadding()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val availableWidth = if (this.maxWidth != Dp.Infinity) this.maxWidth else config.screenWidthDp.dp
                    val availableHeight = if (this.maxHeight != Dp.Infinity) this.maxHeight else config.screenHeightDp.dp
                    val modalLayout = computeModalDialogLayout(
                        availableWidth = availableWidth,
                        availableHeight = availableHeight,
                        maxWidth = windowedMaxWidth,
                        maxHeightFraction = windowedMaxHeightFraction,
                    )
                    val maxModalHeight = modalLayout.maxDialogHeight
                    val maxPagerHeight = minOf(
                        maxModalHeight,
                        (modalLayout.metrics.availableHeight * 0.56f).coerceAtLeast(180.dp),
                    )
                    val clampedFixedHeight = windowedFixedHeight?.coerceAtMost(maxModalHeight)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = HordeColors.CardSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = modalLayout.targetDialogWidth)
                            .heightIn(min = clampedFixedHeight ?: 0.dp, max = maxModalHeight)
                            .then(clampedFixedHeight?.let { Modifier.height(it) } ?: Modifier.wrapContentHeight())
                            .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(20.dp))
                            .pointerInput(Unit) { detectTapGestures { } }
                            .then(windowedSurfaceModifier),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                                .then(windowedContentModifier),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            windowedContent(maxModalHeight, maxPagerHeight)
                        }
                    }
                }
            }

            overlayContent()
        }
    }
}

/**
 * Wrap-around previous/next pager navigation chevrons shared across Gallery and
 * Civitai preview viewers.
 */
@Composable
fun BoxScope.MediaViewerPagerChevrons(
    itemCount: Int,
    currentPage: Int,
    pagerState: PagerState,
    scope: CoroutineScope,
    previousTooltip: String = "Previous image",
    nextTooltip: String = "Next image",
    prevWrapperModifier: Modifier = Modifier,
    nextWrapperModifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier
        .clip(CircleShape)
        .background(Color.Black.copy(alpha = 0.55f)),
    prevTestTag: String? = null,
    nextTestTag: String? = null,
) {
    if (itemCount <= 1) return
    val prevMod = if (prevTestTag != null) buttonModifier.testTag(prevTestTag) else buttonModifier
    val nextMod = if (nextTestTag != null) buttonModifier.testTag(nextTestTag) else buttonModifier
    HordeIconButton(
        tooltip = previousTooltip,
        onClick = {
            scope.launch {
                val prev = if (currentPage <= 0) itemCount - 1 else currentPage - 1
                pagerState.animateScrollToPage(prev)
            }
        },
        wrapperModifier = Modifier
            .align(Alignment.CenterStart)
            .then(prevWrapperModifier),
        modifier = prevMod,
    ) {
        Icon(Icons.Outlined.ChevronLeft, "Previous", tint = Color.White)
    }
    HordeIconButton(
        tooltip = nextTooltip,
        onClick = {
            scope.launch {
                val next = (currentPage + 1) % itemCount
                pagerState.animateScrollToPage(next)
            }
        },
        wrapperModifier = Modifier
            .align(Alignment.CenterEnd)
            .then(nextWrapperModifier),
        modifier = nextMod,
    ) {
        Icon(Icons.Outlined.ChevronRight, "Next", tint = Color.White)
    }
}
