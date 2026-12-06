package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.WorkerMessageItem
import net.hordeslop.studio.ui.ComposeCleanupRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-mdpi")
class WorkerMessagesLayoutTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ComposeCleanupRule())
        .around(composeTestRule)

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
                    onInspectModel = {},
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
    @Config(sdk = [35], qualifiers = "w1024dp-h600dp-mdpi")
    fun tabletLandscapeScrollsWorkerMessagesAboveBottomNavbar() {
        assertTabletMessagesScrollAboveNavbar(
            statusBarHeightDp = 24f,
            navBarHeightDp = 64f,
        )
    }

    @Test
    @Config(sdk = [35], qualifiers = "w800dp-h1000dp-mdpi")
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
                    onInspectModel = {},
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
}
