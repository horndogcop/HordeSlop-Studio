package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.domain.GalleryFilterState
import net.hordeslop.studio.domain.GalleryStatusCategory
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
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
class GalleryViewerDeduplicationTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun createReadableTestFileUri(id: String): String =
        File.createTempFile("gallery_dedup_${id}_", ".webp").apply {
            writeBytes(byteArrayOf(1))
            deleteOnExit()
        }.toURI().toString()

    private fun sampleImage(
        id: String,
        prompt: String,
        createdAtMillis: Long,
        fileUri: String = createReadableTestFileUri(id),
    ): SavedImage = SavedImage(
        id = id,
        requestId = "req_$id",
        generationId = "gen_$id",
        fileUri = fileUri,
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

    private fun sampleErrorJob(
        id: String = "job_err_1",
        prompt: String = "failed nebula prompt",
    ): HordeJob = HordeJob(
        id = id,
        requestId = "req_$id",
        prompt = prompt,
        negativePrompt = "blurry",
        models = listOf("Juggernaut XL"),
        status = JobStatus.FAILED,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        seed = "777",
        errorMessage = "Worker error",
        submittedPayloadJson = """{"prompt":"$prompt"}""",
        createdAtMillis = 1_500L,
    )

    @Test
    fun scrolledAndPagedGridsRenderIdenticalCardsAndViewerEntryBehavior() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        val imgId = "img_dedup_grid_1"
        val errJob = sampleErrorJob(id = "job_dedup_err_1", prompt = "failed grid prompt")
        runBlocking {
            dao.upsert(sampleEntity(id = imgId, prompt = "shared grid image prompt", createdAtMillis = 2_000L))
        }
        val vm = MainViewModel(app)
        vm.updateGalleryFilter {
            it.copy(
                filterState = GalleryFilterState(
                    selectedCategories = setOf(
                        GalleryStatusCategory.COMPLETE_GENERATIONS,
                        GalleryStatusCategory.ERRORS,
                    ),
                ),
            )
        }
        var pagedMode by mutableStateOf(false)
        try {
            composeTestRule.setContent {
                val savedImages by vm.savedImages.collectAsStateWithLifecycle()
                HordecraftTheme {
                    GalleryScreen(
                        vm = vm,
                        images = savedImages,
                        settings = AppSettings(galleryPagedMode = pagedMode, galleryColumns = 2),
                        toastMessage = null,
                        jobs = listOf(errJob),
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(hasTestTag("gallery_grid_card_$imgId"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag("gallery_grid_card_$imgId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_job_card_${errJob.id}", useUnmergedTree = true).assertIsDisplayed()

            // Switch to paged mode via state and verify shared galleryGridEntries binding
            pagedMode = true
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_grid_card_$imgId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_job_card_${errJob.id}", useUnmergedTree = true).assertIsDisplayed()

            // Tapping the completed image card opens the windowed viewer modal
            composeTestRule.onNodeWithTag("gallery_grid_card_$imgId", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_viewer_modal_image_preview", useUnmergedTree = true).assertIsDisplayed()
        } finally {
            runBlocking {
                dao.deleteById(imgId)
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }

    @Test
    fun windowedAndFullscreenViewerSharePagerNavigationAndWrapAroundChevrons() {
        val imgOne = sampleImage(id = "img_pager_1", prompt = "pager prompt one", createdAtMillis = 3_000L)
        val imgTwo = sampleImage(id = "img_pager_2", prompt = "pager prompt two", createdAtMillis = 2_000L)
        val errJob = sampleErrorJob(id = "job_pager_err", prompt = "pager error prompt")
        val items = listOf(
            GalleryViewerItem.ImageResult(imgOne),
            GalleryViewerItem.ImageResult(imgTwo),
            GalleryViewerItem.ErrorResult(errJob),
        )
        var isFullscreen by mutableStateOf(false)
        var fullscreenHudVisible by mutableStateOf(false)
        var studioNavCalls = 0

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = items,
                    initialIndex = 0,
                    isFullscreen = isFullscreen,
                    fullscreenHudVisible = fullscreenHudVisible,
                    onEnterFullscreen = {
                        isFullscreen = true
                        fullscreenHudVisible = false
                    },
                    onExitFullscreen = {
                        isFullscreen = false
                        fullscreenHudVisible = false
                    },
                    onToggleHudVisibility = {
                        fullscreenHudVisible = !fullscreenHudVisible
                    },
                    onToggleFavorite = {},
                    onReroll = {},
                    onUseSettings = { studioNavCalls++ },
                    onUseErrorSettings = { studioNavCalls++ },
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
        composeTestRule.waitForIdle()

        // Windowed mode starts on page 0
        composeTestRule.onNodeWithTag("gallery_viewer_modal_image_preview", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertTextEquals("pager prompt one")

        // Windowed chevron "Previous" wraps 0 -> 2 (ErrorResult)
        composeTestRule.onNodeWithContentDescription("Previous", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.ERROR_PREVIEW_BOX, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("pager error prompt").assertExists()

        // Windowed chevron "Next" wraps 2 -> 0
        composeTestRule.onNodeWithContentDescription("Next", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_image_preview", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertTextEquals("pager prompt one")

        // Tap windowed image to enter fullscreen, then reveal HUD
        composeTestRule.onNodeWithTag("gallery_viewer_modal_image_preview", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_image_preview", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        // Fullscreen chevron "Next" moves 0 -> 1
        composeTestRule.onNodeWithContentDescription("Next", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertTextEquals("pager prompt two")

        // Fullscreen chevron "Next" moves 1 -> 2 (ErrorResult)
        composeTestRule.onNodeWithContentDescription("Next", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.ERROR_PREVIEW_BOX, useUnmergedTree = true).assertIsDisplayed()

        // Fullscreen chevron "Next" wraps 2 -> 0
        composeTestRule.onNodeWithContentDescription("Next", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_image_preview", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, studioNavCalls)
    }
}
