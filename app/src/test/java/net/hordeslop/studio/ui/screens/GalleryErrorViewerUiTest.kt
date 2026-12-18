package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.RequestWarning
import net.hordeslop.studio.domain.ShareParameterFormat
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
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class GalleryErrorViewerUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val noWorkerWarning = RequestWarning(
        code = "NoAvailableWorker",
        message = "Warning: No available workers can fulfill this request.",
    )

    @Test
    fun errorResultUsesNormalViewerWithoutImageAndSupportsSendToStudioAndBothResubmissions() {
        var selectedJob by mutableStateOf(
            HordeJob(
                id = "job-censored",
                requestId = "req-censored",
                prompt = "stormy ocean harbor",
                negativePrompt = "blurry",
                models = listOf("Juggernaut XL"),
                status = JobStatus.FAILED,
                waitTimeSeconds = 0,
                queuePosition = 0,
                finished = 0,
                processing = 0,
                total = 1,
                seed = "135792468",
                errorMessage = "Censored NSFW",
                warnings = listOf(noWorkerWarning),
                submittedPayloadJson = """{"prompt":"stormy ocean harbor"}""",
            ),
        )
        var sendToStudioCount = 0
        val resubmitChoices = mutableListOf<Boolean>()
        val deletedIds = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ErrorResult(selectedJob)),
                    initialIndex = 0,
                    isFullscreen = false,
                    fullscreenHudVisible = false,
                    onEnterFullscreen = {},
                    onExitFullscreen = {},
                    onToggleHudVisibility = {},
                    onToggleFavorite = {},
                    onReroll = {},
                    onResubmitError = { _, keepSameSeed -> resubmitChoices += keepSameSeed },
                    onUseSettings = {},
                    onUseErrorSettings = { sendToStudioCount++ },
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
                    onDeleteError = { job -> deletedIds += job.id },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Normal viewer renders error preview (no image) and omits stale NoAvailableWorker on censored failure
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.ERROR_PREVIEW_BOX, useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Generation Error").assertExists()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_TEXT, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Seed: 135792468").assertExists()
        composeTestRule.onNodeWithText("stormy ocean harbor").assertExists()
        composeTestRule.onNodeWithText("NoAvailableWorker", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("No available workers", substring = true).assertDoesNotExist()

        // Details dialog also omits stale NoAvailableWorker warning
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DETAILS_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        val detailsText = composeTestRule.onNodeWithTag("gallery_viewer_metadata_text", useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            .joinToString("\n") { it.text }
        assertTrue(detailsText.contains("Censored NSFW"))
        assertTrue(detailsText.contains("Seed: 135792468"))
        assertFalse(detailsText.contains("NoAvailableWorker"))
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        // Send to Studio via normal Use settings icon button
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.USE_SETTINGS_BUTTON, useUnmergedTree = true).assertExists().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, sendToStudioCount)

        // Resubmit via normal Reroll button menu: both new seed & same seed
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_BUTTON, useUnmergedTree = true).assertExists().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_MENU, useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_NEW_SEED, useUnmergedTree = true).assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_SAME_SEED, useUnmergedTree = true).assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(false, true), resubmitChoices)

        // Timed out job without seed keeps NoAvailableWorker visible and disables same-seed resubmit
        composeTestRule.runOnIdle {
            selectedJob = selectedJob.copy(
                id = "job-expired",
                status = JobStatus.EXPIRED,
                seed = "",
                errorMessage = "Request expired or was removed from API",
                warnings = listOf(noWorkerWarning),
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Request Expired").assertExists()
        composeTestRule.onNodeWithText("NoAvailableWorker", substring = true).assertExists()

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_NEW_SEED, useUnmergedTree = true).assertIsEnabled()
        composeTestRule.onNodeWithText("Same seed unavailable").assertExists()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_SAME_SEED, useUnmergedTree = true).assertIsNotEnabled()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_NEW_SEED, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(false, true, false), resubmitChoices)

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Delete failed result?").assertExists()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).assertExists().performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("job-expired"), deletedIds)
    }

    @Test
    fun censoredNsfwAndCsamEntriesExposeApplicableViewerActionsAndOmitFileOnlyActions() {
        val samplePayload = """
            {
              "prompt": "neon alleyway rain",
              "models": ["Juggernaut XL"],
              "params": {
                "steps": 24,
                "cfg_scale": 6.5,
                "width": 768,
                "height": 1024,
                "seed": "246801357"
              }
            }
        """.trimIndent()

        var selectedJob by mutableStateOf(
            HordeJob(
                id = "job-censored-actions",
                requestId = "req-censored-actions",
                prompt = "neon alleyway rain",
                negativePrompt = "blurry",
                models = listOf("Juggernaut XL"),
                status = JobStatus.FAILED,
                waitTimeSeconds = 0,
                queuePosition = 0,
                finished = 0,
                processing = 0,
                total = 1,
                seed = "246801357",
                errorMessage = "Censored NSFW",
                submittedPayloadJson = samplePayload,
            ),
        )

        var isFullscreen by mutableStateOf(false)
        var fullscreenHudVisible by mutableStateOf(false)
        val sameRequests = mutableListOf<String>()
        val copiedTexts = mutableListOf<Pair<String, String>>()
        val copiedCurls = mutableListOf<String>()
        val sharedParamJobIds = mutableListOf<String>()
        val studioJobIds = mutableListOf<String>()
        val deletedJobIds = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ErrorResult(selectedJob)),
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
                    onResubmitError = { _, _ -> },
                    onUseSettings = {},
                    onUseErrorSettings = { job -> studioJobIds += job.id },
                    onSameRequest = { reqId -> sameRequests += reqId },
                    onCopyImage = {},
                    onCopyText = { label, text -> copiedTexts += label to text },
                    onCopyCurl = { json -> copiedCurls += json },
                    onShare = {},
                    onOpenIn = {},
                    onShareErrorParameters = { job -> sharedParamJobIds += job.id },
                    onSetWallpaper = { _, _ -> },
                    onMoveToExternal = {},
                    onInspectMetadata = {},
                    onDelete = { _, _ -> },
                    onDeleteError = { job -> deletedJobIds += job.id },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        fun assertErrorEntryCapabilities(expectedJobId: String, expectedReqId: String) {
            // Applicable bottom pills are present
            composeTestRule.onNodeWithText("Same request").assertExists()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DETAILS_PILL, useUnmergedTree = true).assertExists()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON, useUnmergedTree = true).assertExists()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).assertExists()

            // File-only bottom pills & Favorite icon are omitted
            composeTestRule.onNodeWithText("Metadata").assertDoesNotExist()
            composeTestRule.onNodeWithText("Copy").assertDoesNotExist()
            composeTestRule.onNodeWithText("Save to external").assertDoesNotExist()
            composeTestRule.onNodeWithContentDescription("Favorite").assertDoesNotExist()

            // Top bar exposes Resubmit, Use settings, Fullscreen toggle, More actions
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RESUBMIT_BUTTON, useUnmergedTree = true).assertExists()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.USE_SETTINGS_BUTTON, useUnmergedTree = true).assertExists()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.FULLSCREEN_TOGGLE_BUTTON, useUnmergedTree = true).assertExists()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_BUTTON, useUnmergedTree = true).assertExists()
            composeTestRule.onNodeWithTag(GalleryNsfwTags.VIEWER_TOGGLE, useUnmergedTree = true).assertExists()

            // Share menu exposes parameter/payload actions and omits image/file actions
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.MENU, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_SHARE_PARAMETERS, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_COPY_REQUEST_JSON, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_COPY_CURL, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_SHARE_IMAGE, useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_COPY_IMAGE, useUnmergedTree = true).assertDoesNotExist()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_OPEN_IN_APP, useUnmergedTree = true).assertDoesNotExist()

            // Trigger Share generation parameters from Share menu
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_SHARE_PARAMETERS, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            assertEquals(expectedJobId, sharedParamJobIds.lastOrNull())

            // Trigger Copy request JSON & Copy as curl from Share menu
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_COPY_REQUEST_JSON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            assertEquals("request JSON" to samplePayload, copiedTexts.last())

            composeTestRule.onNodeWithTag(GalleryShareMenuTags.SHARE_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryShareMenuTags.OPTION_COPY_CURL, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            assertEquals(samplePayload, copiedCurls.last())

            // Overflow More menu exposes Request info, Server response, Share generation parameters, Copy JSON, curl; omits file-only items
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_MENU, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_REQUEST_INFO, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_SERVER_RESPONSE, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_SHARE_PARAMETERS, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_COPY_REQUEST_JSON, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_COPY_CURL, useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithText("Set as wallpaper").assertDoesNotExist()
            composeTestRule.onNodeWithText("Inspect embedded metadata").assertDoesNotExist()
            composeTestRule.onNodeWithText("Open in...").assertDoesNotExist()
            composeTestRule.onNodeWithText("Move to external storage").assertDoesNotExist()

            // Open Request info dialog -> Copy, curl, Save are available
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_REQUEST_INFO, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Request Info").assertIsDisplayed()
            composeTestRule.onNodeWithText("Copy").assertIsDisplayed()
            composeTestRule.onNodeWithText("curl").assertIsDisplayed()
            composeTestRule.onNodeWithText("Save").assertIsDisplayed()
            composeTestRule.onNodeWithText("Close").performClick()
            composeTestRule.waitForIdle()

            // Open Server response dialog -> Copy & Save are available
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.MORE_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.OPTION_SERVER_RESPONSE, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Server Response").assertIsDisplayed()
            composeTestRule.onNodeWithText("Copy").assertIsDisplayed()
            composeTestRule.onNodeWithText("Save").assertIsDisplayed()
            composeTestRule.onNodeWithText("Close").performClick()
            composeTestRule.waitForIdle()

            // Same request pill & Use settings button work
            composeTestRule.onNodeWithText("Same request").performClick()
            composeTestRule.waitForIdle()
            assertEquals(expectedReqId, sameRequests.last())

            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.USE_SETTINGS_BUTTON, useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            assertEquals(expectedJobId, studioJobIds.last())
        }

        // 1. Verify Censored NSFW entry
        assertErrorEntryCapabilities(
            expectedJobId = "job-censored-actions",
            expectedReqId = "req-censored-actions",
        )

        // Fullscreen toggle works on Censored NSFW entry and exits back to modal
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.FULLSCREEN_TOGGLE_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.ERROR_PREVIEW_BOX, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_close_button", useUnmergedTree = true).assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_viewer_fullscreen_container", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("gallery_viewer_modal_surface", useUnmergedTree = true).assertIsDisplayed()

        // 2. Switch to CSAM-blocked entry and verify the exact same applicable/excluded contract
        composeTestRule.runOnIdle {
            selectedJob = selectedJob.copy(
                id = "job-csam-actions",
                requestId = "req-csam-actions",
                errorMessage = "CSAM blocked",
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_TEXT, useUnmergedTree = true).assertIsDisplayed()

        assertErrorEntryCapabilities(
            expectedJobId = "job-csam-actions",
            expectedReqId = "req-csam-actions",
        )

        // Delete confirms cleanly for CSAM-blocked entry
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Delete failed result?").assertExists()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON, useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("job-csam-actions"), deletedJobIds)
    }

    @Test
    fun shareParametersFormatDialogEncodesUrlForCensoredAndCsamJobs() {
        val csamJob = HordeJob(
            id = "job-csam-share",
            requestId = "req-csam-share",
            prompt = "sunset over ancient ruins",
            negativePrompt = "lowres",
            models = listOf("Juggernaut XL"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            seed = "99887766",
            errorMessage = "CSAM blocked",
            submittedPayloadJson = """{"prompt":"sunset over ancient ruins ### lowres","models":["Juggernaut XL"],"params":{"steps":26,"cfg_scale":7.0,"seed":"99887766"}}""",
        )
        val emitted = mutableListOf<Pair<String, ShareParameterFormat>>()

        composeTestRule.setContent {
            HordecraftTheme {
                ShareParametersFormatDialog(
                    job = csamJob,
                    onShareUrl = { url, format -> emitted += url to format },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ShareParametersDialogTags.DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ShareParametersDialogTags.SHARE_BUTTON).assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, emitted.size)
        assertEquals(ShareParameterFormat.HORNDOGCOP_GITHUB_IO, emitted[0].second)
        assertTrue(emitted[0].first.startsWith("https://horndogcop.github.io/HordeSlop-Studio/inspector/?"))
    }

    @Test
    fun censoredAndCsamPreviewShowsExplanationAndRecoveryActions() {
        val samplePonyJob = HordeJob(
            id = "job-pony-censored",
            requestId = "req-pony-censored",
            prompt = "pony character in magical forest",
            negativePrompt = "ugly",
            models = listOf("Pony Diffusion XL"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            seed = "445566",
            errorMessage = "Censored NSFW",
            submittedPayloadJson = """
                {
                  "prompt": "pony character in magical forest ### ugly",
                  "models": ["Pony Diffusion XL"],
                  "nsfw": false,
                  "censor_nsfw": true,
                  "params": {
                    "seed": "445566",
                    "clip_skip": 1
                  }
                }
            """.trimIndent(),
        )

        var selectedJob by mutableStateOf(samplePonyJob)
        val rerollToggledNsfwChoices = mutableListOf<Boolean>()
        var sendToStudioToggledCount = 0
        var rerunClipSkip2Count = 0

        composeTestRule.setContent {
            HordecraftTheme {
                GalleryViewerModal(
                    items = listOf(GalleryViewerItem.ErrorResult(selectedJob)),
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
                    onRerollToggledNsfw = { _, keepSameSeed -> rerollToggledNsfwChoices += keepSameSeed },
                    onUseErrorSettingsToggledNsfw = { sendToStudioToggledCount++ },
                    onRerunClipSkip2 = { rerunClipSkip2Count++ },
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

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_CARD, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_TEXT, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains(
                "censored by the AI Horde worker because NSFW content was detected",
                substring = true,
            )

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_SAME_SEED, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(true), rerollToggledNsfwChoices)

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_NEW_SEED, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(true, false), rerollToggledNsfwChoices)

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.SEND_TO_STUDIO_TOGGLED_NSFW, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, sendToStudioToggledCount)

        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RERUN_CLIP_SKIP_2_BUTTON, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, rerunClipSkip2Count)

        composeTestRule.runOnIdle {
            selectedJob = samplePonyJob.copy(
                id = "job-no-seed",
                seed = "",
                submittedPayloadJson = """{"prompt":"pony character","models":["Pony Diffusion XL"],"params":{"clip_skip":1}}""",
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_SAME_SEED, useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsNotEnabled()

        composeTestRule.runOnIdle {
            selectedJob = samplePonyJob.copy(
                id = "job-csam",
                errorMessage = "CSAM blocked",
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_CARD, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_TEXT, useUnmergedTree = true)
            .assertTextContains(
                "blocked by the safety checker for a suspected CSAM filter match",
                substring = true,
            )

        composeTestRule.runOnIdle {
            selectedJob = samplePonyJob.copy(
                id = "job-sdxl",
                models = listOf("Juggernaut XL"),
                submittedPayloadJson = """{"prompt":"landscape","models":["Juggernaut XL"],"params":{"clip_skip":1}}""",
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RERUN_CLIP_SKIP_2_BUTTON, useUnmergedTree = true)
            .assertDoesNotExist()

        composeTestRule.runOnIdle {
            selectedJob = samplePonyJob.copy(
                id = "job-general-error",
                errorMessage = "Worker out of memory",
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_CARD, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_SAME_SEED, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_NEW_SEED, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.SEND_TO_STUDIO_TOGGLED_NSFW, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(GalleryErrorViewerTags.RERUN_CLIP_SKIP_2_BUTTON, useUnmergedTree = true)
            .assertDoesNotExist()
    }
}
