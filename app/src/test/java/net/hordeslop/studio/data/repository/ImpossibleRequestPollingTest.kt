package net.hordeslop.studio.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.DatabaseBackupCodec.toEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationProgressDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import okhttp3.MediaType.Companion.toMediaType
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
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImpossibleRequestPollingTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var fakeHordeApi: TestHordeApiService
    private val json: Json get() = harness.json
    private val database: HordecraftDatabase get() = harness.database
    private val repository: HordecraftRepository get() = harness.repository

    private class TestHordeApiService : FakeHordeApiService() {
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
    }

    @Before
    fun setUp() {
        fakeHordeApi = TestHordeApiService()
        harness = TestRepositoryHarness(hordeApi = fakeHordeApi)
    }

    @After
    fun tearDown() {
        harness.close()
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

        val checkProgress: GenerationProgressDto = checkDto
        val statusProgress: GenerationProgressDto = statusDto
        assertEquals(checkProgress.toSnapshot(), statusProgress.toSnapshot())
    }

    @Test
    fun noAvailableWorkerPersistsWarningsAndExpiresOn404() = runBlocking {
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
    fun noAvailableWorkerTransitionsToCompletedWhenWorkerAppears() = runBlocking {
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
    fun noAvailableWorkerOmittedOnCensorshipOrFault() = runBlocking {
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
    fun resubmitJobSupportsSameSeedAndNewSeed() = runBlocking {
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

    @Test
    fun syncDismissedJobsHandlesTerminalDeletionExpiryAndNewResultResurface() = runBlocking {
        val dao = database.activeJobDao()

        // 1) Dismissed terminal job returning 404 is deleted without notification.
        dao.upsert(
            localQueuedJob("dismissed-terminal").copy(
                id = "dismissed-terminal",
                requestId = "dismissed-terminal",
                status = JobStatus.COMPLETED.name,
                finished = 1,
                total = 1,
                dismissed = true,
                dismissedAtFinishedCount = 1,
            ),
        )
        // 2) Dismissed running job returning 404 resurfaces as EXPIRED with notification.
        dao.upsert(
            localQueuedJob("dismissed-expired").copy(
                id = "dismissed-expired",
                requestId = "dismissed-expired",
                status = JobStatus.QUEUED.name,
                finished = 0,
                total = 1,
                dismissed = true,
                dismissedAtFinishedCount = 0,
            ),
        )
        // 3) Dismissed multi-image job gaining a new finished count resurfaces cleanly.
        dao.upsert(
            localQueuedJob("dismissed-resurface").copy(
                id = "dismissed-resurface",
                requestId = "dismissed-resurface",
                status = JobStatus.PROCESSING.name,
                finished = 0,
                total = 2,
                dismissed = true,
                dismissedAtFinishedCount = 0,
            ),
        )
        // 4) Dismissed job whose sole generation was censored resurfaces as FAILED with notification.
        dao.upsert(
            localQueuedJob("dismissed-blocked").copy(
                id = "dismissed-blocked",
                requestId = "dismissed-blocked",
                status = JobStatus.PROCESSING.name,
                finished = 0,
                total = 1,
                dismissed = true,
                dismissedAtFinishedCount = 0,
            ),
        )

        fakeHordeApi.checkResponses.addLast(Result.failure(http404()))
        fakeHordeApi.checkResponses.addLast(Result.failure(http404()))
        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 1, processing = 1, done = false, isPossible = true)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(GenerationStatusDto(finished = 1, processing = 1, done = false, isPossible = true, generations = emptyList())),
        )
        fakeHordeApi.checkResponses.addLast(
            Result.success(GenerationCheckDto(finished = 1, done = true, isPossible = true)),
        )
        fakeHordeApi.statusResponses.addLast(
            Result.success(
                GenerationStatusDto(
                    finished = 1,
                    done = true,
                    isPossible = true,
                    generations = listOf(
                        net.hordeslop.studio.data.remote.GeneratedImageDto(
                            id = "gen-dismissed-blocked",
                            img = "placeholder",
                            censored = true,
                            state = "censored",
                        ),
                    ),
                ),
            ),
        )

        val notifications = repository.syncDismissedJobs()
        assertEquals(2, notifications.size)
        assertEquals("Generation expired", notifications[0].title)
        assertEquals("Generation blocked", notifications[1].title)

        assertNull(dao.findById("dismissed-terminal"))

        val expiredJob = dao.findById("dismissed-expired")!!
        assertEquals(JobStatus.EXPIRED.name, expiredJob.status)
        assertFalse(expiredJob.dismissed)

        val resurfacedJob = dao.findById("dismissed-resurface")!!
        assertEquals(JobStatus.PROCESSING.name, resurfacedJob.status)
        assertEquals(1, resurfacedJob.finished)
        assertFalse(resurfacedJob.dismissed)
        assertEquals(0, resurfacedJob.dismissedAtFinishedCount)

        val blockedJob = dao.findById("dismissed-blocked")!!
        assertEquals(JobStatus.FAILED.name, blockedJob.status)
        assertEquals("Censored NSFW", blockedJob.errorMessage)
        assertFalse(blockedJob.dismissed)
    }

    @Test
    fun formatApiErrorAndExecuteWithAdbLoggingParseHttpErrorMessageConsistently() = runBlocking {
        fun httpError(code: Int, jsonBody: String): HttpException = HttpException(
            Response.error<Any>(code, jsonBody.toResponseBody("application/json".toMediaType())),
        )

        val validBody = """{"message":"Invalid API key"}"""
        assertEquals("HTTP 401: Invalid API key", repository.formatApiError(httpError(401, validBody)))

        val loggedMsg = runCatching {
            repository.executeWithAdbLogging("auth check") { throw httpError(401, validBody) }
        }.exceptionOrNull()?.message
        assertEquals("HTTP 401: Invalid API key", loggedMsg)

        val blankBody = """{"message":"   "}"""
        assertEquals("HTTP 400 API error", repository.formatApiError(httpError(400, blankBody)))
        val blankLoggedMsg = runCatching {
            repository.executeWithAdbLogging("submit") { throw httpError(400, blankBody) }
        }.exceptionOrNull()?.message
        assertEquals("HTTP 400 submit failed", blankLoggedMsg)
    }
}
