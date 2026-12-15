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
        assertTrue(HordeManagementPolicy.canManageWorker(otherWorker, modUser))

        val anonUser = UserStatsSummary(authMode = AuthMode.ANONYMOUS, moderator = true, workerIds = listOf("w-own"))
        assertFalse(HordeManagementPolicy.canManageWorker(ownWorker, anonUser))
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
}
