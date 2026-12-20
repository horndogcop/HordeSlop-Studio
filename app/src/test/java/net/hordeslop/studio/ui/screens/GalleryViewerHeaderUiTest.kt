package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import net.hordeslop.studio.domain.GalleryViewerHeaderFormatter
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h900dp-mdpi")
class GalleryViewerHeaderUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleImage(
        seed: String = "123456789",
        styleId: String? = "watercolor-v1",
        styleName: String? = "Watercolor",
        model: String = "Juggernaut XL",
    ): SavedImage = SavedImage(
        id = "img-1",
        requestId = "req1234567890",
        generationId = "gen6789012345",
        fileUri = "content://media/external/images/1",
        prompt = "sunlit alpine cabin",
        negativePrompt = "blurry",
        model = model,
        seed = seed,
        steps = 28,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "karras",
        width = 1024,
        height = 1024,
        destinationLabel = "Downloads/Hordecraft",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = """{"prompt":"sunlit alpine cabin"}""",
        statusMetadataJson = "{}",
        createdAtMillis = 1_700_000_000_000L,
        styleId = styleId,
        styleName = styleName,
    )

    private fun sampleErrorJob(
        seed: String = "",
        styleId: String? = null,
        styleName: String? = null,
        submittedPayloadJson: String = """{"prompt":"stormy harbor"}""",
        models: List<String> = listOf("Deliberate"),
    ): HordeJob = HordeJob(
        id = "job-err-1",
        requestId = "err1234567890",
        prompt = "stormy harbor",
        negativePrompt = "",
        models = models,
        status = JobStatus.FAILED,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        seed = seed,
        styleId = styleId,
        styleName = styleName,
        errorMessage = "Censored NSFW",
        submittedPayloadJson = submittedPayloadJson,
    )

    private fun renderViewer(
        item: GalleryViewerItem,
        isFullscreen: Boolean = false,
        fullscreenHudVisible: Boolean = false,
    ) {
        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(item),
                    initialIndex = 0,
                    isFullscreen = isFullscreen,
                    fullscreenHudVisible = fullscreenHudVisible,
                    onEnterFullscreen = {},
                    onExitFullscreen = {},
                    onToggleHudVisibility = {},
                    onToggleFavorite = {},
                    onReroll = {},
                    onResubmitError = { _, _ -> },
                    onUseSettings = {},
                    onUseErrorSettings = {},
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
                    onDeleteError = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun formatter_handlesImagesErrorJobsAndFiltersNonRealStyles() {
        val withSeedAndStyle = sampleImage()
        assertEquals(
            "req12345 · gen67890 · 123456789",
            GalleryViewerHeaderFormatter.formatIdAndSeedLabel(withSeedAndStyle, null),
        )
        assertEquals(
            "Juggernaut XL · Watercolor",
            GalleryViewerHeaderFormatter.formatModelAndStyleLabel(withSeedAndStyle, null),
        )

        val withoutSeedOrStyle = sampleImage(seed = "  ", styleId = "none", styleName = "Raw Prompt")
        assertEquals(
            "req12345 · gen67890",
            GalleryViewerHeaderFormatter.formatIdAndSeedLabel(withoutSeedOrStyle, null),
        )
        assertNull(GalleryViewerHeaderFormatter.formatStyleLabel(withoutSeedOrStyle, null))
        assertEquals(
            "Juggernaut XL",
            GalleryViewerHeaderFormatter.formatModelAndStyleLabel(withoutSeedOrStyle, null),
        )

        assertNull(GalleryViewerHeaderFormatter.resolveDisplayStyleName("pseudo_let_horde_decide", "Let Horde Decide"))
        assertEquals("cyberpunk-v2", GalleryViewerHeaderFormatter.resolveDisplayStyleName("cyberpunk-v2", null))

        val errorWithDirectSeed = sampleErrorJob(seed = "424242", styleName = "Oil Painting")
        assertEquals(
            "err12345 · 0/1 · 424242",
            GalleryViewerHeaderFormatter.formatIdAndSeedLabel(null, errorWithDirectSeed),
        )
        assertEquals(
            "Deliberate · Oil Painting",
            GalleryViewerHeaderFormatter.formatModelAndStyleLabel(null, errorWithDirectSeed),
        )

        val errorWithPayloadSeed = sampleErrorJob(
            seed = "",
            submittedPayloadJson = """{"prompt":"stormy harbor","params":{"seed":"987654321"}}""",
        )
        assertEquals(
            "err12345 · 0/1 · 987654321",
            GalleryViewerHeaderFormatter.formatIdAndSeedLabel(null, errorWithPayloadSeed),
        )

        val errorWithoutSeed = sampleErrorJob(seed = "", styleName = "none")
        assertEquals(
            "err12345 · 0/1",
            GalleryViewerHeaderFormatter.formatIdAndSeedLabel(null, errorWithoutSeed),
        )
        assertEquals(
            "Deliberate",
            GalleryViewerHeaderFormatter.formatModelAndStyleLabel(null, errorWithoutSeed),
        )
    }

    @Test
    fun windowedNarrowViewer_displaysImageSeedAndStyleWithoutOverlap() {
        renderViewer(
            item = GalleryViewerItem.ImageResult(
                sampleImage(
                    seed = "123456789",
                    styleName = "Watercolor Fantasy",
                    model = "Juggernaut XL",
                ),
            ),
            isFullscreen = false,
        )

        val idSeedNode = composeTestRule.onNodeWithTag(GalleryErrorViewerTags.HEADER_ID_SEED, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("req12345 · gen67890 · 123456789")
        val modelStyleNode = composeTestRule.onNodeWithTag(GalleryErrorViewerTags.HEADER_MODEL_STYLE, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Juggernaut XL · Watercolor Fantasy")

        val idBounds = idSeedNode.fetchSemanticsNode().boundsInRoot
        val modelBounds = modelStyleNode.fetchSemanticsNode().boundsInRoot
        assertFalse(
            "Expected ID/seed ($idBounds) and model/style ($modelBounds) not to overlap on 360dp width",
            idBounds.overlaps(modelBounds),
        )
    }

    @Test
    fun fullscreenHud_displaysImageSeedAndStyle() {
        renderViewer(
            item = GalleryViewerItem.ImageResult(
                sampleImage(
                    seed = "777888999",
                    styleName = "Neon Noir",
                    model = "Pony Diffusion V6 XL",
                ),
            ),
            isFullscreen = true,
            fullscreenHudVisible = true,
        )

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.HEADER_ID_SEED, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("req12345 · gen67890 · 777888999")
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.HEADER_MODEL_STYLE, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Pony Diffusion V6 XL · Neon Noir")
    }

    @Test
    fun errorViewer_displaysPayloadResolvedSeedAndOmitsRawPromptStyle() {
        renderViewer(
            item = GalleryViewerItem.ErrorResult(
                sampleErrorJob(
                    seed = "",
                    styleName = "Raw Prompt",
                    submittedPayloadJson = """{"prompt":"stormy harbor","params":{"seed":"987654321"}}""",
                ),
            ),
            isFullscreen = false,
        )

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.HEADER_ID_SEED, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("err12345 · 0/1 · 987654321")
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.HEADER_MODEL_STYLE, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Deliberate")
    }
}
