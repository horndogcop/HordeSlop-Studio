package net.hordeslop.studio.ui.screens

import java.io.File

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-mdpi")
class GalleryViewerDeleteLastItemTest {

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
        File.createTempFile("gallery_delete_test_${id}_", ".webp").apply {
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
    fun galleryViewerDeletingLastItemStaysOpen() {
        val first = sampleImage(id = "img_first", prompt = "first item prompt", createdAtMillis = 2_000L)
        val second = sampleImage(id = "img_last", prompt = "last item prompt", createdAtMillis = 1_000L)
        var modalItems by mutableStateOf(listOf(first, second))
        var dismissCount = 0

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = modalItems,
                    initialIndex = 1,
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
                    onDelete = { img, _ ->
                        modalItems = modalItems.filterNot { it.id == img.id }
                    },
                    onDismiss = { dismissCount++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("last item prompt").assertIsDisplayed()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, dismissCount)
        composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("first item prompt").assertIsDisplayed()
        composeTestRule.onNodeWithText("last item prompt").assertDoesNotExist()
    }

    @Test
    fun galleryViewerFullscreenDeletingLastItemStaysOpen() {
        val first = sampleImage(id = "img_fs_1", prompt = "fullscreen first prompt", createdAtMillis = 2_000L)
        val second = sampleImage(id = "img_fs_2", prompt = "fullscreen last prompt", createdAtMillis = 1_000L)
        var modalItems by mutableStateOf(listOf(first, second))
        var dismissCount = 0

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = modalItems,
                    initialIndex = 1,
                    isFullscreen = true,
                    fullscreenHudVisible = true,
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
                    onDelete = { img, _ ->
                        modalItems = modalItems.filterNot { it.id == img.id }
                    },
                    onDismiss = { dismissCount++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("fullscreen last prompt").assertIsDisplayed()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, dismissCount)
        composeTestRule.onNodeWithText("fullscreen first prompt").assertIsDisplayed()
        composeTestRule.onNodeWithText("fullscreen last prompt").assertDoesNotExist()
    }

    @Test
    fun galleryViewerEmptyingItemsDismissesCleanly() {
        val first = sampleImage(id = "img_reopen_1", prompt = "first reopen prompt", createdAtMillis = 2_000L)
        val second = sampleImage(id = "img_reopen_2", prompt = "second reopen prompt", createdAtMillis = 1_000L)
        val fresh = sampleImage(id = "img_reopen_3", prompt = "fresh reopen prompt", createdAtMillis = 3_000L)
        var modalItems by mutableStateOf(listOf(first, second))
        var dismissCount = 0

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = modalItems,
                    initialIndex = 1,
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
                    onDelete = { img, _ ->
                        modalItems = modalItems.filterNot { it.id == img.id }
                    },
                    onDismiss = { dismissCount++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            modalItems = emptyList()
        }
        composeTestRule.waitForIdle()
        assertTrue(dismissCount >= 1)

        composeTestRule.runOnIdle {
            modalItems = listOf(fresh)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("fresh reopen prompt").assertIsDisplayed()
    }

    @Test
    fun galleryScreenDeletingLastItemKeepsViewerOpen() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        runBlocking {
            dao.upsert(sampleEntity(id = "img_newest", prompt = "prompt newest", createdAtMillis = 2_000L))
            dao.upsert(sampleEntity(id = "img_oldest", prompt = "prompt oldest", createdAtMillis = 1_000L))
        }
        val vm = MainViewModel(app)

        try {
            composeTestRule.setContent {
                val savedImages by vm.savedImages.collectAsStateWithLifecycle()
                HordecraftTheme {
                    GalleryScreen(
                        vm = vm,
                        images = savedImages,
                        settings = AppSettings(),
                        toastMessage = null,
                        jobs = emptyList(),
                    )
                }
            }
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(hasTestTag("gallery_grid_card_img_oldest"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // Open the last gallery item (index 1)
            composeTestRule.onNodeWithTag("gallery_grid_card_img_oldest", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true).assertIsDisplayed().assertTextEquals("prompt oldest")

            // Delete the last item: viewer must stay open and display the remaining previous item
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                shadowOf(Looper.getMainLooper()).idle()
                val daoDeleted = runBlocking { dao.findById("img_oldest") == null }
                val flowEmitted = vm.savedImages.value.none { it.id == "img_oldest" }
                val uiEmitted = composeTestRule
                    .onAllNodes(hasTestTag("gallery_grid_card_img_oldest"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
                daoDeleted && flowEmitted && uiEmitted
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true).assertIsDisplayed().assertTextEquals("prompt newest")

            // Close viewer and tap remaining grid item: viewer must reopen cleanly (not wedged)
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertDoesNotExist()

            composeTestRule.onNodeWithTag("gallery_grid_card_img_newest", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true).assertIsDisplayed().assertTextEquals("prompt newest")

            // Delete the final remaining item: viewer closes cleanly and shows empty state
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                shadowOf(Looper.getMainLooper()).idle()
                val daoDeleted = runBlocking { dao.findById("img_newest") == null && dao.findById("img_oldest") == null }
                val flowEmitted = vm.savedImages.value.none { it.id == "img_newest" || it.id == "img_oldest" }
                val uiEmitted = composeTestRule
                    .onAllNodes(hasText("No saved WebP images yet"))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
                daoDeleted && flowEmitted && uiEmitted
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithText("No saved WebP images yet").assertIsDisplayed()
            assertFalse(vm.savedImages.value.any { it.id == "img_newest" || it.id == "img_oldest" })
        } finally {
            runBlocking {
                dao.deleteById("img_newest")
                dao.deleteById("img_oldest")
            }
        }
    }
}
