package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.remote.CivitaiImageDto
import net.hordeslop.studio.domain.CivitaiMediaHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.CivitaiPreviewThumbnail
import net.hordeslop.studio.ui.components.CivitaiVideoPlaybackCallback
import net.hordeslop.studio.ui.components.CivitaiVideoPlaybackDriver
import net.hordeslop.studio.ui.components.CivitaiVideoPreviewPlayer
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
class CivitaiVideoPreviewTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun mediaHelperDetectsVideoAndDerivesStillThumbnailForCivitaiCdn() {
        assertTrue(CivitaiMediaHelper.isVideoPreview("https://image.civitai.com/x/id/clip", "video"))
        assertFalse(CivitaiMediaHelper.isVideoPreview("https://image.civitai.com/x/id/clip.mp4", "image"))
        assertTrue(CivitaiMediaHelper.isVideoPreview("https://cdn.example.com/demo.webm?token=1", null))
        assertTrue(CivitaiMediaHelper.isVideoPreview("https://cdn.example.com/demo.MP4", null))
        assertFalse(CivitaiMediaHelper.isVideoPreview("https://cdn.example.com/pic.webp", null))

        val cdnWithOptions = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/uuid-1/original=true/sample.mp4"
        val thumb = CivitaiMediaHelper.resolveStillThumbnailUrl(cdnWithOptions, "video")
        assertTrue("Expected anim=false in $thumb", thumb.contains("anim=false"))
        assertTrue("Expected transcode=true in $thumb", thumb.contains("transcode=true"))
        assertFalse("Expected original=true stripped in $thumb", thumb.contains("original=true"))
        assertTrue("Expected .jpeg extension in $thumb", thumb.endsWith("/sample.jpeg"))

        val imageUrl = "https://image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/uuid-2/width=450/pic.jpeg"
        assertEquals(imageUrl, CivitaiMediaHelper.resolveStillThumbnailUrl(imageUrl, "image"))

        val dto = json.decodeFromString<CivitaiImageDto>(
            """{"id":42,"url":"https://image.civitai.com/x/u/vid.mp4","type":"video","width":512,"height":512}""",
        )
        assertEquals("video", dto.type)
        assertTrue(dto.isVideo())
    }

    @Test
    fun thumbnailShowsVideoBadgeOnlyForVideoPreviews() {
        val videoPreview = CivitaiPreview(
            url = "https://image.civitai.com/x/u/original=true/demo.mp4",
            isMature = false,
            mediaType = "video",
        )
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewThumbnail(
                    preview = videoPreview,
                    contentDescription = "Preview",
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("civitai_video_badge", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun stillThumbnailOmitsVideoBadge() {
        val imagePreview = CivitaiPreview(
            url = "https://image.civitai.com/x/u/width=450/pic.jpeg",
            isMature = false,
            mediaType = "image",
        )
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewThumbnail(
                    preview = imagePreview,
                    contentDescription = "Preview",
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("civitai_video_badge", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun previewViewerSwitchesBetweenVideoPlayerAndZoomableStillImage() {
        val mixedPreviews = listOf(
            CivitaiPreview(
                url = "https://image.civitai.com/x/u/demo.mp4",
                isMature = false,
                imageId = 10L,
                mediaType = "video",
            ),
            CivitaiPreview(
                url = "https://image.civitai.com/x/u/still.webp",
                isMature = false,
                imageId = 11L,
                mediaType = "image",
            ),
        )
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewDetailDialog(
                    target = PreviewDetailTarget(
                        preview = mixedPreviews[0],
                        modelId = 50L,
                        modelVersionId = 60L,
                        assetName = "Video Lora",
                        previews = mixedPreviews,
                        initialIndex = 0,
                    ),
                    onOpenCivitaiUrl = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_detail_video_player", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_detail_video_player", useUnmergedTree = true).assertHasNoClickAction()
        composeTestRule.onNodeWithTag("preview_zoom_controls", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_video_label", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("preview_zoom_in", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("preview_zoom_reset", useUnmergedTree = true).assertTextContains("150%")
        composeTestRule.onNodeWithTag("preview_detail_pager", useUnmergedTree = true).performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("preview_detail_page_counter", useUnmergedTree = true).assertTextContains("1 / 2")
        composeTestRule.onNodeWithTag("preview_detail_fullscreen_toggle", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_zoom_controls", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_detail_video_player", useUnmergedTree = true).assertHasNoClickAction()
        composeTestRule.onNodeWithTag("preview_zoom_reset", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("preview_detail_fullscreen_toggle", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        // Swipe/step to the still image page -> video player disposed, zoom controls shown
        composeTestRule.onNodeWithTag("preview_detail_next", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_detail_video_player", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("preview_zoom_controls", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_zoom_reset", useUnmergedTree = true).assertTextContains("100%")
        composeTestRule.onNodeWithTag("preview_zoom_in", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("preview_zoom_reset", useUnmergedTree = true).assertTextContains("150%")
    }

    @Test
    fun videoFailureKeepsDiagnosticRetryAndExternalFallbackWithoutComposeClickOverlay() {
        val drivers = mutableListOf<FakeVideoDriver>()
        var openedUrl: String? = null
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiVideoPreviewPlayer(
                    videoUrl = "https://image.civitai.com/x/u/original=true/demo.mp4?token=private",
                    assetName = "Video Lora",
                    civitaiImageUrl = "https://civitai.com/images/101",
                    onOpenCivitaiUrl = { openedUrl = it },
                    onControllerVisibilityChanged = {},
                    driverFactory = { callbacks ->
                        FakeVideoDriver(callbacks).also(drivers::add)
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_detail_video_player", useUnmergedTree = true).assertHasNoClickAction()

        composeTestRule.runOnIdle {
            drivers.single().callbacks.onError(2004, "ERROR_CODE_IO_BAD_HTTP_STATUS")
        }
        composeTestRule.onNodeWithTag("preview_video_error", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("ERROR_CODE_IO_BAD_HTTP_STATUS", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_video_open_civitai", useUnmergedTree = true)
            .performScrollTo().performClick()
        assertEquals("https://civitai.com/images/101", openedUrl)

        composeTestRule.onNodeWithTag("preview_video_retry", useUnmergedTree = true)
            .performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, drivers.size)
        assertEquals(drivers[0].preparedUrl, drivers[1].preparedUrl)
        assertEquals(1, drivers[0].releaseCalls)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-mdpi")
    fun widePreviewKnownPortraitDimensionsUsesExpandedStableViewport() {
        val preview = CivitaiPreview(
            url = "https://img/portrait.mp4",
            isMature = false,
            mediaType = "video",
            width = 768,
            height = 1024,
        )
        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewDetailDialog(
                    target = PreviewDetailTarget(
                        preview = preview,
                        modelId = 50L,
                        modelVersionId = 60L,
                        assetName = "Portrait video",
                        previews = listOf(preview),
                    ),
                    onOpenCivitaiUrl = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        val bounds = composeTestRule.onNodeWithTag("preview_detail_media_viewport", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        org.junit.Assert.assertTrue(
            "Wide preview was only ${bounds.bottom - bounds.top}; expected more than the old 240.dp cap",
            bounds.bottom - bounds.top > 240.dp,
        )
        composeTestRule.onNodeWithTag("preview_video_label", useUnmergedTree = true)
            .assertTextContains("768 × 1024")
        composeTestRule.onNodeWithTag("preview_zoom_in", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("preview_zoom_reset", useUnmergedTree = true).assertTextContains("150%")
    }

    private class FakeVideoDriver(
        val callbacks: CivitaiVideoPlaybackCallback,
    ) : CivitaiVideoPlaybackDriver {
        var preparedUrl: String? = null
        var releaseCalls = 0
        override val isPlaying: Boolean get() = false

        override fun prepare(videoUrl: String) {
            preparedUrl = videoUrl
        }

        override fun play() = Unit

        override fun pause() = Unit

        override fun release() {
            releaseCalls++
        }
    }
}
