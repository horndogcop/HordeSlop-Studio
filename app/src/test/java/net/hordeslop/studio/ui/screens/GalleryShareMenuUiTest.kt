package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.ShareParameterFormat
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h900dp-mdpi")
class GalleryShareMenuUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleImage(
        prompt: String = "misty pine forest at dawn",
        negativePrompt: String = "blurry",
        model: String = "Juggernaut XL",
        steps: Int = 28,
        cfg: Float = 6.5f,
        requestJson: String = "",
    ): SavedImage = SavedImage(
        id = "img_ui_1",
        requestId = "req_ui_1",
        generationId = "gen_ui_1",
        fileUri = "",
        prompt = prompt,
        negativePrompt = negativePrompt,
        model = model,
        seed = "424242",
        steps = steps,
        cfg = cfg,
        clipSkip = 2,
        sampler = "k_dpmpp_2m",
        scheduler = "karras",
        width = 832,
        height = 1216,
        destinationLabel = "App Storage/images",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = requestJson,
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
    )

    @Test
    fun shareButtonOpensFourOptionMenuAndDispatchesEachActionIncludingWithoutMetadata() {
        val noMetadataImage = sampleImage(
            prompt = "",
            negativePrompt = "",
            model = "",
            steps = 0,
            cfg = 0f,
            requestJson = "",
        ).copy(seed = "", clipSkip = 0, sampler = "", scheduler = "", width = 0, height = 0)

        val triggeredActions = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = listOf(noMetadataImage),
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
                    onCopyImage = { triggeredActions += "copy" },
                    onCopyText = { _, _ -> },
                    onCopyCurl = {},
                    onShare = { triggeredActions += "share_image" },
                    onOpenIn = { triggeredActions += "open_in" },
                    onShareParameters = { triggeredActions += "share_params" },
                    onSetWallpaper = { _, _ -> },
                    onMoveToExternal = {},
                    onInspectMetadata = {},
                    onDelete = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Share button exposes accessibility contentDescription
        val shareButtonNode = composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON).fetchSemanticsNode()
        assertEquals(listOf("Share options"), shareButtonNode.config[SemanticsProperties.ContentDescription])

        // 1. Share image
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.MENU).assertIsDisplayed()
        composeTestRule.onNodeWithText("Share image").assertIsDisplayed()
        composeTestRule.onNodeWithText("Copy image to clipboard").assertIsDisplayed()
        composeTestRule.onNodeWithText("Open in another app").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share generation parameters").assertIsDisplayed()
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_SHARE_IMAGE).performClick()
        composeTestRule.waitForIdle()

        // 2. Copy image to clipboard
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_COPY_IMAGE).performClick()
        composeTestRule.waitForIdle()

        // 3. Open in another app
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_OPEN_IN_APP).performClick()
        composeTestRule.waitForIdle()

        // 4. Share generation parameters (still opens dialog even when metadata is missing)
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_SHARE_PARAMETERS).performClick()
        composeTestRule.waitForIdle()

        assertEquals(
            listOf("share_image", "copy", "open_in", "share_params"),
            triggeredActions,
        )
    }

    @Test
    fun galleryViewerModalDisplaysFeedbackBannerWithPoliteLiveRegionSemantics() {
        composeTestRule.mainClock.autoAdvance = false
        try {
            var toast by mutableStateOf<String?>("Copied image to clipboard")
            composeTestRule.setContent {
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
                        onShareParameters = {},
                        toastMessage = toast,
                        onClearToast = { toast = null },
                        onSetWallpaper = { _, _ -> },
                        onMoveToExternal = {},
                        onInspectMetadata = {},
                        onDelete = { _, _ -> },
                        onDismiss = {},
                    )
                }
            }
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(GalleryShareMenuTags.VIEWER_FEEDBACK_BANNER).assertIsDisplayed()
            composeTestRule.onNodeWithText("Copied image to clipboard").assertIsDisplayed()
            val bannerNode = composeTestRule.onNodeWithTag(GalleryShareMenuTags.VIEWER_FEEDBACK_BANNER).fetchSemanticsNode()
            assertEquals(LiveRegionMode.Polite, bannerNode.config[SemanticsProperties.LiveRegion])
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun shareParametersFormatDialogSupportsFormatSelectionWarningsAndDispatch() {
        val richImage = sampleImage(
            requestJson = """
                {
                  "prompt": "misty pine forest at dawn",
                  "models": ["Juggernaut XL", "Deliberate"],
                  "params": {
                    "steps": 28,
                    "cfg_scale": 6.5,
                    "loras": [{"name": "148291", "model": 0.8}]
                  }
                }
            """.trimIndent(),
        )
        val sharedCalls = mutableListOf<Pair<String, ShareParameterFormat>>()

        composeTestRule.setContent {
            HordecraftTheme {
                ShareParametersFormatDialog(
                    image = richImage,
                    onShareUrl = { url, format -> sharedCalls += url to format },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ShareParametersDialogTags.DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText("horndogcop.github.io").assertIsDisplayed()
        composeTestRule.onNodeWithText("ArtBot v2").assertIsDisplayed()
        composeTestRule.onNodeWithText("StableUI").assertIsDisplayed()
        composeTestRule.onNodeWithText("aihorde.net").assertIsDisplayed()

        // Defaults to horndogcop.github.io and emits shortest encoded URL on that host
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.SHARE_BUTTON).assertIsEnabled().performClick()
        assertEquals(1, sharedCalls.size)
        assertEquals(ShareParameterFormat.HORNDOGCOP_GITHUB_IO, sharedCalls[0].second)
        assertTrue(sharedCalls[0].first.startsWith("https://horndogcop.github.io/HordeSlop-Studio/inspector/?"))

        // RadioButton semantics & >= 48dp touch target
        val artBotNode = composeTestRule.onNodeWithTag(ShareParametersDialogTags.FORMAT_ARTBOT_V2).fetchSemanticsNode()
        assertEquals(Role.RadioButton, artBotNode.config[SemanticsProperties.Role])
        val minTouchPx = with(composeTestRule.density) { 48.dp.toPx() }
        assertTrue(
            "Expected ArtBot option height >= 48dp, got ${artBotNode.boundsInRoot.height}px vs ${minTouchPx}px",
            artBotNode.boundsInRoot.height >= minTouchPx - 1f,
        )

        // Select ArtBot v2 -> compatibility warnings display & confirm emits artbot.site URL
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.FORMAT_ARTBOT_V2).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.WARNINGS_BOX).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.SHARE_BUTTON).assertIsEnabled().performClick()
        assertEquals(2, sharedCalls.size)
        assertEquals(ShareParameterFormat.ARTBOT_V2, sharedCalls[1].second)
        assertTrue(sharedCalls[1].first.startsWith("https://artbot.site/create?share="))

        // Switch to StableUI -> emits stable-ui URL
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.FORMAT_STABLE_UI).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.SHARE_BUTTON).performClick()
        assertEquals(3, sharedCalls.size)
        assertEquals(ShareParameterFormat.STABLE_UI, sharedCalls[2].second)
        assertTrue(sharedCalls[2].first.startsWith("https://aqualxx.github.io/stable-ui/?share="))

        // Switch to aihorde.net -> emits aihorde.net URL
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.FORMAT_AI_HORDE).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.SHARE_BUTTON).performClick()
        assertEquals(4, sharedCalls.size)
        assertEquals(ShareParameterFormat.AI_HORDE, sharedCalls[3].second)
        assertTrue(sharedCalls[3].first.startsWith("https://aihorde.net/generate/image?r="))
    }

    @Test
    fun shareParametersFormatDialogShowsErrorAndDisablesShareWhenMetadataMissing() {
        val emptyImage = sampleImage(
            prompt = "",
            negativePrompt = "",
            model = "",
            steps = 0,
            cfg = 0f,
            requestJson = "",
        ).copy(seed = "", clipSkip = 0, sampler = "", scheduler = "", width = 0, height = 0)
        var dismissed = false

        composeTestRule.setContent {
            HordecraftTheme {
                ShareParametersFormatDialog(
                    image = emptyImage,
                    onShareUrl = { _, _ -> },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ShareParametersDialogTags.ERROR_TEXT).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.SHARE_BUTTON).assertIsNotEnabled()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.CANCEL_BUTTON).performClick()
        assertTrue(dismissed)
    }
}
