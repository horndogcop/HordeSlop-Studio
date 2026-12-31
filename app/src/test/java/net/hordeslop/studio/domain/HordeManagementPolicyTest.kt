package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HordeManagementPolicyTest {

    @Test
    fun parseKudosRecipientStripsUsernameHashPrefix() {
        assertEquals("12345", HordeManagementPolicy.parseKudosRecipient("artist#12345"))
        assertEquals("999", HordeManagementPolicy.parseKudosRecipient("weird#name#999"))
        assertEquals("42", HordeManagementPolicy.parseKudosRecipient("  42  "))
        assertEquals("", HordeManagementPolicy.parseKudosRecipient("   "))
    }

    @Test
    fun shouldConfirmLargeKudosTransferWhenOver1000OrOver5Percent() {
        assertFalse(HordeManagementPolicy.shouldConfirmLargeKudosTransfer(0L, 10_000.0))
        assertFalse(HordeManagementPolicy.shouldConfirmLargeKudosTransfer(500L, 10_000.0))
        assertFalse(HordeManagementPolicy.shouldConfirmLargeKudosTransfer(1000L, 20_000.0))
        assertTrue(HordeManagementPolicy.shouldConfirmLargeKudosTransfer(1001L, 100_000.0))
        assertTrue(HordeManagementPolicy.shouldConfirmLargeKudosTransfer(60L, 1_000.0))
        assertFalse(HordeManagementPolicy.shouldConfirmLargeKudosTransfer(50L, 1_000.0))
    }

    @Test
    fun computeExpiryDaysReturnsNullForUnsetOrPastAndCeilsFutureDays() {
        val now = 1_700_000_000_000L
        assertNull(HordeManagementPolicy.computeExpiryDaysFromEpochMillis(null, now))
        assertNull(HordeManagementPolicy.computeExpiryDaysFromEpochMillis(now, now))
        assertNull(HordeManagementPolicy.computeExpiryDaysFromEpochMillis(now - 1_000L, now))
        assertEquals(1, HordeManagementPolicy.computeExpiryDaysFromEpochMillis(now + 3_600_000L, now))
        assertEquals(2, HordeManagementPolicy.computeExpiryDaysFromEpochMillis(now + 90_000_000L, now))
    }

    @Test
    fun evaluateSharedKeyExpiryDetectsExpiredSoonAndValidDates() {
        val now = 1_700_000_000_000L // 2023-11-14T22:13:20Z
        val none = HordeManagementPolicy.evaluateSharedKeyExpiry(null, now)
        assertEquals("No expiration", none.displayLabel)
        assertFalse(none.isExpired)
        assertFalse(none.isExpiringSoon)

        val expired = HordeManagementPolicy.evaluateSharedKeyExpiry("2023-11-10T00:00:00+00:00", now)
        assertTrue(expired.isExpired)
        assertFalse(expired.isExpiringSoon)

        val soon = HordeManagementPolicy.evaluateSharedKeyExpiry("2023-11-17T00:00:00+00:00", now)
        assertFalse(soon.isExpired)
        assertTrue(soon.isExpiringSoon)

        val far = HordeManagementPolicy.evaluateSharedKeyExpiry("2024-01-15T00:00:00+00:00", now)
        assertFalse(far.isExpired)
        assertFalse(far.isExpiringSoon)
    }

    @Test
    fun validateWorkerRenameBlocksOnlineWorkersAndValidatesLength() {
        val onlineErr = HordeManagementPolicy.validateWorkerRename("ValidOfflineName", currentlyOnline = true)
        assertNotNull(onlineErr)
        assertTrue(onlineErr!!.contains("stop the worker", ignoreCase = true))

        assertNotNull(HordeManagementPolicy.validateWorkerRename("abc", currentlyOnline = false))
        assertNull(HordeManagementPolicy.validateWorkerRename("My GPU Worker", currentlyOnline = false))
    }

    @Test
    fun filterWorkersMatchesAllOnlineOfflineAndMaintenance() {
        val w1 = HordeWorker(id = "1", name = "A", online = true, maintenanceMode = false)
        val w2 = HordeWorker(id = "2", name = "B", online = true, maintenanceMode = true)
        val w3 = HordeWorker(id = "3", name = "C", online = false, maintenanceMode = false)
        val all = listOf(w1, w2, w3)

        assertEquals(listOf("1", "2", "3"), HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.ALL).map { it.id })
        assertEquals(listOf("1", "2"), HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.ONLINE).map { it.id })
        assertEquals(listOf("3"), HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.OFFLINE).map { it.id })
        assertEquals(listOf("2"), HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.MAINTENANCE).map { it.id })
    }

    @Test
    fun isTeamOwnedByUserOnlyAllowsCreatorWithPersonalKey() {
        val currentUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 1234L,
            username = "horndog#1234",
        )
        val ownedExact = HordeTeam(id = "t1", name = "My Team", creator = "horndog#1234")
        val ownedCaseInsensitive = HordeTeam(id = "t2", name = "My Team 2", creator = "HornDog#1234")
        val otherUserSamePrefix = HordeTeam(id = "t3", name = "Lookalike", creator = "horndog#9999")
        val otherUser = HordeTeam(id = "t4", name = "Someone Else", creator = "alice#555")
        val missingCreator = HordeTeam(id = "t5", name = "Unknown", creator = null)

        assertTrue(HordeManagementPolicy.isTeamOwnedByUser(ownedExact, currentUser))
        assertTrue(HordeManagementPolicy.isTeamOwnedByUser(ownedCaseInsensitive, currentUser))
        assertFalse(HordeManagementPolicy.isTeamOwnedByUser(otherUserSamePrefix, currentUser))
        assertFalse(HordeManagementPolicy.isTeamOwnedByUser(otherUser, currentUser))
        assertFalse(HordeManagementPolicy.isTeamOwnedByUser(missingCreator, currentUser))

        val baseOnlyUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 1234L,
            username = "horndog",
        )
        assertTrue(HordeManagementPolicy.isTeamOwnedByUser(ownedExact, baseOnlyUser))
        assertFalse(HordeManagementPolicy.isTeamOwnedByUser(otherUserSamePrefix, baseOnlyUser))

        val sharedKeyUser = currentUser.copy(authMode = AuthMode.SHARED_KEY)
        assertFalse(HordeManagementPolicy.isTeamOwnedByUser(ownedExact, sharedKeyUser))

        val anonymousUser = UserStatsSummary(authMode = AuthMode.ANONYMOUS)
        assertFalse(HordeManagementPolicy.isTeamOwnedByUser(ownedExact, anonymousUser))
    }

    @Test
    fun sortTeamsWithOwnedFirstPinsOwnedAndPreservesOrder() {
        val currentUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 1234L,
            username = "horndog#1234",
        )
        val other1 = HordeTeam(id = "t-other-1", name = "Alpha Public", creator = "alice#1")
        val owned1 = HordeTeam(id = "t-owned-1", name = "My First", creator = "horndog#1234")
        val missing = HordeTeam(id = "t-missing", name = "No Creator", creator = null)
        val owned2 = HordeTeam(id = "t-owned-2", name = "My Second", creator = "HornDog#1234")
        val other2 = HordeTeam(id = "t-other-2", name = "Zeta Public", creator = "horndog#9999")
        val mixed = listOf(other1, owned1, missing, owned2, other2)

        assertEquals(
            listOf("t-owned-1", "t-owned-2", "t-other-1", "t-missing", "t-other-2"),
            HordeManagementPolicy.sortTeamsWithOwnedFirst(mixed, currentUser).map { it.id },
        )

        val noOwnedList = listOf(other1, missing, other2)
        assertEquals(
            noOwnedList.map { it.id },
            HordeManagementPolicy.sortTeamsWithOwnedFirst(noOwnedList, currentUser).map { it.id },
        )

        val sharedKeyUser = currentUser.copy(authMode = AuthMode.SHARED_KEY)
        assertEquals(
            mixed.map { it.id },
            HordeManagementPolicy.sortTeamsWithOwnedFirst(mixed, sharedKeyUser).map { it.id },
        )

        val anonymousUser = UserStatsSummary(authMode = AuthMode.ANONYMOUS)
        assertEquals(
            mixed.map { it.id },
            HordeManagementPolicy.sortTeamsWithOwnedFirst(mixed, anonymousUser).map { it.id },
        )
    }

    @Test
    fun parseUserIdLookupQueryParsesNumericAndHandleForms() {
        assertEquals(12345L, HordeManagementPolicy.parseUserIdLookupQuery("12345"))
        assertEquals(12345L, HordeManagementPolicy.parseUserIdLookupQuery("#12345"))
        assertEquals(12345L, HordeManagementPolicy.parseUserIdLookupQuery("artist#12345"))
        assertEquals(999L, HordeManagementPolicy.parseUserIdLookupQuery("multi#part#999"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("0"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("-5"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("artist#"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("GPU-Worker-1"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("   "))
    }

    @Test
    fun canManageWorkerChecksAuthModeOwnershipAndModeratorStatus() {
        val ownWorker = HordeWorker(id = "w-own", name = "Mine", owner = "horndog#77")
        val idMatchedWorker = HordeWorker(id = "w-owner-id", name = "MineByOwner", owner = "horndog#77")
        val otherWorker = HordeWorker(id = "w-other", name = "PublicRig", owner = "someone#999")

        val ownerUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            workerIds = listOf("w-own"),
        )
        assertTrue(HordeManagementPolicy.canManageWorker(ownWorker, ownerUser))
        assertTrue(HordeManagementPolicy.canManageWorker(idMatchedWorker, ownerUser))
        assertTrue(HordeManagementPolicy.canManageWorker(otherWorker, ownerUser, myWorkerIds = setOf("w-other")))
        assertFalse(HordeManagementPolicy.canManageWorker(otherWorker, ownerUser))

        val modUser = ownerUser.copy(moderator = true)
        assertTrue(HordeManagementPolicy.isModeratorCapable(modUser))
        assertFalse(HordeManagementPolicy.isModeratorCapable(ownerUser))
        // Default OFF moderator mode does NOT grant management of third-party workers
        assertFalse(HordeManagementPolicy.canManageWorker(otherWorker, modUser))
        assertTrue(HordeManagementPolicy.canManageWorker(ownWorker, modUser))
        // Explicit active moderator mode unlocks third-party workers
        assertTrue(HordeManagementPolicy.canManageWorker(otherWorker, modUser, moderatorModeActive = true))
        assertTrue(HordeManagementPolicy.isWorkerOwnedByUser(ownWorker, modUser))
        assertFalse(HordeManagementPolicy.isWorkerOwnedByUser(otherWorker, modUser))

        val anonUser = UserStatsSummary(authMode = AuthMode.ANONYMOUS, moderator = true, workerIds = listOf("w-own"))
        assertFalse(HordeManagementPolicy.isModeratorCapable(anonUser))
        assertFalse(HordeManagementPolicy.canManageWorker(ownWorker, anonUser))
        assertFalse(HordeManagementPolicy.canManageWorker(otherWorker, anonUser, moderatorModeActive = true))

        val sharedUser = UserStatsSummary(authMode = AuthMode.SHARED_KEY, moderator = true, workerIds = listOf("w-own"))
        assertFalse(HordeManagementPolicy.isModeratorCapable(sharedUser))
        assertFalse(HordeManagementPolicy.canManageWorker(otherWorker, sharedUser, moderatorModeActive = true))
    }

    @Test
    fun canManageTeamRequiresExplicitModeratorActivationForUnownedTeams() {
        val ownTeam = HordeTeam(id = "t-own", name = "Mine", creator = "horndog#77")
        val otherTeam = HordeTeam(id = "t-other", name = "Community", creator = "someone#999")
        val modUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            moderator = true,
        )
        assertTrue(HordeManagementPolicy.canManageTeam(ownTeam, modUser))
        assertFalse(HordeManagementPolicy.canManageTeam(otherTeam, modUser))
        assertTrue(HordeManagementPolicy.canManageTeam(otherTeam, modUser, moderatorModeActive = true))

        val regularUser = modUser.copy(moderator = false)
        assertFalse(HordeManagementPolicy.canManageTeam(otherTeam, regularUser, moderatorModeActive = true))
        val anonUser = modUser.copy(authMode = AuthMode.ANONYMOUS)
        assertFalse(HordeManagementPolicy.canManageTeam(otherTeam, anonUser, moderatorModeActive = true))
    }

    @Test
    fun filterWorkersSupportsTypeFilterSearchQueryAndIgnoreSearchFlag() {
        val w1 = HordeWorker(
            id = "w-img",
            name = "PixelForge",
            type = "image",
            online = true,
            owner = "alice#10",
            models = listOf("SDXL 1.0"),
        )
        val w2 = HordeWorker(
            id = "w-txt",
            name = "ChatNode",
            type = "text",
            online = true,
            owner = "bob#20",
            models = listOf("Llama-3"),
        )
        val w3 = HordeWorker(
            id = "w-alch",
            name = "Interrogator",
            type = "interrogation",
            online = false,
            owner = "alice#10",
        )
        val all = listOf(w1, w2, w3)

        assertEquals(
            listOf("w-txt"),
            HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.ALL, WorkerTypeFilter.TEXT).map { it.id },
        )
        assertEquals(
            listOf("w-alch"),
            HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.ALL, WorkerTypeFilter.ALCHEMIST).map { it.id },
        )
        assertEquals(
            listOf("w-img"),
            HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.ALL, WorkerTypeFilter.ALL, "sdxl").map { it.id },
        )
        assertEquals(
            listOf("w-img", "w-alch"),
            HordeManagementPolicy.filterWorkers(all, WorkerFilterChip.ALL, WorkerTypeFilter.ALL, "alice#10").map { it.id },
        )
        assertEquals(
            listOf("w-img", "w-txt", "w-alch"),
            HordeManagementPolicy.filterWorkers(
                workers = all,
                statusChip = WorkerFilterChip.ALL,
                typeFilter = WorkerTypeFilter.ALL,
                searchQuery = "nonexistent",
                ignoreSearchFilter = true,
            ).map { it.id },
        )
    }

    @Test
    fun buildWorkersDirectoryQueryMapsAllApiFiltersAndSortOptions() {
        assertEquals(null, WorkerFilterChip.ALL.onlineApiValue)
        assertEquals(true, WorkerFilterChip.ONLINE.onlineApiValue)
        assertEquals(false, WorkerFilterChip.OFFLINE.onlineApiValue)
        assertEquals(null, WorkerFilterChip.MAINTENANCE.onlineApiValue)

        assertEquals(WorkerSortOption.UPTIME, WorkerSortOption.fromApiValue(null))
        assertEquals(WorkerSortOption.REQUESTS_FULFILLED, WorkerSortOption.fromApiValue("requests_fulfilled"))
        assertEquals(WorkerSortOption.KUDOS_REWARDS, WorkerSortOption.fromApiValue("kudos_rewards"))
        assertEquals(WorkerSortOption.NAME, WorkerSortOption.fromApiValue("name"))

        assertTrue(HordeManagementPolicy.isValidUuid("11111111-2222-3333-4444-555555555555"))
        assertFalse(HordeManagementPolicy.isValidUuid("not-a-uuid"))

        val longSearch = "rig-" + "x".repeat(120)
        val query = HordeManagementPolicy.buildWorkersDirectoryQuery(
            statusChip = WorkerFilterChip.ONLINE,
            typeFilter = WorkerTypeFilter.IMAGE,
            searchQuery = "  $longSearch  ",
            modelFilter = "  Juggernaut XL  ",
            teamIdFilter = "  11111111-2222-3333-4444-555555555555  ",
            ownerIdFilter = 42L,
            sortOption = WorkerSortOption.KUDOS_REWARDS,
        )
        assertEquals("image", query.type)
        assertEquals(100, query.nameContains?.length)
        assertEquals(true, query.online)
        assertEquals(42L, query.ownerId)
        assertEquals("11111111-2222-3333-4444-555555555555", query.teamId)
        assertEquals("Juggernaut XL", query.model)
        assertEquals("kudos_rewards", query.sort)

        // User ID search query should not be forwarded as `name_contains`
        val userQuery = HordeManagementPolicy.buildWorkersDirectoryQuery(
            statusChip = WorkerFilterChip.OFFLINE,
            searchQuery = "alice#99",
        )
        assertEquals(false, userQuery.online)
        assertNull(userQuery.nameContains)
    }

    @Test
    fun filterWorkersAndSortWorkersSupportModelTeamOwnerAndAllSortOrders() {
        val w1 = HordeWorker(
            id = "w-1",
            name = "ZuluNode",
            type = "image",
            online = true,
            teamId = "team-a",
            owner = "alice#10",
            models = listOf("SDXL 1.0", "Juggernaut XL"),
            uptimeSeconds = 1_000L,
            requestsFulfilled = 200L,
            kudosRewards = 500.0,
        )
        val w2 = HordeWorker(
            id = "w-2",
            name = "AlphaNode",
            type = "image",
            online = true,
            teamId = "team-b",
            owner = "bob#20",
            models = listOf("Flux.1"),
            uptimeSeconds = 5_000L,
            requestsFulfilled = 50L,
            kudosRewards = 9_000.0,
        )
        val w3 = HordeWorker(
            id = "w-3",
            name = "BetaNode",
            type = "image",
            online = false,
            teamId = "team-a",
            owner = "bob#20",
            models = listOf("SDXL 1.0"),
            uptimeSeconds = 2_500L,
            requestsFulfilled = 800L,
            kudosRewards = 1_200.0,
        )
        val all = listOf(w1, w2, w3)

        assertEquals(
            listOf("w-1", "w-3"),
            HordeManagementPolicy.filterWorkers(
                workers = all,
                statusChip = WorkerFilterChip.ALL,
                modelFilter = "sdxl 1.0",
            ).map { it.id },
        )
        assertEquals(
            listOf("w-1", "w-3"),
            HordeManagementPolicy.filterWorkers(
                workers = all,
                statusChip = WorkerFilterChip.ALL,
                teamIdFilter = "team-a",
            ).map { it.id },
        )
        assertEquals(
            listOf("w-2", "w-3"),
            HordeManagementPolicy.filterWorkers(
                workers = all,
                statusChip = WorkerFilterChip.ALL,
                ownerIdFilter = 20L,
            ).map { it.id },
        )
        assertEquals(
            listOf("w-2", "w-3", "w-1"),
            HordeManagementPolicy.sortWorkers(all, WorkerSortOption.UPTIME).map { it.id },
        )
        assertEquals(
            listOf("w-3", "w-1", "w-2"),
            HordeManagementPolicy.sortWorkers(all, WorkerSortOption.REQUESTS_FULFILLED).map { it.id },
        )
        assertEquals(
            listOf("w-2", "w-3", "w-1"),
            HordeManagementPolicy.sortWorkers(all, WorkerSortOption.KUDOS_REWARDS).map { it.id },
        )
        assertEquals(
            listOf("w-2", "w-3", "w-1"),
            HordeManagementPolicy.sortWorkers(all, WorkerSortOption.NAME).map { it.id },
        )
    }

    @Test
    fun formatUserHandleAvoidsDuplicatingNumericIdDiscriminator() {
        assertEquals("researcher#547884", HordeManagementPolicy.formatUserHandle("researcher#547884", 547884L))
        assertEquals("researcher#547884", HordeManagementPolicy.formatUserHandle("  researcher#547884  ", 547884L))
        assertEquals("researcher#547884", HordeManagementPolicy.formatUserHandle("researcher", 547884L))
        assertEquals("#547884", HordeManagementPolicy.formatUserHandle("", 547884L))
        assertEquals("#547884", HordeManagementPolicy.formatUserHandle(null, 547884L))
        assertEquals("alice#101", HordeManagementPolicy.formatUserHandle("alice#101", 0L))
        assertEquals("", HordeManagementPolicy.formatUserHandle(null, 0L))
        assertEquals("cool#name#12345", HordeManagementPolicy.formatUserHandle("cool#name#12345", 12345L))
        assertEquals("cool#name#12345", HordeManagementPolicy.formatUserHandle("cool#name", 12345L))
        assertEquals("User##12345", HordeManagementPolicy.formatUserHandle("User#", 12345L))
    }

    @Test
    fun extractEditableUsernameStripsImmutableIdDiscriminator() {
        assertEquals("researcher", HordeManagementPolicy.extractEditableUsername("researcher#547884", 547884L))
        assertEquals("researcher", HordeManagementPolicy.extractEditableUsername("  researcher#547884  ", 547884L))
        assertEquals("researcher", HordeManagementPolicy.extractEditableUsername("researcher#547884", 0L))
        assertEquals("researcher", HordeManagementPolicy.extractEditableUsername("researcher", 547884L))
        assertEquals("Alice", HordeManagementPolicy.extractEditableUsername("Alice #12345", 12345L))
        assertEquals("cool#name", HordeManagementPolicy.extractEditableUsername("cool#name#12345", 12345L))
        assertEquals("cool#name", HordeManagementPolicy.extractEditableUsername("cool#name", 12345L))
        assertEquals("User#", HordeManagementPolicy.extractEditableUsername("User#", 12345L))
        assertEquals("", HordeManagementPolicy.extractEditableUsername("#547884", 547884L))
        assertEquals("", HordeManagementPolicy.extractEditableUsername(null, 547884L))
        assertEquals("", HordeManagementPolicy.extractEditableUsername("   ", 547884L))
    }

    @Test
    fun canModerateUserRequiresPersonalModeratorKeyActiveModeAndValidTarget() {
        val modUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 77L,
            username = "horndog#77",
            moderator = true,
        )
        val regularUser = modUser.copy(moderator = false)
        val sharedMod = modUser.copy(authMode = AuthMode.SHARED_KEY)
        val anonMod = modUser.copy(authMode = AuthMode.ANONYMOUS)
        val targetUser = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 547884L,
            username = "target#547884",
        )
        val invalidTarget = targetUser.copy(userId = 0L)

        assertFalse(HordeManagementPolicy.canModerateUser(modUser, targetUser, moderatorModeActive = false))
        assertTrue(HordeManagementPolicy.canModerateUser(modUser, targetUser, moderatorModeActive = true))
        assertFalse(HordeManagementPolicy.canModerateUser(modUser, null, moderatorModeActive = true))
        assertFalse(HordeManagementPolicy.canModerateUser(modUser, invalidTarget, moderatorModeActive = true))
        assertFalse(HordeManagementPolicy.canModerateUser(regularUser, targetUser, moderatorModeActive = true))
        assertFalse(HordeManagementPolicy.canModerateUser(sharedMod, targetUser, moderatorModeActive = true))
        assertFalse(HordeManagementPolicy.canModerateUser(anonMod, targetUser, moderatorModeActive = true))
    }

    @Test
    fun validateUserModerationPatchEnforcesFieldBounds() {
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch()))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(username = "ab")))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(username = "x".repeat(101))))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(contact = "hi")))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(adminComment = "note")))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(kudosDelta = 0.0)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(kudosDelta = Double.NaN)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(concurrency = -1)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(concurrency = 501)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(proxiedConcurrency = 501)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(usageMultiplier = 0.05)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(usageMultiplier = 10.5)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(workerInvited = -1)))
        assertNotNull(HordeManagementPolicy.validateUserModerationPatch(UserModerationPatch(monthlyKudos = -5)))

        assertNull(
            HordeManagementPolicy.validateUserModerationPatch(
                UserModerationPatch(
                    username = "valid_name",
                    contact = "mod@example.com",
                    adminComment = "Reviewed worker setup",
                    kudosDelta = -250.0,
                    concurrency = 50,
                    proxiedConcurrency = 10,
                    usageMultiplier = 1.5,
                    workerInvited = 2,
                    monthlyKudos = 1000,
                ),
            ),
        )
    }

    @Test
    fun highImpactModerationReasonsIdentifiesSensitiveChangesAndSelfDemotion() {
        val target = UserStatsSummary(
            authMode = AuthMode.USER_KEY,
            userId = 500L,
            username = "inspected#500",
        )
        assertTrue(
            HordeManagementPolicy.highImpactModerationReasons(
                UserModerationPatch(concurrency = 40, adminComment = "Routine update", kudosDelta = 500.0),
                target,
                viewerUserId = 77L,
            ).isEmpty(),
        )

        val reasons = HordeManagementPolicy.highImpactModerationReasons(
            UserModerationPatch(
                flagged = true,
                moderator = false,
                filtered = true,
                kudosDelta = -100.0,
                resetSuspicion = true,
                generateProxyPasskey = true,
            ),
            target,
            viewerUserId = 500L,
        )
        assertTrue(reasons.any { it.contains("Flag account") })
        assertTrue(reasons.any { it.contains("YOUR OWN") })
        assertTrue(reasons.any { it.contains("filter ON") })
        assertTrue(reasons.any { it.contains("Deduct 100 kudos") })
        assertTrue(reasons.any { it.contains("Reset suspicion") })
        assertTrue(reasons.any { it.contains("proxy passkey") })
    }
}
