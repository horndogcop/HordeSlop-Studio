package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
@Config(sdk = [34], qualifiers = "w360dp-h1200dp-mdpi")
class WorkersPagedViewUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val sampleWorkers = listOf(
        HordeWorker(id = "w1", name = "Alpha", type = "image", online = true),
        HordeWorker(id = "w2", name = "Beta", type = "image", online = true),
    )

    @Test
    fun headerToggleSwitchesBetweenScrollAndPagedWithAccessibleTouchTargets() {
        var pagedMode by mutableStateOf(false)
        var pageNumber by mutableStateOf(1)
        var pageRangeStart by mutableStateOf(1)
        var hasPreviousPage by mutableStateOf(false)
        var hasMorePages by mutableStateOf(true)
        var nextClicks = 0
        var prevClicks = 0

        composeTestRule.setContent {
            HordecraftTheme {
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
                    totalCount = 120,
                    hasMorePages = hasMorePages,
                    pagedMode = pagedMode,
                    pageNumber = pageNumber,
                    pageRangeStart = pageRangeStart,
                    hasPreviousPage = hasPreviousPage,
                    onTogglePagedMode = { pagedMode = it },
                    onPreviousPage = { prevClicks++ },
                    onNextPage = { nextClicks++ },
                    showHeader = true,
                    fillListHeight = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Narrow 360dp header keeps title and >= 48dp controls visible
        composeTestRule.onNodeWithTag("workers_browser_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_paged_toggle")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assertTextEquals("Scroll")
        val refreshNode = composeTestRule.onNodeWithTag("workers_refresh_button")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        with(composeTestRule.density) {
            val refreshWidth = refreshNode.layoutInfo.width.toDp()
            val refreshHeight = refreshNode.layoutInfo.height.toDp()
            assertTrue("Expected refresh button layout width >= 48.dp (tolerance 0.5.dp), was $refreshWidth", refreshWidth >= 47.5.dp)
            assertTrue("Expected refresh button layout height >= 48.dp (tolerance 0.5.dp), was $refreshHeight", refreshHeight >= 47.5.dp)
        }

        // Scroll mode shows Load more workers and PR #489 count summary
        composeTestRule.onNodeWithTag("workers_list_count_summary").assertTextEquals("Showing 2/120")
        composeTestRule.onNodeWithTag("workers_load_more_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_pagination_bar").assertDoesNotExist()

        // Toggle to Paged mode -> page 1 disables Previous, enables Next
        composeTestRule.onNodeWithTag("workers_paged_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workers_paged_toggle").assertTextEquals("Paged")
        composeTestRule.onNodeWithTag("workers_load_more_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("workers_list_count_summary").assertTextEquals("Showing 1–2/120")
        composeTestRule.onNodeWithTag("workers_pagination_bar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Page 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("1–2/120").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_page_prev").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("workers_page_next").assertIsEnabled().performClick()
        assertEquals(1, nextClicks)

        // Simulate advancing to final page (Page 2, no next cursor)
        composeTestRule.runOnIdle {
            pageNumber = 2
            pageRangeStart = 51
            hasPreviousPage = true
            hasMorePages = false
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Page 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("51–52/120").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_page_next").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("workers_page_prev").assertIsEnabled().performClick()
        assertEquals(1, prevClicks)
    }
}
