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
import net.hordeslop.studio.data.local.DatabaseBackupCodec.toEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.data.remote.*
import net.hordeslop.studio.domain.JobStatus
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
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
import retrofit2.HttpException
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImpossibleRequestPollingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase
    private lateinit var fakeHordeApi: FakeHordeApiService
    private lateinit var repository: HordecraftRepository

    private class FakeHordeApiService : HordeApiService {
        lateinit var submitResponse: AsyncRequestResponseDto
        val checkResponses = ArrayDeque<Result<GenerationCheckDto>>()
        val statusResponses = ArrayDeque<Result<GenerationStatusDto>>()
        var checkCallCount = 0

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto = submitResponse

        override suspend fun checkGeneration(id: String): GenerationCheckDto {
            checkCallCount++
            return checkResponses.removeFirst().getOrThrow()
        }

        override suspend fun getGenerationStatus(id: String): GenerationStatusDto =
            statusResponses.removeFirst().getOrThrow()

        override suspend fun getImageRequestParameters(id: String): JsonObject =
            error("Unexpected call")

        override suspend fun cancelGeneration(id: String): GenerationStatusDto =
            error("Unexpected call")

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

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto =
            CivitaiModelDto()

        override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto =
            CivitaiModelVersionDto()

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
        val app = RuntimeEnvironment.getApplication() as HordecraftApp
        context = app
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
        database.close()
    }

    private fun localQueuedJob(id: String = "local_1"): ActiveJobEntity = ActiveJobEntity(
        id = id,
        requestId = "",
        prompt = "test",
        negativePrompt = "",
        modelsJoined = "the",
        status = JobStatus.LOCAL_QUEUED.name,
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
        width = 64,
        height = 64,
        submittedPayloadJson = """{"prompt":"test","models":["the"],"params":{"width":64,"height":64,"steps":20,"n":1,"sampler_name":"k_euler"},"nsfw":true,"censor_nsfw":false}""",
        errorMessage = null,
        createdAtMillis = 1_000L,
    )

    private fun http404(): HttpException = HttpException(
        Response.error<Any>(404, """{"message":"Request not found"}""".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun parsesLiveNoAvailableWorkerSubmissionAndCheckDtos() {
        val submitJson = """
            {
              "id": "1b905a93-79b1-495d-a9bc-970093e15d5d",
              "kudos": 6.0,
              "message": "Warning: No available workers can fulfill this request.",
              "warnings": [
                {
                  "code": "NoAvailableWorker",
                  "message": "Warning: No available workers can fulfill this request. It will expire in 20 minutes unless a worker appears."
                }
              ]
            }
        """.trimIndent()
        val submitDto = json.decodeFromString(AsyncRequestResponseDto.serializer(), submitJson)
        assertEquals("1b905a93-79b1-495d-a9bc-970093e15d5d", submitDto.id)
        assertEquals(1, submitDto.warnings.size)
        assertEquals("NoAvailableWorker", submitDto.warnings.first().code)

        val checkJson = """
            {
              "finished": 0,
              "processing": 0,
              "restarted": 0,
              "waiting": 1,
              "done": false,
              "faulted": false,
              "wait_time": 746,
              "queue_position": 394,
              "kudos": 1.0,
              "is_possible": false,
              "eligible_workers": 0,
              "eligible_worker_threads": 0,
              "might_stall": false
            }
        """.trimIndent()
        val checkDto = json.decodeFromString(GenerationCheckDto.serializer(), checkJson)
        assertFalse(checkDto.isPossible)
        assertEquals(0, checkDto.eligibleWorkers)
        assertEquals(0, checkDto.eligibleWorkerThreads)
        assertFalse(checkDto.mightStall)
        assertEquals(746, checkDto.waitTime)
        assertEquals(394, checkDto.queuePosition)

        val statusDto = json.decodeFromString(GenerationStatusDto.serializer(), checkJson)
        assertFalse(statusDto.isPossible)
        assertEquals(0, statusDto.eligibleWorkers)
        assertEquals(0, statusDto.eligibleWorkerThreads)
        assertFalse(statusDto.mightStall)
    }

    @Test
    fun noAvailableWorkerPersistsWarningsKeepsPollingOnIsPossibleFalseAndExpiresOn404() = runBlocking {
        val requestId = "1b905a93-79b1-495d-a9bc-970093e15d5d"
        val warningMessage = "Warning: No available workers can fulfill this request. It will expire in 20 minutes unless a worker appears."
        fakeHordeApi.submitResponse = json.decodeFromString(
            AsyncRequestResponseDto.serializer(),
            """
            {
              "id": "$requestId",
              "kudos": 6.0,
              "message": "$warningMessage",
              "warnings": [
                {
                  "code": "NoAvailableWorker",
                  "message": "$warningMessage"
                }
              ]
            }
            """.trimIndent(),
        )

        database.activeJobDao().upsert(localQueuedJob("local_1"))

        val dispatchNotif = repository.dispatchLocalQueuedJob(database.activeJobDao().findById("local_1")!!)
        assertNull(dispatchNotif)

        val dispatched = database.activeJobDao().findById(requestId)
        assertNotNull(dispatched)
        assertEquals(JobStatus.WAITING_IMPOSSIBLE.name, dispatched!!.status)
        assertEquals(warningMessage, dispatched.errorMessage)
        assertTrue(dispatched.warningsJson.contains("NoAvailableWorker"))

        val domainJobs = repository.activeJobsFlow.first()
        assertEquals(1, domainJobs.size)
        assertTrue(domainJobs.first().hasNoAvailableWorkerWarning)
        assertEquals("NoAvailableWorker", domainJobs.first().warnings.first().code)

        // Two polls return is_possible: false — job must stay runnable in WAITING_IMPOSSIBLE, NOT FAILED
        repeat(2) {
            fakeHordeApi.checkResponses.addLast(
                Result.success(
                    GenerationCheckDto(
                        finished = 0,
                        processing = 0,
                        waiting = 1,
                        done = false,
                        faulted = false,
                        waitTime = 746,
                        queuePosition = 394,
                        isPossible = false,
                        eligibleWorkers = 0,
                        eligibleWorkerThreads = 0,
                        mightStall = false,
                    ),
                ),
            )
            val pollNotif = repository.pollVisibleRunnableJob(database.activeJobDao().findById(requestId)!!)
            assertNull(pollNotif)

            val polled = database.activeJobDao().findById(requestId)!!
            assertEquals(JobStatus.WAITING_IMPOSSIBLE.name, polled.status)
            assertEquals(warningMessage, polled.errorMessage)
            assertTrue(JobStatus.fromStorage(polled.status).isRunnable)
            assertTrue(repository.getTrackedJobsForPolling().any { it.id == requestId })
        }

        // After 20-minute expiration window, API returns HTTP 404 -> transitions to EXPIRED
        fakeHordeApi.checkResponses.addLast(Result.failure(http404()))
        val expiredNotif = repository.pollVisibleRunnableJob(database.activeJobDao().findById(requestId)!!)
        assertNotNull(expiredNotif)
        assertEquals("Generation expired", expiredNotif!!.title)

        val expired = database.activeJobDao().findById(requestId)!!
        assertEquals(JobStatus.EXPIRED.name, expired.status)
        assertFalse(JobStatus.fromStorage(expired.status).isRunnable)
        assertFalse(repository.getTrackedJobsForPolling().any { it.id == requestId })
        assertTrue(expired.warningsJson.contains("NoAvailableWorker"))
        assertEquals(3, fakeHordeApi.checkCallCount)
    }

    @Test
    fun noAvailableWorkerTransitionsToCompletedAndOmitsWarningIfWorkerLaterAppears() = runBlocking {
        val requestId = "req-worker-appears"
        val warningMessage = "Warning: No available workers can fulfill this request."
        fakeHordeApi.submitResponse = AsyncRequestResponseDto(
            id = requestId,
            warnings = listOf(
                net.hordeslop.studio.data.remote.RequestWarningDto(
                    code = "NoAvailableWorker",
                    message = warningMessage,
                ),
            ),
        )
        database.activeJobDao().upsert(localQueuedJob("local_2"))
        repository.dispatchLocalQueuedJob(database.activeJobDao().findById("local_2")!!)

        // Poll 1: impossible
        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(waiting = 1, isPossible = false, eligibleWorkers = 0)),
        )
        assertNull(repository.pollVisibleRunnableJob(database.activeJobDao().findById(requestId)!!))
        assertEquals(JobStatus.WAITING_IMPOSSIBLE.name, database.activeJobDao().findById(requestId)!!.status)

        // Poll 2: worker appeared and is processing -> clears NoAvailableWorker
        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(processing = 1, isPossible = true, eligibleWorkers = 1, eligibleWorkerThreads = 1)),
        )
        assertNull(repository.pollVisibleRunnableJob(database.activeJobDao().findById(requestId)!!))
        val processing = database.activeJobDao().findById(requestId)!!
        assertEquals(JobStatus.PROCESSING.name, processing.status)
        assertNull(processing.errorMessage)
        assertFalse(processing.warningsJson.contains("NoAvailableWorker"))

        // Poll 3: done -> NoAvailableWorker remains omitted
        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 1, done = true, isPossible = true, eligibleWorkers = 1)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(GenerationStatusDto(finished = 1, done = true, isPossible = true, generations = emptyList())),
        )
        repository.pollVisibleRunnableJob(database.activeJobDao().findById(requestId)!!)
        val completed = database.activeJobDao().findById(requestId)!!
        assertEquals(JobStatus.COMPLETED.name, completed.status)
        assertFalse(completed.warningsJson.contains("NoAvailableWorker"))
        assertFalse(repository.activeJobsFlow.first().first { it.id == requestId }.hasNoAvailableWorkerWarning)
    }

    @Test
    fun noAvailableWorkerIsOmittedWhenJobFailsDueToCensorshipOrFault() = runBlocking {
        val warningMessage = "Warning: No available workers can fulfill this request."
        // Case 1: Censored result after initial NoAvailableWorker warning
        val censoredReqId = "req-censored-after-noworker"
        fakeHordeApi.submitResponse = AsyncRequestResponseDto(
            id = censoredReqId,
            warnings = listOf(
                net.hordeslop.studio.data.remote.RequestWarningDto(
                    code = "NoAvailableWorker",
                    message = warningMessage,
                ),
            ),
        )
        database.activeJobDao().upsert(localQueuedJob("local_censored"))
        repository.dispatchLocalQueuedJob(database.activeJobDao().findById("local_censored")!!)
        assertTrue(database.activeJobDao().findById(censoredReqId)!!.warningsJson.contains("NoAvailableWorker"))

        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 1, done = true, isPossible = true, eligibleWorkers = 1)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(
                GenerationStatusDto(
                    finished = 1,
                    done = true,
                    isPossible = true,
                    generations = listOf(
                        net.hordeslop.studio.data.remote.GeneratedImageDto(
                            id = "gen-censored-1",
                            img = "placeholder",
                            seed = "987654321",
                            censored = true,
                            state = "censored",
                        ),
                    ),
                ),
            ),
        )
        repository.pollVisibleRunnableJob(database.activeJobDao().findById(censoredReqId)!!)
        val censoredFailed = database.activeJobDao().findById(censoredReqId)!!
        assertEquals(JobStatus.FAILED.name, censoredFailed.status)
        assertEquals("Censored NSFW", censoredFailed.errorMessage)
        assertEquals("987654321", censoredFailed.seed)
        assertFalse(censoredFailed.warningsJson.contains("NoAvailableWorker"))

        // Case 2: Faulted request after initial NoAvailableWorker warning
        val faultedReqId = "req-faulted-after-noworker"
        fakeHordeApi.submitResponse = AsyncRequestResponseDto(
            id = faultedReqId,
            warnings = listOf(
                net.hordeslop.studio.data.remote.RequestWarningDto(
                    code = "NoAvailableWorker",
                    message = warningMessage,
                ),
            ),
        )
        database.activeJobDao().upsert(localQueuedJob("local_faulted"))
        repository.dispatchLocalQueuedJob(database.activeJobDao().findById("local_faulted")!!)

        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 0, done = true, faulted = true, isPossible = true)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(GenerationStatusDto(finished = 0, done = true, faulted = true, isPossible = true)),
        )
        repository.pollVisibleRunnableJob(database.activeJobDao().findById(faultedReqId)!!)
        val faultedFailed = database.activeJobDao().findById(faultedReqId)!!
        assertEquals(JobStatus.FAILED.name, faultedFailed.status)
        assertFalse(faultedFailed.warningsJson.contains("NoAvailableWorker"))
    }

    @Test
    fun resubmitJobSupportsSameSeedAndNewSeedForFailedAndFilteredJobs() = runBlocking {
        val requestId = "req-csam-filtered"
        val richPayload = """
            {
              "prompt": "dramatic lighthouse storm ### lowres, blurry",
              "models": ["AlbedoBase XL (SDXL)"],
              "style": "cinematic-style",
              "params": {
                "width": 832,
                "height": 1216,
                "steps": 26,
                "cfg_scale": 6.5,
                "clip_skip": 2,
                "n": 2,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "hires_fix": true,
                "loras": [{"name": "148291", "model": 0.8, "clip": 0.7, "is_version": true}],
                "tis": [{"name": "998877", "strength": 0.9, "inject_ti": "negprompt"}]
              },
              "nsfw": true,
              "censor_nsfw": false
            }
        """.trimIndent()
        val initial = localQueuedJob("local_filtered").copy(
            prompt = "dramatic lighthouse storm",
            negativePrompt = "lowres, blurry",
            modelsJoined = "AlbedoBase XL (SDXL)",
            total = 2,
            steps = 26,
            cfg = 6.5f,
            clipSkip = 2,
            sampler = "k_dpmpp_2m",
            scheduler = "karras",
            width = 832,
            height = 1216,
            submittedPayloadJson = richPayload,
        )
        database.activeJobDao().upsert(initial)
        fakeHordeApi.submitResponse = AsyncRequestResponseDto(id = requestId)
        repository.dispatchLocalQueuedJob(database.activeJobDao().findById("local_filtered")!!)

        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 1, done = true, isPossible = true, eligibleWorkers = 1)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(
                GenerationStatusDto(
                    finished = 1,
                    done = true,
                    isPossible = true,
                    generations = listOf(
                        net.hordeslop.studio.data.remote.GeneratedImageDto(
                            id = "gen-blocked-1",
                            img = "placeholder",
                            seed = "42424242",
                            censored = true,
                            state = "csam",
                        ),
                    ),
                ),
            ),
        )
        repository.pollVisibleRunnableJob(database.activeJobDao().findById(requestId)!!)

        val domainJob = repository.activeJobsFlow.first().first { it.id == requestId }
        assertEquals(JobStatus.FAILED, domainJob.status)
        assertEquals("CSAM blocked", domainJob.errorMessage)
        assertEquals("42424242", domainJob.seed)

        // Resubmit with the same worker-captured seed
        val sameSeedEntity = repository.resubmitJob(domainJob, keepSameSeed = true)
        assertEquals(JobStatus.LOCAL_QUEUED.name, sameSeedEntity.status)
        assertEquals("42424242", sameSeedEntity.seed)
        assertNull(sameSeedEntity.errorMessage)
        assertEquals("[]", sameSeedEntity.warningsJson)
        val sameSeedJson = json.parseToJsonElement(sameSeedEntity.submittedPayloadJson) as JsonObject
        val sameSeedParams = sameSeedJson["params"] as JsonObject
        assertEquals("42424242", (sameSeedParams["seed"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("cinematic-style", (sameSeedJson["style"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("true", (sameSeedJson["nsfw"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("false", (sameSeedJson["censor_nsfw"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertTrue(sameSeedParams.containsKey("loras"))
        assertTrue(sameSeedParams.containsKey("tis"))

        // Resubmit with a new seed strips params.seed and clears entity.seed
        val newSeedEntity = repository.resubmitJob(domainJob, keepSameSeed = false)
        assertEquals(JobStatus.LOCAL_QUEUED.name, newSeedEntity.status)
        assertEquals("", newSeedEntity.seed)
        val newSeedJson = json.parseToJsonElement(newSeedEntity.submittedPayloadJson) as JsonObject
        val newSeedParams = newSeedJson["params"] as JsonObject
        assertFalse(newSeedParams.containsKey("seed"))
        assertEquals(26, (newSeedParams["steps"] as kotlinx.serialization.json.JsonPrimitive).content.toInt())

        // Requesting same seed when no seed exists fails explicitly rather than queuing a random seed
        val noSeedFailedJob = domainJob.copy(id = "missing-seed-id", seed = "")
        val sameSeedError = runCatching { repository.resubmitJob(noSeedFailedJob, keepSameSeed = true) }
        assertTrue(sameSeedError.isFailure)
        assertTrue(sameSeedError.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun backupRoundTripPreservesWarningsJsonOnActiveJobs() {
        val entity = localQueuedJob("req-backup").copy(
            warningsJson = """[{"code":"NoAvailableWorker","message":"No workers"}]""",
        )
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = listOf(entity),
        )
        val decoded = DatabaseBackupCodec.decodeJson(DatabaseBackupCodec.encodeJson(bundle))
        val restored = decoded.activeJobs.single().toEntity()
        assertEquals(entity.warningsJson, restored.warningsJson)
    }
}
