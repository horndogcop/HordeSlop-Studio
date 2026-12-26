package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1024dp-h800dp-mdpi")
class WorkersResponsiveGridUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val sampleWorkers = listOf(
        HordeWorker(id = "g1", name = "Grid Alpha", type = "image", online = true, threads = 2, models = listOf("M1")),
        HordeWorker(id = "g2", name = "Grid Beta", type = "image", online = true, threads = 1, models = listOf("M2")),
        HordeWorker(id = "g3", name = "Grid Gamma", type = "image", online = false, threads = 1, models = listOf("M3")),
    )

    @Test
    fun computeWorkersGridColumns_scalesWithViewportWidth() {
        assertEquals(1, computeWorkersGridColumns(360.dp))
        assertEquals(1, computeWorkersGridColumns(599.dp))
        assertEquals(2, computeWorkersGridColumns(620.dp))
        assertEquals(3, computeWorkersGridColumns(940.dp))
        assertEquals(4, computeWorkersGridColumns(1280.dp))
    }

    @Test
    fun narrowViewport_usesSingleColumnLayout() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    WorkersBrowserContent(
                        workers = sampleWorkers,
                        teams = emptyList(),
                        loading = false,
                        selectedFilter = WorkerFilterChip.ALL,
                        selectedInspectionWorker = null,
                        toastMessage = null,
                        onDismissToast = {},
                        onSelectFilter = {},
                        onRefresh = {},
                        onOpenTeams = {},
                        onBulkMaintenance = {},
                        onToggleMaintenance = { _, _ -> },
                        onInspectWorker = {},
                        onRefreshWorkerDetail = {},
                        onUpdateWorker = { _, _, _, _, _, _, onDone -> onDone() },
                        onDeleteWorker = {},
                        onPostMessage = { _, _, _ -> },
                        onDeleteMessage = { _, _ -> },
                        onCopyText = { _, _ -> },
                        authMode = AuthMode.USER_KEY,
                        selectedScope = WorkerDirectoryScope.ALL_WORKERS,
                        selectedTypeFilter = WorkerTypeFilter.ALL,
                        showHeader = false,
                        fillListHeight = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workers_group_image_cols_1").assertIsDisplayed()
        val firstBounds = composeTestRule.onNodeWithTag("worker_card_g1").fetchSemanticsNode().boundsInRoot
        val secondBounds = composeTestRule.onNodeWithTag("worker_card_g2").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Single column cards should stack vertically: first=$firstBounds second=$secondBounds",
            secondBounds.top >= firstBounds.bottom,
        )
    }

    @Test
    fun wideViewport_rendersSideBySideMultiColumnGridWithoutCramping() {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.size(width = 960.dp, height = 700.dp)) {
                    WorkersBrowserContent(
                        workers = sampleWorkers,
                        teams = emptyList(),
                        loading = false,
                        selectedFilter = WorkerFilterChip.ALL,
                        selectedInspectionWorker = null,
                        toastMessage = null,
                        onDismissToast = {},
                        onSelectFilter = {},
                        onRefresh = {},
                        onOpenTeams = {},
                        onBulkMaintenance = {},
                        onToggleMaintenance = { _, _ -> },
                        onInspectWorker = {},
                        onRefreshWorkerDetail = {},
                        onUpdateWorker = { _, _, _, _, _, _, onDone -> onDone() },
                        onDeleteWorker = {},
                        onPostMessage = { _, _, _ -> },
                        onDeleteMessage = { _, _ -> },
                        onCopyText = { _, _ -> },
                        authMode = AuthMode.USER_KEY,
                        selectedScope = WorkerDirectoryScope.ALL_WORKERS,
                        selectedTypeFilter = WorkerTypeFilter.ALL,
                        showHeader = false,
                        fillListHeight = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workers_group_image_cols_3").assertIsDisplayed()
        val firstBounds = composeTestRule.onNodeWithTag("worker_card_g1").fetchSemanticsNode().boundsInRoot
        val secondBounds = composeTestRule.onNodeWithTag("worker_card_g2").fetchSemanticsNode().boundsInRoot
        val thirdBounds = composeTestRule.onNodeWithTag("worker_card_g3").fetchSemanticsNode().boundsInRoot
        assertEquals(firstBounds.top, secondBounds.top, 2f)
        assertEquals(firstBounds.top, thirdBounds.top, 2f)
        assertTrue("Second card must sit to the right of first card", secondBounds.left >= firstBounds.right)
        assertTrue("Third card must sit to the right of second card", thirdBounds.left >= secondBounds.right)
    }
}
