package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class WorkersScreenInsetsTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val sampleWorkers = (1..12).map { idx ->
        HordeWorker(
            id = "worker-inset-$idx",
            name = "Worker-$idx",
            type = "image",
            online = true,
            performance = "${idx}.5 MPS/s",
            threads = 1,
        )
    }

    @Test
    fun bottomNavModeKeepsPaginationBarAboveBottomNavigationBar() {
        assertFullscreenWorkersClearNavigation(
            navLayout = NavLayoutMode.BOTTOM,
            pagedMode = true,
            statusBarHeightDp = 24f,
            navBarHeightDp = 48f,
            expectBottomBar = true,
        )
    }

    @Test
    fun menuDrawerModeKeepsPaginationBarAboveThreeButtonNavigationBar() {
        assertFullscreenWorkersClearNavigation(
            navLayout = NavLayoutMode.MENU,
            pagedMode = true,
            statusBarHeightDp = 24f,
            navBarHeightDp = 48f,
            expectBottomBar = false,
        )
    }

    @Test
    fun menuDrawerModeKeepsLoadMoreButtonAboveGestureNavigationBar() {
        assertFullscreenWorkersClearNavigation(
            navLayout = NavLayoutMode.MENU,
            pagedMode = false,
            statusBarHeightDp = 24f,
            navBarHeightDp = 24f,
            expectBottomBar = false,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1024dp-h600dp-mdpi")
    fun adaptiveWideModeKeepsPaginationBarAboveSystemNavigationBar() {
        assertFullscreenWorkersClearNavigation(
            navLayout = NavLayoutMode.ADAPTIVE,
            pagedMode = true,
            statusBarHeightDp = 24f,
            navBarHeightDp = 48f,
            expectBottomBar = false,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
    fun adaptiveNarrowModeKeepsLoadMoreButtonAboveBottomNavigationBar() {
        assertFullscreenWorkersClearNavigation(
            navLayout = NavLayoutMode.ADAPTIVE,
            pagedMode = false,
            statusBarHeightDp = 24f,
            navBarHeightDp = 48f,
            expectBottomBar = true,
        )
    }

    private fun assertFullscreenWorkersClearNavigation(
        navLayout: NavLayoutMode,
        pagedMode: Boolean,
        statusBarHeightDp: Float,
        navBarHeightDp: Float,
        expectBottomBar: Boolean,
    ) {
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("workers_insets_test_root")) {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.WORKERS,
                    settings = AppSettings(
                        onboardingCompleted = true,
                        useSeparateActivities = false,
                        navLayout = navLayout,
                    ),
                    userStats = UserStatsSummary(authMode = AuthMode.USER_KEY),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    systemBarInsetsOverride = WindowInsets(
                        top = statusBarHeightDp.dp,
                        bottom = navBarHeightDp.dp,
                    ),
                ) {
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
                        hasMorePages = true,
                        pagedMode = pagedMode,
                        pageNumber = 1,
                        pageRangeStart = 1,
                        hasPreviousPage = false,
                        showHeader = true,
                        fillListHeight = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .testTag("workers_fullscreen_browser"),
                    )
                }
                }
            }
        }

        composeTestRule.waitForIdle()
        val navBarPx = with(composeTestRule.density) { navBarHeightDp.dp.toPx() }
        val contentBounds = composeTestRule
            .onNodeWithTag("horde_scaffold_content")
            .fetchSemanticsNode()
            .boundsInRoot
        val scrollBounds = composeTestRule
            .onNodeWithTag("workers_list_scroll_column")
            .fetchSemanticsNode()
            .boundsInRoot

        val bottomLimit = if (expectBottomBar) {
            val bottomBarNode = composeTestRule.onNodeWithTag("horde_bottom_navigation_bar")
            bottomBarNode.assertIsDisplayed()
            bottomBarNode.fetchSemanticsNode().boundsInRoot.top
        } else {
            composeTestRule.onNodeWithTag("horde_bottom_navigation_bar").assertDoesNotExist()
            val rootBounds = composeTestRule
                .onNodeWithTag("workers_insets_test_root")
                .fetchSemanticsNode()
                .boundsInRoot
            val maxSystemY = rootBounds.bottom - navBarPx
            maxSystemY
        }

        assertTrue(
            "Scaffold content extended past navigation limit: content=$contentBounds limit=$bottomLimit",
            contentBounds.bottom <= bottomLimit + 1f,
        )
        assertTrue(
            "Workers scroll viewport extended past navigation limit: scroll=$scrollBounds limit=$bottomLimit",
            scrollBounds.bottom <= bottomLimit + 1f,
        )

        val footerTag = if (pagedMode) "workers_pagination_bar" else "workers_load_more_button"
        val footerNode = composeTestRule.onNodeWithTag(footerTag).performScrollTo()
        footerNode.assertIsDisplayed()
        if (!pagedMode) {
            footerNode.assertHeightIsAtLeast(48.dp)
        }
        val footerBounds = footerNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "$footerTag overlapped navigation area: footer=$footerBounds limit=$bottomLimit",
            footerBounds.bottom <= bottomLimit + 1f,
        )
    }
}
