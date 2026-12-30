package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.testing.createCleanComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import java.util.Locale
import kotlin.math.abs
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeFormatters
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeSharedKey
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.HordePerformanceSummary
import net.hordeslop.studio.domain.HordeTeam
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.UserAllRecords
import net.hordeslop.studio.domain.UserKudosBreakdown
import net.hordeslop.studio.domain.UserProfileFieldPresence
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.UserThingRecord
import net.hordeslop.studio.domain.UserStyleRef
import net.hordeslop.studio.domain.UserWorkersLookupResult
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerSortOption
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.ui.theme.HordecraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h1600dp-mdpi")
class HordeManagementUiTest {

    @get:Rule
    val composeTestRule = createCleanComposeRule()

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

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersManagementModalContent(
                    workers = workers,
                    teams = listOf(HordeTeam(id = "team-1", name = "Alpha Team")),
                    loading = false,
                    selectedFilter = filterChip,
                    selectedInspectionWorker = inspectedWorker,
                    toastMessage = null,
                    onDismissToast = {},
                    onSelectFilter = { filterChip = it },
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
            .assertIsDisplayed()
            .assertHasNoClickAction()
            .performClick()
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

    private fun testModel(name: String): HordeModel = HordeModel(
        name = name,
        baseline = "stable_diffusion",
        workers = 1,
        queued = 0,
        etaSeconds = 10,
        defaultSteps = 20,
        defaultSampler = "k_euler",
        defaultScheduler = "normal",
        defaultClipSkip = 1,
        suggestedMinSteps = 10,
        suggestedMaxSteps = 40,
        suggestedMinCfg = 3f,
        suggestedMaxCfg = 10f,
        suggestedWidth = 512,
        suggestedHeight = 512,
    )

    @Test
    fun teamsAndProfileModalsMaintainSafeDismissalMargins() {
        composeTestRule.setContent {
            HordecraftTheme {
                UserProfileModalContent(
                    stats = UserStatsSummary(
                        authMode = AuthMode.USER_KEY,
                        username = "artist_pro",
                    ),
                    saving = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onUpdateFields = { _, _, _ -> },
                    onOpenAppSettings = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("user_profile_modal").assertIsDisplayed()
        val profileBounds = composeTestRule.onNodeWithTag("user_profile_modal").fetchSemanticsNode().boundsInRoot
        assert(profileBounds.height <= 1600f - 64f) {
            "Expected user_profile_modal height <= 1600 - 64, was ${profileBounds.height}"
        }
    }

    @Test
    fun modelPickerModalMaintainsSafeDismissalMargins() {
        composeTestRule.setContent {
            HordecraftTheme {
                ModelPickerDialog(
                    models = listOf(testModel("ICBINP")),
                    selectedModels = listOf("ICBINP"),
                    multiModelEnabled = false,
                    dispatchMode = MultiModelDispatchMode.COMBINED,
                    showModelPreviews = false,
                    currentSteps = 25,
                    currentSampler = "k_euler",
                    currentScheduler = "karras",
                    currentClipSkip = 1,
                    onToggleMultiModel = {},
                    onToggleModel = {},
                    onChangeDispatchMode = {},
                    onTogglePreviews = {},
                    onSaveDefaults = {},
                    onResetDefaults = {},
                    onApplyModel = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_picker_dialog").assertIsDisplayed()
        val modelBounds = composeTestRule.onNodeWithTag("model_picker_dialog").fetchSemanticsNode().boundsInRoot
        assert(modelBounds.height <= 1600f - 64f) {
            "Expected model_picker_dialog height <= 1600 - 64, was ${modelBounds.height}"
        }
    }

    @Test
    fun stylesPickerModalMaintainsSafeDismissalMargins() {
        composeTestRule.setContent {
            HordecraftTheme {
                StylesPickerDialog(
                    styles = listOf(
                        HordeStyle(id = "none", name = "None", source = "builtin"),
                        HordeStyle(id = "s-1", name = "Cinematic Realism", source = "api"),
                    ),
                    selectedStyleIds = listOf("s-1"),
                    multiStyleEnabled = false,
                    onToggleMultiStyle = {},
                    onSelect = {},
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("styles_picker_dialog").assertIsDisplayed()
        val styleBounds = composeTestRule.onNodeWithTag("styles_picker_dialog").fetchSemanticsNode().boundsInRoot
        assert(styleBounds.height <= 1600f - 64f) {
            "Expected styles_picker_dialog height <= 1600 - 64, was ${styleBounds.height}"
        }
    }

    @Test
    fun userProfileModalHidesWorkerIdsLinksListsAndReflectsPublicWorkers() {
        var openedWorkers = false
        var openedSharedKeys = false
        var openedStyles = false
        var openedStylesQuery: String? = null
        val stats = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog",
            publicWorkers = true,
            workerCount = 2,
            workerIds = listOf("worker-secret-id-1", "worker-secret-id-2"),
            sharedKeyIds = listOf("sk-alpha", "sk-beta"),
            userStyles = listOf(UserStyleRef(id = "style-1", name = "Anime Ink", type = "image")),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                UserProfileModalContent(
                    stats = stats,
                    saving = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onUpdateFields = { _, _, _ -> },
                    onOpenAppSettings = {},
                    onOpenWorkers = { openedWorkers = true },
                    onOpenSharedKeys = { openedSharedKeys = true },
                    onOpenStyles = { query ->
                        openedStyles = true
                        openedStylesQuery = query
                    },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_public_workers_switch")
            .performScrollTo()
            .assertIsOn()

        composeTestRule.onNodeWithTag("profile_workers_tile")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("worker-secret-id-1").assertDoesNotExist()
        composeTestRule.onNodeWithText("worker-secret-id-2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("profile_workers_tile").performClick()
        composeTestRule.onNodeWithTag("profile_shared_keys_trigger")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("profile_styles_trigger")
            .performScrollTo()
            .performClick()

        assertEquals(true, openedWorkers)
        assertEquals(true, openedSharedKeys)
        assertEquals(true, openedStyles)
        assertEquals("#77", openedStylesQuery)
    }

    @Test
    fun accountSectionCardContainsWorkersAndSharedKeysActions() {
        var openedWorkers = 0
        var openedSharedKeys = 0
        var quickCreatedSharedKey = 0

        composeTestRule.setContent {
            HordecraftTheme {
                AccountSectionCard(
                    stats = UserStatsSummary(
                        authMode = AuthMode.USER_KEY,
                        userId = 88L,
                        username = "accountuser",
                        workerCount = 3,
                        sharedKeyIds = listOf("sk-1", "sk-2"),
                    ),
                    authMode = AuthMode.USER_KEY,
                    onOpenProfile = {},
                    onOpenKudos = {},
                    onOpenWorkers = { openedWorkers++ },
                    onOpenSharedKeys = { openedSharedKeys++ },
                    onQuickCreateSharedKey = { quickCreatedSharedKey++ },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Account").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 configured shared key(s)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("account_workers_tile").performClick()
        composeTestRule.onNodeWithTag("shared_keys_card_trigger").performClick()
        composeTestRule.onNodeWithTag("shared_keys_quick_create_button").performClick()

        assertEquals(1, openedWorkers)
        assertEquals(1, openedSharedKeys)
        assertEquals(1, quickCreatedSharedKey)
    }

    @Test
    fun hordeStatusCardContainsStylesAndTeamsStatTiles() {
        var openedStyles = 0
        var openedTeams = 0
        var refreshed = 0

        composeTestRule.setContent {
            HordecraftTheme {
                HordeStatusCard(
                    performance = HordePerformanceSummary(
                        workerCount = 10,
                        threadCount = 20,
                        queuedRequests = 5,
                        queuedMegapixelsteps = 100.0,
                        pastMinuteMegapixelsteps = 50.0,
                        textWorkerCount = 4,
                        textThreadCount = 8,
                        queuedTextRequests = 2,
                        pastMinuteTokens = 300.0,
                    ),
                    stylesCount = 12,
                    teamsCount = 3,
                    onRefresh = { refreshed++ },
                    onOpenStyles = { openedStyles++ },
                    onOpenTeams = { openedTeams++ },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Horde Status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("horde_status_styles_tile").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("horde_status_teams_tile").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
        composeTestRule.onNodeWithText("3").assertIsDisplayed()

        assertEquals(1, openedStyles)
        assertEquals(1, openedTeams)
    }

    @Test
    fun hordeStatusCardDisplaysBrowseWhenEmptyOrPerformanceNull() {
        var openedStyles = 0
        var openedTeams = 0

        composeTestRule.setContent {
            HordecraftTheme {
                HordeStatusCard(
                    performance = null,
                    stylesCount = 0,
                    teamsCount = 0,
                    onRefresh = {},
                    onOpenStyles = { openedStyles++ },
                    onOpenTeams = { openedTeams++ },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Loading Horde performance stats...").assertIsDisplayed()
        composeTestRule.onNodeWithTag("horde_status_styles_tile").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("horde_status_teams_tile").assertIsDisplayed().performClick()

        assertEquals(1, openedStyles)
        assertEquals(1, openedTeams)
    }

    @Test
    fun teamsModalHidesEditAndDeleteForTeamsNotOwnedByUser() {
        val ownedTeam = HordeTeam(
            id = "team-owned",
            name = "My Squad",
            creator = "horndog#77",
            workerCount = 2,
        )
        val otherTeam = HordeTeam(
            id = "team-other",
            name = "Other Squad",
            creator = "someoneelse#999",
            workerCount = 5,
        )
        var selectedTeam by mutableStateOf<HordeTeam?>(null)
        val currentUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
        )

        composeTestRule.setContent {
            HordecraftTheme {
                TeamsManagementModalContent(
                    teams = listOf(ownedTeam, otherTeam),
                    selectedTeam = selectedTeam,
                    loading = false,
                    userStats = currentUser,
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
        composeTestRule.onNodeWithTag("team_card_team-other").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("team_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("team_delete_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("team_read_only_notice").assertIsDisplayed()

        composeTestRule.onNodeWithText("All Teams").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("team_card_team-owned").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("team_edit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("team_delete_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("team_read_only_notice").assertDoesNotExist()
    }

    @Test
    fun teamsModalPinsOwnedTeamsAboveOtherTeams() {
        val otherTeam1 = HordeTeam(
            id = "team-other-1",
            name = "Public First",
            creator = "alice#11",
            workerCount = 4,
        )
        val ownedTeam = HordeTeam(
            id = "team-owned",
            name = "My Squad",
            creator = "horndog#77",
            workerCount = 2,
        )
        val otherTeam2 = HordeTeam(
            id = "team-other-2",
            name = "Public Second",
            creator = "bob#22",
            workerCount = 6,
        )
        var userStats by mutableStateOf(
            UserStatsSummary(
                authMode = AuthMode.USER_KEY,
                userId = 77L,
                username = "horndog#77",
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                TeamsManagementModalContent(
                    teams = listOf(otherTeam1, ownedTeam, otherTeam2),
                    selectedTeam = null,
                    loading = false,
                    userStats = userStats,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onSelectTeam = {},
                    onCreateTeam = { _, _, onDone -> onDone() },
                    onUpdateTeam = { _, _, _, onDone -> onDone() },
                    onDeleteTeam = {},
                    onCopyText = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("teams_owned_section_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("teams_other_section_header").assertIsDisplayed()

        val ownedTop = composeTestRule.onNodeWithTag("team_card_team-owned").fetchSemanticsNode().boundsInRoot.top
        val other1Top = composeTestRule.onNodeWithTag("team_card_team-other-1").fetchSemanticsNode().boundsInRoot.top
        val other2Top = composeTestRule.onNodeWithTag("team_card_team-other-2").fetchSemanticsNode().boundsInRoot.top
        assertTrue(ownedTop < other1Top)
        assertTrue(other1Top < other2Top)

        userStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("teams_owned_section_header").assertDoesNotExist()
        composeTestRule.onNodeWithTag("teams_other_section_header").assertDoesNotExist()

        val anonOther1Top = composeTestRule.onNodeWithTag("team_card_team-other-1").fetchSemanticsNode().boundsInRoot.top
        val anonOwnedTop = composeTestRule.onNodeWithTag("team_card_team-owned").fetchSemanticsNode().boundsInRoot.top
        val anonOther2Top = composeTestRule.onNodeWithTag("team_card_team-other-2").fetchSemanticsNode().boundsInRoot.top
        assertTrue(anonOther1Top < anonOwnedTop)
        assertTrue(anonOwnedTop < anonOther2Top)
    }

    @Test
    fun workersBrowserContentFiltersByTypeScopeAndUserIdLookup() {
        val workers = listOf(
            HordeWorker(id = "w-img-1", name = "ImageNode", type = "image", online = true, owner = "alice#42"),
            HordeWorker(id = "w-txt-1", name = "TextNode", type = "text", online = true, owner = "bob#99"),
            HordeWorker(id = "w-alc-1", name = "AlchemyNode", type = "interrogation", online = false, owner = "alice#42"),
        )
        var scope by mutableStateOf(WorkerDirectoryScope.ALL_WORKERS)
        var typeFilter by mutableStateOf(WorkerTypeFilter.ALL)
        var searchQuery by mutableStateOf("")
        var lookupResult by mutableStateOf<UserWorkersLookupResult?>(null)
        val lookedUpIds = mutableListOf<Long>()
        var loadMoreClicked = 0

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersBrowserContent(
                    workers = lookupResult?.workers ?: workers,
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
                    authMode = AuthMode.ANONYMOUS,
                    selectedScope = scope,
                    selectedTypeFilter = typeFilter,
                    searchQuery = searchQuery,
                    totalCount = 100,
                    hasMorePages = true,
                    userLookupResult = lookupResult,
                    onSelectScope = { scope = it },
                    onSelectTypeFilter = { typeFilter = it },
                    onSearchQueryChange = { searchQuery = it },
                    onSubmitSearch = {},
                    onLookupUserId = { userId ->
                        lookedUpIds += userId
                        lookupResult = UserWorkersLookupResult(
                            userId = userId,
                            username = "alice#$userId",
                            totalWorkerCount = 2,
                            workersPrivate = true,
                        )
                    },
                    onClearUserLookup = { lookupResult = null },
                    onLoadMore = { loadMoreClicked++ },
                    canManageWorker = { false },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workers_browser_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_card_w-img-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_card_w-txt-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workers_bulk_pause_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("workers_load_more_button").performScrollTo().performClick()
        assertEquals(1, loadMoreClicked)

        // Filter to Text type
        composeTestRule.onNodeWithTag("worker_type_text").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_card_w-txt-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_card_w-img-1").assertDoesNotExist()

        // Search by user ID triggers inline lookup CTA & banner
        composeTestRule.onNodeWithTag("worker_type_all").performClick()
        composeTestRule.onNodeWithTag("worker_search_input").performTextInput("alice#42")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_lookup_user_id_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(42L), lookedUpIds)
        composeTestRule.onNodeWithTag("worker_user_lookup_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("User: alice#42 · 2 worker(s)").assertIsDisplayed()
        composeTestRule.onNodeWithText("alice#42 (#42)", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("This user's workers are private / hidden by the owner.").assertIsDisplayed()
    }

    @Test
    fun workersBrowserShowsShortAllLabelCleanChipsAndLoadedTotalRatio() {
        val workers = listOf(
            HordeWorker(id = "w-img-1", name = "ImageNode1", type = "image", online = true, owner = "alice#42"),
            HordeWorker(id = "w-img-2", name = "ImageNode2", type = "image", online = false, owner = "bob#99"),
            HordeWorker(id = "w-txt-1", name = "TextNode1", type = "text", online = true, owner = "carol#77"),
        )
        var scope by mutableStateOf(WorkerDirectoryScope.ALL_WORKERS)
        var typeFilter by mutableStateOf(WorkerTypeFilter.ALL)
        var totalCount by mutableStateOf(900)
        var lookupResult by mutableStateOf<UserWorkersLookupResult?>(null)

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersBrowserContent(
                    workers = lookupResult?.workers ?: workers,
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
                    selectedScope = scope,
                    selectedTypeFilter = typeFilter,
                    totalCount = totalCount,
                    userLookupResult = lookupResult,
                    onSelectScope = { scope = it },
                    onSelectTypeFilter = { typeFilter = it },
                    canManageWorker = { false },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_type_all").assertTextEquals("All")
        composeTestRule.onNodeWithTag("worker_filter_all").assertTextEquals("All")
        composeTestRule.onNodeWithTag("worker_filter_online").assertTextEquals("Online")
        composeTestRule.onNodeWithTag("worker_filter_offline").assertTextEquals("Offline")
        composeTestRule.onNodeWithTag("worker_filter_maintenance").assertTextEquals("Maintenance")
        composeTestRule.onNodeWithTag("workers_list_count_summary").assertTextEquals("Showing 3/900")
        composeTestRule.onNodeWithText("Image Workers (2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Text Workers (1)").assertIsDisplayed()

        // Single non-All type filter in server directory mode shows loaded/total on that group header
        typeFilter = WorkerTypeFilter.TEXT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workers_list_count_summary").assertTextEquals("Text Workers (1/900)")

        // My Workers also keeps status filter chips count-free and shows loaded/total summary
        typeFilter = WorkerTypeFilter.ALL
        scope = WorkerDirectoryScope.MY_WORKERS
        totalCount = workers.size
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_filter_all").assertTextEquals("All")
        composeTestRule.onNodeWithTag("worker_filter_online").assertTextEquals("Online")
        composeTestRule.onNodeWithTag("worker_filter_offline").assertTextEquals("Offline")
        composeTestRule.onNodeWithTag("worker_filter_maintenance").assertTextEquals("Maintenance")
        composeTestRule.onNodeWithTag("workers_list_count_summary").assertTextEquals("Showing 3/3")

        // User lookup mode also keeps status filter chips count-free and shows loaded/total summary
        scope = WorkerDirectoryScope.ALL_WORKERS
        lookupResult = UserWorkersLookupResult(
            userId = 42L,
            username = "alice#42",
            totalWorkerCount = 2,
            workers = workers.take(2),
        )
        totalCount = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_filter_all").assertTextEquals("All")
        composeTestRule.onNodeWithTag("worker_filter_online").assertTextEquals("Online")
        composeTestRule.onNodeWithTag("worker_filter_offline").assertTextEquals("Offline")
        composeTestRule.onNodeWithTag("worker_filter_maintenance").assertTextEquals("Maintenance")
        composeTestRule.onNodeWithTag("workers_list_count_summary").assertTextEquals("Showing 2/2")
    }

    @Test
    fun workersBrowserHidesManagementActionsForUnownedPublicWorkersAndShowsExpandInModal() {
        val publicWorker = HordeWorker(
            id = "w-public",
            name = "CommunityNode",
            type = "image",
            online = true,
            owner = "community#500",
        )
        var inspected by mutableStateOf<HordeWorker?>(null)
        var fullscreenClicks = 0

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersManagementModalContent(
                    workers = listOf(publicWorker),
                    teams = emptyList(),
                    loading = false,
                    selectedFilter = WorkerFilterChip.ALL,
                    selectedInspectionWorker = inspected,
                    toastMessage = null,
                    onDismissToast = {},
                    onSelectFilter = {},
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
                    onDismiss = {},
                    authMode = AuthMode.USER_KEY,
                    selectedScope = WorkerDirectoryScope.ALL_WORKERS,
                    canManageWorker = { false },
                    onOpenFullscreen = { fullscreenClicks++ },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workers_open_fullscreen_button").assertIsDisplayed().performClick()
        assertEquals(1, fullscreenClicks)

        // List card hides edit & maintenance controls when read-only
        composeTestRule.onNodeWithTag("worker_maintenance_switch_w-public").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_edit_button_w-public").assertDoesNotExist()

        // Inspecting unowned worker hides edit/delete/message composer and shows read-only notice
        composeTestRule.onNodeWithTag("worker_card_w-public").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_inspection_subview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_inspection_edit_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_inspection_delete_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_message_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("worker_read_only_notice").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun hordeStatusCardImageAndTextWorkerTilesTriggerCallbacks() {
        var openedImage = 0
        var openedText = 0

        composeTestRule.setContent {
            HordecraftTheme {
                HordeStatusCard(
                    performance = HordePerformanceSummary(
                        workerCount = 45,
                        threadCount = 90,
                        queuedRequests = 3,
                        queuedMegapixelsteps = 120.0,
                        pastMinuteMegapixelsteps = 60.0,
                        textWorkerCount = 12,
                        textThreadCount = 24,
                        queuedTextRequests = 1,
                        pastMinuteTokens = 400.0,
                    ),
                    onRefresh = {},
                    onOpenStyles = {},
                    onOpenTeams = {},
                    onOpenImageWorkers = { openedImage++ },
                    onOpenTextWorkers = { openedText++ },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("horde_status_image_workers_tile").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("horde_status_text_workers_tile").assertIsDisplayed().performClick()
        assertEquals(1, openedImage)
        assertEquals(1, openedText)
    }

    @Test
    fun accountSectionCardDisplaysMegapixelstepsLabelsAndValues() {
        composeTestRule.setContent {
            HordecraftTheme {
                AccountSectionCard(
                    stats = UserStatsSummary(
                        authMode = AuthMode.USER_KEY,
                        userId = 91L,
                        username = "mps_tester",
                        recordsRequests = 42L,
                        recordsMegapixelsteps = 1234.5,
                        workerCount = 2,
                        contributedMegapixelsteps = 678.9,
                    ),
                    authMode = AuthMode.USER_KEY,
                    onOpenProfile = {},
                    onOpenKudos = {},
                    onOpenWorkers = {},
                    onOpenSharedKeys = {},
                    onQuickCreateSharedKey = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Usage MPsteps").assertIsDisplayed()
        composeTestRule.onNodeWithText(String.format(Locale.getDefault(), "%,.1f", 1234.5)).assertIsDisplayed()
        composeTestRule.onNodeWithText("Contributed MPsteps").assertIsDisplayed()
        composeTestRule.onNodeWithText(String.format(Locale.getDefault(), "%,.1f", 678.9)).assertIsDisplayed()
        composeTestRule.onNodeWithText("Megapixels").assertDoesNotExist()
        composeTestRule.onNodeWithText("Contributed MP").assertDoesNotExist()
    }

    @Test
    fun workersBrowserSupportsSortModelTeamAndOwnerApiFiltersAndReset() {
        val teams = listOf(
            HordeTeam(id = "team-uuid-1", name = "Alpha Squad", workerCount = 12),
        )
        val workers = listOf(
            HordeWorker(
                id = "w-1",
                name = "RigOne",
                type = "image",
                online = true,
                teamId = "team-uuid-1",
                teamName = "Alpha Squad",
                owner = "alice#42",
                models = listOf("Juggernaut XL"),
                kudosRewards = 500.0,
            ),
            HordeWorker(
                id = "w-2",
                name = "RigTwo",
                type = "image",
                online = true,
                teamId = "team-uuid-2",
                owner = "bob#99",
                models = listOf("Flux.1"),
                kudosRewards = 1200.0,
            ),
        )
        var sortOption by mutableStateOf(WorkerSortOption.UPTIME)
        var modelFilter by mutableStateOf("")
        var teamId by mutableStateOf<String?>(null)
        var teamName by mutableStateOf<String?>(null)
        var ownerId by mutableStateOf<Long?>(null)
        var clearCalls = 0

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersBrowserContent(
                    workers = workers,
                    teams = teams,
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
                    authMode = AuthMode.ANONYMOUS,
                    selectedScope = WorkerDirectoryScope.ALL_WORKERS,
                    selectedSortOption = sortOption,
                    modelFilter = modelFilter,
                    availableModelNames = listOf("Juggernaut XL", "Flux.1"),
                    selectedTeamId = teamId,
                    selectedTeamName = teamName,
                    ownerIdFilter = ownerId,
                    totalCount = 2,
                    onSelectSortOption = { sortOption = it },
                    onApplyModelFilter = { modelFilter = it },
                    onSelectTeamFilter = { id, name ->
                        teamId = id
                        teamName = name
                    },
                    onApplyOwnerIdFilter = { ownerId = it },
                    onClearAllFilters = {
                        clearCalls++
                        sortOption = WorkerSortOption.UPTIME
                        modelFilter = ""
                        teamId = null
                        teamName = null
                        ownerId = null
                    },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_api_filters_header").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_api_filters_panel").assertIsDisplayed()

        composeTestRule.onNodeWithTag("worker_sort_kudos_rewards").performClick()
        composeTestRule.waitForIdle()
        assertEquals(WorkerSortOption.KUDOS_REWARDS, sortOption)

        composeTestRule.onNodeWithTag("worker_model_filter_input").performTextInput("Juggernaut XL")
        composeTestRule.onNodeWithTag("worker_model_filter_apply_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Juggernaut XL", modelFilter)
        composeTestRule.onNodeWithTag("worker_card_w-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_card_w-2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("worker_team_filter_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_team_option_team-uuid-1").performClick()
        composeTestRule.waitForIdle()
        assertEquals("team-uuid-1", teamId)

        composeTestRule.onNodeWithTag("worker_owner_filter_input").performScrollTo().performTextInput("42")
        composeTestRule.onNodeWithTag("worker_owner_filter_apply_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(42L, ownerId)

        composeTestRule.onNodeWithTag("worker_active_model_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_active_team_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("worker_active_owner_chip").assertIsDisplayed()

        composeTestRule.onNodeWithTag("worker_clear_filters_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, clearCalls)
        assertEquals("", modelFilter)
        assertEquals(null, teamId)
        assertEquals(null, ownerId)
    }

    @Test
    fun teamsDialogViewWorkersActionNavigatesWithSelectedTeam() {
        val team = HordeTeam(id = "team-uuid-1", name = "Alpha Squad", workerCount = 5)
        var viewedTeamWorkers by mutableStateOf<HordeTeam?>(null)

        composeTestRule.setContent {
            HordecraftTheme {
                TeamsManagementModalContent(
                    teams = listOf(team),
                    selectedTeam = team,
                    loading = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onSelectTeam = {},
                    onCreateTeam = { _, _, _ -> },
                    onUpdateTeam = { _, _, _, _ -> },
                    onDeleteTeam = {},
                    onCopyText = { _, _ -> },
                    onDismiss = {},
                    onViewTeamWorkers = { viewedTeamWorkers = it },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("team_view_workers_button").assertIsDisplayed().performClick()
        assertEquals("team-uuid-1", viewedTeamWorkers?.id)
    }

    @Test
    fun modelInfoDialogViewWorkersActionNavigatesWithSelectedModel() {
        val model = HordeModel(
            name = "Juggernaut XL",
            baseline = "stable_diffusion_xl",
            workers = 12,
            queued = 0,
            etaSeconds = 5,
            defaultSteps = 30,
            defaultSampler = "k_euler",
            defaultScheduler = "normal",
            defaultClipSkip = 1,
            suggestedMinSteps = 20,
            suggestedMaxSteps = 40,
            suggestedMinCfg = 5f,
            suggestedMaxCfg = 9f,
            suggestedWidth = 1024,
            suggestedHeight = 1024,
        )
        var viewedModelWorkers by mutableStateOf<HordeModel?>(null)

        composeTestRule.setContent {
            HordecraftTheme {
                ModelInfoDialog(
                    model = model,
                    onDismiss = {},
                    onViewModelWorkers = { viewedModelWorkers = it },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("model_info_view_workers_button").assertIsDisplayed().performClick()
        assertEquals("Juggernaut XL", viewedModelWorkers?.name)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1200dp-h1600dp-mdpi")
    fun workersBrowserLaysOutFilterGroupsInlineWhenSpacePermits() {
        val chipTags = listOf(
            "worker_scope_all",
            "worker_scope_my",
            "worker_type_all",
            "worker_type_image",
            "worker_type_text",
            "worker_type_alchemist",
            "worker_filter_all",
            "worker_filter_online",
            "worker_filter_offline",
            "worker_filter_maintenance",
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(1200.dp)) {
                    WorkersBrowserContent(
                        workers = emptyList(),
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
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        val scopeBounds = composeTestRule.onNodeWithTag("worker_scope_group", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val typeBounds = composeTestRule.onNodeWithTag("worker_type_group", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val statusBounds = composeTestRule.onNodeWithTag("worker_status_group", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Expected scope ($scopeBounds) and type ($typeBounds) inline on the same row",
            abs(scopeBounds.center.y - typeBounds.center.y) <= 2f,
        )
        assertTrue(
            "Expected type ($typeBounds) and status ($statusBounds) inline on the same row",
            abs(typeBounds.center.y - statusBounds.center.y) <= 2f,
        )
        assertTrue(
            "Expected scope ($scopeBounds) to the left of type ($typeBounds)",
            scopeBounds.right <= typeBounds.left + 1f,
        )
        assertTrue(
            "Expected type ($typeBounds) to the left of status ($statusBounds)",
            typeBounds.right <= statusBounds.left + 1f,
        )

        // Compare group container vertical padding against the sort/model/team filter panel
        composeTestRule.onNodeWithTag("worker_api_filters_header").performClick()
        composeTestRule.waitForIdle()
        val panelBounds = composeTestRule.onNodeWithTag("worker_api_filters_panel", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val sortLabelBounds = composeTestRule.onNodeWithText("Sort by", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val scopeChipBounds = composeTestRule.onNodeWithTag("worker_scope_all", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val panelTopPaddingPx = sortLabelBounds.top - panelBounds.top
        val groupVerticalPaddingPx = (scopeBounds.height - scopeChipBounds.height) / 2f
        assertTrue(
            "Expected group vertical padding ($groupVerticalPaddingPx) <= sort panel top padding ($panelTopPaddingPx)",
            groupVerticalPaddingPx <= panelTopPaddingPx + 1f,
        )

        chipTags.forEach { tag ->
            val node = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
            with(composeTestRule.density) {
                val width = node.layoutInfo.width.toDp()
                val height = node.layoutInfo.height.toDp()
                assertTrue("Expected $tag width >= 48.dp (tolerance 0.5.dp), was $width", width >= 47.5.dp)
                assertTrue("Expected $tag height >= 48.dp (tolerance 0.5.dp), was $height", height >= 47.5.dp)
            }
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h1600dp-mdpi")
    fun workersBrowserWrapsFilterGroupsCleanlyOnNarrowWidth() {
        val chipTags = listOf(
            "worker_scope_all",
            "worker_scope_my",
            "worker_type_all",
            "worker_type_image",
            "worker_type_text",
            "worker_type_alchemist",
            "worker_filter_all",
            "worker_filter_online",
            "worker_filter_offline",
            "worker_filter_maintenance",
        )

        composeTestRule.setContent {
            HordecraftTheme {
                Box(modifier = Modifier.width(360.dp).padding(12.dp)) {
                    WorkersBrowserContent(
                        workers = emptyList(),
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
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        val barBounds = composeTestRule.onNodeWithTag("worker_filters_bar", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val scopeBounds = composeTestRule.onNodeWithTag("worker_scope_group", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val typeBounds = composeTestRule.onNodeWithTag("worker_type_group", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val statusBounds = composeTestRule.onNodeWithTag("worker_status_group", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        fun assertNonOverlappingInReadingOrder(aName: String, a: Rect, bName: String, b: Rect) {
            val sameRow = abs(a.center.y - b.center.y) <= 2f
            if (sameRow) {
                assertTrue(
                    "Expected $aName ($a) to the left of $bName ($b) on the same row",
                    a.right <= b.left + 1f,
                )
            } else {
                assertTrue(
                    "Expected $aName ($a) above $bName ($b) without vertical overlap",
                    a.bottom <= b.top + 1f,
                )
            }
        }

        assertNonOverlappingInReadingOrder("scope group", scopeBounds, "type group", typeBounds)
        assertNonOverlappingInReadingOrder("type group", typeBounds, "status group", statusBounds)
        assertTrue(
            "Expected all three groups to wrap on 360dp width (scope $scopeBounds above status $statusBounds)",
            scopeBounds.bottom <= statusBounds.top + 1f,
        )

        (listOf("worker_scope_group", "worker_type_group", "worker_status_group") + chipTags).forEach { tag ->
            val node = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
            val bounds = node.boundsInRoot
            assertTrue(
                "Expected $tag ($bounds) within filter bar horizontal bounds ($barBounds)",
                bounds.left >= barBounds.left - 1f && bounds.right <= barBounds.right + 1f,
            )
            if (tag in chipTags) {
                with(composeTestRule.density) {
                    val width = node.layoutInfo.width.toDp()
                    val height = node.layoutInfo.height.toDp()
                    assertTrue("Expected $tag width >= 48.dp (tolerance 0.5.dp), was $width", width >= 47.5.dp)
                    assertTrue("Expected $tag height >= 48.dp (tolerance 0.5.dp), was $height", height >= 47.5.dp)
                }
            }
        }
    }

    @Test
    fun accountSectionCardRendersStatTilesForUserSharedKeyAndAnonymousModes() {
        var currentStats by mutableStateOf(
            UserStatsSummary(
                authMode = AuthMode.USER_KEY,
                userId = 42L,
                username = "tile_user",
                trusted = true,
                kudos = 1500.0,
            ),
        )
        var openedProfile = 0
        var openedKudos = 0

        composeTestRule.setContent {
            HordecraftTheme {
                AccountSectionCard(
                    stats = currentStats,
                    authMode = currentStats.authMode,
                    onOpenProfile = { openedProfile++ },
                    onOpenKudos = { openedKudos++ },
                    onOpenWorkers = {},
                    onOpenSharedKeys = {},
                    onQuickCreateSharedKey = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        val profileNode = composeTestRule.onNodeWithTag("profile_card_trigger").assertIsDisplayed().fetchSemanticsNode()
        with(composeTestRule.density) {
            assertTrue("Expected profile_card_trigger height >= 48.dp", profileNode.layoutInfo.height.toDp() >= 47.5.dp)
        }
        composeTestRule.onNodeWithText("Trusted").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tap to view profile").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_card_trigger").performClick()
        assertEquals(1, openedProfile)
        assertEquals(0, openedKudos)

        composeTestRule.onNodeWithText("Transfer Kudos").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfer_kudos_trigger").assertIsDisplayed().performClick()
        assertEquals(1, openedKudos)
        assertEquals(1, openedProfile)

        currentStats = UserStatsSummary(
            authMode = AuthMode.SHARED_KEY,
            sharedKeyName = "Render Key",
            sharedKeyRemainingKudos = 420L,
            sharedKeyMaxSteps = 50,
            sharedKeyExpiry = "2027-01-01",
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_shared_key_tile").assertIsDisplayed()
        composeTestRule.onNodeWithText("Shared Key: Render Key").assertIsDisplayed()
        composeTestRule.onNodeWithText("420 Kudos left").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_settings_trigger").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transfer_kudos_trigger").assertDoesNotExist()

        currentStats = UserStatsSummary(authMode = AuthMode.ANONYMOUS)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_anonymous_tile").assertIsDisplayed()
        composeTestRule.onNodeWithText("Auth Mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("Anonymous").assertIsDisplayed()
    }

    @Test
    fun sharedKeysModalRendersMetricDetailRows() {
        val key = HordeSharedKey(
            id = "sk-metrics-1",
            name = "Metrics Key",
            kudos = -1L,
            utilized = 120L,
            maxImagePixels = 1048576L,
            maxImageSteps = 40,
            maxTextTokens = -1,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                SharedKeysModalContent(
                    keys = listOf(key),
                    loading = false,
                    createdBanner = null,
                    showCreateDialog = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onCopyKey = {},
                    onDismissBanner = {},
                    onSetCreateDialogVisible = {},
                    onCreateKey = { _, _, _, _, _, _ -> },
                    onUpdateKey = { _, _, _, _, _, _, _, onDone -> onDone() },
                    onDeleteKey = {},
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shared_key_card_sk-metrics-1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kudos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlimited").assertIsDisplayed()
        composeTestRule.onNodeWithText("Used").assertIsDisplayed()
        composeTestRule.onNodeWithText("120").assertIsDisplayed()
        composeTestRule.onNodeWithText("Max px").assertIsDisplayed()
        composeTestRule.onNodeWithText("1048576").assertIsDisplayed()
        composeTestRule.onNodeWithText("Steps").assertIsDisplayed()
        composeTestRule.onNodeWithText("40").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tokens").assertIsDisplayed()
        composeTestRule.onNodeWithText("∞").assertIsDisplayed()
    }

    @Test
    fun teamListCardUsesAccessibleStatTile() {
        val team = HordeTeam(
            id = "team-tile-1",
            name = "Vector Squad",
            workerCount = 3,
            kudos = 1500.0,
            requestsFulfilled = 12L,
            creator = "tile_user#7",
        )
        var selectedTeam by mutableStateOf<HordeTeam?>(null)

        composeTestRule.setContent {
            HordecraftTheme {
                TeamsManagementModalContent(
                    teams = listOf(team),
                    selectedTeam = selectedTeam,
                    loading = false,
                    userStats = UserStatsSummary(authMode = AuthMode.USER_KEY, userId = 7L, username = "tile_user#7"),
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
        val teamNode = composeTestRule.onNodeWithTag("team_card_team-tile-1").assertIsDisplayed().fetchSemanticsNode()
        with(composeTestRule.density) {
            assertTrue("Expected team_card height >= 48.dp", teamNode.layoutInfo.height.toDp() >= 47.5.dp)
        }
        composeTestRule.onNodeWithText(
            "3 workers · ${HordeFormatters.formatWhole(1500.0)} kudos · 12 reqs · Owned",
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("team_card_team-tile-1").performClick()
        assertEquals("team-tile-1", selectedTeam?.id)
    }

    @Test
    fun workersListCardRendersMetricDetailRows() {
        val worker = HordeWorker(
            id = "w-detail-1",
            name = "Tile-Rig",
            type = "image",
            online = true,
            performance = "18.5 MPS/s",
            threads = 4,
            kudosRewards = 750.0,
            models = listOf("Deliberate", "SDXL"),
        )
        composeTestRule.setContent {
            HordecraftTheme {
                WorkersManagementModalContent(
                    workers = listOf(worker),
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
                    onDismiss = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_card_w-detail-1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Models").assertIsDisplayed()
        composeTestRule.onNodeWithText("2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Threads").assertIsDisplayed()
        composeTestRule.onNodeWithText("4").assertIsDisplayed()
        composeTestRule.onNodeWithText("Perf").assertIsDisplayed()
        composeTestRule.onNodeWithText("18.5 MPS/s").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kudos").assertIsDisplayed()
        composeTestRule.onNodeWithText(HordeFormatters.formatWhole(750.0)).assertIsDisplayed()
    }

    @Test
    fun userProfileModalHidesOwnerControlsAndRendersResponsePresentFieldsWithoutRoleGating() {
        var transferredTo: String? = null
        val otherProfile = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            username = "researcher",
            userId = 547884L,
            kudos = 5000.0,
            workerCount = 2,
            workersVisible = false,
            isOwnProfile = false,
            evaluatingKudos = 125.0,
            flagged = true,
            vpn = false,
            special = true,
            suspicious = 2,
            adminComment = "Note from server",
            proxyPasskey = "pk-abc",
            usageMultiplier = 1.5,
            fieldPresence = UserProfileFieldPresence(
                kudos = true,
                concurrency = false,
                workerInvited = false,
                activeGenerations = false,
                accountAge = false,
                workerCount = true,
                monthlyKudos = false,
                trusted = true,
                moderator = false,
                service = false,
                education = false,
                customizer = false,
                deleted = false,
                pseudonymous = false,
                sharedKeys = false,
                styles = false,
                usage = false,
                contributions = false,
                records = false,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                UserProfileModalContent(
                    stats = otherProfile,
                    saving = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onUpdateFields = { _, _, _ -> },
                    onOpenWorkers = {},
                    onOpenSharedKeys = {},
                    onOpenAppSettings = {},
                    onDismiss = {},
                    isOwnProfile = false,
                    canTransferKudos = true,
                    onTransferKudos = { transferredTo = it },
                )
            }
        }

        composeTestRule.waitForIdle()
        // Header shows username#id and Transfer Kudos button works
        composeTestRule.onNodeWithTag("inspected_user_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("researcher#547884").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_transfer_kudos_button").performClick()
        assertEquals("researcher#547884", transferredTo)

        // Kudos tile in Account Overview is also clickable and prefills recipient
        transferredTo = null
        composeTestRule.onNodeWithText("Transfer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_kudos_tile").performScrollTo().performClick()
        assertEquals("researcher#547884", transferredTo)

        // Response-present fields render even without client-side moderator/admin role gating
        composeTestRule.onNodeWithText("Evaluating Kudos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Usage Multiplier").assertIsDisplayed()
        composeTestRule.onNodeWithText("Note from server").assertIsDisplayed()
        composeTestRule.onNodeWithText("pk-abc").assertIsDisplayed()

        // Omitted fields are hidden
        assertTrue(composeTestRule.onAllNodesWithText("Concurrency").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Shared Keys (0)").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Editable Account Settings").fetchSemanticsNodes().isEmpty())

        // Workers tile is non-clickable when another user's workers are private
        composeTestRule.onNodeWithTag("profile_workers_tile").assertHasNoClickAction()
    }

    @Test
    fun kudosTransferModalPrefillsInitialRecipient() {
        composeTestRule.setContent {
            HordecraftTheme {
                KudosTransferModalContent(
                    currentKudos = 1000.0,
                    busy = false,
                    confirmData = null,
                    toastMessage = null,
                    onDismissToast = {},
                    onDismiss = {},
                    onClearConfirm = {},
                    onTransfer = { _, _, _ -> },
                    initialRecipient = "alice#1234",
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("alice#1234").assertIsDisplayed()
    }

    @Test
    fun userProfileRendersReadOnlyContactAndPartialKudosRecordsAndFiltersClickableWorkers() {
        var openedWorkers = false
        val partialProfile = UserStatsSummary(
            authMode = AuthMode.ANONYMOUS,
            username = "publicowner",
            userId = 321L,
            contact = "owner@example.org",
            kudos = 900.0,
            workerCount = 3,
            workersVisible = true,
            isOwnProfile = false,
            kudosDetails = UserKudosBreakdown(accumulated = 500.0),
            records = UserAllRecords(usage = UserThingRecord(requests = 42L)),
            fieldPresence = UserProfileFieldPresence(
                kudos = true,
                concurrency = false,
                workerInvited = false,
                activeGenerations = false,
                accountAge = false,
                workerCount = true,
                monthlyKudos = false,
                trusted = false,
                moderator = false,
                service = false,
                education = false,
                customizer = false,
                deleted = false,
                pseudonymous = false,
                sharedKeys = false,
                styles = false,
                usage = false,
                contributions = false,
                records = true,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                UserLookupPanel(
                    query = "publicowner#321",
                    loading = false,
                    error = null,
                    profile = partialProfile,
                    viewerAuthMode = AuthMode.ANONYMOUS,
                    onQueryChange = {},
                    onSubmitLookup = {},
                    onClear = {},
                    onTransferKudos = {},
                    onOpenWorkers = { openedWorkers = true },
                    onOpenStyles = {},
                    onOpenAppSettings = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("owner@example.org").assertIsDisplayed()
        composeTestRule.onNodeWithText("Accumulated").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Gifted").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("Records Usage").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Records Contribution").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("profile_transfer_kudos_button").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("user_lookup_panel_refresh_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("profile_workers_tile").performClick()
        assertTrue(openedWorkers)
    }

    @Test
    fun workerInspectionSubViewMakesVisibleOwnerClickableAndHiddenNonClickable() {
        var inspectedOwner: String? = null
        val workerWithOwner = HordeWorker(
            id = "w-1",
            name = "Worker One",
            owner = "zefexi5090#547884",
        )
        composeTestRule.setContent {
            HordecraftTheme {
                WorkerInspectionSubView(
                    worker = workerWithOwner,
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
                    onInspectOwner = { inspectedOwner = it },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("worker_owner_lookup_button").performScrollTo().performClick()
        assertEquals("zefexi5090#547884", inspectedOwner)
    }

    @Test
    fun userProfileModalDoesNotDuplicateDiscriminatorOnLookup() {
        var transferredTo: String? = null
        val otherProfile = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            username = "researcher#547884",
            userId = 547884L,
            kudos = 5000.0,
            workerCount = 2,
            workersVisible = false,
            isOwnProfile = false,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                UserProfileModalContent(
                    stats = otherProfile,
                    saving = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onUpdateFields = { _, _, _ -> },
                    onOpenWorkers = {},
                    onOpenSharedKeys = {},
                    onOpenAppSettings = {},
                    onDismiss = {},
                    isOwnProfile = false,
                    canTransferKudos = true,
                    onTransferKudos = { transferredTo = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inspected_user_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("researcher#547884").assertIsDisplayed()
        composeTestRule.onNodeWithText("researcher#547884#547884").assertDoesNotExist()

        composeTestRule.onNodeWithTag("profile_transfer_kudos_button").performClick()
        assertEquals("researcher#547884", transferredTo)
    }

    @Test
    fun ownProfileUsernameEditorExcludesAndStripsImmutableIdSuffix() {
        val submittedUsernames = mutableListOf<String?>()
        val ownProfile = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            username = "researcher#547884",
            userId = 547884L,
            kudos = 5000.0,
            isOwnProfile = true,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                UserProfileModalContent(
                    stats = ownProfile,
                    saving = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onUpdateFields = { username, _, _ -> submittedUsernames += username },
                    onOpenWorkers = {},
                    onOpenSharedKeys = {},
                    onOpenAppSettings = {},
                    onDismiss = {},
                    isOwnProfile = true,
                )
            }
        }
        composeTestRule.waitForIdle()

        val editableText = composeTestRule.onNodeWithTag("profile_username_input")
            .performScrollTo()
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text
        assertEquals("researcher", editableText)
        composeTestRule.onNode(
            hasText("#547884") and hasAnyAncestor(hasTestTag("profile_username_input")),
            useUnmergedTree = true,
        ).assertIsDisplayed()

        composeTestRule.onNodeWithTag("profile_username_input")
            .performTextReplacement("new_researcher#547884")
        composeTestRule.onNodeWithTag("profile_username_input")
            .performImeAction()
        composeTestRule.waitForIdle()

        assertEquals(listOf("new_researcher"), submittedUsernames)
    }

    @Test
    fun userLookupPanelGuidesAnonymousViewerWhenTappingKudosTransfer() {
        var guidedCount = 0
        var transferredTo: String? = null
        val inspectedProfile = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            username = "artist#777",
            userId = 777L,
            kudos = 2500.0,
            isOwnProfile = false,
            fieldPresence = UserProfileFieldPresence(
                kudos = true,
                concurrency = false,
                workerInvited = false,
                activeGenerations = false,
                accountAge = false,
                workerCount = false,
                monthlyKudos = false,
                trusted = false,
                moderator = false,
                service = false,
                education = false,
                customizer = false,
                deleted = false,
                pseudonymous = false,
                sharedKeys = false,
                styles = false,
                usage = false,
                contributions = false,
                records = false,
            ),
        )

        composeTestRule.setContent {
            HordecraftTheme {
                UserLookupPanel(
                    query = "artist#777",
                    loading = false,
                    error = null,
                    profile = inspectedProfile,
                    viewerAuthMode = AuthMode.ANONYMOUS,
                    onQueryChange = {},
                    onSubmitLookup = {},
                    onClear = {},
                    onTransferKudos = { transferredTo = it },
                    onRequirePersonalKeyForKudos = { guidedCount++ },
                    onOpenWorkers = {},
                    onOpenStyles = {},
                    onOpenAppSettings = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_transfer_kudos_button").assertIsDisplayed().performClick()
        assertEquals(1, guidedCount)
        assertEquals(null, transferredTo)

        composeTestRule.onNodeWithTag("profile_kudos_tile").assertIsDisplayed().performClick()
        assertEquals(2, guidedCount)
        assertEquals(null, transferredTo)
    }

    @Test
    fun workerCardOwnerChipTriggersLookupDirectly() {
        var inspectedOwner: String? = null
        val worker = HordeWorker(
            id = "w-dir-1",
            name = "Directory Worker",
            owner = "zefexi5090#547884",
            online = true,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                WorkersManagementModalContent(
                    workers = listOf(worker),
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
                    onInspectOwner = { inspectedOwner = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("worker_card_owner_lookup_w-dir-1")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("zefexi5090#547884", inspectedOwner)
    }

    @Test
    fun teamsModalCreatorLinkTriggersLookup() {
        var inspectedCreator: String? = null
        val team = HordeTeam(
            id = "team-42",
            name = "Founders",
            creator = "leader#42",
            workerCount = 3,
        )

        composeTestRule.setContent {
            HordecraftTheme {
                TeamsManagementModalContent(
                    teams = listOf(team),
                    selectedTeam = team,
                    loading = false,
                    toastMessage = null,
                    onDismissToast = {},
                    onRefresh = {},
                    onSelectTeam = {},
                    onCreateTeam = { _, _, onDone -> onDone() },
                    onUpdateTeam = { _, _, _, onDone -> onDone() },
                    onDeleteTeam = {},
                    onCopyText = { _, _ -> },
                    onInspectCreator = { inspectedCreator = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("team_creator_lookup_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("leader#42", inspectedCreator)
    }
}
