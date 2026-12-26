package net.hordeslop.studio.ui.screens

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.LocalActivityRootWindowInsetsReader
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class GalleryViewerInsetsAndBackTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleImage(): SavedImage = SavedImage(
        id = "img_inset_1",
        requestId = "req_inset_1",
        generationId = "gen_inset_1",
        fileUri = "",
        prompt = "A long scenic prompt used to verify bottom inset clearance inside the gallery viewer.",
        negativePrompt = "blurry",
        model = "Juggernaut XL",
        seed = "123456",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "karras",
        width = 512,
        height = 512,
        destinationLabel = "App Storage/images",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
    )

    private fun simulatedBarInsets(statusTopPx: Int, navBottomPx: Int): WindowInsetsCompat =
        WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusTopPx, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBottomPx))
            .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusTopPx, 0, 0))
            .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBottomPx))
            .setVisible(WindowInsetsCompat.Type.statusBars(), true)
            .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
            .build()

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
    fun windowedViewerClearsPhoneThreeButtonNavbarWhenDialogInsetsAreZero() {
        val statusTopPx = with(composeTestRule.density) { 24.dp.roundToPx() }
        val navBottomPx = with(composeTestRule.density) { 48.dp.roundToPx() }
        val rootHeightPx = with(composeTestRule.density) { 780.dp.toPx() }
        val simulated = simulatedBarInsets(statusTopPx, navBottomPx)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityRootWindowInsetsReader provides { simulated }) {
                HordecraftTheme {
                    GalleryViewerModal(
                        images = listOf(sampleImage()),
                        initialIndex = 0,
                        isFullscreen = false,
                        fullscreenHudVisible = false,
                        onEnterFullscreen = {},
                        onExitFullscreen = {},
                        onToggleHudVisibility = {},
                        onToggleFavorite = {},
                        onReroll = {},
                        onUseSettings = {},
                        onSameRequest = {},
                        onCopyImage = {},
                        onCopyText = { _, _ -> },
                        onCopyCurl = {},
                        onShare = {},
                        onOpenIn = {},
                        onSetWallpaper = { _, _ -> },
                        onMoveToExternal = {},
                        onInspectMetadata = {},
                        onDelete = { _, _ -> },
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val cardBounds = composeTestRule
            .onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Windowed gallery card top overlapped status bar: card=$cardBounds statusTopPx=$statusTopPx",
            cardBounds.top >= statusTopPx - 1f,
        )
        assertTrue(
            "Windowed gallery card bottom overlapped 3-button navbar: card=$cardBounds rootHeight=$rootHeightPx navBottomPx=$navBottomPx",
            cardBounds.bottom <= rootHeightPx - navBottomPx + 1f,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun windowedViewerClearsTabletTaskbarWhenDialogInsetsAreZero() {
        val statusTopPx = with(composeTestRule.density) { 24.dp.roundToPx() }
        val navBottomPx = with(composeTestRule.density) { 72.dp.roundToPx() }
        val rootHeightPx = with(composeTestRule.density) { 1000.dp.toPx() }
        val simulated = simulatedBarInsets(statusTopPx, navBottomPx)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityRootWindowInsetsReader provides { simulated }) {
                HordecraftTheme {
                    GalleryViewerModal(
                        images = listOf(sampleImage()),
                        initialIndex = 0,
                        isFullscreen = false,
                        fullscreenHudVisible = false,
                        onEnterFullscreen = {},
                        onExitFullscreen = {},
                        onToggleHudVisibility = {},
                        onToggleFavorite = {},
                        onReroll = {},
                        onUseSettings = {},
                        onSameRequest = {},
                        onCopyImage = {},
                        onCopyText = { _, _ -> },
                        onCopyCurl = {},
                        onShare = {},
                        onOpenIn = {},
                        onSetWallpaper = { _, _ -> },
                        onMoveToExternal = {},
                        onInspectMetadata = {},
                        onDelete = { _, _ -> },
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val cardBounds = composeTestRule
            .onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Windowed gallery card top overlapped tablet status bar: card=$cardBounds statusTopPx=$statusTopPx",
            cardBounds.top >= statusTopPx - 1f,
        )
        assertTrue(
            "Windowed gallery card bottom overlapped tablet taskbar: card=$cardBounds rootHeight=$rootHeightPx navBottomPx=$navBottomPx",
            cardBounds.bottom <= rootHeightPx - navBottomPx + 1f,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun fullscreenHudClearsTabletTaskbarAndSystemBackUnwindsOneLayerAtATime() {
        val statusTopPx = with(composeTestRule.density) { 24.dp.roundToPx() }
        val navBottomPx = with(composeTestRule.density) { 72.dp.roundToPx() }
        val rootHeightPx = with(composeTestRule.density) { 1000.dp.toPx() }
        val simulated = simulatedBarInsets(statusTopPx, navBottomPx)
        var showViewer by mutableStateOf(true)
        var isFullscreen by mutableStateOf(true)
        var hudVisible by mutableStateOf(true)
        var exitFullscreenCount = 0
        var dismissCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityRootWindowInsetsReader provides { simulated }) {
                HordecraftTheme {
                    if (showViewer) {
                        GalleryViewerModal(
                            images = listOf(sampleImage()),
                            initialIndex = 0,
                            isFullscreen = isFullscreen,
                            fullscreenHudVisible = hudVisible,
                            onEnterFullscreen = { isFullscreen = true },
                            onExitFullscreen = {
                                exitFullscreenCount++
                                isFullscreen = false
                                hudVisible = false
                            },
                            onToggleHudVisibility = { hudVisible = !hudVisible },
                            onToggleFavorite = {},
                            onReroll = {},
                            onUseSettings = {},
                            onSameRequest = {},
                            onCopyImage = {},
                            onCopyText = { _, _ -> },
                            onCopyCurl = {},
                            onShare = {},
                            onOpenIn = {},
                            onSetWallpaper = { _, _ -> },
                            onMoveToExternal = {},
                            onInspectMetadata = {},
                            onDelete = { _, _ -> },
                            onDismiss = {
                                dismissCount++
                                showViewer = false
                            },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val topBounds = composeTestRule
            .onNodeWithTag("gallery_viewer_fullscreen_topbar", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val bottomBounds = composeTestRule
            .onNodeWithTag("gallery_viewer_fullscreen_bottom_metadata", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Fullscreen top bar overlapped status bar: top=$topBounds statusTopPx=$statusTopPx",
            topBounds.top >= statusTopPx - 1f,
        )
        assertTrue(
            "Fullscreen bottom metadata overlapped persistent tablet taskbar: bottom=$bottomBounds rootHeight=$rootHeightPx navBottomPx=$navBottomPx",
            bottomBounds.bottom <= rootHeightPx - navBottomPx + 1f,
        )

        // First Back exits fullscreen -> windowed viewer
        val dialog1 = ShadowDialog.getLatestDialog()
        assertNotNull(dialog1)
        composeTestRule.runOnUiThread {
            (dialog1 as? OnBackPressedDispatcherOwner)?.onBackPressedDispatcher?.onBackPressed()
                ?: dialog1.onBackPressed()
        }
        composeTestRule.waitForIdle()
        assertEquals(1, exitFullscreenCount)
        assertEquals(0, dismissCount)
        assertFalse(isFullscreen)
        assertTrue(showViewer)
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()

        // Second Back dismisses windowed viewer -> gallery grid
        val dialog2 = ShadowDialog.getLatestDialog()
        assertNotNull(dialog2)
        composeTestRule.runOnUiThread {
            (dialog2 as? OnBackPressedDispatcherOwner)?.onBackPressedDispatcher?.onBackPressed()
                ?: dialog2.onBackPressed()
        }
        composeTestRule.waitForIdle()
        assertEquals(1, dismissCount)
        assertFalse(showViewer)
    }
}
