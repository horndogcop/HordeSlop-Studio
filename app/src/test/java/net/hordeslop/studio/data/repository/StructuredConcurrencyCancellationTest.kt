package net.hordeslop.studio.data.repository

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.HordeStyleDto
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.testing.FakeCivitaiApiService
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StructuredConcurrencyCancellationTest {

    private lateinit var harness: TestRepositoryHarness
    private lateinit var fakeHordeApi: TestHordeApiService
    private lateinit var fakeCivitaiApi: TestCivitaiApiService
    private val json: Json get() = harness.json
    private val database: HordecraftDatabase get() = harness.database
    private val repository: HordecraftRepository get() = harness.repository

    private class TestHordeApiService : FakeHordeApiService() {
        var onGetModels: suspend () -> List<ActiveModelDto> = { emptyList() }
        var onGetImageStyles: suspend (Int) -> List<HordeStyleDto> = { emptyList() }
        var onSubmitAsync: suspend (JsonObject) -> AsyncRequestResponseDto = { error("Unexpected") }

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto = onSubmitAsync(payload)
        override suspend fun getModels(type: String): List<ActiveModelDto> = onGetModels()
        override suspend fun getImageStyles(page: Int): List<HordeStyleDto> = onGetImageStyles(page)
    }

    private class TestCivitaiApiService : FakeCivitaiApiService() {
        var onGetModelById: suspend (Long) -> CivitaiModelDto = { CivitaiModelDto() }

        override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto =
            onGetModelById(id)
    }

    @Before
    fun setUp() {
        fakeHordeApi = TestHordeApiService()
        fakeCivitaiApi = TestCivitaiApiService()
        harness = TestRepositoryHarness(hordeApi = fakeHordeApi, civitaiApi = fakeCivitaiApi)
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun runCatchingCancellable_rethrowsCancellationException_andWrapsOtherThrowables() {
        var rethrown: CancellationException? = null
        try {
            runCatchingCancellable {
                throw CancellationException("scope cancelled")
            }
        } catch (ce: CancellationException) {
            rethrown = ce
        }
        assertNotNull(rethrown)

        val failureResult = runCatchingCancellable {
            throw IOException("network failure")
        }
        assertTrue(failureResult.isFailure)
        assertTrue(failureResult.exceptionOrNull() is IOException)
    }

    @Test
    fun fetchModels_rethrowsCancellationExceptionWhenScopeCancelled() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        fakeHordeApi.onGetModels = {
            entered.complete(Unit)
            delay(10_000L)
            emptyList()
        }

        var caughtCancellation: CancellationException? = null
        val job = launch {
            try {
                repository.fetchModels()
            } catch (ce: CancellationException) {
                caughtCancellation = ce
                throw ce
            }
        }

        entered.await()
        job.cancelAndJoin()
        assertNotNull(caughtCancellation)
    }

    @Test
    fun fetchCivitaiLoraById_rethrowsCancellationExceptionWhenScopeCancelled() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        fakeCivitaiApi.onGetModelById = {
            entered.complete(Unit)
            delay(10_000L)
            CivitaiModelDto()
        }

        var caughtCancellation: CancellationException? = null
        val job = launch {
            try {
                repository.fetchCivitaiLoraById(modelId = 12345L)
            } catch (ce: CancellationException) {
                caughtCancellation = ce
                throw ce
            }
        }

        entered.await()
        job.cancelAndJoin()
        assertNotNull(caughtCancellation)
    }

    @Test
    fun dispatchLocalQueuedJob_rethrowsCancellationWithoutMarkingJobFailed() = runBlocking {
        val jobId = "local_cancel_test"
        val entity = ActiveJobEntity(
            id = jobId,
            requestId = "",
            prompt = "a test prompt",
            negativePrompt = "",
            modelsJoined = "Juggernaut XL",
            status = JobStatus.LOCAL_QUEUED.name,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            seed = "",
            steps = 25,
            cfg = 7.0f,
            clipSkip = 1,
            sampler = "k_euler",
            scheduler = "normal",
            width = 512,
            height = 512,
            submittedPayloadJson = """{"prompt":"a test prompt","params":{"steps":25},"models":["Juggernaut XL"]}""",
            errorMessage = null,
            createdAtMillis = 1_000L,
        )
        database.activeJobDao().upsert(entity)

        val entered = CompletableDeferred<Unit>()
        fakeHordeApi.onSubmitAsync = {
            entered.complete(Unit)
            delay(10_000L)
            AsyncRequestResponseDto(id = "remote-1")
        }

        var caughtCancellation: CancellationException? = null
        val job = launch {
            try {
                repository.dispatchLocalQueuedJob(entity)
            } catch (ce: CancellationException) {
                caughtCancellation = ce
                throw ce
            }
        }

        entered.await()
        job.cancelAndJoin()
        assertNotNull(caughtCancellation)
        assertEquals(JobStatus.LOCAL_QUEUED.name, database.activeJobDao().findById(jobId)!!.status)
    }
}
