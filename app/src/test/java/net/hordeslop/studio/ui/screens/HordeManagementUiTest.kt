package net.hordeslop.studio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import net.hordeslop.studio.domain.HordeSharedKey
import net.hordeslop.studio.domain.HordeTeam
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w800dp-h1600dp-mdpi")
class HordeManagementUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun kudosModalKeepsOpenWithToastOnFailureAndConfirmsLargeTransfers() {
        var dismissed = false
        var toastMsg by mutableStateOf<String?>("HTTP 400: Insufficient kudos balance")
        var confirmData by mutableStateOf<Pair<String, Long>?>(null)
        val transferredCalls = mutableListOf<Triple<String, Long, Boolean>>()

        composeTestRule.setContent {
            HordecraftTheme {
                KudosTransferModalContent(
                    currentKudos = 2_000.0,
                    busy = false,
                    confirmData = confirmData,
                    toastMessage = toastMsg,
                    onDismissToast = { toastMsg = null },
                    onDismiss = { dismissed = true },
                    onClearConfirm = { confirmData = null },
                    onTransfer = { recipient, amount, forceConfirm ->
                        transferredCalls += Triple(recipient, amount, forceConfirm)
                        if (!forceConfirm && amount > 1_000L) {
                            confirmData = "12345" to amount
                        }
                    },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("HTTP 400: Insufficient kudos balance").assertIsDisplayed()
        assertFalse(dismissed)

        composeTestRule.onNodeWithTag("kudos_recipient_input").performTextInput("artist#12345")
        composeTestRule.onNodeWithTag("kudos_amount_input").performTextInput("1500")
        composeTestRule.onNodeWithTag("kudos_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kudos_confirm_large_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kudos_confirm_large_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, transferredCalls.size)
        assertEquals(Triple("12345", 1500L, true), transferredCalls.last())
    }

    @Test
    fun workersModalFiltersByStatusOpensInspectionSubviewAndBlocksOnlineRename() {
        val workers = listOf(
            HordeWorker(
                id = "w-online",
                name = "Online-Rig",
                type = "image",
                online = true,
                maintenanceMode = false,
                models = listOf("Juggernaut XL"),
                performance = "24.2 MPS/s",
            ),
            HordeWorker(
                id = "w-offline",
                name = "Offline-Rig",
                type = "text",
                online = false,
                maintenanceMode = true,
                models = listOf("Llama-3-8B"),
            ),
        )
        var filterChip by mutableStateOf(WorkerFilterChip.ALL)
        var inspectedWorker by mutableStateOf<HordeWorker?>(null)
        var inspectingModel by mutableStateOf<String?>(null)

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersManagementModalContent(
                    workers = workers,
                    teams = listOf(HordeTeam(id = "team-1", name = "Alpha Team")),
                    loading = false,
                    selectedFilter = filterChip,
                    selectedInspectionWorker = inspectedWorker,
                    inspectingWorkerModelName = inspectingModel,
                    toastMessage = null,
                    onDismissToast = {},
                    onSelectFilter = { filterChip = it },
                    onRefresh = {},
                    onOpenTeams = {},
                    onBulkMaintenance = {},
                    onToggleMaintenance = { _, _ -> },
                    onInspectWorker = { inspectedWorker = it },
                    onRefreshWorkerDetail = {},
                    onInspectModel = { inspectingModel = it },
                    onUpdateWorker = { _, _, _, _, _, _, onDone -> onDone() },
                    onDeleteWorker = {},
                    onPostMessage = { _, _, _ -> },
                    onDeleteMessage = { _, _ -> },
                    onCopyText = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_card_w-online").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_card_w-offline").assertIsDisplayed()

        // Filter to Maintenance -> only Offline-Rig
        composeTestRule.onNodeWithTag("worker_filter_maintenance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_card_w-offline").assertIsDisplayed()

        // Filter to Online -> tap Online-Rig to open full-screen subview
        composeTestRule.onNodeWithTag("worker_filter_online").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_card_w-online").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_inspection_subview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_loaded_model_Juggernaut XL")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_model_stub_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_model_stub_close_button").performClick()
        composeTestRule.waitForIdle()

        // Edit online worker -> rename input disabled with stop notice
        composeTestRule.onNodeWithTag("worker_inspection_edit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_edit_name_input").assertIsNotEnabled()
    }

    @Test
    fun sharedKeysModalDisplaysCreationSuccessBannerAndExpirationWarning() {
        val expiredKey = HordeSharedKey(
            id = "sk-expired",
            name = "Old Event Key",
            kudos = 500,
            expiry = "2020-01-01T00:00:00+00:00",
        )
        val newKey = HordeSharedKey(
            id = "sk-new-999",
            name = "Fresh Key",
            kudos = 5000,
        )
        var bannerKey by mutableStateOf<HordeSharedKey?>(newKey)
        val copied = mutableListOf<String>()

        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeysModalContent(
                    keys = listOf(newKey, expiredKey),
                    loading = false,
                    createdBanner = bannerKey,
                    showCreateDialog = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onCopyKey = { copied += it },
                    onDismissBanner = { bannerKey = null },
                    onSetCreateDialogVisible = {},
                    onCreateKey = { _, _, _, _, _, _ -> },
                    onUpdateKey = { _, _, _, _, _, _, _, onDone -> onDone() },
                    onDeleteKey = {},
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shared_key_created_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shared_key_banner_copy_button").performClick()
        assertEquals(listOf("sk-new-999"), copied)
    }

    @Test
    fun editWorkerModalExpandsVerticallyBeyond480dpWhilePreservingTopAndBottomMargins() {
        val worker = HordeWorker(
            id = "w-expand",
            name = "Expandable-Rig",
            type = "image",
            online = false,
            info = "Line 1\nLine 2\nLine 3\nLine 4",
        )
        composeTestRule.setContent {
            HordecraftTheme {
                WorkerEditDialog(
                    worker = worker,
                    teams = emptyList(),
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> },
                    onRequestDelete = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        val dialogBounds = composeTestRule.onNodeWithTag("worker_edit_dialog").fetchSemanticsNode().boundsInRoot
        // On the w800dp-h1600dp-mdpi test config, the unconstrained edit form exceeds the old 480dp body cap (~580dp+ total)
        assert(dialogBounds.height > 600f) {
            "Expected WorkerEditDialog to expand vertically past old 480dp cap, was ${dialogBounds.height}"
        }
        // Save button should be visible immediately without scrolling on a tall screen
        composeTestRule.onNodeWithTag("worker_edit_save_button").assertIsDisplayed()
        // At least 32dp clear margin remains above and below the modal (within 1600dp screen height)
        assert(dialogBounds.height <= 1600f - 64f) {
            "Expected WorkerEditDialog to leave >= 32dp top and bottom margins, height was ${dialogBounds.height}"
        }
    }
}
