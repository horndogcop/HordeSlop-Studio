package net.hordeslop.studio.data.repository

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.*
import net.hordeslop.studio.domain.JobStatus
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OrphanedGenerationCancellationTest {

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

        override suspend fun checkGeneration(id: String): GenerationCheckDto = error("Unexpected call")
        override suspend fun getGenerationStatus(id: String): GenerationStatusDto = error("Unexpected call")
        override suspend fun getImageRequestParameters(id: String): JsonObject = error("Unexpected call")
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
