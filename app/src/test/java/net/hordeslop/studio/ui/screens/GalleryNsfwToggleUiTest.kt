package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-mdpi")
class GalleryNsfwToggleUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleEntity(
        id: String,
        prompt: String,
        createdAtMillis: Long,
        apiNsfw: Boolean = false,
        requestJson: String = "{}",
        statusMetadataJson: String = "{}",
    ): SavedImageEntity = SavedImageEntity(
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
        requestJson = requestJson,
        statusMetadataJson = statusMetadataJson,
        createdAtMillis = createdAtMillis,
        apiNsfw = apiNsfw,
    )

    private fun sampleImage(
        id: String,
        prompt: String,
        createdAtMillis: Long,
        apiNsfw: Boolean = false,
        statusMetadataJson: String = "{}",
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
        statusMetadataJson = statusMetadataJson,
        createdAtMillis = createdAtMillis,
        apiNsfw = apiNsfw,
    )

    @Test
    fun galleryToggleDefaultsToBlurCyclesThreeStatesAndRequiresTwoTapsOnBlurredNsfw() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        val sfwId = "img_sfw_404"
        val nsfwId = "img_nsfw_404"
        runBlocking {
            dao.upsert(
                sampleEntity(
                    id = sfwId,
                    prompt = "sunny meadow",
                    createdAtMillis = 2_000L,
                    apiNsfw = false,
                    requestJson = """{"nsfw":true}""",
                    statusMetadataJson = """{"censored":true,"gen_metadata":[{"type":"censorship","value":"nsfw"}]}""",
                ),
            )
            dao.upsert(
                sampleEntity(
                    id = nsfwId,
                    prompt = "nsfw artwork",
                    createdAtMillis = 1_000L,
                    apiNsfw = true,
                    statusMetadataJson = """{"nsfw":true}""",
                ),
            )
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
                    .onAllNodes(hasTestTag("gallery_grid_card_$nsfwId"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // Default is Blur NSFW: API NSFW is blurred, censorship-tag-only SFW is not blurred
            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE)
                .assertIsDisplayed()
                .assertTextContains(GalleryNsfwDisplayMode.BLUR.label)
            composeTestRule.onNodeWithTag(GalleryNsfwTags.gridOverlay(nsfwId), useUnmergedTree = true)
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.gridOverlay(sfwId), useUnmergedTree = true)
                .assertDoesNotExist()

            // First tap reveals NSFW image without opening the viewer
            composeTestRule.onNodeWithTag("gallery_grid_card_$nsfwId", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.gridOverlay(nsfwId), useUnmergedTree = true)
                .assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true)
                .assertDoesNotExist()

            // Second tap opens viewer with initial mode synced to Gallery (Blur NSFW) and image unblurred
            composeTestRule.onNodeWithTag("gallery_grid_card_$nsfwId", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true)
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.VIEWER_TOGGLE)
                .assertTextContains(GalleryNsfwDisplayMode.BLUR.label)
            composeTestRule.onNodeWithTag(GalleryNsfwTags.viewerOverlay(nsfwId), useUnmergedTree = true)
                .assertDoesNotExist()

            // Close viewer back to Gallery
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()

            // Cycle Gallery toggle: Blur NSFW -> Hide NSFW -> Show all -> Blur NSFW
            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE)
                .assertTextContains(GalleryNsfwDisplayMode.HIDE.label)
            composeTestRule.onNodeWithTag("gallery_grid_card_$nsfwId", useUnmergedTree = true)
                .assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_grid_card_$sfwId", useUnmergedTree = true)
                .assertIsDisplayed()

            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.GALLERY_TOGGLE)
                .assertTextContains(GalleryNsfwDisplayMode.SHOW_ALL.label)
            composeTestRule.onNodeWithTag("gallery_grid_card_$nsfwId", useUnmergedTree = true)
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.gridOverlay(nsfwId), useUnmergedTree = true)
                .assertDoesNotExist()

            // Opening viewer while Gallery is set to Show all defaults viewer toggle to Show all
            composeTestRule.onNodeWithTag("gallery_grid_card_$sfwId", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.VIEWER_TOGGLE)
                .assertTextContains(GalleryNsfwDisplayMode.SHOW_ALL.label)
        } finally {
            runBlocking {
                dao.deleteById(sfwId)
                dao.deleteById(nsfwId)
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }

    @Test
    fun revealingBlurredNsfwInViewerSyncsBackToGalleryGrid() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        val sfwId = "img_sync_sfw"
        val nsfwId = "img_sync_nsfw"
        runBlocking {
            dao.upsert(sampleEntity(id = sfwId, prompt = "sfw first", createdAtMillis = 2_000L, apiNsfw = false))
            dao.upsert(sampleEntity(id = nsfwId, prompt = "nsfw second", createdAtMillis = 1_000L, apiNsfw = true))
        }
        val vm = MainViewModel(app)

        try {
            composeTestRule.setContent {
                val savedImages by vm.savedImages.collectAsStateWithLifecycle()
                HordecraftTheme {
                    GalleryScreen(
                        vm = vm,
                        images = savedImages,
                        settings = AppSettings(galleryNsfwDisplayMode = GalleryNsfwDisplayMode.BLUR),
                        toastMessage = null,
                        jobs = emptyList(),
                    )
                }
            }
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(hasTestTag("gallery_grid_card_$sfwId"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // Open viewer on SFW image, then navigate to NSFW image inside viewer
            composeTestRule.onNodeWithTag("gallery_grid_card_$sfwId", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()

            composeTestRule.onNodeWithContentDescription("Next").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(hasTestTag(GalleryNsfwTags.viewerOverlay(nsfwId)), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // NSFW image is blurred in viewer until tapped (and first tap reveals rather than entering fullscreen)
            composeTestRule.onNodeWithTag(GalleryNsfwTags.viewerOverlay(nsfwId), useUnmergedTree = true)
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_image_preview", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(GalleryNsfwTags.viewerOverlay(nsfwId), useUnmergedTree = true)
                .assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true)
                .assertDoesNotExist()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true)
                .assertIsDisplayed()

            // Closing viewer keeps NSFW image unblurred in Gallery grid
            composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.gridOverlay(nsfwId), useUnmergedTree = true)
                .assertDoesNotExist()
        } finally {
            runBlocking {
                dao.deleteById(sfwId)
                dao.deleteById(nsfwId)
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }

    @Test
    fun viewerHideNsfwShowsHiddenPlaceholderWhenAllViewerImagesAreNsfwAndAllowsBlurRecovery() {
        val nsfwImg = sampleImage(id = "only_nsfw", prompt = "only nsfw", createdAtMillis = 1_000L, apiNsfw = true)
        var dismissCount = 0

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = listOf(nsfwImg),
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
                    onDismiss = { dismissCount++ },
                    initialNsfwDisplayMode = GalleryNsfwDisplayMode.BLUR,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Toggle viewer from Blur NSFW -> Hide NSFW
        composeTestRule.onNodeWithTag(GalleryNsfwTags.VIEWER_TOGGLE).performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, dismissCount)
        composeTestRule.onNodeWithTag(GalleryNsfwTags.VIEWER_TOGGLE)
            .assertTextContains(GalleryNsfwDisplayMode.HIDE.label)
        composeTestRule.onNodeWithTag(GalleryNsfwTags.VIEWER_HIDDEN_PLACEHOLDER, useUnmergedTree = true)
            .assertIsDisplayed()

        // Tapping "Blur NSFW instead" switches back to Blur NSFW and displays the blurred image overlay
        composeTestRule.onNodeWithText("Blur NSFW instead", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryNsfwTags.viewerOverlay("only_nsfw"), useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
