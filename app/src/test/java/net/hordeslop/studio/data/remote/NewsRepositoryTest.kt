package net.hordeslop.studio.data.remote

import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import net.hordeslop.studio.data.remote.NewsRepository.Companion.toNewsItem
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.NewsImportance
import net.hordeslop.studio.domain.NewsSource
import net.hordeslop.studio.testing.FakeHordeApiService
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsRepositoryTest {

    @Test
    fun parseNewsArrayJsonHandlesNullTagsMissingUrlsUnknownKeysAndMalformedEntries() {
        val raw = """
            [
              {
                "date_published": "2026-12-22",
                "title": "Support AI Horde",
                "newspiece": "Donate at [Haidra](https://haidra.net/donate/).",
                "importance": "Information",
                "tags": null,
                "extra_future_field": 42
              },
              "not-an-object",
              123,
              {
                "date_published": "2026-12-21",
                "title": "Malformed tags",
                "newspiece": "Should be skipped",
                "tags": "oops"
              },
              {
                "date_published": "2026-12-20",
                "title": "Clean item",
                "newspiece": "Details here",
                "importance": "Workers",
                "tags": ["gpu", null, "  ", "GPU"],
                "more_info_urls": ["https://example.com/a", "javascript:alert(1)", "/relative"]
              }
            ]
        """.trimIndent()

        val dtos = NewsRepository.parseNewsArrayJson(raw, HordeJson.app)
        assertEquals(2, dtos.size)

        val first = dtos[0].toNewsItem(NewsSource.HORDE_SLOP_STUDIO)
        assertNotNull(first)
        assertEquals(emptyList<String>(), first!!.tags)
        assertEquals(emptyList<String>(), first.moreInfoUrls)
        assertEquals(NewsImportance.INFORMATION, first.importance)

        val second = dtos[1].toNewsItem(NewsSource.AI_HORDE)
        assertNotNull(second)
        assertEquals(listOf("gpu"), second!!.tags)
        assertEquals(listOf("https://example.com/a"), second.moreInfoUrls)
        assertEquals(NewsImportance.WORKERS, second.importance)
    }

    @Test(expected = SerializationException::class)
    fun parseNewsArrayJsonRejectsNonArrayRoot() {
        NewsRepository.parseNewsArrayJson("""{"title":"wrong shape"}""", HordeJson.app)
    }

    @Test(expected = SerializationException::class)
    fun parseNewsArrayJsonRejectsEmptyBody() {
        NewsRepository.parseNewsArrayJson("   ", HordeJson.app)
    }

    @Test
    fun toNewsItemSkipsBlankTitleOrBodyAndPreservesUnknownImportanceLabel() {
        assertNull(
            HordeNewsItemDto(datePublished = "2026-12-22", title = "   ", newspiece = "body")
                .toNewsItem(NewsSource.AI_HORDE),
        )
        assertNull(
            HordeNewsItemDto(datePublished = "2026-12-22", title = "title", newspiece = " ")
                .toNewsItem(NewsSource.AI_HORDE),
        )
        val custom = HordeNewsItemDto(
            datePublished = "2026-12-22",
            title = "Patch",
            newspiece = "Notes",
            importance = "ReleaseNote",
        ).toNewsItem(NewsSource.HORDE_SLOP_STUDIO)
        assertNotNull(custom)
        assertEquals("ReleaseNote", custom!!.importanceLabel)
        assertEquals(NewsImportance.OTHER, custom.importance)

        val defaulted = HordeNewsItemDto(
            datePublished = "2026-12-22",
            title = "Notice",
            newspiece = "Body",
            importance = "   ",
        ).toNewsItem(NewsSource.AI_HORDE)
        assertEquals("Information", defaulted!!.importanceLabel)
        assertEquals(NewsImportance.INFORMATION, defaulted.importance)
    }

    @Test
    fun fetchMergedNewsIsolatesPartialAndTotalFailures(): Unit = runBlocking {
        val samplePagesJson = """
            [
              {
                "date_published": "2026-12-22",
                "title": "Studio Release",
                "newspiece": "New release out.",
                "importance": "Information",
                "tags": ["release"],
                "more_info_urls": ["https://github.com/horndogcop/HordeSlop-Studio/releases"]
              }
            ]
        """.trimIndent()
        val hordeItem = HordeNewsItemDto(
            datePublished = "2026-12-21",
            title = "Horde Notice",
            newspiece = "Workers updated.",
            importance = "Workers",
        )

        // Case 1: AI Horde fails, GitHub Pages succeeds
        val hordeFailsRepo = NewsRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getNews(bypassCache: String?): List<HordeNewsItemDto> {
                    throw IOException("Horde offline")
                }
            },
            rawOkHttpClient = fakeClient { req -> okJson(req, samplePagesJson) },
            json = HordeJson.app,
            monoClockMs = { 1_000L },
        )
        val hordeFailsResult = hordeFailsRepo.fetchMergedNews()
        assertEquals(listOf("Studio Release"), hordeFailsResult.items.map { it.title })
        assertEquals(setOf(NewsSource.AI_HORDE), hordeFailsResult.sourceErrors.keys)

        // Case 2: GitHub Pages fails, AI Horde succeeds
        val pagesFailsRepo = NewsRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getNews(bypassCache: String?): List<HordeNewsItemDto> =
                    listOf(hordeItem)
            },
            rawOkHttpClient = fakeClient { req -> errorResponse(req, 404, "Not Found") },
            json = HordeJson.app,
            monoClockMs = { 1_000L },
        )
        val pagesFailsResult = pagesFailsRepo.fetchMergedNews()
        assertEquals(listOf("Horde Notice"), pagesFailsResult.items.map { it.title })
        assertEquals(setOf(NewsSource.HORDE_SLOP_STUDIO), pagesFailsResult.sourceErrors.keys)

        // Case 3: Both fail
        val bothFailRepo = NewsRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getNews(bypassCache: String?): List<HordeNewsItemDto> {
                    throw IOException("Horde down")
                }
            },
            rawOkHttpClient = fakeClient { _ -> throw IOException("No network") },
            json = HordeJson.app,
            monoClockMs = { 1_000L },
        )
        val bothFailResult = bothFailRepo.fetchMergedNews()
        assertTrue(bothFailResult.items.isEmpty())
        assertEquals(
            setOf(NewsSource.AI_HORDE, NewsSource.HORDE_SLOP_STUDIO),
            bothFailResult.sourceErrors.keys,
        )
    }

    @Test
    fun pagesCacheUsesTtlConditionalEtagAndForceBypass(): Unit = runBlocking {
        val clockMs = AtomicLong(1_000L)
        val pagesHits = AtomicInteger(0)
        val lastIfNoneMatch = AtomicReference<String?>(null)
        val lastHordeBypass = AtomicReference<String?>(null)
        var nextStatus = 200
        var nextEtag: String? = "\"v1\""
        var nextBody = """
            [
              {
                "date_published": "2026-12-22",
                "title": "First",
                "newspiece": "Body 1",
                "importance": "Information"
              }
            ]
        """.trimIndent()

        val repo = NewsRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getNews(bypassCache: String?): List<HordeNewsItemDto> {
                    lastHordeBypass.set(bypassCache)
                    return emptyList()
                }
            },
            rawOkHttpClient = fakeClient { req ->
                pagesHits.incrementAndGet()
                lastIfNoneMatch.set(req.header("If-None-Match"))
                if (nextStatus == 304) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(304)
                        .message("Not Modified")
                        .body(ByteArray(0).toResponseBody(null))
                        .build()
                } else {
                    okJson(req, nextBody, etag = nextEtag)
                }
            },
            json = HordeJson.app,
            cacheTtlMs = 60_000L,
            monoClockMs = { clockMs.get() },
        )

        val initial = repo.fetchMergedNews(force = false)
        assertEquals(1, pagesHits.get())
        assertNull(lastIfNoneMatch.get())
        assertNull(lastHordeBypass.get())
        assertEquals(listOf("First"), initial.items.map { it.title })

        // Within TTL -> zero network hits
        clockMs.addAndGet(30_000L)
        val cached = repo.fetchMergedNews(force = false)
        assertEquals(1, pagesHits.get())
        assertEquals(listOf("First"), cached.items.map { it.title })

        // After TTL -> sends If-None-Match, handles 304 and reuses cached items
        clockMs.addAndGet(60_000L)
        nextStatus = 304
        val revalidated = repo.fetchMergedNews(force = false)
        assertEquals(2, pagesHits.get())
        assertEquals("\"v1\"", lastIfNoneMatch.get())
        assertEquals(listOf("First"), revalidated.items.map { it.title })
        assertTrue(revalidated.sourceErrors.isEmpty())

        // force = true -> bypasses TTL and passes X-Horde-Bypass-Cache header
        nextStatus = 200
        nextEtag = "\"v2\""
        nextBody = """
            [
              {
                "date_published": "2026-12-23",
                "title": "Second",
                "newspiece": "Body 2",
                "importance": "Information"
              }
            ]
        """.trimIndent()
        val forced = repo.fetchMergedNews(force = true)
        assertEquals(3, pagesHits.get())
        assertEquals("true", lastHordeBypass.get())
        assertEquals(listOf("Second"), forced.items.map { it.title })
    }

    @Test
    fun refreshRetainsPreviousItemsForFailedSourceWhileReportingError(): Unit = runBlocking {
        var failHorde = false
        val repo = NewsRepository(
            hordeApi = object : FakeHordeApiService() {
                override suspend fun getNews(bypassCache: String?): List<HordeNewsItemDto> {
                    if (failHorde) throw IOException("Temporary failure")
                    return listOf(
                        HordeNewsItemDto(
                            datePublished = "2026-12-21",
                            title = "Horde Item",
                            newspiece = "Still retained",
                            importance = "Information",
                        ),
                    )
                }
            },
            rawOkHttpClient = fakeClient { req ->
                okJson(
                    req,
                    """[{"date_published":"2026-12-22","title":"Studio Item","newspiece":"Fresh","importance":"Information"}]""",
                )
            },
            json = HordeJson.app,
            monoClockMs = { 1_000L },
        )

        repo.refresh(force = false)
        assertEquals(listOf("Studio Item", "Horde Item"), repo.uiState.value.items.map { it.title })
        assertTrue(repo.uiState.value.hasLoadedOnce)

        failHorde = true
        repo.refresh(force = true)
        assertEquals(listOf("Studio Item", "Horde Item"), repo.uiState.value.items.map { it.title })
        assertEquals(setOf(NewsSource.AI_HORDE), repo.uiState.value.sourceErrors.keys)
        assertFalse(repo.uiState.value.isRefreshing)
    }

    @Test
    fun rateLimitConfigClassifiesStatusNewsCorrectly() {
        val rule = HordeEndpointClassifier.classify(
            method = "GET",
            pathSegments = listOf("api", "v2", "status", "news"),
            configuredBaseUrl = HordeConstants.DEFAULT_API_BASE_URL,
        )
        assertEquals("/status/news", rule.pathKey)
        assertEquals(EndpointBucketId.METADATA_READ, rule.bucket)
        assertEquals(PriorityLane.BACKGROUND_METADATA, rule.lane)
        assertTrue(rule.cacheEnabled)
        assertEquals(HordeConstants.NEWS_CACHE_TTL_MS, rule.cacheTtlMs)
        assertEquals(1_800_000L, rule.cacheTtlMs)
        assertTrue(rule.keyByUrl)
        assertFalse(rule.keyByApiKey)
        assertTrue(rule.deduplicateInFlight)
        assertEquals("news", rule.category)
        assertTrue(rule.autoRetryGetHead)
        assertEquals(2, rule.maxRetries)
    }

    private fun fakeClient(handler: (Request) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain -> handler(chain.request()) }
            .build()

    private fun okJson(req: Request, body: String, etag: String? = null): Response {
        val builder = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
        if (etag != null) {
            builder.header("ETag", etag)
        }
        return builder.build()
    }

    private fun errorResponse(req: Request, code: Int, message: String): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .body("{\"error\":\"$message\"}".toResponseBody("application/json".toMediaType()))
            .build()
}
