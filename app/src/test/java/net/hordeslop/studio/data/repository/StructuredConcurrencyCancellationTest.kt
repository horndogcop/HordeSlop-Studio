package net.hordeslop.studio.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.content.Context
import androidx.room.Room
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
class StructuredConcurrencyCancellationTest {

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
        var delayMs: Long = 0L

        override suspend fun getModels(type: String): List<ActiveModelDto> {
            if (delayMs > 0) delay(delayMs)
            throw IOException("Network error")
        }

        override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto = error("Unexpected")
        override suspend fun checkGeneration(id: String): GenerationCheckDto = error("Unexpected")
        override suspend fun getGenerationStatus(id: String): GenerationStatusDto = error("Unexpected")
        override suspend fun getImageRequestParameters(id: String): JsonObject = error("Unexpected")
        override suspend fun cancelGeneration(id: String): GenerationStatusDto = error("Unexpected")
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
        override suspend fun createTeam(body: JsonObject): ModifyTeamDto = ModifyTeamDto()
        override suspend fun updateTeam(id: String, body: JsonObject): ModifyTeamDto = ModifyTeamDto(id = id)
        override suspend fun deleteTeam(id: String): DeletedTeamDto = DeletedTeamDto(deletedId = id)
    }

    private class NoOpCivitaiApiService : CivitaiApiService {
        override suspend fun searchModels(authHeader: String?, query: String?, type: String, baseModels: List<String>?, limit: Int, sort: String, nsfw: Boolean) = CivitaiSearchResponseDto()
        override suspend fun getModelById(authHeader: String?, id: Long) = CivitaiModelDto()
        override suspend fun getModelVersionById(authHeader: String?, id: Long) = CivitaiModelVersionDto()
        override suspend fun getImages(authHeader: String?, imageId: Long?, modelVersionId: Long?, limit: Int, nsfw: String?) = CivitaiImagesResponseDto()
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

    @Test(expected = CancellationException::class)
    fun runCatchingCancellableRethrowsCancellationException() = runBlocking {
        fakeHordeApi.delayMs = 100L
        val job = launch {
            repository.fetchModels()
        }
        job.cancel()
        job.join()
    }
}
