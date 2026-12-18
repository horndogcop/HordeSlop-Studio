package net.hordeslop.studio.ui.screens

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.CollapsibleSectionsState
import net.hordeslop.studio.domain.GalleryFilterPreferences
import net.hordeslop.studio.domain.GalleryFilterState
import net.hordeslop.studio.domain.GalleryStatusCategory
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h5000dp-mdpi")
class StudioClearDoneErrorRetentionUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private lateinit var app: HordecraftApp

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        app.container.database.activeJobDao().deleteAll()
        app.container.database.savedImageDao().deleteAll()
        app.container.updateCollapsibleSections { CollapsibleSectionsState() }
        app.container.updateGalleryFilter {
            GalleryFilterPreferences(
                filterState = GalleryFilterState(
                    selectedCategories = setOf(
                        GalleryStatusCategory.ERRORS,
                        GalleryStatusCategory.COMPLETE_GENERATIONS,
                    ),
                ),
            )
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: suspend () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(20L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    private fun jobEntity(
        id: String,
        status: JobStatus,
        finished: Int = 0,
        errorMessage: String? = null,
        createdAtMillis: Long = 1_000L,
    ): ActiveJobEntity = ActiveJobEntity(
        id = id,
        requestId = id,
        prompt = "prompt-$id",
        negativePrompt = "",
        modelsJoined = "Juggernaut XL",
        status = status.name,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = finished,
        processing = 0,
        total = 1,
        seed = "42",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        submittedPayloadJson = """{"prompt":"prompt-$id","models":["Juggernaut XL"]}""",
        errorMessage = errorMessage,
        createdAtMillis = createdAtMillis,
    )

    @Test
    fun tappingClearDoneOnStudioClearsQueueCardsWhilePreservingErrorsInGallery() {
        val dao = app.container.database.activeJobDao()
        val completedId = "studio_done_422"
        val failedId = "studio_fail_422"
        val expiredId = "studio_expired_422"

        runBlocking {
            dao.upsertAll(
                listOf(
                    jobEntity(completedId, JobStatus.COMPLETED, finished = 1, createdAtMillis = 3_000L),
                    jobEntity(failedId, JobStatus.FAILED, errorMessage = "Censored NSFW", createdAtMillis = 2_000L),
                    jobEntity(expiredId, JobStatus.EXPIRED, errorMessage = "Expired from API", createdAtMillis = 1_000L),
                ),
            )
        }

        val vm = MainViewModel(app)
        var showStudio by mutableStateOf(true)

        try {
            composeTestRule.setContent {
                val studioState by vm.studio.collectAsStateWithLifecycle()
                val studioJobs by vm.studioJobs.collectAsStateWithLifecycle()
                val activeJobs by vm.activeJobs.collectAsStateWithLifecycle()
                val savedImages by vm.savedImages.collectAsStateWithLifecycle()
                val history by vm.history.collectAsStateWithLifecycle()
                HordecraftTheme {
                    if (showStudio) {
                        StudioScreen(
                            vm = vm,
                            studio = studioState,
                            settings = AppSettings(),
                            history = history,
                            jobs = studioJobs,
                        )
                    } else {
                        GalleryScreen(
                            vm = vm,
                            images = savedImages,
                            settings = AppSettings(),
                            toastMessage = null,
                            jobs = activeJobs,
                        )
                    }
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                shadowOf(Looper.getMainLooper()).idle()
                vm.studioJobs.value.size == 3 &&
                    composeTestRule
                        .onAllNodes(hasTestTag("studio_queue_card_$completedId"))
                        .fetchSemanticsNodes()
                        .isNotEmpty()
            }

            composeTestRule.onNodeWithTag("studio_queue_card_$completedId").assertIsDisplayed()
            composeTestRule.onNodeWithTag("studio_queue_card_$failedId").assertIsDisplayed()
            composeTestRule.onNodeWithTag("studio_queue_card_$expiredId").assertIsDisplayed()

            composeTestRule.onNodeWithTag("studio_clear_done_button")
                .performScrollTo()
                .performClick()

            runBlocking {
                awaitCondition {
                    vm.studioJobs.value.isEmpty() &&
                        vm.activeJobs.value.map { it.id } == listOf(failedId, expiredId)
                }
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("studio_queue_card_$completedId").assertDoesNotExist()
            composeTestRule.onNodeWithTag("studio_queue_card_$failedId").assertDoesNotExist()
            composeTestRule.onNodeWithTag("studio_queue_card_$expiredId").assertDoesNotExist()

            // Switch to Gallery screen and confirm both FAILED and EXPIRED cards remain visible under Errors
            showStudio = false
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("gallery_job_card_$failedId", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gallery_job_card_$expiredId", useUnmergedTree = true).assertIsDisplayed()

            // Open the failed error job modal and delete it from Gallery Errors -> removed from DB/Gallery
            composeTestRule.onNodeWithTag("gallery_job_card_$failedId", useUnmergedTree = true).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_PILL).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON).performClick()

            runBlocking {
                awaitCondition {
                    app.container.repository.activeJobsFlow.first().map { it.id } == listOf(expiredId) &&
                        vm.activeJobs.value.map { it.id } == listOf(expiredId)
                }
            }
            composeTestRule.waitForIdle()

            assertEquals(listOf(expiredId), vm.activeJobs.value.map { it.id })
        } finally {
            runBlocking {
                dao.deleteAll()
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }
}
