package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.SavedImageEntity
import net.hordeslop.studio.data.local.toDomain
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class GalleryNsfwOverrideUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private suspend fun awaitToastMessage(vm: MainViewModel, message: String) {
        withTimeout(10_000L) {
            while (vm.studio.value.toastMessage != message) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10L)
            }
        }
    }

    private fun sampleEntity(
        id: String,
        prompt: String = "test",
        createdAtMillis: Long = 1_000L,
        apiNsfw: Boolean = false,
        nsfwOverride: Boolean? = null,
        statusMetadataJson: String = "{}",
    ): SavedImageEntity = SavedImageEntity(
        id = id,
        requestId = "req-$id",
        generationId = "gen-$id",
        fileUri = "",
        prompt = prompt,
        negativePrompt = "",
        model = "Juggernaut XL",
        seed = "12345",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        destinationLabel = "App Storage/images",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = statusMetadataJson,
        createdAtMillis = createdAtMillis,
        apiNsfw = apiNsfw,
        nsfwOverride = nsfwOverride,
    )

    private fun sampleImage(
        id: String,
        prompt: String = "test",
        apiNsfw: Boolean = false,
        nsfwOverride: Boolean? = null,
    ): SavedImage = SavedImage(
        id = id,
        requestId = "req-$id",
        generationId = "gen-$id",
        fileUri = "file:///tmp/$id.webp",
        prompt = prompt,
        negativePrompt = "",
        model = "Juggernaut XL",
        seed = "12345",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        destinationLabel = "App Storage/images",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
        apiNsfw = apiNsfw,
        nsfwOverride = nsfwOverride,
    )

    @Test
    fun savedImageDaoUpdatesNsfwOverrideColumn() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        val imageId = "test-override-dao-1"
        try {
            dao.upsert(
                sampleEntity(
                    id = imageId,
                    apiNsfw = false,
                    nsfwOverride = null,
                ),
            )
            val initial = dao.findById(imageId)
            assertNull(initial?.nsfwOverride)

            dao.setNsfwOverride(imageId, true)
            val markedNsfw = dao.findById(imageId)
            assertEquals(true, markedNsfw?.nsfwOverride)
            assertTrue(markedNsfw!!.toDomain().effectiveIsNsfw)

            dao.setNsfwOverride(imageId, false)
            val markedSfw = dao.findById(imageId)
            assertEquals(false, markedSfw?.nsfwOverride)
            assertFalse(markedSfw!!.toDomain().effectiveIsNsfw)

            dao.setNsfwOverride(imageId, null)
            val cleared = dao.findById(imageId)
            assertNull(cleared?.nsfwOverride)
            assertFalse(cleared!!.toDomain().effectiveIsNsfw)
        } finally {
            dao.deleteById(imageId)
        }
    }

    @Test
    fun viewModelSetSavedImageNsfwOverrideUpdatesDbAndShowsToast() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val dao = app.container.database.savedImageDao()
        val vm = MainViewModel(app)
        val imageId = "test-vm-override-1"
        try {
            dao.upsert(sampleEntity(id = imageId, apiNsfw = true, nsfwOverride = null))

            vm.setSavedImageNsfwOverride(imageId, false)
            awaitToastMessage(vm, "Marked as SFW")
            assertEquals("Marked as SFW", vm.studio.value.toastMessage)
            assertEquals(false, dao.findById(imageId)?.nsfwOverride)

            vm.setSavedImageNsfwOverride(imageId, true)
            awaitToastMessage(vm, "Marked as NSFW")
            assertEquals("Marked as NSFW", vm.studio.value.toastMessage)
            assertEquals(true, dao.findById(imageId)?.nsfwOverride)
        } finally {
            dao.deleteById(imageId)
        }
    }

    @Test
    fun galleryViewerMoreMenuShowsNsfwOverrideAsSecondItemForSavedImage() {
        val nsfwImage = sampleImage(id = "img-nsfw", apiNsfw = true, nsfwOverride = null)
        var overrideCallbackImage: SavedImage? = null
        var overrideCallbackValue: Boolean? = null

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ImageResult(nsfwImage)),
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
                    onSetNsfwOverride = { img, newOverride ->
                        overrideCallbackImage = img
                        overrideCallbackValue = newOverride
                    },
                )
            }
        }

        // Open More menu
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        // Verify MORE_MENU is displayed
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_MENU, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_REQUEST_INFO, useUnmergedTree = true).assertIsDisplayed()

        // When effectively NSFW, second item is OPTION_NSFW_OVERRIDE with "Mark as SFW (override NSFW)"
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_NSFW_OVERRIDE, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Mark as SFW (override NSFW)", useUnmergedTree = true).assertIsDisplayed()

        // Click it
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_NSFW_OVERRIDE, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        assertEquals(nsfwImage.id, overrideCallbackImage?.id)
        assertEquals(false, overrideCallbackValue)
    }

    @Test
    fun galleryViewerMoreMenuShowsMarkAsNsfwWhenEffectivelySfw() {
        val sfwImage = sampleImage(id = "img-sfw", apiNsfw = false, nsfwOverride = null)
        var overrideCallbackImage: SavedImage? = null
        var overrideCallbackValue: Boolean? = null

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ImageResult(sfwImage)),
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
                    onSetNsfwOverride = { img, newOverride ->
                        overrideCallbackImage = img
                        overrideCallbackValue = newOverride
                    },
                )
            }
        }

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_NSFW_OVERRIDE, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Mark as NSFW", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_NSFW_OVERRIDE, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        assertEquals(sfwImage.id, overrideCallbackImage?.id)
        assertEquals(true, overrideCallbackValue)
    }

    @Test
    fun galleryViewerMoreMenuDoesNotShowNsfwOverrideForErrorJobs() {
        val errorJob = HordeJob(
            id = "job-1",
            requestId = "req-1",
            prompt = "forest",
            negativePrompt = "",
            models = listOf("model-1"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            seed = "123",
            errorMessage = "Censored NSFW",
            submittedPayloadJson = "{}",
            createdAtMillis = 1000L,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ErrorResult(errorJob)),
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

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_REQUEST_INFO, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_NSFW_OVERRIDE, useUnmergedTree = true).assertDoesNotExist()
    }
}
