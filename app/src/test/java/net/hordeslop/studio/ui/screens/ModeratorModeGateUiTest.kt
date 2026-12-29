package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.domain.HordeTeam
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.WorkerMessageItem
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.testing.createCleanComposeRule
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h800dp-mdpi")
class ModeratorModeGateUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

    private val ownWorker = HordeWorker(
        id = "w-own",
        name = "My Rig",
        type = "image",
        online = true,
        owner = "horndog#77",
        models = listOf("SDXL 1.0"),
    )

    private val thirdPartyWorker = HordeWorker(
        id = "w-other",
        name = "Public Rig",
        type = "image",
        online = false,
        owner = "someone#999",
        models = listOf("Flux.1"),
        messages = listOf(
            WorkerMessageItem(id = "msg-1", message = "Keep running", origin = "admin#1"),
        ),
    )

    @Test
    fun nonModeratorUser_neverSeesModeratorToggleButtons() {
        val regularUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            moderator = false,
            workerIds = listOf("w-own"),
        )
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.size(width = 412.dp, height = 700.dp)) {
                    WorkersBrowserContent(
                        workers = listOf(ownWorker, thirdPartyWorker),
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
                        isModerator = HordeManagementPolicy.isModeratorCapable(regularUser),
                        isWorkerOwned = { HordeManagementPolicy.isWorkerOwnedByUser(it, regularUser) },
                        canManageWorker = { HordeManagementPolicy.canManageWorker(it, regularUser) },
                        showHeader = true,
                        fillListHeight = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workers_mod_mode_toggle_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("workers_mod_mode_active_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_edit_button_w-own").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_edit_button_w-other").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_maintenance_switch_w-other").assertDoesNotExist()
    }

    @Test
    fun moderatorDefaultsToOff_andActivatingOnWorkersDoesNotUnlockInspection() {
        val modUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            moderator = true,
            workerIds = listOf("w-own"),
        )
        var inspectedWorker by mutableStateOf<HordeWorker?>(null)
        var modModeOnWorkers by mutableStateOf(false)
        var minTouchPx = 0f

        composeTestRule.setContent {
            HordecraftTheme {
                val density = LocalDensity.current
                minTouchPx = with(density) { 48.dp.toPx() }
                Box(modifier = Modifier.size(width = 412.dp, height = 740.dp)) {
                    WorkersBrowserContent(
                        workers = listOf(ownWorker, thirdPartyWorker),
                        teams = emptyList(),
                        loading = false,
                        selectedFilter = WorkerFilterChip.ALL,
                        selectedInspectionWorker = inspectedWorker,
                        toastMessage = null,
                        onDismissToast = {},
                        onSelectFilter = {},
                        onRefresh = {},
                        onOpenTeams = {},
                        onBulkMaintenance = {},
                        onToggleMaintenance = { _, _ -> },
                        onInspectWorker = { inspectedWorker = it },
                        onRefreshWorkerDetail = {},
                        onUpdateWorker = { _, _, _, _, _, _, onDone -> onDone() },
                        onDeleteWorker = {},
                        onPostMessage = { _, _, _ -> },
                        onDeleteMessage = { _, _ -> },
                        onCopyText = { _, _ -> },
                        authMode = AuthMode.USER_KEY,
                        selectedScope = WorkerDirectoryScope.ALL_WORKERS,
                        selectedTypeFilter = WorkerTypeFilter.ALL,
                        isModerator = HordeManagementPolicy.isModeratorCapable(modUser),
                        moderatorModeEnabled = modModeOnWorkers,
                        onModeratorModeChange = { modModeOnWorkers = it },
                        isWorkerOwned = { HordeManagementPolicy.isWorkerOwnedByUser(it, modUser) },
                        canManageWorker = {
                            HordeManagementPolicy.canManageWorker(
                                worker = it,
                                userStats = modUser,
                                moderatorModeActive = modModeOnWorkers,
                            )
                        },
                        showHeader = true,
                        fillListHeight = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Moderator toggle present with >= 48dp height, defaults to OFF
        val toggleBounds = composeTestRule.onNodeWithTag("workers_mod_mode_toggle_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(minTouchPx > 0f && toggleBounds.height >= minTouchPx - 1f)
        composeTestRule.onNodeWithTag("workers_mod_mode_active_banner").assertDoesNotExist()
        // Own worker remains manageable even when Mod Mode is OFF; third-party does NOT
        composeTestRule.onNodeWithTag("worker_edit_button_w-own").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_edit_button_w-other").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_maintenance_switch_w-other").assertDoesNotExist()

        // Tapping opens confirmation dialog before elevating privileges
        composeTestRule.onNodeWithTag("workers_mod_mode_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workers_mod_mode_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_mod_mode_confirm_enable_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workers_mod_mode_active_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_edit_button_w-other").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_maintenance_switch_w-other").performScrollTo().assertIsDisplayed()

        // Inspecting third-party worker from Workers must STILL start read-only (per-screen isolation)
        composeTestRule.onNodeWithTag("worker_card_w-other").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_inspection_mod_mode_toggle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_inspection_mod_mode_active_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_inspection_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_inspection_delete_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_read_only_notice").performScrollTo().assertIsDisplayed()

        // Activating Mod Mode inside Worker Inspection unlocks inspection controls & requires owner-named delete confirm
        composeTestRule.onNodeWithTag("worker_inspection_mod_mode_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_inspection_mod_mode_confirm_enable_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_inspection_mod_mode_active_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_inspection_edit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_inspection_delete_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Moderator Delete Worker?", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("owned by someone#999", substring = true).assertIsDisplayed()
    }

    @Test
    fun bulkMaintenanceStaysHiddenWithoutOwnedWorkersEvenWhenModModeActive() {
        val modUserWithoutWorkers = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            moderator = true,
            workerIds = emptyList(),
        )
        var modMode by mutableStateOf(true)
        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.size(width = 412.dp, height = 700.dp)) {
                    WorkersBrowserContent(
                        workers = listOf(thirdPartyWorker),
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
                        selectedScope = WorkerDirectoryScope.MY_WORKERS,
                        selectedTypeFilter = WorkerTypeFilter.ALL,
                        isModerator = HordeManagementPolicy.isModeratorCapable(modUserWithoutWorkers),
                        moderatorModeEnabled = modMode,
                        onModeratorModeChange = { modMode = it },
                        isWorkerOwned = { HordeManagementPolicy.isWorkerOwnedByUser(it, modUserWithoutWorkers) },
                        canManageWorker = {
                            HordeManagementPolicy.canManageWorker(
                                worker = it,
                                userStats = modUserWithoutWorkers,
                                moderatorModeActive = modMode,
                            )
                        },
                        showHeader = true,
                        fillListHeight = true,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workers_mod_mode_active_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_bulk_pause_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("workers_bulk_resume_button").assertDoesNotExist()
    }

    @Test
    fun teamsModalModeratorGateStartsOffAndRequiresOwnerNamedDeleteConfirmation() {
        val modUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            moderator = true,
        )
        val ownedTeam = HordeTeam(id = "t-own", name = "My Team", creator = "horndog#77")
        val otherTeam = HordeTeam(id = "t-other", name = "Public Team", creator = "alice#123")
        var selectedTeam by mutableStateOf<HordeTeam?>(otherTeam)

        composeTestRule.setContent {
            HordecraftTheme {
                TeamsManagementModalContent(
                    teams = listOf(ownedTeam, otherTeam),
                    selectedTeam = selectedTeam,
                    loading = false,
                    userStats = modUser,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onSelectTeam = { selectedTeam = it },
                    onCreateTeam = { _, _, onDone -> onDone() },
                    onUpdateTeam = { _, _, _, onDone -> onDone() },
                    onDeleteTeam = {},
                    onCopyText = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("teams_mod_mode_toggle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("teams_refresh_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("teams_mod_mode_active_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("team_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("team_delete_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("team_read_only_notice").performScrollTo().assertIsDisplayed()

        // Activate Teams Mod Mode via confirmation dialog
        composeTestRule.onNodeWithTag("teams_mod_mode_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("teams_mod_mode_confirm_enable_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("teams_mod_mode_active_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("team_edit_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("team_delete_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("team_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Moderator Delete Team?", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("created by alice#123", substring = true).assertIsDisplayed()
    }
}
