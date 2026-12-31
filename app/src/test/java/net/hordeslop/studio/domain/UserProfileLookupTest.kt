package net.hordeslop.studio.domain

import kotlinx.serialization.json.Json
import net.hordeslop.studio.data.remote.HordeUserDto
import net.hordeslop.studio.data.remote.ModifyUserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserProfileLookupTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parseUserIdLookupQueryAcceptsNumericAndUsernameHashFormats() {
        assertEquals(547884L, HordeManagementPolicy.parseUserIdLookupQuery("547884"))
        assertEquals(547884L, HordeManagementPolicy.parseUserIdLookupQuery("  zefexi5090#547884  "))
        assertEquals(42L, HordeManagementPolicy.parseUserIdLookupQuery("#42"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery(""))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("not-a-user-id"))
        assertNull(HordeManagementPolicy.parseUserIdLookupQuery("Hidden"))
    }

    @Test
    fun hordeUserDtoKeepsOmittedOptionalAndRestrictedFieldsNull() {
        val dto = json.decodeFromString<HordeUserDto>(
            """{
              "id": 999,
              "username": "someone#999",
              "kudos": 1200.0,
              "worker_count": 2
            }""",
        )

        assertEquals(999L, dto.id)
        assertEquals(1200.0, dto.kudos!!, 0.001)
        assertEquals(2, dto.workerCount)
        assertNull(dto.trusted)
        assertNull(dto.moderator)
        assertNull(dto.service)
        assertNull(dto.education)
        assertNull(dto.customizer)
        assertNull(dto.deleted)
        assertNull(dto.pseudonymous)
        assertNull(dto.concurrency)
        assertNull(dto.workerInvited)
        assertNull(dto.workerIds)
        assertNull(dto.sharedkeyIds)
        assertNull(dto.styles)
        assertNull(dto.accountAge)
        assertNull(dto.evaluatingKudos)
        assertNull(dto.flagged)
        assertNull(dto.vpn)
        assertNull(dto.special)
        assertNull(dto.suspicious)
        assertNull(dto.adminComment)
        assertNull(dto.proxyPasskey)
        assertNull(dto.usageMultiplier)
        assertNull(dto.publicWorkers)
    }

    @Test
    fun hordeUserDtoDecodesModAndAdminFieldsWhenReturnedByApi() {
        val dto = json.decodeFromString<HordeUserDto>(
            """{
              "id": 500,
              "username": "inspected#500",
              "evaluating_kudos": 250.0,
              "flagged": true,
              "vpn": false,
              "special": true,
              "suspicious": 3,
              "admin_comment": "Verified researcher",
              "proxy_passkey": "pk-xyz",
              "usage_multiplier": 1.5,
              "public_workers": true,
              "trusted": true,
              "moderator": false
            }""",
        )

        assertEquals(250.0, dto.evaluatingKudos!!, 0.001)
        assertTrue(dto.flagged == true)
        assertFalse(dto.vpn == true)
        assertTrue(dto.special == true)
        assertEquals(3, dto.suspicious)
        assertEquals("Verified researcher", dto.adminComment)
        assertEquals("pk-xyz", dto.proxyPasskey)
        assertEquals(1.5, dto.usageMultiplier!!, 0.001)
        assertTrue(dto.publicWorkers == true)
        assertTrue(dto.trusted == true)
        assertFalse(dto.moderator == true)
    }

    @Test
    fun hordeUserDtoPreservesPartialNestedKudosAndRecordsNullability() {
        val dto = json.decodeFromString<HordeUserDto>(
            """{
              "id": 77,
              "username": "partial#77",
              "kudos_details": {"accumulated": 1234.0},
              "monthly_kudos": {"last_received": "2026-12-01T00:00:00Z"},
              "records": {"usage": {"requests": 9}}
            }""",
        )

        assertEquals(1234.0, dto.kudosDetails?.accumulated!!, 0.001)
        assertNull(dto.kudosDetails?.gifted)
        assertNull(dto.kudosDetails?.admin)
        assertNull(dto.monthlyKudos?.amount)
        assertEquals("2026-12-01T00:00:00Z", dto.monthlyKudos?.lastReceived)
        assertEquals(9L, dto.records?.usage?.requests)
        assertNull(dto.records?.usage?.megapixelsteps)
        assertNull(dto.records?.contribution)
    }

    @Test
    fun userLookupDestinationIsRegisteredWithRouteKey() {
        assertEquals("user_lookup", ActivityDestination.USER_LOOKUP.routeKey)
        assertEquals("User Lookup", ActivityDestination.USER_LOOKUP.label)
    }

    @Test
    fun hordeUserAndModifyUserDtosDecodeModeratorFieldsAndProxiedConcurrency() {
        val userDto = json.decodeFromString<HordeUserDto>(
            """{
              "id": 88,
              "username": "proxy#88",
              "proxied_concurrency": 15
            }""",
        )
        assertEquals(15, userDto.proxiedConcurrency)

        val modDto = json.decodeFromString<ModifyUserDto>(
            """{
              "new_kudos": 9500.0,
              "concurrency": 50,
              "proxied_concurrency": 20,
              "usage_multiplier": 1.2,
              "worker_invited": 3,
              "moderator": true,
              "public_workers": false,
              "username": "proxy",
              "monthly_kudos": 500,
              "trusted": true,
              "flagged": false,
              "customizer": true,
              "vpn": true,
              "service": true,
              "education": false,
              "special": true,
              "new_suspicion": 0,
              "contact": "ops@example.com",
              "admin_comment": "Proxy approved",
              "proxy_passkey": "0123456789abcdef"
            }""",
        )
        assertEquals(9500.0, modDto.newKudos!!, 0.001)
        assertEquals(20, modDto.proxiedConcurrency)
        assertEquals(false, modDto.flagged)
        assertEquals(true, modDto.customizer)
        assertEquals(true, modDto.vpn)
        assertEquals(true, modDto.service)
        assertEquals(false, modDto.education)
        assertEquals(true, modDto.special)
        assertEquals(0, modDto.newSuspicion)
        assertEquals("Proxy approved", modDto.adminComment)
        assertEquals("0123456789abcdef", modDto.proxyPasskey)
    }
}
