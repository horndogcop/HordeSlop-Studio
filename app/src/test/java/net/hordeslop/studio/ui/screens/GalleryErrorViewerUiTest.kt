package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.RequestWarning
import net.hordeslop.studio.ui.ComposeCleanupRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1000dp-h5000dp-mdpi")
class GalleryErrorViewerUiTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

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
        composeTestRule.onNodeWithText("Censored NSFW").assertExists()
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
}
