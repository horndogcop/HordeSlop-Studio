package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.NavLayoutMode
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerMessageItem
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.components.HordeModeScaffold
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class WorkerMessagesLayoutTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun workerMessagesAndComposerStayWithinPhoneScreenBoundsInsideScaffold() {
        val posted = mutableListOf<Pair<String, Int?>>()
        val deleted = mutableListOf<String>()
        val worker = HordeWorker(
            id = "worker-layout-1",
            name = "Phone-Test-Worker",
            type = "image",
            online = true,
            performance = "10.0 MPS/s",
            messages = listOf(
                WorkerMessageItem(
                    id = "msg-1",
                    workerId = "worker-layout-1",
                    message = "Please upgrade your bridge client and check https://github.com/Haidra-Org/horde-worker-reGen/releases/tag/v10.1.2-super-long-unbroken-segment-for-wrapping",
                    origin = "AI Horde Moderators",
                    expiryHours = 12,
                    expiry = "Mon, 07 Dec 2026 00:00:00 -0000",
                ),
                WorkerMessageItem(
                    id = "",
                    workerId = "worker-layout-1",
                    message = "Second message without delete id and with verylongunbrokentoken0123456789012345678901234567890123456789",
                    origin = "moderator#999999",
                    expiryHours = 24,
                    expiry = "Tue, 08 Dec 2026 12:00:00 -0000",
                ),
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("worker_messages_test_root")) {
                    HordeModeScaffold(
                        currentDestination = ActivityDestination.WORKERS,
                        settings = AppSettings(
                            onboardingCompleted = true,
                            useSeparateActivities = false,
                            navLayout = NavLayoutMode.MENU,
                        ),
                        userStats = UserStatsSummary(authMode = AuthMode.USER_KEY),
                        activeJobs = emptyList(),
                        queuePaused = false,
                        onDismissOnboarding = {},
                        systemBarInsetsOverride = WindowInsets(top = 24.dp, bottom = 48.dp),
                    ) {
                        WorkerInspectionSubView(
                            worker = worker,
                            toastMessage = null,
                            onDismissToast = {},
                            onBack = {},
                            onRefresh = {},
                            onEdit = {},
                            onToggleMaintenance = {},
                            onDelete = {},
                            onPostMessage = { text, hrs -> posted += text to hrs },
                            onDeleteMessage = { id -> deleted += id },
                            onCopyText = { _, _ -> },
                            fillHeight = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        // Worker Inspection must live directly inside HordeModeScaffold, not in a standalone Dialog.
        assertNull("WorkerInspectionSubView must not create a separate Dialog window", ShadowDialog.getLatestDialog())

        val navBarPx = with(composeTestRule.density) { 48.dp.toPx() }
        val rootBounds = composeTestRule.onNodeWithTag("worker_messages_test_root").fetchSemanticsNode().boundsInRoot
        val subviewBounds = composeTestRule.onNodeWithTag("worker_inspection_subview").fetchSemanticsNode().boundsInRoot
        val scrollBounds = composeTestRule.onNodeWithTag("worker_inspection_scroll_column").fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Scroll viewport extended behind phone 3-button navbar: scroll=$scrollBounds root=$rootBounds navBarPx=$navBarPx",
            scrollBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
        )

        val cardNode = composeTestRule.onNodeWithTag("worker_messages_card").performScrollTo()
        cardNode.assertIsDisplayed()
        val cardBounds = cardNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Worker messages card extended horizontally outside screen: card=$cardBounds subview=$subviewBounds",
            cardBounds.left >= subviewBounds.left - 1f && cardBounds.right <= subviewBounds.right + 1f,
        )

        val inputBounds = composeTestRule.onNodeWithTag("worker_message_input").performScrollTo().fetchSemanticsNode().boundsInRoot
        val expiryBounds = composeTestRule.onNodeWithTag("worker_message_expiry_input").performScrollTo().fetchSemanticsNode().boundsInRoot
        val sendBounds = composeTestRule.onNodeWithTag("worker_message_send_button").performScrollTo().fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Message input exceeded card bounds: input=$inputBounds card=$cardBounds",
            inputBounds.left >= cardBounds.left - 1f && inputBounds.right <= cardBounds.right + 1f,
        )
        assertTrue(
            "Expiry input exceeded card bounds: expiry=$expiryBounds card=$cardBounds",
            expiryBounds.left >= cardBounds.left - 1f && expiryBounds.right <= cardBounds.right + 1f,
        )
        assertTrue(
            "Send button exceeded card bounds: send=$sendBounds card=$cardBounds",
            sendBounds.left >= cardBounds.left - 1f && sendBounds.right <= cardBounds.right + 1f,
        )
        assertTrue(
            "On narrow phone width, expiry and send sit below message input without cramping",
            expiryBounds.top >= inputBounds.bottom - 2f && sendBounds.top >= inputBounds.bottom - 2f,
        )
        assertTrue(
            "Send button overlapped 3-button navbar: send=$sendBounds root=$rootBounds navBarPx=$navBarPx",
            sendBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
        )

        (0..1).forEach { index ->
            val itemBounds = composeTestRule
                .onNodeWithTag("worker_message_item_$index")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot
            assertTrue(
                "Message item $index exceeded card bounds: item=$itemBounds card=$cardBounds",
                itemBounds.left >= cardBounds.left - 1f && itemBounds.right <= cardBounds.right + 1f,
            )
            assertTrue(
                "Message item $index overlapped 3-button navbar: item=$itemBounds root=$rootBounds navBarPx=$navBarPx",
                itemBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
            )
        }

        val deleteBounds = composeTestRule
            .onNodeWithTag("worker_message_delete_msg-1")
            .performScrollTo()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Delete button exceeded card bounds: delete=$deleteBounds card=$cardBounds",
            deleteBounds.right <= cardBounds.right + 1f,
        )

        composeTestRule.onNodeWithTag("worker_message_delete_msg-1").performClick()
        assertEquals(listOf("msg-1"), deleted)

        composeTestRule.onNodeWithTag("worker_message_input").performScrollTo().performTextInput("Restart bridge")
        composeTestRule.onNodeWithTag("worker_message_send_button").performScrollTo().performClick()
        assertEquals(listOf("Restart bridge" to 12), posted)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
    fun phoneBottomBarAndThreeButtonNavbarKeepWorkerMessagesClear() {
        assertMessagesClearNavbarInsideScaffold(
            navLayout = NavLayoutMode.BOTTOM,
            statusBarHeightDp = 24f,
            navBarHeightDp = 48f,
            expectBottomBar = true,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1024dp-h600dp-mdpi")
    fun tabletLandscapeScrollsWorkerMessagesAboveTaskbarInsideScaffold() {
        assertMessagesClearNavbarInsideScaffold(
            navLayout = NavLayoutMode.ADAPTIVE,
            statusBarHeightDp = 24f,
            navBarHeightDp = 64f,
            expectBottomBar = false,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun tabletPortraitScrollsWorkerMessagesAboveTaskbarInsideScaffold() {
        assertMessagesClearNavbarInsideScaffold(
            navLayout = NavLayoutMode.MENU,
            statusBarHeightDp = 24f,
            navBarHeightDp = 72f,
            expectBottomBar = false,
        )
    }

    @Test
    fun workersScreenInspectionBackReturnsToFilteredWorkersList() {
        val onlineWorker = HordeWorker(
            id = "w-back-online",
            name = "Back-Online-Rig",
            type = "image",
            online = true,
            performance = "15.0 MPS/s",
        )
        val maintWorker = HordeWorker(
            id = "w-back-maint",
            name = "Back-Maint-Rig",
            type = "image",
            online = false,
            maintenanceMode = true,
            performance = "0.0 MPS/s",
        )
        var filter by mutableStateOf(WorkerFilterChip.ALL)
        var inspected by mutableStateOf<HordeWorker?>(null)

        composeTestRule.setContent {
            HordecraftTheme {
                HordeModeScaffold(
                    currentDestination = ActivityDestination.WORKERS,
                    settings = AppSettings(
                        onboardingCompleted = true,
                        useSeparateActivities = false,
                        navLayout = NavLayoutMode.MENU,
                    ),
                    userStats = UserStatsSummary(authMode = AuthMode.USER_KEY),
                    activeJobs = emptyList(),
                    queuePaused = false,
                    onDismissOnboarding = {},
                    systemBarInsetsOverride = WindowInsets(top = 24.dp, bottom = 48.dp),
                ) {
                    WorkersBrowserContent(
                        workers = listOf(onlineWorker, maintWorker),
                        teams = emptyList(),
                        loading = false,
                        selectedFilter = filter,
                        selectedInspectionWorker = inspected,
                        toastMessage = null,
                        onDismissToast = {},
                        onSelectFilter = { filter = it },
                        onRefresh = {},
                        onOpenTeams = {},
                        onBulkMaintenance = {},
                        onToggleMaintenance = { _, _ -> },
                        onInspectWorker = { inspected = it },
                        onRefreshWorkerDetail = {},
                        onUpdateWorker = { _, _, _, _, _, _, onDone -> onDone() },
                        onDeleteWorker = {},
                        onPostMessage = { _, _, _ -> },
                        onDeleteMessage = { _, _ -> },
                        onCopyText = { _, _ -> },
                        showHeader = true,
                        fillListHeight = true,
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_filter_online").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_card_w-back-online").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertNull("In-scaffold worker inspection must not open a Dialog", ShadowDialog.getLatestDialog())
        composeTestRule.onNodeWithTag("worker_inspection_subview").assertIsDisplayed()

        // Header back returns strictly to the Workers list with Online filter preserved
        composeTestRule.onNodeWithTag("worker_inspection_back_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_inspection_subview").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_card_w-back-online").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_card_w-back-maint").assertDoesNotExist()
        assertEquals(WorkerFilterChip.ONLINE, filter)
    }

    private fun assertMessagesClearNavbarInsideScaffold(
        navLayout: NavLayoutMode,
        statusBarHeightDp: Float,
        navBarHeightDp: Float,
        expectBottomBar: Boolean,
    ) {
        val worker = HordeWorker(
            id = "worker-tablet-1",
            name = "Tablet-Test-Worker",
            type = "image",
            online = true,
            performance = "24.5 MPS/s",
            models = listOf("Juggernaut XL", "AlbedoBase XL", "DreamShaper XL", "SDXL Base"),
            messages = (0..3).map { idx ->
                WorkerMessageItem(
                    id = "msg-$idx",
                    workerId = "worker-tablet-1",
                    message = "Tablet worker notice #$idx: keep bridge online and monitor queue depth.",
                    origin = "moderator#$idx",
                    expiryHours = 12 + idx,
                    expiry = "Mon, 07 Dec 2026 0$idx:00:00 -0000",
                )
            },
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("worker_messages_test_root")) {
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
                        WorkerInspectionSubView(
                            worker = worker,
                            toastMessage = null,
                            onDismissToast = {},
                            onBack = {},
                            onRefresh = {},
                            onEdit = {},
                            onToggleMaintenance = {},
                            onDelete = {},
                            onPostMessage = { _, _ -> },
                            onDeleteMessage = {},
                            onCopyText = { _, _ -> },
                            fillHeight = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        assertNull("WorkerInspectionSubView must not create a separate Dialog window", ShadowDialog.getLatestDialog())

        val statusBarPx = with(composeTestRule.density) { statusBarHeightDp.dp.toPx() }
        val navBarPx = with(composeTestRule.density) { navBarHeightDp.dp.toPx() }

        val rootBounds = composeTestRule.onNodeWithTag("worker_messages_test_root").fetchSemanticsNode().boundsInRoot
        val topBarBounds = composeTestRule.onNodeWithTag("worker_inspection_topbar").fetchSemanticsNode().boundsInRoot
        val backButtonBounds = composeTestRule.onNodeWithTag("worker_inspection_back_button").fetchSemanticsNode().boundsInRoot
        val scrollViewportBounds = composeTestRule.onNodeWithTag("worker_inspection_scroll_column").fetchSemanticsNode().boundsInRoot

        val bottomLimit = if (expectBottomBar) {
            val bottomBar = composeTestRule.onNodeWithTag("horde_bottom_navigation_bar")
            bottomBar.assertIsDisplayed()
            minOf(bottomBar.fetchSemanticsNode().boundsInRoot.top, rootBounds.bottom - navBarPx)
        } else {
            rootBounds.bottom - navBarPx
        }

        assertTrue(
            "Top bar action button overlapped status bar: back=$backButtonBounds statusBarPx=$statusBarPx",
            backButtonBounds.top >= rootBounds.top + statusBarPx - 1f,
        )
        assertTrue(
            "Scroll viewport extended behind bottom navbar/taskbar: scroll=$scrollViewportBounds limit=$bottomLimit",
            scrollViewportBounds.bottom <= bottomLimit + 1f,
        )
        assertTrue(
            "Scroll viewport started above topBar bottom: scroll=$scrollViewportBounds topBar=$topBarBounds",
            scrollViewportBounds.top >= topBarBounds.bottom - 1f,
        )

        val sendBounds = composeTestRule.onNodeWithTag("worker_message_send_button").performScrollTo().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Send button rendered below navbar/taskbar: send=$sendBounds limit=$bottomLimit",
            sendBounds.bottom <= bottomLimit + 1f,
        )

        (0..3).forEach { idx ->
            val node = composeTestRule.onNodeWithTag("worker_message_item_$idx").performScrollTo()
            node.assertIsDisplayed()
            val itemBounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Message $idx rendered off-screen or below navbar/taskbar: item=$itemBounds viewport=$scrollViewportBounds limit=$bottomLimit",
                itemBounds.top >= scrollViewportBounds.top - 1f &&
                    itemBounds.bottom <= scrollViewportBounds.bottom + 1f &&
                    itemBounds.bottom <= bottomLimit + 1f,
            )
        }
    }
}
