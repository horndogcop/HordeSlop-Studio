package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class StudioQueueActionsTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun previousJobRowShowsRetryAndLoadSettingsWithAccessibleTouchTargets() {
        var retried = 0
        var loaded = 0
        var viewed = 0
        var cleared = 0
        val completedJob = HordeJob(
            id = "done-1",
            requestId = "req-done-1",
            prompt = "A dramatic lighthouse at dusk",
            negativePrompt = "blurry",
            models = listOf("Juggernaut XL"),
            status = JobStatus.COMPLETED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 1,
            processing = 0,
            total = 1,
            submittedPayloadJson = """{"prompt":"A dramatic lighthouse at dusk","models":["Juggernaut XL"]}""",
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Column(modifier = Modifier.padding(12.dp)) {
                    StudioQueueJobCard(
                        job = completedJob,
                        onViewInGallery = { viewed++ },
                        onCancel = {},
                        onClear = { cleared++ },
                        onRetry = { retried++ },
                        onLoadSettings = { loaded++ },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("studio_queue_view_done-1").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("studio_queue_retry_done-1")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("studio_queue_load_settings_done-1")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("studio_queue_clear_done-1")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, viewed)
        assertEquals(1, retried)
        assertEquals(1, loaded)
        assertEquals(1, cleared)
    }

    @Test
    fun activeJobRowHidesRetryAndLoadSettingsAndShowsCancel() {
        val activeJob = HordeJob(
            id = "run-1",
            requestId = "req-run-1",
            prompt = "Active landscape",
            negativePrompt = "",
            models = listOf("AlbedoBase XL"),
            status = JobStatus.PROCESSING,
            waitTimeSeconds = 12,
            queuePosition = 1,
            finished = 0,
            processing = 1,
            total = 1,
            submittedPayloadJson = """{"prompt":"Active landscape"}""",
        )

        composeTestRule.setContent {
            HordecraftTheme {
                StudioQueueJobCard(
                    job = activeJob,
                    onViewInGallery = {},
                    onCancel = {},
                    onClear = {},
                    onRetry = {},
                    onLoadSettings = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("studio_queue_cancel_run-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_queue_retry_run-1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("studio_queue_load_settings_run-1").assertDoesNotExist()
    }

    @Test
    fun incompleteJobRowWithoutPayloadOrPromptDisablesRetryAndLoadSettings() {
        val emptyJob = HordeJob(
            id = "empty-1",
            requestId = "req-empty-1",
            prompt = "",
            negativePrompt = "",
            models = listOf("Unknown"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = "{}",
        )

        composeTestRule.setContent {
            HordecraftTheme {
                StudioQueueJobCard(
                    job = emptyJob,
                    onViewInGallery = {},
                    onCancel = {},
                    onClear = {},
                    onRetry = {},
                    onLoadSettings = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("studio_queue_retry_empty-1")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeTestRule.onNodeWithTag("studio_queue_load_settings_empty-1")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }
}
