package net.hordeslop.studio.data.repository

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.*
import net.hordeslop.studio.domain.ConcurrentRequestPolicy
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.JobStatus
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MaxConcurrentRequestsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var app: HordecraftApp
    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase
    private lateinit var fakeHordeApi: FakeHordeApiService
    private lateinit var repository: HordecraftRepository

    private class FakeHordeApiService : HordeApiService {
        var submitCallCount = 0
        val submitResponses = ArrayDeque<AsyncRequestResponseDto>()
        val checkResponses = ArrayDeque<Result<GenerationCheckDto>>()
        val statusResponses = ArrayDeque<Result<GenerationStatusDto>>()

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto {
            submitCallCount++
            return if (submitResponses.isNotEmpty()) {
                submitResponses.removeFirst()
            } else {
                AsyncRequestResponseDto(id = "req-$submitCallCount")
            }
        }

        override suspend fun checkGeneration(id: String): GenerationCheckDto =
            checkResponses.removeFirst().getOrThrow()

        override suspend fun getGenerationStatus(id: String): GenerationStatusDto =
            statusResponses.removeFirst().getOrThrow()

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
        override suspend fun getSharedKey(id: String): SharedKeyDto = SharedKeyDto()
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

    private class NoOpCivitaiApiService : CivitaiApiService {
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
        override suspend fun getImages(
            authHeader: String?,
            imageId: Long?,
            modelVersionId: Long?,
            limit: Int,
            nsfw: String?,
        ): CivitaiImagesResponseDto = CivitaiImagesResponseDto()
    }

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as HordecraftApp
        context = app
        runBlocking {
            app.container.settingsStore.setMaxConcurrentRequests(ConcurrentRequestPolicy.DEFAULT_LIMIT)
        }
        database = Room.inMemoryDatabaseBuilder(context, HordecraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeHordeApi = FakeHordeApiService()
        val okHttp = OkHttpClient()
        repository = HordecraftRepository(
            context = context,
            database = database,
            settingsStore = app.container.settingsStore,
            promptHistoryDao = database.promptHistoryDao(),
            modelDefaultsDao = database.modelDefaultsDao(),
            savedImageDao = database.savedImageDao(),
            activeJobDao = database.activeJobDao(),
            hordeApi = fakeHordeApi,
            civitaiApi = NoOpCivitaiApiService(),
            modelRefRepo = ModelReferenceRepository(okHttp, json),
            storageManager = WebpStorageManager(context),
            downloadOkHttpClient = okHttp,
            json = json,
        )
    }

    @After
    fun tearDown() {
        runBlocking {
            app.container.settingsStore.setMaxConcurrentRequests(ConcurrentRequestPolicy.DEFAULT_LIMIT)
        }
        database.close()
    }

    private fun jobEntity(
        id: String,
        status: JobStatus = JobStatus.LOCAL_QUEUED,
        requestId: String = "",
        dismissed: Boolean = false,
        createdAtMillis: Long = 1_000L,
    ): ActiveJobEntity = ActiveJobEntity(
        id = id,
        requestId = requestId,
        prompt = "alpine observatory",
        negativePrompt = "",
        modelsJoined = "Deliberate",
        status = status.name,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        seed = "",
        steps = 20,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        submittedPayloadJson = """{"prompt":"alpine observatory","models":["Deliberate"],"params":{"width":512,"height":512,"steps":20,"n":1,"sampler_name":"k_euler"}}""",
        errorMessage = null,
        createdAtMillis = createdAtMillis,
        dismissed = dismissed,
    )

    @Test
    fun policyAndInFlightCounterBehaveCorrectly() {
        assertEquals(30, HordeConstants.MAX_CONCURRENT_REQUESTS_LIMIT)
        assertEquals(1, ConcurrentRequestPolicy.clampLimit(-5))
        assertEquals(1, ConcurrentRequestPolicy.clampLimit(0))
        assertEquals(4, ConcurrentRequestPolicy.clampLimit(4))
        assertEquals(27, ConcurrentRequestPolicy.clampLimit(27))
        assertEquals(30, ConcurrentRequestPolicy.clampLimit(30))
        assertEquals(HordeConstants.MAX_CONCURRENT_REQUESTS_LIMIT, ConcurrentRequestPolicy.clampLimit(99))

        assertEquals(listOf(1, 5, 10, 15, 20, 25, 30), ConcurrentRequestPolicy.SLIDER_STOPS)
        assertEquals(1, ConcurrentRequestPolicy.snapToSliderStop(0f))
        assertEquals(1, ConcurrentRequestPolicy.snapToSliderStop(1f))
        assertEquals(1, ConcurrentRequestPolicy.snapToSliderStop(2.9f))
        assertEquals(5, ConcurrentRequestPolicy.snapToSliderStop(3.1f))
        assertEquals(10, ConcurrentRequestPolicy.snapToSliderStop(12f))
        assertEquals(15, ConcurrentRequestPolicy.snapToSliderStop(13f))
        assertEquals(25, ConcurrentRequestPolicy.snapToSliderStop(24f))
        assertEquals(30, ConcurrentRequestPolicy.snapToSliderStop(28f))
        assertEquals(30, ConcurrentRequestPolicy.snapToSliderStop(35f))

        assertEquals(1, ConcurrentRequestPolicy.toSliderPosition(0))
        assertEquals(12, ConcurrentRequestPolicy.toSliderPosition(12))
        assertEquals(30, ConcurrentRequestPolicy.fromSliderPosition(99))
        assertEquals(3, ConcurrentRequestPolicy.fromSliderPosition(3))

        assertEquals("1 request", ConcurrentRequestPolicy.formatLabel(0))
        assertEquals("1 request", ConcurrentRequestPolicy.formatLabel(1))
        assertEquals("5 requests", ConcurrentRequestPolicy.formatLabel(5))
        assertEquals("30 requests", ConcurrentRequestPolicy.formatLabel(30))

        assertEquals(20, ConcurrentRequestPolicy.availableDispatchSlots(30, 10))
        assertTrue(ConcurrentRequestPolicy.canDispatchMore(30, 29))
        assertFalse(ConcurrentRequestPolicy.canDispatchMore(30, 30))
        assertEquals(1, ConcurrentRequestPolicy.availableDispatchSlots(3, 2))
        assertEquals(0, ConcurrentRequestPolicy.availableDispatchSlots(2, 3))
        assertFalse(ConcurrentRequestPolicy.canDispatchMore(2, 2))

        val jobs = listOf(
            jobEntity("l1", JobStatus.LOCAL_QUEUED, requestId = ""),
            jobEntity("p_local", JobStatus.PAUSED, requestId = ""),
            jobEntity("p_server", JobStatus.PAUSED, requestId = "req-paused"),
            jobEntity("q1", JobStatus.QUEUED, requestId = "req-q1"),
            jobEntity("w1", JobStatus.WAITING_IMPOSSIBLE, requestId = "req-w1"),
            jobEntity("pr1", JobStatus.PROCESSING, requestId = "req-pr1"),
            jobEntity("u1", JobStatus.UNOBSERVABLE, requestId = "req-u1", dismissed = true),
            jobEntity("c1", JobStatus.COMPLETED, requestId = "req-c1"),
            jobEntity("cp1", JobStatus.CANCELLED_PARTIAL, requestId = "req-cp1"),
            jobEntity("f1", JobStatus.FAILED, requestId = "req-f1"),
            jobEntity("e1", JobStatus.EXPIRED, requestId = "req-e1"),
        )
        // Counts p_server, q1, w1, pr1, u1 = 5
        assertEquals(5, SubmissionQueueCoordinator.countInFlightServerRequests(jobs))
    }

    @Test
    fun repositoryCapsDispatchedRequestsAndReleasesSlotsOnCompletionOrRaisingCap() = runBlocking {
        app.container.settingsStore.setMaxConcurrentRequests(2)
        assertEquals(2, app.container.settingsStore.settings.first().maxConcurrentRequests)

        val dao = database.activeJobDao()
        dao.upsertAll(
            listOf(
                jobEntity("local_1", createdAtMillis = 100L),
                jobEntity("local_2", createdAtMillis = 200L),
                jobEntity("local_3", createdAtMillis = 300L),
                jobEntity("local_4", createdAtMillis = 400L),
            ),
        )

        assertTrue(repository.hasAvailableDispatchSlot())
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_1")!!))
        assertEquals(1, fakeHordeApi.submitCallCount)

        assertTrue(repository.hasAvailableDispatchSlot())
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_2")!!))
        assertEquals(2, fakeHordeApi.submitCallCount)

        // Cap of 2 reached -> 3rd and 4th remain LOCAL_QUEUED and are NOT sent
        assertFalse(repository.hasAvailableDispatchSlot())
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_3")!!))
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_4")!!))
        assertEquals(2, fakeHordeApi.submitCallCount)
        assertEquals(JobStatus.LOCAL_QUEUED.name, dao.findById("local_3")!!.status)
        assertEquals(JobStatus.LOCAL_QUEUED.name, dao.findById("local_4")!!.status)
        assertNotNull(dao.findById("req-1"))
        assertNotNull(dao.findById("req-2"))

        // Complete req-1 -> frees 1 slot -> local_3 dispatches, local_4 still held
        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 1, done = true, isPossible = true)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(GenerationStatusDto(finished = 1, done = true, isPossible = true, generations = emptyList())),
        )
        repository.pollVisibleRunnableJob(dao.findById("req-1")!!)
        assertEquals(JobStatus.COMPLETED.name, dao.findById("req-1")!!.status)

        assertTrue(repository.hasAvailableDispatchSlot())
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_3")!!))
        assertEquals(3, fakeHordeApi.submitCallCount)
        assertNotNull(dao.findById("req-3"))

        assertFalse(repository.hasAvailableDispatchSlot())
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_4")!!))
        assertEquals(3, fakeHordeApi.submitCallCount)
        assertEquals(JobStatus.LOCAL_QUEUED.name, dao.findById("local_4")!!.status)

        // Raising cap to max limit (30) allows local_4 to dispatch immediately
        app.container.settingsStore.setMaxConcurrentRequests(ConcurrentRequestPolicy.MAX_LIMIT)
        assertTrue(repository.hasAvailableDispatchSlot())
        assertNull(repository.dispatchLocalQueuedJob(dao.findById("local_4")!!))
        assertEquals(4, fakeHordeApi.submitCallCount)
        assertNotNull(dao.findById("req-4"))
    }

    @Test
    fun serverPausedJobCountsTowardCapWhileLocalPausedDoesNot() = runBlocking {
        app.container.settingsStore.setMaxConcurrentRequests(1)
        val dao = database.activeJobDao()

        // Local-only paused job does not consume a server concurrency slot
        dao.upsert(jobEntity("paused_local", status = JobStatus.PAUSED, requestId = ""))
        dao.upsert(jobEntity("local_waiting", status = JobStatus.LOCAL_QUEUED, requestId = ""))
        assertTrue(repository.hasAvailableDispatchSlot())
        repository.dispatchLocalQueuedJob(dao.findById("local_waiting")!!)
        assertEquals(1, fakeHordeApi.submitCallCount)

        // Reset: a paused job with an active server requestId DOES consume a server slot
        dao.deleteAll()
        dao.upsert(jobEntity("req-server-paused", status = JobStatus.PAUSED, requestId = "req-server-paused"))
        dao.upsert(jobEntity("local_waiting_2", status = JobStatus.LOCAL_QUEUED, requestId = ""))
        assertFalse(repository.hasAvailableDispatchSlot())
        repository.dispatchLocalQueuedJob(dao.findById("local_waiting_2")!!)
        assertEquals(1, fakeHordeApi.submitCallCount)
        assertEquals(JobStatus.LOCAL_QUEUED.name, dao.findById("local_waiting_2")!!.status)
    }

    @Test
    fun settingsDataStoreClampsMaxConcurrentRequests() = runBlocking {
        app.container.settingsStore.setMaxConcurrentRequests(999)
        assertEquals(HordeConstants.MAX_CONCURRENT_REQUESTS_LIMIT, app.container.settingsStore.settings.first().maxConcurrentRequests)

        app.container.settingsStore.setMaxConcurrentRequests(0)
        assertEquals(ConcurrentRequestPolicy.MIN_LIMIT, app.container.settingsStore.settings.first().maxConcurrentRequests)

        app.container.settingsStore.setMaxConcurrentRequests(-3)
        assertEquals(ConcurrentRequestPolicy.MIN_LIMIT, app.container.settingsStore.settings.first().maxConcurrentRequests)

        app.container.settingsStore.setMaxConcurrentRequests(4)
        assertEquals(4, app.container.settingsStore.settings.first().maxConcurrentRequests)

        app.container.settingsStore.setMaxConcurrentRequests(27)
        assertEquals(27, app.container.settingsStore.settings.first().maxConcurrentRequests)
    }

    @Test
    fun legacyBackupWithoutMaxConcurrentRequestsDefaultsToMaxLimitAndRejectsZero() {
        val legacyJson = """
            {
              "app": "hordeslop-studio",
              "formatVersion": 2,
              "exportedAtMillis": 1000,
              "appSettings": {
                "globalRateLimitSeconds": 5
              },
              "promptHistory": [],
              "modelDefaults": [],
              "savedImages": [],
              "activeJobs": []
            }
        """.trimIndent()
        val bundle = DatabaseBackupCodec.decodeJson(legacyJson)
        DatabaseBackupCodec.validateBackupBundle(bundle)
        assertEquals(ConcurrentRequestPolicy.DEFAULT_LIMIT, bundle.appSettings?.maxConcurrentRequests)

        val zeroJson = legacyJson.replace("\"globalRateLimitSeconds\": 5", "\"globalRateLimitSeconds\": 5, \"maxConcurrentRequests\": 0")
        val zeroBundle = DatabaseBackupCodec.decodeJson(zeroJson)
        var threw = false
        try {
            DatabaseBackupCodec.validateBackupBundle(zeroBundle)
        } catch (e: IllegalArgumentException) {
            threw = e.message?.contains("maxConcurrentRequests") == true
        }
        assertTrue("Expected validation failure for maxConcurrentRequests=0", threw)
    }
}
