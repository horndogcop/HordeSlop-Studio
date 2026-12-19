package net.hordeslop.studio.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.ImageUriReadabilityChecker
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-mdpi")
class ImageUriReadabilityAndGalleryFallbackTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleImage(
        id: String,
        prompt: String,
        fileUri: String,
        createdAtMillis: Long = 1_000L,
    ): SavedImage = SavedImage(
        id = id,
        requestId = "req_$id",
        generationId = "gen_$id",
        fileUri = fileUri,
        prompt = prompt,
        negativePrompt = "",
        model = "Juggernaut XL",
        seed = "42",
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
    fun findUnreadableImageIdsFlagsMissingBlankEmptyAndInaccessibleUris() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validFile = File.createTempFile("valid_img_", ".webp").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            deleteOnExit()
        }
        val emptyFile = File.createTempFile("empty_img_", ".webp").apply {
            writeBytes(byteArrayOf())
            deleteOnExit()
        }
        val missingFile = File(context.cacheDir, "does_not_exist_${System.nanoTime()}.webp")

        val images = listOf(
            sampleImage(id = "valid_file", prompt = "ok", fileUri = validFile.toURI().toString()),
            sampleImage(id = "https_img", prompt = "remote", fileUri = "https://example.com/image.webp"),
            sampleImage(id = "blank", prompt = "blank", fileUri = "   "),
            sampleImage(id = "empty", prompt = "empty", fileUri = emptyFile.toURI().toString()),
            sampleImage(id = "missing", prompt = "missing", fileUri = missingFile.toURI().toString()),
            sampleImage(id = "stale_content", prompt = "saf", fileUri = "content://com.example.missing/document/99"),
        )

        val unreadable = ImageUriReadabilityChecker.findUnreadableImageIds(
            images = images,
            contentResolver = context.contentResolver,
            ioDispatcher = Dispatchers.Default,
        )

        assertEquals(setOf("blank", "empty", "missing", "stale_content"), unreadable)
    }

    @Test
    fun viewerSkipsUnreadableImagesWhenPaging() {
        val validFirst = sampleImage(id = "valid_1", prompt = "first readable", fileUri = "https://example.com/1.webp", createdAtMillis = 3_000L)
        val missingMiddle = sampleImage(id = "missing_2", prompt = "missing middle", fileUri = "", createdAtMillis = 2_000L)
        val validLast = sampleImage(id = "valid_3", prompt = "last readable", fileUri = "https://example.com/3.webp", createdAtMillis = 1_000L)

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = listOf(validFirst, missingMiddle, validLast),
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
                    unreadableImageIds = setOf("missing_2"),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("first readable")

        composeTestRule.onNodeWithContentDescription("Next").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gallery_viewer_prompt_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("last readable")
    }

    @Test
    fun viewerShowsMissingPlaceholderWhenAllImagesAreUnreadable() {
        val missingOnly = sampleImage(id = "missing_only", prompt = "gone", fileUri = "")

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = listOf(missingOnly),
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
                    unreadableImageIds = setOf("missing_only"),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(GalleryMissingImageTags.VIEWER_EMPTY_PLACEHOLDER, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Image files unavailable").assertIsDisplayed()
        composeTestRule.onNodeWithText("NSFW images are hidden").assertDoesNotExist()
    }
}
