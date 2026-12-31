package net.hordeslop.studio.ui.screens

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.CivitaiImageMetadata
import net.hordeslop.studio.domain.CivitaiMetadataFetchResult
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
class CivitaiPreviewViewerTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val previews = listOf(
        CivitaiPreview(
            url = "https://example.com/p1.webp",
            isMature = false,
            width = 512,
            height = 768,
            imageId = 1L,
            metadata = CivitaiImageMetadata(prompt = "first forest scene"),
        ),
        CivitaiPreview(
            url = "https://example.com/p2.webp",
            isMature = false,
            width = 768,
            height = 512,
            imageId = 2L,
        ),
        CivitaiPreview(
            url = "https://example.com/p3.webp",
            isMature = false,
            width = 1024,
            height = 1024,
            imageId = 3L,
            metadata = CivitaiImageMetadata(prompt = "third neon skyline"),
        ),
    )

    @Test
    fun previewDetailOpensAtInitialIndexOmitsDescriptionsAndNavigatesWithLazyMetadata() {
        val fetchedUrls = mutableListOf<String>()
        val target = PreviewDetailTarget(
            preview = previews[1],
            modelId = 100L,
            modelVersionId = 200L,
            assetName = "Scenic Lora",
            versionLabel = "v2.0",
            modelDescription = "SHOULD_NOT_APPEAR_MODEL_DESC",
            versionDescription = "SHOULD_NOT_APPEAR_VERSION_DESC",
            previews = previews,
            initialIndex = 1,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewDetailDialog(
                    target = target,
                    onResolveMetadataResult = { preview, _ ->
                        fetchedUrls += preview.url
                        CivitaiMetadataFetchResult.Found(
                            preview.copy(metadata = CivitaiImageMetadata(prompt = "second desert canyon")),
                        )
                    },
                    onOpenCivitaiUrl = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(2, target.safeInitialIndex + 1)
        composeTestRule.onNodeWithTag("preview_detail_page_counter", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("2 / 3")
        composeTestRule.onNodeWithText("second desert canyon").performScrollTo().assertIsDisplayed()
        assertEquals(listOf("https://example.com/p2.webp"), fetchedUrls)

        // Parent LoRA/Embedding descriptions must be omitted from the preview viewer
        composeTestRule.onNodeWithText("Version Description").assertDoesNotExist()
        composeTestRule.onNodeWithText("About Scenic Lora").assertDoesNotExist()
        composeTestRule.onNodeWithText("SHOULD_NOT_APPEAR_MODEL_DESC").assertDoesNotExist()
        composeTestRule.onNodeWithText("SHOULD_NOT_APPEAR_VERSION_DESC").assertDoesNotExist()

        // Navigate forward to preview 3 and back to preview 2 (should reuse cached metadata)
        composeTestRule.onNodeWithTag("preview_detail_next", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_detail_page_counter", useUnmergedTree = true)
            .assertTextContains("3 / 3")
        composeTestRule.onNodeWithText("third neon skyline").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("preview_detail_prev", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_detail_page_counter", useUnmergedTree = true)
            .assertTextContains("2 / 3")
        assertEquals(listOf("https://example.com/p2.webp"), fetchedUrls)
    }

    @Test
    fun fullscreenToggleEntersFullscreenAndClosingReturnsToWindowedModal() {
        var dismissedCount = 0
        val target = PreviewDetailTarget(
            preview = previews[0],
            modelId = 100L,
            modelVersionId = 200L,
            assetName = "Scenic Lora",
            previews = previews,
            initialIndex = 0,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                CivitaiPreviewDetailDialog(
                    target = target,
                    onOpenCivitaiUrl = {},
                    onDismiss = { dismissedCount += 1 },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_detail_content_column", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_detail_fullscreen_toggle", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("preview_detail_fullscreen_container", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("preview_detail_close_button", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        // Closing from fullscreen returns to windowed modal instead of dismissing
        assertEquals(0, dismissedCount)
        composeTestRule.onNodeWithTag("preview_detail_content_column", useUnmergedTree = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("preview_detail_close_button", useUnmergedTree = true)
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, dismissedCount)
    }

    @Test
    fun previewDetailTargetSafeInitialIndexClampsAndMatchesByPreview() {
        val mismatched = PreviewDetailTarget(
            preview = previews[2],
            modelId = 1L,
            modelVersionId = 2L,
            assetName = "Asset",
            previews = previews,
            initialIndex = 99,
        )
        assertEquals(2, mismatched.safeInitialIndex)

        val emptyList = PreviewDetailTarget(
            preview = previews[0],
            modelId = 1L,
            modelVersionId = 2L,
            assetName = "Asset",
            previews = emptyList(),
            initialIndex = 5,
        )
        assertEquals(listOf(previews[0]), emptyList.effectivePreviews)
        assertEquals(0, emptyList.safeInitialIndex)
    }
}
