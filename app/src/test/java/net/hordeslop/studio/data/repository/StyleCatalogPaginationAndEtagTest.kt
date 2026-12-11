package net.hordeslop.studio.data.repository

import android.content.Context
import androidx.room.Room
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.local.HordecraftDatabase
import net.hordeslop.studio.data.local.StyleCacheManager
import net.hordeslop.studio.data.local.WebpStorageManager
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.data.remote.ConditionalHordeStylesService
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
import net.hordeslop.studio.domain.HordeConstants
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StyleCatalogPaginationAndEtagTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private lateinit var context: Context
    private lateinit var database: HordecraftDatabase
    private lateinit var styleCacheRoot: File
    private lateinit var styleCacheManager: StyleCacheManager

    private class StubHordeApiService : HordeApiService {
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

    private class StubCivitaiApiService : CivitaiApiService {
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
        styleCacheRoot = File(
            System.getProperty("java.io.tmpdir", "/tmp"),
            "issue281_style_cache_${System.nanoTime()}",
        ).apply { mkdirs() }
        styleCacheManager = StyleCacheManager(json = json, baseCacheDir = styleCacheRoot)
    }

    @After
    fun tearDown() {
        database.close()
        styleCacheRoot.deleteRecursively()
    }

    @Test
    fun loadRepoStylesFromUrls_sendsIfNoneMatchAndReusesCachedStylesOn304() = runBlocking {
        val stylesUrl = "https://raw.githubusercontent.com/example/styles/main/styles.json"
        val categoriesUrl = "https://raw.githubusercontent.com/example/styles/main/categories.json"
        val stylesEtag = "\"styles-v1-etag\""
        val categoriesEtag = "\"categories-v1-etag\""

        val stylesPayloadsServed = AtomicInteger(0)
        val categoriesPayloadsServed = AtomicInteger(0)
        val seenStylesIfNoneMatch = CopyOnWriteArrayList<String?>()
        val seenCategoriesIfNoneMatch = CopyOnWriteArrayList<String?>()

        val stylesJson = """
            {
              "Neon Noir": {"prompt": "{p}, neon noir###{np}", "model": "Juggernaut XL", "steps": 28},
              "Oil Painting": {"prompt": "{p}, impasto oil###{np}", "model": "Deliberate", "steps": 30}
            }
        """.trimIndent()
        val categoriesJson = """
            {
              "Sci-Fi": ["Neon Noir"],
              "Fine Art": ["Oil Painting"]
            }
        """.trimIndent()

        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                val ifNoneMatch = req.header("If-None-Match")
                when (url) {
                    stylesUrl -> {
                        seenStylesIfNoneMatch += ifNoneMatch
                        if (ifNoneMatch == stylesEtag) {
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(304)
                                .message("Not Modified")
                                .header("ETag", stylesEtag)
                                .body("".toResponseBody("application/json".toMediaType()))
                                .build()
                        } else {
                            stylesPayloadsServed.incrementAndGet()
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(200)
                                .message("OK")
                                .header("ETag", stylesEtag)
                                .body(stylesJson.toResponseBody("application/json".toMediaType()))
                                .build()
                        }
                    }
                    categoriesUrl -> {
                        seenCategoriesIfNoneMatch += ifNoneMatch
                        if (ifNoneMatch == categoriesEtag) {
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(304)
                                .message("Not Modified")
                                .header("ETag", categoriesEtag)
                                .body("".toResponseBody("application/json".toMediaType()))
                                .build()
                        } else {
                            categoriesPayloadsServed.incrementAndGet()
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(200)
                                .message("OK")
                                .header("ETag", categoriesEtag)
                                .body(categoriesJson.toResponseBody("application/json".toMediaType()))
                                .build()
                        }
                    }
                    else -> error("Unexpected URL: $url")
                }
            }
            .build()

        val repo = ModelReferenceRepository(okHttp, json)
        val (firstStyles, _) = repo.loadRepoStylesFromUrls(
            repoUrls = listOf(stylesUrl),
            previewsMap = emptyMap(),
            styleCacheManager = styleCacheManager,
            forceRefresh = true,
        )
        assertEquals(2, firstStyles.size)
        assertEquals(1, stylesPayloadsServed.get())
        assertEquals(1, categoriesPayloadsServed.get())

        val persistedBundle = styleCacheManager.getCachedRepoBundle(stylesUrl)
        assertEquals(stylesEtag, persistedBundle?.etag)
        assertEquals(categoriesEtag, persistedBundle?.categoriesEtag)

        // Force refresh again -> must send If-None-Match headers, receive 304, and skip re-downloading bodies
        val (refreshedStyles, refreshedCategories) = repo.loadRepoStylesFromUrls(
            repoUrls = listOf(stylesUrl),
            previewsMap = emptyMap(),
            styleCacheManager = styleCacheManager,
            forceRefresh = true,
        )
        assertEquals(2, refreshedStyles.size)
        assertEquals(listOf("Sci-Fi"), refreshedCategories["neon noir"])
        assertEquals(listOf("Fine Art"), refreshedCategories["oil painting"])
        assertEquals(listOf(null, stylesEtag), seenStylesIfNoneMatch)
        assertEquals(listOf(null, categoriesEtag), seenCategoriesIfNoneMatch)
        assertEquals(1, stylesPayloadsServed.get())
        assertEquals(1, categoriesPayloadsServed.get())
    }

    @Test
    fun loadStylePreviews_sendsIfNoneMatchAndReusesCacheOn304() = runBlocking {
        val previewsEtag = "\"previews-v1\""
        val payloadsServed = AtomicInteger(0)
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val ifNoneMatch = req.header("If-None-Match")
                if (ifNoneMatch == previewsEtag) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(304)
                        .message("Not Modified")
                        .header("ETag", previewsEtag)
                        .body("".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    payloadsServed.incrementAndGet()
                    val body = """{"Neon Noir":{"place":"https://example.com/neon.webp"}}"""
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("ETag", previewsEtag)
                        .body(body.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
            .build()

        val repo = ModelReferenceRepository(okHttp, json)
        val first = repo.loadStylePreviews(HordeConstants.DEFAULT_STYLES_PREVIEWS_URL, forceRefresh = true)
        assertEquals(listOf("https://example.com/neon.webp"), first["neon noir"])
        assertEquals(1, payloadsServed.get())

        val second = repo.loadStylePreviews(HordeConstants.DEFAULT_STYLES_PREVIEWS_URL, forceRefresh = true)
        assertEquals(listOf("https://example.com/neon.webp"), second["neon noir"])
        assertEquals(1, payloadsServed.get())
    }

    @Test
    fun fetchStyles_paginatesInBoundedChunksOfTwoAndStopsAtShortPage() = runBlocking {
        val activeCalls = AtomicInteger(0)
        val maxConcurrentCalls = AtomicInteger(0)
        val pagesRequested = CopyOnWriteArrayList<Int>()

        val offlineOkHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val conditionalApi = object : ConditionalHordeStylesService {
            override suspend fun getImageStylesWithResponse(
                page: Int,
                ifNoneMatch: String?,
            ): retrofit2.Response<List<HordeStyleDto>> {
                pagesRequested += page
                val nowActive = activeCalls.incrementAndGet()
                maxConcurrentCalls.updateAndGet { prev -> maxOf(prev, nowActive) }
                try {
                    delay(40L)
                    val count = when (page) {
                        1, 2, 3, 4 -> 25
                        5 -> 8
                        else -> 0
                    }
                    val items = (1..count).map { idx ->
                        HordeStyleDto(
                            id = "api_p${page}_$idx",
                            name = "Style P$page #$idx",
                        )
                    }
                    return retrofit2.Response.success(items)
                } finally {
                    activeCalls.decrementAndGet()
                }
            }
        }

        val repo = HordecraftRepository(
            context = context,
            database = database,
            settingsStore = (context as HordecraftApp).container.settingsStore,
            promptHistoryDao = database.promptHistoryDao(),
            modelDefaultsDao = database.modelDefaultsDao(),
            savedImageDao = database.savedImageDao(),
            activeJobDao = database.activeJobDao(),
            hordeApi = StubHordeApiService(),
            civitaiApi = StubCivitaiApiService(),
            modelRefRepo = ModelReferenceRepository(offlineOkHttp, json),
            storageManager = WebpStorageManager(context),
            downloadOkHttpClient = offlineOkHttp,
            json = json,
            styleCacheManager = styleCacheManager,
            conditionalStylesApi = conditionalApi,
        )

        val styles = repo.fetchStyles(knownUsername = null, forceRefresh = true)
        val apiStyles = styles.filter { it.inApi }
        assertEquals(108, apiStyles.size)
        assertTrue(
            "Expected bounded concurrency <= 2, observed ${maxConcurrentCalls.get()}",
            maxConcurrentCalls.get() in 1..HordecraftRepository.MAX_STYLE_PAGE_CONCURRENCY,
        )
        assertEquals(
            "Expected chunks of 2 to achieve 2 concurrent calls on multi-page fetch",
            2,
            maxConcurrentCalls.get(),
        )
        assertFalse("Pages beyond 5 must not be requested", pagesRequested.any { it > 6 })
    }

    @Test
    fun fetchStyles_whenPage1Returns304OnIfNoneMatch_skipsDownstreamPages() = runBlocking {
        val pagesRequested = CopyOnWriteArrayList<Int>()
        val seenIfNoneMatch = CopyOnWriteArrayList<String?>()
        val apiEtag = "\"api-styles-etag-v1\""

        val offlineOkHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        var returnNotModified = false
        val conditionalApi = object : ConditionalHordeStylesService {
            override suspend fun getImageStylesWithResponse(
                page: Int,
                ifNoneMatch: String?,
            ): retrofit2.Response<List<HordeStyleDto>> {
                pagesRequested += page
                if (page == 1) {
                    seenIfNoneMatch += ifNoneMatch
                }
                if (returnNotModified && page == 1 && ifNoneMatch == apiEtag) {
                    val raw304 = Response.Builder()
                        .request(okhttp3.Request.Builder().url("https://aihorde.net/api/v2/styles/image?page=1").build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(304)
                        .message("Not Modified")
                        .header("ETag", apiEtag)
                        .build()
                    return retrofit2.Response.error(
                        "".toResponseBody("application/json".toMediaType()),
                        raw304,
                    )
                }
                val count = when (page) {
                    1, 2 -> 25
                    3 -> 5
                    else -> 0
                }
                val items = (1..count).map { idx ->
                    HordeStyleDto(
                        id = "api_p${page}_$idx",
                        name = "Cached Style P$page #$idx",
                    )
                }
                return retrofit2.Response.success(
                    items,
                    Headers.headersOf("ETag", apiEtag),
                )
            }
        }

        val repo = HordecraftRepository(
            context = context,
            database = database,
            settingsStore = (context as HordecraftApp).container.settingsStore,
            promptHistoryDao = database.promptHistoryDao(),
            modelDefaultsDao = database.modelDefaultsDao(),
            savedImageDao = database.savedImageDao(),
            activeJobDao = database.activeJobDao(),
            hordeApi = StubHordeApiService(),
            civitaiApi = StubCivitaiApiService(),
            modelRefRepo = ModelReferenceRepository(offlineOkHttp, json),
            storageManager = WebpStorageManager(context),
            downloadOkHttpClient = offlineOkHttp,
            json = json,
            styleCacheManager = styleCacheManager,
            conditionalStylesApi = conditionalApi,
        )

        // First load populates API styles cache + ETag
        val initial = repo.fetchStyles(knownUsername = null, forceRefresh = true)
        assertEquals(55, initial.count { it.inApi })
        assertEquals(listOf<String?>(null), seenIfNoneMatch)

        // Force refresh with 304 Not Modified on page 1 -> must skip pages 2..15 completely
        pagesRequested.clear()
        returnNotModified = true
        val refreshed = repo.fetchStyles(knownUsername = null, forceRefresh = true)
        assertEquals(55, refreshed.count { it.inApi })
        assertEquals(listOf(1), pagesRequested.toList())
        assertEquals(listOf(null, apiEtag), seenIfNoneMatch)
    }
}
