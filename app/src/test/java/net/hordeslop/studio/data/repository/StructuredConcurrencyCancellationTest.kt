package net.hordeslop.studio.data.repository

import android.content.Context
import androidx.room.Room
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.data.remote.DeletedTeamDto
import net.hordeslop.studio.data.remote.DeletedWorkerDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.data.remote.HordeApiService
import net.hordeslop.studio.data.remote.HordePerformanceDto
import net.hordeslop.studio.data.remote.HordeStyleDto
import net.hordeslop.studio.data.remote.HordeUserDto
import net.hordeslop.studio.data.remote.KudosTransferredDto
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import net.hordeslop.studio.data.remote.ModifyTeamDto
import net.hordeslop.studio.data.remote.ModifyUserDto
import net.hordeslop.studio.data.remote.ModifyWorkerDto
import net.hordeslop.studio.data.remote.SharedKeyDto
import net.hordeslop.studio.data.remote.SimpleResponseDto
import net.hordeslop.studio.data.remote.TeamDetailsDto
import net.hordeslop.studio.data.remote.WorkerDetailsDto
import net.hordeslop.studio.data.remote.WorkerMessageDto
import net.hordeslop.studio.data.remote.WorkerPageDto
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.runCatchingCancellable
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StructuredConcurrencyCancellationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase
    private lateinit var fakeHordeApi: FakeHordeApiService
    private lateinit var fakeCivitaiApi: FakeCivitaiApiService
    private lateinit var repository: HordecraftRepository

    private class FakeHordeApiService : HordeApiService {
        var onGetModels: suspend () -> List<ActiveModelDto> = { emptyList() }
        var onGetImageStyles: suspend (Int) -> List<HordeStyleDto> = { emptyList() }
        var onSubmitAsync: suspend (JsonObject) -> AsyncRequestResponseDto = { error("Unexpected") }

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto = onSubmitAsync(payload)
        override suspend fun checkGeneration(id: String): GenerationCheckDto = error("Unexpected")
        override suspend fun getGenerationStatus(id: String): GenerationStatusDto = error("Unexpected")
        override suspend fun getImageRequestParameters(id: String): JsonObject = error("Unexpected")
        override suspend fun cancelGeneration(id: String): GenerationStatusDto = error("Unexpected")
        override suspend fun getModels(type: String): List<ActiveModelDto> = onGetModels()
        override suspend fun getImageStyles(page: Int): List<HordeStyleDto> = onGetImageStyles(page)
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
        override suspend fun getWorkerMessages(
            userId: Long?,
            workerId: String?,
            validity: String?,
            page: Int?,
        ): List<WorkerMessageDto> = emptyList()
        override suspend fun postWorkerMessage(body: JsonObject): WorkerMessageDto = WorkerMessageDto()
        override suspend fun deleteWorkerMessage(id: String): SimpleResponseDto = SimpleResponseDto()
        override suspend fun getTeams(): List<TeamDetailsDto> = emptyList()
        override suspend fun getTeam(id: String): TeamDetailsDto = TeamDetailsDto(id = id)
        override suspend fun createTeam(body: JsonObject): ModifyTeamDto = ModifyTeamDto()
        override suspend fun updateTeam(id: String, body: JsonObject): ModifyTeamDto = ModifyTeamDto(id = id)
        override suspend fun deleteTeam(id: String): DeletedTeamDto = DeletedTeamDto(deletedId = id)
    }

    private class FakeCivitaiApiService : CivitaiApiService {
        var onGetModelById: suspend (Long) -> CivitaiModelDto = { CivitaiModelDto() }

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
            onGetModelById(id)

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
        fakeCivitaiApi = FakeCivitaiApiService()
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
            civitaiApi = fakeCivitaiApi,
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
