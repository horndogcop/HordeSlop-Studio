package net.hordeslop.studio.data.repository

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OrphanedGenerationCancellationTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var fakeHordeApi: TestHordeApiService
    private val json: Json get() = harness.json
    private val database: HordecraftDatabase get() = harness.database
    private val repository: HordecraftRepository get() = harness.repository

    private class TestHordeApiService : FakeHordeApiService() {
        var submitResponse: AsyncRequestResponseDto? = null
        var submitException: Throwable? = null
        var onSubmitAsync: (suspend (JsonObject) -> Unit)? = null
        val cancelledGenerations = mutableListOf<String>()

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto {
            onSubmitAsync?.invoke(payload)
            submitException?.let { throw it }
            return submitResponse ?: error("No submitResponse provided")
        }

        override suspend fun cancelGeneration(id: String): GenerationStatusDto {
            cancelledGenerations.add(id)
            return GenerationStatusDto()
        }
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
        prompt = "fantasy landscape",
        negativePrompt = "",
        modelsJoined = "Alchemist",
        status = JobStatus.LOCAL_QUEUED.name,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        seed = "12345",
        steps = 20,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 768,
        submittedPayloadJson = """{"prompt":"fantasy landscape","models":["Alchemist"],"params":{"width":512,"height":768,"steps":20,"n":1,"sampler_name":"k_euler"},"nsfw":true,"censor_nsfw":false}""",
        errorMessage = null,
        createdAtMillis = 1_000L,
    )

    @Test
    fun whenJobCancelledDuringAsyncSubmission_remoteGenerationIsCancelledImmediately() = runBlocking {
        val dao = database.activeJobDao()
        dao.upsert(localQueuedJob("local_cancel_1"))

        fakeHordeApi.submitResponse = AsyncRequestResponseDto(id = "remote_gen_cancel_1")
        fakeHordeApi.onSubmitAsync = {
            // Simulate user clicking cancel while submitAsync is awaiting response
            repository.cancelJobWithPartialRecovery("local_cancel_1")
        }

        val notif = repository.dispatchLocalQueuedJob(dao.findById("local_cancel_1")!!)
        assertNull(notif)

        // Verify remote generation was cancelled on AI Horde
        assertEquals(listOf("remote_gen_cancel_1"), fakeHordeApi.cancelledGenerations)

        // Verify local job remained FAILED with Cancelled message and was not overwritten as QUEUED
        val jobInDb = dao.findById("local_cancel_1")
        assertNotNull(jobInDb)
        assertEquals(JobStatus.FAILED.name, jobInDb!!.status)
        assertEquals("Cancelled", jobInDb.errorMessage)

        // Verify remote ID was never tracked as an active queue entry
        assertNull(dao.findById("remote_gen_cancel_1"))
    }

    @Test
    fun whenJobDismissedDuringAsyncSubmission_remoteGenerationIsCancelledImmediately() = runBlocking {
        val dao = database.activeJobDao()
        dao.upsert(localQueuedJob("local_dismiss_1"))

        fakeHordeApi.submitResponse = AsyncRequestResponseDto(id = "remote_gen_dismiss_1")
        fakeHordeApi.onSubmitAsync = {
            // Simulate job being dismissed while submission was in-flight
            repository.dismissJob("local_dismiss_1")
        }

        val notif = repository.dispatchLocalQueuedJob(dao.findById("local_dismiss_1")!!)
        assertNull(notif)

        // Verify remote generation was cancelled on AI Horde
        assertEquals(listOf("remote_gen_dismiss_1"), fakeHordeApi.cancelledGenerations)
        assertNull(dao.findById("remote_gen_dismiss_1"))
    }

    @Test
    fun whenJobDeletedDuringAsyncSubmission_remoteGenerationIsCancelledImmediately() = runBlocking {
        val dao = database.activeJobDao()
        dao.upsert(localQueuedJob("local_delete_1"))

        fakeHordeApi.submitResponse = AsyncRequestResponseDto(id = "remote_gen_delete_1")
        fakeHordeApi.onSubmitAsync = {
            dao.deleteById("local_delete_1")
        }

        val notif = repository.dispatchLocalQueuedJob(localQueuedJob("local_delete_1"))
        assertNull(notif)

        assertEquals(listOf("remote_gen_delete_1"), fakeHordeApi.cancelledGenerations)
        assertNull(dao.findById("remote_gen_delete_1"))
    }

    @Test
    fun whenSubmissionSucceedsNormally_remoteGenerationIsNotCancelled() = runBlocking {
        val dao = database.activeJobDao()
        dao.upsert(localQueuedJob("local_normal_1"))

        fakeHordeApi.submitResponse = AsyncRequestResponseDto(id = "remote_gen_normal_1")
        fakeHordeApi.onSubmitAsync = null

        val notif = repository.dispatchLocalQueuedJob(dao.findById("local_normal_1")!!)
        assertNull(notif)

        assertTrue(fakeHordeApi.cancelledGenerations.isEmpty())

        // Verified transitioned to QUEUED with remote ID
        val remoteJob = dao.findById("remote_gen_normal_1")
        assertNotNull(remoteJob)
        assertEquals(JobStatus.QUEUED.name, remoteJob!!.status)
        assertEquals("remote_gen_normal_1", remoteJob.requestId)
        assertNull(dao.findById("local_normal_1"))
    }

    @Test
    fun whenSubmissionFailsAndJobAlreadyCancelled_doesNotOverwriteCancelledStatusOrNotify() = runBlocking {
        val dao = database.activeJobDao()
        dao.upsert(localQueuedJob("local_fail_cancel"))

        fakeHordeApi.submitException = IOException("Network unreachable")
        fakeHordeApi.onSubmitAsync = {
            repository.cancelJobWithPartialRecovery("local_fail_cancel")
        }

        val notif = repository.dispatchLocalQueuedJob(dao.findById("local_fail_cancel")!!)
        // Notification suppressed because user cancelled the job
        assertNull(notif)

        val jobInDb = dao.findById("local_fail_cancel")
        assertNotNull(jobInDb)
        assertEquals(JobStatus.FAILED.name, jobInDb!!.status)
        assertEquals("Cancelled", jobInDb.errorMessage)
    }
}
