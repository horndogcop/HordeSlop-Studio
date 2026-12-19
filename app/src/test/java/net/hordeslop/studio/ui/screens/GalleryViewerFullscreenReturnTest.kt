package net.hordeslop.studio.ui.screens

import java.io.File

import android.os.Looper
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-mdpi")
class GalleryViewerFullscreenReturnTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleImage(
        id: String,
        prompt: String,
        createdAtMillis: Long,
    ): SavedImage = SavedImage(
        id = id,
        requestId = "req_$id",
        generationId = "gen_$id",
        fileUri = "",
        prompt = prompt,
        negativePrompt = "blurry",
        model = "Juggernaut XL",
        seed = "424242",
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
        createdAtMillis = createdAtMillis,
    )

    private fun createReadableTestFileUri(id: String): String =
        File.createTempFile("gallery_fs_test_${id}_", ".webp").apply {
            writeBytes(byteArrayOf(1))
            deleteOnExit()
        }.toURI().toString()

    private fun sampleEntity(
        id: String,
        prompt: String,
        createdAtMillis: Long,
    ): SavedImageEntity = SavedImageEntity(
        id = id,
        requestId = "req_$id",
        generationId = "gen_$id",
        fileUri = createReadableTestFileUri(id),
        prompt = prompt,
        negativePrompt = "blurry",
        model = "Juggernaut XL",
        seed = "424242",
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
        createdAtMillis = createdAtMillis,
    )

    @Test
    fun closingFullscreenCloseButtonReturnsToModalOnSamePageAndSecondCloseDismisses() {
        val first = sampleImage(id = "img_fs_1", prompt = "first fullscreen prompt", createdAtMillis = 2_000L)
        val second = sampleImage(id = "img_fs_2", prompt = "second fullscreen prompt", createdAtMillis = 1_000L)
        var showViewer by mutableStateOf(true)
        var isFullscreen by mutableStateOf(false)
        var fullscreenHudVisible by mutableStateOf(false)
        var exitFullscreenCount = 0
        var dismissCount = 0

        composeTestRule.setContent {
            HordecraftTheme {
                if (showViewer) {
                    GalleryViewerModal(
                        images = listOf(first, second),
                        initialIndex = 1,
                        isFullscreen = isFullscreen,
                        fullscreenHudVisible = fullscreenHudVisible,
                        onEnterFullscreen = {
                            isFullscreen = true
                            fullscreenHudVisible = false
                        },
                        onExitFullscreen = {
                            exitFullscreenCount++
                            isFullscreen = false
                            fullscreenHudVisible = false
                        },
                        onToggleHudVisibility = {
                            fullscreenHudVisible = !fullscreenHudVisible
                        },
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
                            isFullscreen = false
                            fullscreenHudVisible = false
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Starts in windowed modal viewer on page 2
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("second fullscreen prompt")

        // Tap image to enter fullscreen
        composeTestRule.onNodeWithTag("gallery_viewer_modal_image_preview", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()

        // Tap fullscreen image to reveal HUD, then tap the close (X) button
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_image_preview", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Returns to windowed modal viewer on the same page instead of dismissing completely
        assertEquals(1, exitFullscreenCount)
        assertEquals(0, dismissCount)
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("second fullscreen prompt")

        // Second tap on close button (now in modal viewer) dismisses completely
        composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, dismissCount)
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun backPressInFullscreenReturnsToModalThenSecondBackDismisses() {
        val image = sampleImage(id = "img_back_1", prompt = "back navigation prompt", createdAtMillis = 1_000L)
        var showViewer by mutableStateOf(true)
        var isFullscreen by mutableStateOf(true)
        var fullscreenHudVisible by mutableStateOf(false)
        var exitFullscreenCount = 0
        var dismissCount = 0

        composeTestRule.setContent {
            HordecraftTheme {
                if (showViewer) {
                    GalleryViewerModal(
                        images = listOf(image),
                        initialIndex = 0,
                        isFullscreen = isFullscreen,
                        fullscreenHudVisible = fullscreenHudVisible,
                        onEnterFullscreen = {
                            isFullscreen = true
                            fullscreenHudVisible = false
                        },
                        onExitFullscreen = {
                            exitFullscreenCount++
                            isFullscreen = false
                            fullscreenHudVisible = false
                        },
                        onToggleHudVisibility = {
                            fullscreenHudVisible = !fullscreenHudVisible
                        },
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
                            isFullscreen = false
                            fullscreenHudVisible = false
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()

        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        assertTrue(dialog is OnBackPressedDispatcherOwner)

        // First system Back press in fullscreen exits to modal viewer
        composeTestRule.runOnIdle {
            (dialog as OnBackPressedDispatcherOwner).onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, exitFullscreenCount)
        assertEquals(0, dismissCount)
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()

        // Second system Back press in modal viewer dismisses the viewer
        composeTestRule.runOnIdle {
            (dialog as OnBackPressedDispatcherOwner).onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun galleryScreenWithSkipModalToFullscreenReturnsToModalBeforeClosingToGrid() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        runBlocking {
            dao.upsert(sampleEntity(id = "img_fs_ret_1", prompt = "fs return prompt 1", createdAtMillis = 2_000L))
        }
        val vm = MainViewModel(app)

        try {
            composeTestRule.setContent {
                val savedImages by vm.savedImages.collectAsStateWithLifecycle()
                HordecraftTheme {
                    GalleryScreen(
                        vm = vm,
                        images = savedImages,
                        settings = AppSettings(skipGalleryModalToFullscreen = true),
                        toastMessage = null,
                        jobs = emptyList(),
                    )
                }
            }
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(hasTestTag("gallery_grid_card_img_fs_ret_1"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // Opening from grid goes straight to fullscreen due to skipGalleryModalToFullscreen
            composeTestRule.onNodeWithTag("gallery_grid_card_img_fs_ret_1", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()

            // Reveal HUD and tap close -> returns to windowed modal viewer
            composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_image_preview", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
                .assertIsDisplayed()
                .assertTextEquals("fs return prompt 1")

            // Closing modal viewer returns to Gallery grid
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_grid_card_img_fs_ret_1", useUnmergedTree = true).assertIsDisplayed()
        } finally {
            runBlocking {
                dao.deleteById("img_fs_ret_1")
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }
}
