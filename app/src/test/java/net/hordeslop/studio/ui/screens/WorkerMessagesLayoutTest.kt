package net.hordeslop.studio.ui.screens

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets as AndroidXInsets
import androidx.core.view.WindowInsetsCompat
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerMessageItem
import net.hordeslop.studio.ui.components.LocalActivityRootWindowInsetsReader
import net.hordeslop.studio.ui.components.extractSystemBarInsets
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.robolectric.shadows.ShadowDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
class WorkerMessagesLayoutTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    @Test
    fun workerMessagesAndComposerStayWithinPhoneScreenBounds() {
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
                )
            }
        }

        composeTestRule.waitForIdle()
        val rootBounds = composeTestRule.onNodeWithTag("worker_inspection_subview").fetchSemanticsNode().boundsInRoot

        val cardNode = composeTestRule.onNodeWithTag("worker_messages_card").performScrollTo()
        cardNode.assertIsDisplayed()
        val cardBounds = cardNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Worker messages card extended horizontally outside screen: card=$cardBounds root=$rootBounds",
            cardBounds.left >= rootBounds.left - 1f && cardBounds.right <= rootBounds.right + 1f,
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
    @Config(sdk = [34], qualifiers = "w1024dp-h600dp-mdpi")
    fun tabletLandscapeScrollsWorkerMessagesAboveBottomNavbar() {
        assertTabletMessagesScrollAboveNavbar(
            statusBarHeightDp = 24f,
            navBarHeightDp = 64f,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun tabletPortraitScrollsWorkerMessagesAboveBottomNavbar() {
        assertTabletMessagesScrollAboveNavbar(
            statusBarHeightDp = 24f,
            navBarHeightDp = 72f,
        )
    }

    private fun assertTabletMessagesScrollAboveNavbar(
        statusBarHeightDp: Float,
        navBarHeightDp: Float,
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
                    systemBarInsetsOverride = WindowInsets(
                        top = statusBarHeightDp.dp,
                        bottom = navBarHeightDp.dp,
                    ),
                )
            }
        }

        composeTestRule.waitForIdle()
        val statusBarPx = with(composeTestRule.density) { statusBarHeightDp.dp.toPx() }
        val navBarPx = with(composeTestRule.density) { navBarHeightDp.dp.toPx() }

        val rootBounds = composeTestRule.onNodeWithTag("worker_inspection_subview").fetchSemanticsNode().boundsInRoot
        val topBarBounds = composeTestRule.onNodeWithTag("worker_inspection_topbar").fetchSemanticsNode().boundsInRoot
        val backButtonBounds = composeTestRule.onNodeWithTag("worker_inspection_back_button").fetchSemanticsNode().boundsInRoot
        val scrollViewportBounds = composeTestRule.onNodeWithTag("worker_inspection_scroll_column").fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Top bar action button overlapped status bar: back=$backButtonBounds statusBarPx=$statusBarPx",
            backButtonBounds.top >= rootBounds.top + statusBarPx - 1f,
        )
        assertTrue(
            "Scroll viewport extended behind bottom navbar: scroll=$scrollViewportBounds root=$rootBounds navBarPx=$navBarPx",
            scrollViewportBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
        )
        assertTrue(
            "Scroll viewport started above topBar bottom: scroll=$scrollViewportBounds topBar=$topBarBounds",
            scrollViewportBounds.top >= topBarBounds.bottom - 1f,
        )

        (0..3).forEach { idx ->
            val node = composeTestRule.onNodeWithTag("worker_message_item_$idx").performScrollTo()
            node.assertIsDisplayed()
            val itemBounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Message $idx rendered off-screen or below navbar: item=$itemBounds viewport=$scrollViewportBounds",
                itemBounds.top >= scrollViewportBounds.top - 1f &&
                    itemBounds.bottom <= scrollViewportBounds.bottom + 1f &&
                    itemBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
            )
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h780dp-mdpi")
    fun dialogWithoutOverrideUsesActivityRootWindowInsetsToKeepWorkerMessagesAboveNavbar() {
        assertDialogWithoutOverrideClearsSystemBars(
            statusBarHeightDp = 24f,
            navBarHeightDp = 48f,
            nestedInManagementModal = false,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
    fun nestedModalDialogWorkerInspectionClearsNavbarUsingActivityRootInsets() {
        assertDialogWithoutOverrideClearsSystemBars(
            statusBarHeightDp = 24f,
            navBarHeightDp = 72f,
            nestedInManagementModal = true,
        )
    }

    @Test
    fun extractSystemBarInsetsHandlesVisibleAndHiddenBarsWithoutDoublePadding() {
        val visibleBars = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), AndroidXInsets.of(0, 24, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), AndroidXInsets.NONE)
            .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), AndroidXInsets.of(0, 0, 0, 64))
            .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
            .setInsets(WindowInsetsCompat.Type.displayCutout(), AndroidXInsets.of(12, 0, 0, 0))
            .build()

        assertEquals(
            AndroidXInsets.of(12, 24, 0, 64),
            extractSystemBarInsets(visibleBars),
        )

        val hiddenNavBar = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), AndroidXInsets.of(0, 24, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), AndroidXInsets.NONE)
            .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), AndroidXInsets.of(0, 0, 0, 64))
            .setVisible(WindowInsetsCompat.Type.navigationBars(), false)
            .build()

        assertEquals(
            AndroidXInsets.of(0, 24, 0, 0),
            extractSystemBarInsets(hiddenNavBar),
        )
    }

    private fun assertDialogWithoutOverrideClearsSystemBars(
        statusBarHeightDp: Float,
        navBarHeightDp: Float,
        nestedInManagementModal: Boolean,
    ) {
        val worker = HordeWorker(
            id = "worker-real-insets-1",
            name = "Real-Insets-Worker",
            type = "image",
            online = true,
            performance = "24.5 MPS/s",
            models = listOf("Juggernaut XL", "AlbedoBase XL", "DreamShaper XL", "SDXL Base"),
            messages = (0..3).map { idx ->
                WorkerMessageItem(
                    id = "msg-$idx",
                    workerId = "worker-real-insets-1",
                    message = "Worker message #$idx: verify real activity root insets clear the navbar.",
                    origin = "moderator#$idx",
                    expiryHours = 12 + idx,
                    expiry = "Mon, 07 Dec 2026 0$idx:00:00 -0000",
                )
            },
        )

        val statusBarPxInt = with(composeTestRule.density) { statusBarHeightDp.dp.roundToPx() }
        val navBarPxInt = with(composeTestRule.density) { navBarHeightDp.dp.roundToPx() }
        val activityInsets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), AndroidXInsets.of(0, statusBarPxInt, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), AndroidXInsets.of(0, 0, 0, navBarPxInt))
            .setVisible(WindowInsetsCompat.Type.statusBars(), true)
            .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
            .build()

        composeTestRule.setContent {
            val context = LocalContext.current
            val activityDecorView = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>()
                .firstOrNull()
                ?.window
                ?.decorView

            // Simulate a real device where Dialog windows report null/empty WindowInsets while
            // the host Activity decorView holds the actual status + navigation bar insets.
            CompositionLocalProvider(
                LocalActivityRootWindowInsetsReader provides { view ->
                    if (view === activityDecorView) activityInsets else null
                },
            ) {
                HordecraftTheme {
                    if (nestedInManagementModal) {
                        WorkersManagementModalContent(
                            workers = listOf(worker),
                            teams = emptyList(),
                            loading = false,
                            selectedFilter = WorkerFilterChip.ALL,
                            selectedInspectionWorker = worker,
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
                            onDismiss = {},
                        )
                    } else {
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
                            systemBarInsetsOverride = null,
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        val dialogWindow = ShadowDialog.getLatestDialog()?.window
        assertTrue("Expected edge-to-edge dialog window", dialogWindow != null)
        assertTrue(
            "Expected inspection dialog window to span full width: attr=${dialogWindow!!.attributes.width} decor=${dialogWindow.decorView.width}",
            dialogWindow.attributes.width == ViewGroup.LayoutParams.MATCH_PARENT ||
                (dialogWindow.decorView.width > 0 && dialogWindow.attributes.width == dialogWindow.decorView.width),
        )
        assertTrue(
            "Expected inspection dialog window to span full height: attr=${dialogWindow.attributes.height} decor=${dialogWindow.decorView.height}",
            dialogWindow.attributes.height == ViewGroup.LayoutParams.MATCH_PARENT ||
                (dialogWindow.decorView.height > 0 && dialogWindow.attributes.height == dialogWindow.decorView.height),
        )
        assertEquals(AndroidColor.TRANSPARENT, dialogWindow.statusBarColor)
        assertEquals(AndroidColor.TRANSPARENT, dialogWindow.navigationBarColor)
        assertTrue(
            "Expected FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS on inspection dialog",
            (dialogWindow.attributes.flags and WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS) != 0,
        )
        assertTrue(
            "Expected FLAG_TRANSLUCENT_NAVIGATION cleared on inspection dialog",
            (dialogWindow.attributes.flags and WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION) == 0,
        )
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            dialogWindow.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )

        val statusBarPx = with(composeTestRule.density) { statusBarHeightDp.dp.toPx() }
        val navBarPx = with(composeTestRule.density) { navBarHeightDp.dp.toPx() }

        val rootBounds = composeTestRule.onNodeWithTag("worker_inspection_subview").fetchSemanticsNode().boundsInRoot
        val topBarBounds = composeTestRule.onNodeWithTag("worker_inspection_topbar").fetchSemanticsNode().boundsInRoot
        val backButtonBounds = composeTestRule.onNodeWithTag("worker_inspection_back_button").fetchSemanticsNode().boundsInRoot
        val scrollViewportBounds = composeTestRule.onNodeWithTag("worker_inspection_scroll_column").fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Top bar back button overlapped status bar without override: back=$backButtonBounds statusBarPx=$statusBarPx",
            backButtonBounds.top >= rootBounds.top + statusBarPx - 1f,
        )
        assertTrue(
            "Scroll viewport extended behind navbar without override: scroll=$scrollViewportBounds root=$rootBounds navBarPx=$navBarPx",
            scrollViewportBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
        )
        assertTrue(
            "Scroll viewport started above topBar bottom: scroll=$scrollViewportBounds topBar=$topBarBounds",
            scrollViewportBounds.top >= topBarBounds.bottom - 1f,
        )

        val sendBounds = composeTestRule.onNodeWithTag("worker_message_send_button").performScrollTo().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Send button rendered behind navbar: send=$sendBounds viewport=$scrollViewportBounds",
            sendBounds.bottom <= scrollViewportBounds.bottom + 1f &&
                sendBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
        )

        (0..3).forEach { idx ->
            val node = composeTestRule.onNodeWithTag("worker_message_item_$idx").performScrollTo()
            node.assertIsDisplayed()
            val itemBounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Message $idx rendered off-screen or underneath navbar without override: item=$itemBounds viewport=$scrollViewportBounds navBarPx=$navBarPx",
                itemBounds.top >= scrollViewportBounds.top - 1f &&
                    itemBounds.bottom <= scrollViewportBounds.bottom + 1f &&
                    itemBounds.bottom <= rootBounds.bottom - navBarPx + 1f,
            )
        }
    }
}
