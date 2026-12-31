package net.hordeslop.studio.data.repository

import android.content.Context
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.remote.*
import kotlinx.coroutines.flow.first
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.UserModerationPatch
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response
import java.util.concurrent.atomic.AtomicLong

private typealias FakeHordeApi = FakeHordeApiService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HordeManagementRepositoryTest {

    private lateinit var harness: TestRepositoryHarness
    private val json: Json get() = harness.json
    private val context: Context get() = harness.context

    private fun buildRepo(api: HordeApiService): HordecraftRepository =
        harness.createRepository(hordeApi = api)

    @Before
    fun setUp() {
        harness = TestRepositoryHarness()
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun transferKudosSendsUsernameFieldWithStrippedId() = runBlocking {
        var capturedPayload: TransferKudosRequestDto? = null
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun transferKudos(body: TransferKudosRequestDto): KudosTransferredDto {
                    capturedPayload = body
                    return KudosTransferredDto(transferred = 250.0)
                }
            },
        )
        val transferred = repo.transferKudos("12345", 250L)
        assertEquals(250.0, transferred, 0.01)
        val encoded = json.encodeToJsonElement(TransferKudosRequestDto.serializer(), capturedPayload!!).jsonObject
        assertEquals("12345", encoded["username"]?.jsonPrimitive?.content)
        assertEquals(250, encoded["amount"]?.jsonPrimitive?.int)
    }

    @Test
    fun createSharedKeyOmitsExpiryWhenUnsetAndIncludesIntegerDaysWhenSet() = runBlocking {
        val payloads = mutableListOf<JsonObject>()
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun createSharedKey(body: SharedKeyUpsertRequestDto): SharedKeyDto {
                    payloads += json.encodeToJsonElement(SharedKeyUpsertRequestDto.serializer(), body).jsonObject
                    return SharedKeyDto(id = "sk-1", name = body.name ?: "")
                }
            },
        )
        repo.createSharedKey(
            name = "Friends Key",
            kudos = 5000L,
            expiryDays = null,
            maxImagePixels = null,
            maxImageSteps = null,
            maxTextTokens = null,
        )
        repo.createSharedKey(
            name = "Temp Key",
            kudos = 1000L,
            expiryDays = 7,
            maxImagePixels = 1048576L,
            maxImageSteps = 40,
            maxTextTokens = 256,
        )

        assertFalse(payloads[0].containsKey("expiry"))
        assertEquals("Friends Key", payloads[0]["name"]?.jsonPrimitive?.content)
        assertEquals(7, payloads[1]["expiry"]?.jsonPrimitive?.int)
    }

    @Test
    fun nonJsonResponseRetriesOnceAndThenSurfacesTryAgainLater() = runBlocking {
        var attempts = 0
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun createTeam(body: TeamUpsertRequestDto): ModifyTeamDto {
                    attempts++
                    val htmlBody = "<html><body>Bad Gateway</body></html>".toResponseBody("text/html".toMediaType())
                    throw HttpException(Response.error<ModifyTeamDto>(502, htmlBody))
                }
            },
        )

        val err = runCatching { repo.createTeam("Test Team", null) }.exceptionOrNull()
        assertEquals(2, attempts)
        assertTrue(err?.message?.contains("try again later", ignoreCase = true) == true)
    }

    @Test
    fun fetchMyWorkersFallsBackToFindUserIdsOn404() = runBlocking {
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getMyWorkers(limit: Int?, cursor: String?): WorkerPageDto {
                    val notFoundBody = """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType())
                    throw HttpException(Response.error<WorkerPageDto>(404, notFoundBody))
                }

                override suspend fun findUser(): HordeUserDto = HordeUserDto(
                    id = 99L,
                    username = "tester",
                    workerIds = listOf("w-1", "w-2"),
                )

                override suspend fun getWorker(id: String): WorkerDetailsDto = WorkerDetailsDto(
                    id = id,
                    name = "Worker-$id",
                    online = id == "w-1",
                    performance = "12.5",
                )
            },
        )

        val workers = repo.fetchMyWorkers()
        assertEquals(listOf("w-1", "w-2"), workers.map { it.id })
        assertEquals("12.5", workers.first().performance)
    }

    @Test
    fun findUserDeserializesWhenUsageMegapixelstepsAndNestedCountsAreNull() = runBlocking {
        val rawPayload = """
            {
              "id": 42,
              "username": "newuser#42",
              "kudos": 100.0,
              "usage": {
                "megapixelsteps": null,
                "requests": null
              },
              "contributions": {
                "megapixelsteps": null,
                "fulfillments": null
              },
              "records": {
                "usage": { "megapixelsteps": null, "tokens": null, "requests": null },
                "contribution": { "megapixelsteps": null, "tokens": null, "requests": null },
                "fulfillment": { "image": null, "text": null, "interrogation": null },
                "request": { "image": null, "text": null, "interrogation": null },
                "style": { "image": null, "text": null, "interrogation": null }
              }
            }
        """.trimIndent()

        // Verify both standalone Json (without coerceInputValues) and AppContainer.json decode cleanly
        val decodedStandalone = json.decodeFromString<HordeUserDto>(rawPayload)
        val app = context as HordecraftApp
        val decodedApp = app.container.json.decodeFromString<HordeUserDto>(rawPayload)
        assertEquals(42L, decodedStandalone.id)
        assertEquals(null, decodedStandalone.usage?.megapixelsteps)
        assertEquals(null, decodedApp.usage?.megapixelsteps)

        app.container.settingsStore.setHordeApiKey("user-api-key-12345")
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun findUser(): HordeUserDto = decodedApp
            },
        )
        val stats = repo.fetchUserStats()
        assertEquals("newuser#42", stats.username)
        assertEquals(0.0, stats.usageMegapixelsteps, 0.0001)
        assertEquals(0L, stats.usageRequests)
        assertEquals(0.0, stats.recordsMegapixelsteps, 0.0001)
        assertEquals(0.0, stats.contributedMegapixelsteps, 0.0001)
        assertEquals(0.0, stats.contributionsMegapixelsteps, 0.0001)
        assertEquals(0L, stats.contributionsFulfillments)
        assertEquals(null, stats.records?.usage?.megapixelsteps)
    }

    @Test
    fun fetchUserStatsPreservesRawMegapixelstepsWithoutFixedStepDivision() = runBlocking {
        val app = context as HordecraftApp
        app.container.settingsStore.setHordeApiKey("user-api-key-mps-1")

        val directRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun findUser(): HordeUserDto = HordeUserDto(
                    id = 701L,
                    username = "mpsuser",
                    usage = UserUsageDto(megapixelsteps = 1500.0, requests = 25L),
                    contributions = UserContributionDto(megapixelsteps = 420.5, fulfillments = 10L),
                    records = UserRecordsDto(
                        usage = UserThingRecordsDto(megapixelsteps = 999.0, requests = 12L),
                        contribution = UserThingRecordsDto(megapixelsteps = 300.0, requests = 8L),
                    ),
                )
            },
        )
        val directStats = directRepo.fetchUserStats()
        assertEquals(1500.0, directStats.recordsMegapixelsteps, 0.0001)
        assertEquals(1500.0, directStats.usageMegapixelsteps, 0.0001)
        assertEquals(420.5, directStats.contributedMegapixelsteps, 0.0001)
        assertEquals(420.5, directStats.contributionsMegapixelsteps, 0.0001)

        val fallbackRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun findUser(): HordeUserDto = HordeUserDto(
                    id = 702L,
                    username = "mpsfallback",
                    usage = null,
                    contributions = null,
                    records = UserRecordsDto(
                        usage = UserThingRecordsDto(megapixelsteps = 900.0, requests = 15L),
                        contribution = UserThingRecordsDto(megapixelsteps = 250.25, requests = 9L),
                    ),
                )
            },
        )
        val fallbackStats = fallbackRepo.fetchUserStats()
        assertEquals(900.0, fallbackStats.recordsMegapixelsteps, 0.0001)
        assertEquals(250.25, fallbackStats.contributedMegapixelsteps, 0.0001)
    }

    @Test
    fun fetchUserStatsDetectsPublicWorkersWhenWorkerCountPositive() = runBlocking {
        val app = context as HordecraftApp
        app.container.settingsStore.setHordeApiKey("user-api-key-public-1")
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun findUser(): HordeUserDto = HordeUserDto(
                    id = 501L,
                    username = "workerowner",
                    workerCount = 1,
                    workerIds = listOf("w-1"),
                )

                override suspend fun getPublicUser(id: Long, apiKey: String): HordeUserDto {
                    assertEquals(HordeConstants.ANONYMOUS_KEY, apiKey)
                    return HordeUserDto(
                        id = id,
                        workerCount = 1,
                        workerIds = listOf("w-1"),
                    )
                }
            },
        )
        val stats = repo.fetchUserStats()
        assertEquals(true, stats.publicWorkers)
    }

    @Test
    fun fetchUserStatsSetsPublicWorkersFalseWhenPublicUserHidesWorkers() = runBlocking {
        val app = context as HordecraftApp
        app.container.settingsStore.setHordeApiKey("user-api-key-private-1")
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun findUser(): HordeUserDto = HordeUserDto(
                    id = 502L,
                    username = "privateowner",
                    workerCount = 2,
                    workerIds = listOf("w-1", "w-2"),
                )

                override suspend fun getPublicUser(id: Long, apiKey: String): HordeUserDto = HordeUserDto(
                    id = id,
                    workerCount = 2,
                    workerIds = emptyList(),
                )
            },
        )
        val stats = repo.fetchUserStats()
        assertEquals(false, stats.publicWorkers)
    }

    @Test
    fun updateUserProfilePersistsPublicWorkersWhenWorkerCountIsZero() = runBlocking {
        val app = context as HordecraftApp
        app.container.settingsStore.setHordeApiKey("user-api-key-zero-workers")
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun findUser(): HordeUserDto = HordeUserDto(
                    id = 503L,
                    username = "noworkersyet",
                    workerCount = 0,
                    workerIds = emptyList(),
                )

                override suspend fun updateUser(id: Long, body: UpdateUserRequestDto): ModifyUserDto = ModifyUserDto(
                    publicWorkers = true,
                )
            },
        )
        assertEquals(false, repo.fetchUserStats().publicWorkers)
        repo.updateUserProfile(userId = 503L, publicWorkers = true)
        assertEquals(true, repo.fetchUserStats().publicWorkers)
    }

    @Test
    fun rateLimiterPreservesExplicitAnonymousApiKeyHeader() {
        val elapsedRealtimeMs = AtomicLong(10_000L)
        val interceptor = HordeRateLimiterInterceptor(
            apiKeyProvider = { "personal-secret-key" },
            baseUrlProvider = { "https://aihorde.net/api/v2/" },
            elapsedRealtimeProvider = { elapsedRealtimeMs.get() },
            sleeper = { elapsedRealtimeMs.addAndGet(it) },
        )
        var capturedApiKey: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .addInterceptor { chain ->
                capturedApiKey = chain.request().header("apikey")
                okhttp3.Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        client.newCall(
            Request.Builder()
                .url("https://aihorde.net/api/v2/users/501")
                .header("apikey", HordeConstants.ANONYMOUS_KEY)
                .build(),
        ).execute().close()
        assertEquals(HordeConstants.ANONYMOUS_KEY, capturedApiKey)

        client.newCall(
            Request.Builder()
                .url("https://aihorde.net/api/v2/find_user")
                .build(),
        ).execute().close()
        assertEquals("personal-secret-key", capturedApiKey)
    }

    @Test
    fun workerMessagesDecodeCleanlyWhenNonEmptyAcrossAllApiShapes() = runBlocking {
        val rawWorkerPayload = """
            {
              "id": "worker-msg-1",
              "name": "MessageRig",
              "online": true,
              "messages": [
                {
                  "worker_id": "worker-msg-1",
                  "user_id": 12345,
                  "message": "Update bridge to latest version",
                  "origin": "AI Horde Moderators",
                  "created": "Sun, 06 Dec 2026 12:00:00 -0000",
                  "expiry": "Mon, 07 Dec 2026 00:00:00 -0000"
                },
                {
                  "id": "msg-iso-2",
                  "worker_id": null,
                  "message": "Scheduled maintenance",
                  "origin": null,
                  "created": "2026-12-06T12:00:00Z",
                  "expiry": "2026-12-06T18:00:00Z"
                },
                {
                  "id": null,
                  "message": "Legacy numeric expiry",
                  "expiry": 24
                },
                "Plain string fallback message",
                null
              ]
            }
        """.trimIndent()

        val app = context as HordecraftApp
        val decodedStandalone = json.decodeFromString<WorkerDetailsDto>(rawWorkerPayload)
        val decodedApp = app.container.json.decodeFromString<WorkerDetailsDto>(rawWorkerPayload)

        assertEquals(4, decodedStandalone.messages.size)
        assertEquals(4, decodedApp.messages.size)
        assertEquals("Update bridge to latest version", decodedApp.messages[0].message)
        assertEquals("Mon, 07 Dec 2026 00:00:00 -0000", decodedApp.messages[0].expiry)
        assertEquals("24", decodedApp.messages[2].expiry)
        assertEquals("Plain string fallback message", decodedApp.messages[3].message)

        val nullMessagesWorker = json.decodeFromString<WorkerDetailsDto>(
            """{"id":"w-null","name":"NullMsgs","messages":null}""",
        )
        assertTrue(nullMessagesWorker.messages.isEmpty())

        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getWorker(id: String): WorkerDetailsDto = decodedApp
                override suspend fun getWorkerMessages(
                    userId: Long?,
                    workerId: String?,
                    validity: String?,
                    page: Int?,
                ): List<WorkerMessageDto> = decodedApp.messages
            },
        )

        val worker = repo.fetchWorkerDetail("worker-msg-1")
        assertEquals(4, worker.messages.size)
        assertEquals("AI Horde Moderators", worker.messages[0].origin)
        assertEquals(12, worker.messages[0].expiryHours)
        assertEquals("Mon, 07 Dec 2026 00:00:00 -0000", worker.messages[0].expiry)
        assertEquals(6, worker.messages[1].expiryHours)
        assertEquals(24, worker.messages[2].expiryHours)

        val fetchedMessages = repo.fetchWorkerMessages(workerId = "worker-msg-1")
        assertEquals(4, fetchedMessages.size)
        assertEquals("Update bridge to latest version", fetchedMessages[0].message)
    }

    @Test
    fun fetchAllWorkersPageSupportsPaginationAndFallsBackOn404() = runBlocking {
        var capturedCursor: String? = null
        var capturedType: String? = null
        var capturedSearch: String? = null
        val pagedRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getWorkersPage(
                    limit: Int?,
                    cursor: String?,
                    type: String?,
                    nameContains: String?,
                    online: Boolean?,
                    ownerId: Long?,
                    teamId: String?,
                    model: String?,
                    sort: String?,
                ): WorkerPageDto {
                    capturedCursor = cursor
                    capturedType = type
                    capturedSearch = nameContains
                    return WorkerPageDto(
                        workers = listOf(WorkerDetailsDto(id = "w-p1", name = "PagedImageRig", type = "image", online = true)),
                        nextCursor = "cursor-2",
                        total = 42,
                    )
                }
            },
        )
        val page = pagedRepo.fetchAllWorkersPage(cursor = "cursor-1", type = "image", nameContains = "Paged")
        assertEquals("cursor-1", capturedCursor)
        assertEquals("image", capturedType)
        assertEquals("Paged", capturedSearch)
        assertEquals("cursor-2", page.nextCursor)
        assertEquals(42, page.total)
        assertEquals(listOf("w-p1"), page.workers.map { it.id })

        val fallbackRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getWorkersPage(
                    limit: Int?,
                    cursor: String?,
                    type: String?,
                    nameContains: String?,
                    online: Boolean?,
                    ownerId: Long?,
                    teamId: String?,
                    model: String?,
                    sort: String?,
                ): WorkerPageDto {
                    val body = """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType())
                    throw HttpException(Response.error<WorkerPageDto>(404, body))
                }

                override suspend fun getWorkers(type: String?, name: String?): List<WorkerDetailsDto> = listOf(
                    WorkerDetailsDto(id = "w-fb-1", name = "AlphaGpu", type = "image", online = true),
                    WorkerDetailsDto(id = "w-fb-2", name = "BetaCpu", type = "image", online = false),
                )
            },
        )
        val fallbackPage = fallbackRepo.fetchAllWorkersPage(cursor = null, type = "image", nameContains = "Alpha")
        assertEquals(listOf("w-fb-1"), fallbackPage.workers.map { it.id })
        assertEquals(null, fallbackPage.nextCursor)
    }

    @Test
    fun fetchWorkersForUserIdHandlesPublicPrivateAndNotFoundUsers() = runBlocking {
        val publicRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getUser(id: Long): HordeUserDto = HordeUserDto(
                    id = id,
                    username = "alice#101",
                    workerCount = 1,
                    workerIds = listOf("w-101"),
                )

                override suspend fun getWorker(id: String): WorkerDetailsDto = WorkerDetailsDto(
                    id = id,
                    name = "AliceRig",
                    type = "image",
                    online = true,
                )
            },
        )
        val publicRes = publicRepo.fetchWorkersForUserId(101L)
        assertFalse(publicRes.notFound)
        assertFalse(publicRes.workersPrivate)
        assertEquals("alice#101", publicRes.username)
        assertEquals(listOf("w-101"), publicRes.workers.map { it.id })

        val privateRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getUser(id: Long): HordeUserDto = HordeUserDto(
                    id = id,
                    username = "hidden#202",
                    workerCount = 3,
                    workerIds = emptyList(),
                )
            },
        )
        val privateRes = privateRepo.fetchWorkersForUserId(202L)
        assertFalse(privateRes.notFound)
        assertTrue(privateRes.workersPrivate)
        assertEquals(3, privateRes.totalWorkerCount)
        assertTrue(privateRes.workers.isEmpty())

        val missingRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getUser(id: Long): HordeUserDto {
                    val body = """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType())
                    throw HttpException(Response.error<HordeUserDto>(404, body))
                }
            },
        )
        val missingRes = missingRepo.fetchWorkersForUserId(999999L)
        assertTrue(missingRes.notFound)
        assertTrue(missingRes.workers.isEmpty())
    }

    @Test
    fun fetchAllWorkersPageForwardsAllApiFiltersAndEnforcesLegacyFallbackParity() = runBlocking {
        var capturedLimit: Int? = null
        var capturedCursor: String? = null
        var capturedType: String? = null
        var capturedName: String? = null
        var capturedOnline: Boolean? = null
        var capturedOwnerId: Long? = null
        var capturedTeamId: String? = null
        var capturedModel: String? = null
        var capturedSort: String? = null

        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getWorkersPage(
                    limit: Int?,
                    cursor: String?,
                    type: String?,
                    nameContains: String?,
                    online: Boolean?,
                    ownerId: Long?,
                    teamId: String?,
                    model: String?,
                    sort: String?,
                ): WorkerPageDto {
                    capturedLimit = limit
                    capturedCursor = cursor
                    capturedType = type
                    capturedName = nameContains
                    capturedOnline = online
                    capturedOwnerId = ownerId
                    capturedTeamId = teamId
                    capturedModel = model
                    capturedSort = sort
                    return WorkerPageDto(
                        workers = listOf(
                            WorkerDetailsDto(
                                id = "w-match",
                                name = "FilteredRig",
                                type = "image",
                                online = true,
                                team = TeamDetailsLiteDto(id = "team-uuid-1", name = "Alpha"),
                                models = listOf("Juggernaut XL"),
                            ),
                        ),
                        nextCursor = null,
                        total = 1,
                    )
                }
            },
        )

        val page = repo.fetchAllWorkersPage(
            cursor = null,
            limit = 50,
            type = "image",
            nameContains = "Filtered",
            online = true,
            ownerId = 77L,
            teamId = "team-uuid-1",
            model = "Juggernaut XL",
            sort = "kudos_rewards",
        )
        assertEquals(50, capturedLimit)
        assertEquals(null, capturedCursor)
        assertEquals("image", capturedType)
        assertEquals("Filtered", capturedName)
        assertEquals(true, capturedOnline)
        assertEquals(77L, capturedOwnerId)
        assertEquals("team-uuid-1", capturedTeamId)
        assertEquals("Juggernaut XL", capturedModel)
        assertEquals("kudos_rewards", capturedSort)
        assertEquals(1, page.total)
        assertEquals(listOf("w-match"), page.workers.map { it.id })

        var legacyTypeArg: String? = null
        var legacyNameArg: String? = "UNSET"
        val fallbackRepo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun getWorkersPage(
                    limit: Int?,
                    cursor: String?,
                    type: String?,
                    nameContains: String?,
                    online: Boolean?,
                    ownerId: Long?,
                    teamId: String?,
                    model: String?,
                    sort: String?,
                ): WorkerPageDto {
                    val body = """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType())
                    throw HttpException(Response.error<WorkerPageDto>(404, body))
                }

                override suspend fun getWorkers(type: String?, name: String?): List<WorkerDetailsDto> {
                    legacyTypeArg = type
                    legacyNameArg = name
                    return listOf(
                        WorkerDetailsDto(
                            id = "w-keep-low",
                            name = "AlphaRig-Low",
                            type = "image",
                            online = true,
                            owner = "alice#77",
                            team = TeamDetailsLiteDto(id = "team-uuid-1", name = "Alpha"),
                            models = listOf("Juggernaut XL"),
                            kudosRewards = 100.0,
                        ),
                        WorkerDetailsDto(
                            id = "w-keep-high",
                            name = "AlphaRig-High",
                            type = "image",
                            online = true,
                            owner = "alice#77",
                            team = TeamDetailsLiteDto(id = "team-uuid-1", name = "Alpha"),
                            models = listOf("Juggernaut XL"),
                            kudosRewards = 9_000.0,
                        ),
                        WorkerDetailsDto(
                            id = "w-wrong-team",
                            name = "AlphaRig-TeamB",
                            type = "image",
                            online = true,
                            owner = "alice#77",
                            team = TeamDetailsLiteDto(id = "team-uuid-2", name = "Beta"),
                            models = listOf("Juggernaut XL"),
                        ),
                        WorkerDetailsDto(
                            id = "w-wrong-model",
                            name = "AlphaRig-Flux",
                            type = "image",
                            online = true,
                            owner = "alice#77",
                            team = TeamDetailsLiteDto(id = "team-uuid-1", name = "Alpha"),
                            models = listOf("Flux.1"),
                        ),
                        WorkerDetailsDto(
                            id = "w-offline",
                            name = "AlphaRig-Off",
                            type = "image",
                            online = false,
                            owner = "alice#77",
                            team = TeamDetailsLiteDto(id = "team-uuid-1", name = "Alpha"),
                            models = listOf("Juggernaut XL"),
                        ),
                    )
                }
            },
        )

        val fallback = fallbackRepo.fetchAllWorkersPage(
            cursor = null,
            type = "image",
            nameContains = "AlphaRig",
            online = true,
            ownerId = 77L,
            teamId = "team-uuid-1",
            model = "Juggernaut XL",
            sort = "kudos_rewards",
        )
        assertEquals("image", legacyTypeArg)
        assertEquals(null, legacyNameArg)
        assertEquals(listOf("w-keep-high", "w-keep-low"), fallback.workers.map { it.id })
        assertEquals(2, fallback.total)
    }

    @Test
    fun managementRequestDtosOmitUnsetNullFieldsAndUseSnakeCase() {
        val user = json.encodeToJsonElement(
            UpdateUserRequestDto.serializer(),
            UpdateUserRequestDto(publicWorkers = true),
        ).jsonObject
        assertEquals(setOf("public_workers"), user.keys)
        assertEquals(true, user["public_workers"]?.jsonPrimitive?.content?.toBoolean())

        val sharedKey = json.encodeToJsonElement(
            SharedKeyUpsertRequestDto.serializer(),
            SharedKeyUpsertRequestDto(
                name = "Key",
                maxImagePixels = 1048576L,
                maxImageSteps = 40,
                maxTextTokens = 256,
            ),
        ).jsonObject
        assertEquals(setOf("name", "max_image_pixels", "max_image_steps", "max_text_tokens"), sharedKey.keys)

        val worker = json.encodeToJsonElement(
            UpdateWorkerRequestDto.serializer(),
            UpdateWorkerRequestDto(maintenance = true, maintenanceMsg = "updating"),
        ).jsonObject
        assertEquals(setOf("maintenance", "maintenance_msg"), worker.keys)

        val msg = json.encodeToJsonElement(
            PostWorkerMessageRequestDto.serializer(),
            PostWorkerMessageRequestDto(workerId = "w-1", message = "hi"),
        ).jsonObject
        assertEquals(setOf("worker_id", "message"), msg.keys)

        val msgNoWorker = json.encodeToJsonElement(
            PostWorkerMessageRequestDto.serializer(),
            PostWorkerMessageRequestDto(message = "hello"),
        ).jsonObject
        assertEquals(setOf("message"), msgNoWorker.keys)

        val team = json.encodeToJsonElement(
            TeamUpsertRequestDto.serializer(),
            TeamUpsertRequestDto(name = "Alpha"),
        ).jsonObject
        assertEquals(setOf("name"), team.keys)

        val modUser = json.encodeToJsonElement(
            UpdateUserRequestDto.serializer(),
            UpdateUserRequestDto(
                kudos = -250.0,
                concurrency = 40,
                proxiedConcurrency = 12,
                usageMultiplier = 1.5,
                flagged = true,
                filtered = false,
                resetSuspicion = true,
                generateProxyPasskey = true,
                adminComment = "Checked",
            ),
        ).jsonObject
        assertEquals(
            setOf(
                "kudos",
                "concurrency",
                "proxied_concurrency",
                "usage_multiplier",
                "flagged",
                "filtered",
                "reset_suspicion",
                "generate_proxy_passkey",
                "admin_comment",
            ),
            modUser.keys,
        )
    }

    @Test
    fun moderateUserSendsOnlyModifiedFieldsAndPreservesOwnPublicWorkersSetting() = runBlocking {
        val app = context as HordecraftApp
        app.container.settingsStore.setPublicWorkersStatus(userId = 77L, enabled = true)

        var capturedId: Long? = null
        var capturedBody: UpdateUserRequestDto? = null
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun updateUser(id: Long, body: UpdateUserRequestDto): ModifyUserDto {
                    capturedId = id
                    capturedBody = body
                    return ModifyUserDto(
                        newKudos = 1750.0,
                        concurrency = 45,
                        proxiedConcurrency = 10,
                        publicWorkers = false,
                        flagged = true,
                        newSuspicion = 0,
                        adminComment = "Audit note",
                        proxyPasskey = "abcd1234abcd1234",
                    )
                }

                override suspend fun getUser(id: Long): HordeUserDto = HordeUserDto(
                    id = id,
                    username = "target#$id",
                    proxiedConcurrency = 10,
                )
            },
        )

        val result = repo.moderateUser(
            userId = 999L,
            patch = UserModerationPatch(
                kudosDelta = -250.0,
                concurrency = 45,
                proxiedConcurrency = 10,
                publicWorkers = false,
                flagged = true,
                resetSuspicion = true,
                generateProxyPasskey = true,
                adminComment = "  Audit note  ",
            ),
            isOwnUser = false,
        )

        assertEquals(999L, capturedId)
        assertEquals(-250.0, capturedBody?.kudos!!, 0.001)
        assertEquals(45, capturedBody?.concurrency)
        assertEquals(10, capturedBody?.proxiedConcurrency)
        assertEquals(false, capturedBody?.publicWorkers)
        assertEquals(true, capturedBody?.flagged)
        assertEquals(true, capturedBody?.resetSuspicion)
        assertEquals(true, capturedBody?.generateProxyPasskey)
        assertEquals("Audit note", capturedBody?.adminComment)
        assertEquals(null, capturedBody?.username)

        assertEquals(1750.0, result.newKudos!!, 0.001)
        assertEquals("abcd1234abcd1234", result.proxyPasskey)

        // Moderating a third-party user must not overwrite our own user's cached publicWorkers status
        val settings = app.container.settingsStore.settings.first()
        assertEquals(77L, settings.publicWorkersUserId)
        assertEquals(true, settings.publicWorkersEnabled)

        val summary = repo.lookupUserProfile(userId = 999L, viewerAuthMode = AuthMode.USER_KEY, ownUserId = 77L)
        assertEquals(10, summary.proxiedConcurrency)
    }
}
