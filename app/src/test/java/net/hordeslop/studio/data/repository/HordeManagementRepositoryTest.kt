package net.hordeslop.studio.data.repository

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.HordeRateLimiterInterceptor
import net.hordeslop.studio.domain.HordeConstants
import okhttp3.Request
import okhttp3.Protocol
import net.hordeslop.studio.data.remote.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HordeManagementRepositoryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase

    private open class FakeHordeApi : HordeApiService {
        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto = error("Unused")
        override suspend fun checkGeneration(id: String): GenerationCheckDto = error("Unused")
        override suspend fun getGenerationStatus(id: String): GenerationStatusDto = error("Unused")
        override suspend fun getImageRequestParameters(id: String): JsonObject = error("Unused")
        override suspend fun cancelGeneration(id: String): GenerationStatusDto = error("Unused")
        override suspend fun getModels(type: String): List<ActiveModelDto> = emptyList()
        override suspend fun getImageStyles(page: Int): List<HordeStyleDto> = emptyList()
        override suspend fun getSamplerConstraints(): JsonObject = JsonObject(emptyMap())
        override suspend fun getPerformance(): HordePerformanceDto = HordePerformanceDto()
        override suspend fun findUser(): HordeUserDto = HordeUserDto()
        override suspend fun getUser(id: Long): HordeUserDto = HordeUserDto(id = id)
        override suspend fun getPublicUser(id: Long, apiKey: String): HordeUserDto = getUser(id)
        override suspend fun updateUser(id: Long, body: JsonObject): ModifyUserDto = ModifyUserDto()
        override suspend fun deleteUser(id: Long): SimpleResponseDto = SimpleResponseDto()
        override suspend fun transferKudos(body: JsonObject): KudosTransferredDto = KudosTransferredDto()
        override suspend fun createSharedKey(body: JsonObject): SharedKeyDto = SharedKeyDto()
        override suspend fun getSharedKey(id: String): SharedKeyDto = SharedKeyDto(id = id)
        override suspend fun updateSharedKey(id: String, body: JsonObject): SharedKeyDto = SharedKeyDto(id = id)
        override suspend fun deleteSharedKey(id: String): SimpleResponseDto = SimpleResponseDto()
        override suspend fun getMyWorkers(limit: Int?, cursor: String?): WorkerPageDto = WorkerPageDto()
        override suspend fun getWorkers(type: String?, name: String?): List<WorkerDetailsDto> = emptyList()
        override suspend fun getWorker(id: String): WorkerDetailsDto = WorkerDetailsDto(id = id)
        override suspend fun updateWorker(id: String, body: JsonObject): ModifyWorkerDto = ModifyWorkerDto()
        override suspend fun deleteWorker(id: String): DeletedWorkerDto = DeletedWorkerDto(deletedId = id)
        override suspend fun getWorkerMessages(userId: Long?, workerId: String?, validity: String?, page: Int?): List<WorkerMessageDto> = emptyList()
        override suspend fun postWorkerMessage(body: JsonObject): WorkerMessageDto = WorkerMessageDto()
        override suspend fun deleteWorkerMessage(id: String): SimpleResponseDto = SimpleResponseDto()
        override suspend fun getTeams(): List<TeamDetailsDto> = emptyList()
        override suspend fun getTeam(id: String): TeamDetailsDto = TeamDetailsDto(id = id)
        override suspend fun createTeam(body: JsonObject): ModifyTeamDto = ModifyTeamDto()
        override suspend fun updateTeam(id: String, body: JsonObject): ModifyTeamDto = ModifyTeamDto(id = id)
        override suspend fun deleteTeam(id: String): DeletedTeamDto = DeletedTeamDto(deletedId = id)
    }

    private object UnusedCivitaiApi : CivitaiApiService {
        override suspend fun searchModels(
            authHeader: String?,
            query: String?,
            type: String,
            baseModels: List<String>?,
            limit: Int,
            sort: String,
            nsfw: Boolean,
        ): CivitaiSearchResponseDto = CivitaiSearchResponseDto()

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto = CivitaiModelDto()
        override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto = CivitaiModelVersionDto()
        override suspend fun getImages(authHeader: String?, imageId: Long?, modelVersionId: Long?, limit: Int, nsfw: String?): CivitaiImagesResponseDto =
            CivitaiImagesResponseDto()
    }

    private fun buildRepo(api: HordeApiService): HordecraftRepository {
        val app = context as HordecraftApp
        val okHttp = OkHttpClient()
        return HordecraftRepository(
            context = context,
            database = database,
            settingsStore = app.container.settingsStore,
            promptHistoryDao = database.promptHistoryDao(),
            modelDefaultsDao = database.modelDefaultsDao(),
            savedImageDao = database.savedImageDao(),
            activeJobDao = database.activeJobDao(),
            hordeApi = api,
            civitaiApi = UnusedCivitaiApi,
            modelRefRepo = ModelReferenceRepository(okHttp, json),
            storageManager = WebpStorageManager(context),
            downloadOkHttpClient = okHttp,
            json = json,
        )
    }

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication() as HordecraftApp
        context = app
        database = Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun transferKudosSendsUsernameFieldWithStrippedId() = runBlocking {
        var capturedPayload: JsonObject? = null
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun transferKudos(body: JsonObject): KudosTransferredDto {
                    capturedPayload = body
                    return KudosTransferredDto(transferred = 250.0)
                }
            },
        )
        val transferred = repo.transferKudos("12345", 250L)
        assertEquals(250.0, transferred, 0.01)
        assertEquals("12345", capturedPayload?.get("username")?.jsonPrimitive?.content)
        assertEquals(250, capturedPayload?.get("amount")?.jsonPrimitive?.int)
    }

    @Test
    fun createSharedKeyOmitsExpiryWhenUnsetAndIncludesIntegerDaysWhenSet() = runBlocking {
        val payloads = mutableListOf<JsonObject>()
        val repo = buildRepo(
            object : FakeHordeApi() {
                override suspend fun createSharedKey(body: JsonObject): SharedKeyDto {
                    payloads += body
                    return SharedKeyDto(id = "sk-1", name = body["name"]?.jsonPrimitive?.content ?: "")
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
                override suspend fun createTeam(body: JsonObject): ModifyTeamDto {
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
        assertEquals(0.0, stats.recordsMegapixels, 0.0001)
        assertEquals(0.0, stats.contributionsMegapixelsteps, 0.0001)
        assertEquals(0L, stats.contributionsFulfillments)
        assertEquals(0.0, stats.records?.usage?.megapixelsteps ?: -1.0, 0.0001)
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

                override suspend fun updateUser(id: Long, body: JsonObject): ModifyUserDto = ModifyUserDto(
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
        val interceptor = HordeRateLimiterInterceptor(
            apiKeyProvider = { "personal-secret-key" },
            baseUrlProvider = { "https://aihorde.net/api/v2/" },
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
}
