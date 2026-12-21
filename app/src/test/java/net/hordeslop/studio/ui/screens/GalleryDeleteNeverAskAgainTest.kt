package net.hordeslop.studio.ui.screens

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.SettingsDataStore
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.testing.createCleanComposeRule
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
@Config(sdk = [34], qualifiers = "w412dp-h900dp-mdpi")
class GalleryDeleteNeverAskAgainTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private fun sampleImage(id: String = "img_1"): SavedImage = SavedImage(
        id = id,
        requestId = "req_$id",
        generationId = "gen_$id",
        fileUri = "",
        prompt = "sample prompt",
        negativePrompt = "blurry",
        model = "Juggernaut XL",
        seed = "42",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "karras",
        width = 512,
        height = 512,
        destinationLabel = "Downloads/HordeSlop Studio",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = "{}",
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
    )

    @Test
    fun preferenceEnumMapsKeysChoicesAndFlags() {
        assertEquals(GalleryDeleteImagePreference.ASK, GalleryDeleteImagePreference.fromKey(null))
        assertEquals(GalleryDeleteImagePreference.ASK, GalleryDeleteImagePreference.fromKey("unknown_future_key"))
        assertEquals(
            GalleryDeleteImagePreference.REMOVE_ONLY,
            GalleryDeleteImagePreference.fromKey(GalleryDeleteImagePreference.REMOVE_ONLY.storageKey),
        )
        assertEquals(
            GalleryDeleteImagePreference.DELETE_FILE,
            GalleryDeleteImagePreference.fromKey(GalleryDeleteImagePreference.DELETE_FILE.storageKey),
        )

        assertEquals(GalleryDeleteImagePreference.DELETE_FILE, GalleryDeleteImagePreference.fromChoice(true))
        assertEquals(GalleryDeleteImagePreference.REMOVE_ONLY, GalleryDeleteImagePreference.fromChoice(false))

        assertFalse(GalleryDeleteImagePreference.ASK.skipsConfirmation)
        assertTrue(GalleryDeleteImagePreference.ASK.defaultDeleteFile)
        assertTrue(GalleryDeleteImagePreference.REMOVE_ONLY.skipsConfirmation)
        assertFalse(GalleryDeleteImagePreference.REMOVE_ONLY.defaultDeleteFile)
        assertTrue(GalleryDeleteImagePreference.DELETE_FILE.skipsConfirmation)
        assertTrue(GalleryDeleteImagePreference.DELETE_FILE.defaultDeleteFile)
    }

    @Test
    fun settingsDataStorePersistsAndBackupRoundTripsPreference() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.setGalleryDeleteImagePreference(GalleryDeleteImagePreference.ASK)
        assertEquals(GalleryDeleteImagePreference.ASK, store.settings.first().galleryDeleteImagePreference)

        store.setGalleryDeleteImagePreference(GalleryDeleteImagePreference.REMOVE_ONLY)
        assertEquals(GalleryDeleteImagePreference.REMOVE_ONLY, store.settings.first().galleryDeleteImagePreference)

        store.applyPortableSettings(AppSettings(galleryDeleteImagePreference = GalleryDeleteImagePreference.DELETE_FILE))
        assertEquals(GalleryDeleteImagePreference.DELETE_FILE, store.settings.first().galleryDeleteImagePreference)

        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = AppSettings(galleryDeleteImagePreference = GalleryDeleteImagePreference.REMOVE_ONLY),
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, AppSettings())
        assertEquals(GalleryDeleteImagePreference.REMOVE_ONLY, merged.galleryDeleteImagePreference)

        val legacyJson = """{"app":"hordeslop-studio","formatVersion":2,"appSettings":{}}"""
        val legacyDecoded = DatabaseBackupCodec.decodeJson(legacyJson)
        val legacyMerged = DatabaseBackupCodec.mergeSettings(
            legacyDecoded.appSettings!!,
            AppSettings(galleryDeleteImagePreference = GalleryDeleteImagePreference.DELETE_FILE),
        )
        assertEquals(GalleryDeleteImagePreference.ASK, legacyMerged.galleryDeleteImagePreference)
    }

    @Test
    fun confirmWithNeverAskPersistsChoiceAndCancelDoesNotPersist() {
        val img = sampleImage()
        var persistedPref by mutableStateOf(GalleryDeleteImagePreference.ASK)
        val persistedCalls = mutableListOf<GalleryDeleteImagePreference>()
        val deletedCalls = mutableListOf<Pair<String, Boolean>>()

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = listOf(img),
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
                    onDelete = { target, deleteFile -> deletedCalls += target.id to deleteFile },
                    onDismiss = {},
                    deleteImagePreference = persistedPref,
                    onSetDeleteImagePreference = { pref ->
                        persistedCalls += pref
                        persistedPref = pref
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open dialog, verify touch targets, check "Never ask again", then Cancel -> no persistence, no delete
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_ALSO_FILE_CHECKBOX)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_NEVER_ASK_CHECKBOX)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()
        assertTrue(persistedCalls.isEmpty())
        assertTrue(deletedCalls.isEmpty())

        // Re-open dialog, uncheck "Also delete file", check "Never ask again", and Confirm
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_ALSO_FILE_CHECKBOX).performClick()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_NEVER_ASK_CHECKBOX).performClick()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(GalleryDeleteImagePreference.REMOVE_ONLY), persistedCalls)
        assertEquals(listOf("img_1" to false), deletedCalls)

        // Subsequent tap skips confirmation dialog and deletes with persisted deleteFile = false
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON).assertDoesNotExist()
        assertEquals(listOf("img_1" to false, "img_1" to false), deletedCalls)
    }

    @Test
    fun confirmWithNeverAskAndDeleteFileCheckedPersistsDeleteFilePreference() {
        val img = sampleImage("img_2")
        val persistedCalls = mutableListOf<GalleryDeleteImagePreference>()
        val deletedCalls = mutableListOf<Pair<String, Boolean>>()
        var persistedPref by mutableStateOf(GalleryDeleteImagePreference.ASK)

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    images = listOf(img),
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
                    onDelete = { target, deleteFile -> deletedCalls += target.id to deleteFile },
                    onDismiss = {},
                    deleteImagePreference = persistedPref,
                    onSetDeleteImagePreference = { pref ->
                        persistedCalls += pref
                        persistedPref = pref
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_NEVER_ASK_CHECKBOX).performClick()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(GalleryDeleteImagePreference.DELETE_FILE), persistedCalls)
        assertEquals(listOf("img_2" to true), deletedCalls)

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON).assertDoesNotExist()
        assertEquals(listOf("img_2" to true, "img_2" to true), deletedCalls)
    }

    private fun sampleErrorJob(id: String = "job_err_1"): HordeJob = HordeJob(
        id = id,
        requestId = "req_$id",
        prompt = "sample error prompt",
        negativePrompt = "blurry",
        models = listOf("Juggernaut XL"),
        status = JobStatus.FAILED,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        seed = "42",
        errorMessage = "Generation failed",
        submittedPayloadJson = """{"prompt":"sample error prompt"}""",
    )

    @Test
    fun settingsDataStorePersistsAndBackupRoundTripsConfirmDeleteError() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.setConfirmDeleteGalleryError(true)
        assertTrue(store.settings.first().confirmDeleteGalleryError)

        store.setConfirmDeleteGalleryError(false)
        store.setGalleryDeleteImagePreference(GalleryDeleteImagePreference.ASK)
        val afterDisable = store.settings.first()
        assertFalse(afterDisable.confirmDeleteGalleryError)
        assertEquals(GalleryDeleteImagePreference.ASK, afterDisable.galleryDeleteImagePreference)

        store.applyPortableSettings(
            AppSettings(
                galleryDeleteImagePreference = GalleryDeleteImagePreference.REMOVE_ONLY,
                confirmDeleteGalleryError = true,
            ),
        )
        val afterApply = store.settings.first()
        assertTrue(afterApply.confirmDeleteGalleryError)
        assertEquals(GalleryDeleteImagePreference.REMOVE_ONLY, afterApply.galleryDeleteImagePreference)

        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = AppSettings(confirmDeleteGalleryError = false),
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        val merged = DatabaseBackupCodec.mergeSettings(decoded.appSettings!!, AppSettings(confirmDeleteGalleryError = true))
        assertFalse(merged.confirmDeleteGalleryError)

        val legacyJson = """{"app":"hordeslop-studio","formatVersion":2,"appSettings":{}}"""
        val legacyDecoded = DatabaseBackupCodec.decodeJson(legacyJson)
        val legacyMerged = DatabaseBackupCodec.mergeSettings(
            legacyDecoded.appSettings!!,
            AppSettings(confirmDeleteGalleryError = false),
        )
        assertTrue(legacyMerged.confirmDeleteGalleryError)
    }

    @Test
    fun errorDeleteConfirmWithNeverAskPersistsAndCancelDoesNotPersist() {
        val job = sampleErrorJob()
        var confirmDeleteError by mutableStateOf(true)
        val persistedCalls = mutableListOf<Boolean>()
        val deletedIds = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ErrorResult(job)),
                    initialIndex = 0,
                    isFullscreen = false,
                    fullscreenHudVisible = false,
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
                    onDeleteError = { target -> deletedIds += target.id },
                    onDismiss = {},
                    deleteImagePreference = GalleryDeleteImagePreference.REMOVE_ONLY,
                    confirmDeleteError = confirmDeleteError,
                    onSetConfirmDeleteError = { enabled ->
                        persistedCalls += enabled
                        confirmDeleteError = enabled
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Image delete suppression must not suppress error delete confirmation
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_ERROR_NEVER_ASK_CHECKBOX)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()
        assertTrue(persistedCalls.isEmpty())
        assertTrue(deletedIds.isEmpty())

        // Re-open, check "Never ask again", and confirm -> persists false and deletes
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_ERROR_NEVER_ASK_CHECKBOX).performClick()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(false), persistedCalls)
        assertEquals(listOf("job_err_1"), deletedIds)

        // Subsequent tap skips confirmation dialog and deletes immediately
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON).assertDoesNotExist()
        assertEquals(listOf("job_err_1", "job_err_1"), deletedIds)
    }
}
