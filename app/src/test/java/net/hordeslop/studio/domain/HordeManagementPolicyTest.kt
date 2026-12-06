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
}
