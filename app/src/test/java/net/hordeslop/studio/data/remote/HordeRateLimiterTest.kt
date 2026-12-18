package net.hordeslop.studio.data.remote

import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.ActiveJobEntity
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.testing.FakeHordeApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HordeRateLimiterTest {

    @Test
    fun effectiveMinIntervalMsLegacyHelperClampsCorrectly() {
        assertEquals(1_100L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(1))
        assertEquals(2_000L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(2))
        assertEquals(30_000L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(30))
        assertEquals(30_000L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(99))
    }

    @Test
    fun budgetScalesProportionallyWithMaxConcurrentRequestsAndRelaxesCustomServer() {
        val fullOfficial = HordeRateLimitBudget.forConfig(30, isOfficialServer = true)
        assertEquals(1.0, fullOfficial.shareRatio, 0.0001)
        assertEquals(8, fullOfficial.globalCapacity)
        assertEquals(70.0, fullOfficial.globalRefillTokensPerMinute, 0.0001)
        assertEquals(300L, fullOfficial.globalMinSpacingMs)
        assertEquals(2_100L, fullOfficial.checkTickIntervalMs)
        assertEquals(9, fullOfficial.limitFor(EndpointBucketId.GENERATE_SUBMIT).maxRequests)

        val halfOfficial = HordeRateLimitBudget.forConfig(15, isOfficialServer = true)
        assertEquals(0.5, halfOfficial.shareRatio, 0.0001)
        assertEquals(4, halfOfficial.globalCapacity)
        assertEquals(35.0, halfOfficial.globalRefillTokensPerMinute, 0.0001)
        assertEquals(600L, halfOfficial.globalMinSpacingMs)
        assertEquals(4_200L, halfOfficial.checkTickIntervalMs)
        assertEquals(4, halfOfficial.limitFor(EndpointBucketId.GENERATE_SUBMIT).maxRequests)
        assertEquals(4_200L, halfOfficial.limitFor(EndpointBucketId.GENERATE_CHECK).minSpacingMs)

        val minOfficial = HordeRateLimitBudget.forConfig(1, isOfficialServer = true)
        assertTrue(minOfficial.globalCapacity >= 2)
        assertTrue(minOfficial.globalRefillTokensPerMinute >= 4.0)
        assertEquals(1, minOfficial.limitFor(EndpointBucketId.GENERATE_SUBMIT).maxRequests)
        assertEquals(12_000L, minOfficial.checkTickIntervalMs)

        val customServer = HordeRateLimitBudget.forConfig(15, isOfficialServer = false)
        assertFalse(customServer.isOfficialServer)
        assertEquals(32, customServer.globalCapacity)
        assertEquals(600.0, customServer.globalRefillTokensPerMinute, 0.0001)
        assertEquals(50L, customServer.globalMinSpacingMs)
        assertTrue(customServer.limitFor(EndpointBucketId.GENERATE_SUBMIT).maxRequests >= 24)

        assertTrue(HordeRateLimitBudget.isOfficialServerUrl("https://aihorde.net/api/v2/"))
        assertTrue(HordeRateLimitBudget.isOfficialServerUrl("https://stablehorde.net/api/v2/"))
        assertFalse(HordeRateLimitBudget.isOfficialServerUrl("https://my-custom-horde.local/api/v2/"))
    }

    @Test
    fun interceptorObservesConfiguredConcurrencyAndServerChanges() {
        var maxConcurrent = 30
        var baseUrl = HordeConstants.DEFAULT_API_BASE_URL
        val interceptor = HordeRateLimiterInterceptor(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { HordeConstants.ANONYMOUS_KEY },
            maxConcurrentProvider = { maxConcurrent },
        )

        assertTrue(interceptor.currentBudget.isOfficialServer)
        assertEquals(300L, interceptor.currentMinIntervalMs)
        assertEquals(9, interceptor.currentBudget.limitFor(EndpointBucketId.GENERATE_SUBMIT).maxRequests)

        maxConcurrent = 15
        assertEquals(600L, interceptor.currentMinIntervalMs)
        assertEquals(4, interceptor.currentBudget.limitFor(EndpointBucketId.GENERATE_SUBMIT).maxRequests)

        baseUrl = "https://custom.horde.example/api/v2/"
        assertFalse(interceptor.currentBudget.isOfficialServer)
        assertEquals(50L, interceptor.currentMinIntervalMs)
    }

    @Test
    fun governorReservesLane1TokensAndEnforcesTier1Spacing() {
        val virtualClockMs = AtomicLong(10_000L)
        val totalSleptMs = AtomicLong(0L)
        val governor = HordeRateLimitGovernor(
            budgetProvider = { HordeRateLimitBudget.forConfig(30, isOfficialServer = true) },
            monoClockMs = { virtualClockMs.get() },
            sleeper = { ms ->
                totalSleptMs.addAndGet(ms)
                virtualClockMs.addAndGet(ms)
            },
        )

        // Cap = 8, Lane 1 reserve = 2 -> Lane 3/4 can consume at most 6 tokens before waiting for refill
        val lane3Rule = HordeEndpointClassifier.classify("GET", listOf("api", "v2", "find_user"))
        val lane1Rule = HordeEndpointClassifier.classify("DELETE", listOf("api", "v2", "generate", "status", "abc"))

        // Fire 6 Lane 3/4 requests via metadata/find_user mix so Tier 1 allows 6 calls
        val metadataRule = HordeEndpointClassifier.classify("GET", listOf("api", "v2", "workers"))
        repeat(6) {
            governor.acquire(metadataRule).close()
            virtualClockMs.addAndGet(300L)
        }
        // Now only reserved Lane 1 tokens remain (or near 2 left).
        // Next Lane 3 call requires sleeping for token refill, whereas Lane 1 should pass after global spacing.
        val beforeLane1 = totalSleptMs.get()
        governor.acquire(lane1Rule).close()
        assertEquals(beforeLane1, totalSleptMs.get())

        val beforeLane3 = totalSleptMs.get()
        governor.acquire(lane3Rule).close()
        assertTrue("Expected Lane 3 request to sleep for token refill past Lane 1 reserve", totalSleptMs.get() > beforeLane3)
    }

    @Test
    fun headerCalibrationDownscalesCeilingAndPausesOnRemainingOne() {
        val monoClockMs = AtomicLong(50_000L)
        val wallClockMs = AtomicLong(1_700_000_000_000L)
        val sleptMs = AtomicLong(0L)
        val governor = HordeRateLimitGovernor(
            budgetProvider = { HordeRateLimitBudget.forConfig(30, isOfficialServer = true) },
            monoClockMs = { monoClockMs.get() },
            wallClockMs = { wallClockMs.get() },
            sleeper = { ms ->
                sleptMs.addAndGet(ms)
                monoClockMs.addAndGet(ms)
                wallClockMs.addAndGet(ms)
            },
        )
        val statusRule = HordeEndpointClassifier.classify("GET", listOf("api", "v2", "generate", "status", "job-1"))

        val headers = Headers.headersOf(
            "X-RateLimit-Limit", "5",
            "X-RateLimit-Remaining", "1",
            "X-RateLimit-Reset", "1700000010", // 10s ahead
        )
        governor.inspectResponseHeaders(statusRule, 200, headers)

        val pauseMs = governor.getBucketPauseRemainingMs(EndpointBucketId.GENERATE_STATUS, monoClockMs.get())
        assertTrue("Expected preemptive pause >= 10_000ms, got $pauseMs", pauseMs >= 10_000L)

        // Parsing integer & HTTP-date Retry-After headers
        assertEquals(7_000L, HordeRateLimitGovernor.parseRetryAfterMs("7", wallClockMs.get()))
        val httpDateDelay = HordeRateLimitGovernor.parseRetryAfterMs(
            "Wed, 21 Oct 2015 07:28:10 GMT",
            1_445_412_480_000L, // Wed, 21 Oct 2015 07:28:00 GMT
        )
        assertEquals(10_000L, httpDateDelay)
    }

    @Test
    fun circuitBreaker429PausesLanes234WhileAllowingLane1AndEnforcesCooldown() {
        val monoClockMs = AtomicLong(100_000L)
        val wallClockMs = AtomicLong(1_700_000_000_000L)
        val sleptMs = AtomicLong(0L)
        val governor = HordeRateLimitGovernor(
            budgetProvider = { HordeRateLimitBudget.forConfig(30, isOfficialServer = true) },
            monoClockMs = { monoClockMs.get() },
            wallClockMs = { wallClockMs.get() },
            sleeper = { ms ->
                sleptMs.addAndGet(ms)
                monoClockMs.addAndGet(ms)
                wallClockMs.addAndGet(ms)
            },
        )

        val checkRule = HordeEndpointClassifier.classify("GET", listOf("api", "v2", "generate", "check", "job-1"))
        val cancelRule = HordeEndpointClassifier.classify("DELETE", listOf("api", "v2", "generate", "status", "job-1"))

        val resolvedBackoff = governor.inspectResponseHeaders(
            rule = checkRule,
            statusCode = 429,
            headers = Headers.headersOf("Retry-After", "12"),
        )
        assertEquals(12_000L, resolvedBackoff)
        assertTrue(governor.getCheckSchedulerBackoffRemainingMs(monoClockMs.get()) >= 12_000L)
        assertEquals(0L, governor.getGlobalPauseRemainingMs(PriorityLane.CRITICAL_MUTATIONS, monoClockMs.get()))
        assertTrue(governor.getGlobalPauseRemainingMs(PriorityLane.ACTIVE_JOB_TRACKING, monoClockMs.get()) >= 12_000L)
        assertTrue(governor.isInPostRecoveryCooldown(monoClockMs.get()))

        // Lane 1 cancel should proceed immediately without sleeping 12s
        governor.acquire(cancelRule).close()
        assertEquals(0L, sleptMs.get())

        // After global pause ends (12s later), post-recovery 0.75x cooldown stays active until 180s later
        monoClockMs.addAndGet(15_000L)
        assertEquals(0L, governor.getGlobalPauseRemainingMs(PriorityLane.ACTIVE_JOB_TRACKING, monoClockMs.get()))
        assertTrue(governor.isInPostRecoveryCooldown(monoClockMs.get()))
        monoClockMs.addAndGet(190_000L)
        assertFalse(governor.isInPostRecoveryCooldown(monoClockMs.get()))
    }

    @Test
    fun interceptorCachesByQueryAndApiKeyInvalidatesOnMutationAndCoalescesInFlight() {
        val virtualClockMs = AtomicLong(10_000L)
        var currentApiKey = "key-alpha"
        val networkCalls = AtomicInteger(0)

        val interceptor = HordeRateLimiterInterceptor(
            baseUrlProvider = { "https://aihorde.net/api/v2/" },
            apiKeyProvider = { currentApiKey },
            maxConcurrentProvider = { 30 },
            elapsedRealtimeProvider = { virtualClockMs.get() },
            sleeper = { ms -> virtualClockMs.addAndGet(ms) },
        )

        // 1. Metadata GET /status/models caches by query string
        val req1 = Request.Builder().url("https://aihorde.net/api/v2/status/models?type=image").build()
        val req1Same = Request.Builder().url("https://aihorde.net/api/v2/status/models?type=image").build()
        val req2DiffQuery = Request.Builder().url("https://aihorde.net/api/v2/status/models?type=text").build()

        interceptor.intercept(FakeChain(req1) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """[{"name":"model-a"}]""")
        }).close()
        // Second call within 300s TTL hits cache
        interceptor.intercept(FakeChain(req1Same) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """[{"name":"model-a"}]""")
        }).close()
        assertEquals(1, networkCalls.get())

        // Different query string misses cache
        interceptor.intercept(FakeChain(req2DiffQuery) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """[{"name":"model-b"}]""")
        }).close()
        assertEquals(2, networkCalls.get())

        // 2. /find_user caches per API key and is invalidated by PUT /users/:id
        val findUserReq = Request.Builder().url("https://aihorde.net/api/v2/find_user").build()
        interceptor.intercept(FakeChain(findUserReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """{"id":1}""")
        }).close()
        interceptor.intercept(FakeChain(findUserReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """{"id":1}""")
        }).close()
        assertEquals(3, networkCalls.get())

        // Changing API key misses cache
        currentApiKey = "key-beta"
        virtualClockMs.addAndGet(11_000L)
        interceptor.intercept(FakeChain(findUserReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """{"id":2}""")
        }).close()
        assertEquals(4, networkCalls.get())

        // PUT /users/2 invalidates "user" category for key-beta
        val putUserReq = Request.Builder()
            .url("https://aihorde.net/api/v2/users/2")
            .put("{}".toRequestBody("application/json".toMediaType()))
            .build()
        interceptor.intercept(FakeChain(putUserReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """{"id":2}""")
        }).close()
        assertEquals(5, networkCalls.get())

        virtualClockMs.addAndGet(11_000L)
        interceptor.intercept(FakeChain(findUserReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """{"id":2,"updated":true}""")
        }).close()
        assertEquals(6, networkCalls.get())

        // 3. In-flight single-flight coalescing on /workers
        virtualClockMs.addAndGet(5_000L)
        val workersCalls = AtomicInteger(0)
        val enteredNetwork = CountDownLatch(1)
        val releaseNetwork = CountDownLatch(1)
        val workersReq = Request.Builder().url("https://aihorde.net/api/v2/workers").build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val f1 = pool.submit(Callable {
                interceptor.intercept(FakeChain(workersReq) { req ->
                    workersCalls.incrementAndGet()
                    enteredNetwork.countDown()
                    releaseNetwork.await(3, TimeUnit.SECONDS)
                    okJsonResponse(req, """[{"id":"w1"}]""")
                }).use { it.body?.string() }
            })
            assertTrue(enteredNetwork.await(2, TimeUnit.SECONDS))
            val f2 = pool.submit(Callable {
                interceptor.intercept(FakeChain(workersReq) { req ->
                    workersCalls.incrementAndGet()
                    okJsonResponse(req, """[{"id":"w2"}]""")
                }).use { it.body?.string() }
            })
            Thread.sleep(60L)
            releaseNetwork.countDown()
            assertEquals("""[{"id":"w1"}]""", f1.get(3, TimeUnit.SECONDS))
            assertEquals("""[{"id":"w1"}]""", f2.get(3, TimeUnit.SECONDS))
            assertEquals(1, workersCalls.get())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun interceptorServesStaleCacheOnLane4LoadSheddingAndOnlyAutoRetriesSafeGets() {
        val virtualClockMs = AtomicLong(10_000L)
        var activeJobsCount = 0
        val interceptor = HordeRateLimiterInterceptor(
            baseUrlProvider = { "https://aihorde.net/api/v2/" },
            apiKeyProvider = { "test-key" },
            maxConcurrentProvider = { 30 },
            activeImageJobsProvider = { activeJobsCount },
            elapsedRealtimeProvider = { virtualClockMs.get() },
            sleeper = { ms -> virtualClockMs.addAndGet(ms) },
        )

        // Populate /workers cache, then let TTL (30s) expire
        val workersReq = Request.Builder().url("https://aihorde.net/api/v2/workers").build()
        val networkCalls = AtomicInteger(0)
        interceptor.intercept(FakeChain(workersReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """[{"name":"cached-worker"}]""")
        }).close()
        assertEquals(1, networkCalls.get())

        virtualClockMs.addAndGet(45_000L) // Expired past 30s TTL
        activeJobsCount = 15 // Triggers Lane 4 shedding!
        val shedResponse = interceptor.intercept(FakeChain(workersReq) { req ->
            networkCalls.incrementAndGet()
            okJsonResponse(req, """[{"name":"fresh-worker"}]""")
        })
        assertEquals(200, shedResponse.code)
        assertEquals("stale", shedResponse.header("X-Horde-Cache-Status"))
        assertEquals(1, networkCalls.get())
        shedResponse.close()

        // Non-retryable endpoints (POST /generate/async, GET /generate/check/:id) return 429 on first attempt
        activeJobsCount = 0
        val submitAttempts = AtomicInteger(0)
        val submitReq = Request.Builder()
            .url("https://aihorde.net/api/v2/generate/async")
            .post("{}".toRequestBody("application/json".toMediaType()))
            .build()
        val submitResp = interceptor.intercept(FakeChain(submitReq) { req ->
            submitAttempts.incrementAndGet()
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(429)
                .message("Too Many Requests")
                .header("Retry-After", "2")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        })
        assertEquals(429, submitResp.code)
        assertEquals(1, submitAttempts.get())
        submitResp.close()

        // Advance past pause & verify GET /generate/status/:id auto-retries on 429 up to 2 times
        virtualClockMs.addAndGet(20_000L)
        val statusAttempts = AtomicInteger(0)
        val statusReq = Request.Builder()
            .url("https://aihorde.net/api/v2/generate/status/job-1")
            .build()
        val statusResp = interceptor.intercept(FakeChain(statusReq) { req ->
            val attempt = statusAttempts.incrementAndGet()
            if (attempt <= 2) {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(429)
                    .message("Too Many Requests")
                    .header("Retry-After", "1")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                okJsonResponse(req, """{"done":true}""")
            }
        })
        assertEquals(200, statusResp.code)
        assertEquals(3, statusAttempts.get())
        statusResp.close()
    }

    @Test
    fun sanitizePresignedDownloadRequestStripsAuthHeaders() {
        val dirty = Request.Builder()
            .url("https://r2.cloudflarestorage.com/bucket/img.webp?sig=xyz")
            .header("apikey", "secret-user-key")
            .header("Client-Agent", HordeConstants.CLIENT_AGENT)
            .header("Accept", "*/*")
            .build()

        val clean = HordeRateLimiterInterceptor.sanitizePresignedDownloadRequest(dirty)
        assertNull(clean.header("apikey"))
        assertNull(clean.header("Client-Agent"))
        assertEquals("*/*", clean.header("Accept"))
    }

    @Test
    fun repositorySilent429HandlingAndFindUserReconciliation(): Unit = runBlocking {
        val clockMs = AtomicLong(100_000L)
        var statusCalls = 0
        var findUserCalls = 0
        val fakeApi = object : FakeHordeApiService() {
            override suspend fun submitAsync(payload: kotlinx.serialization.json.JsonObject): AsyncRequestResponseDto {
                throw http429Exception("2")
            }

            override suspend fun checkGeneration(id: String): GenerationCheckDto {
                throw http429Exception("3")
            }

            override suspend fun findUser(): HordeUserDto {
                findUserCalls++
                if (findUserCalls == 1) {
                    return HordeUserDto(
                        id = 42L,
                        username = "tester",
                        kudos = 1000.0,
                        activeGenerations = UserActiveGenerationsDto(image = emptyList()),
                    )
                }
                throw http429Exception("6")
            }

            override suspend fun getGenerationStatus(id: String): GenerationStatusDto {
                statusCalls++
                return GenerationStatusDto(
                    done = true,
                    faulted = false,
                    generations = emptyList(),
                )
            }
        }

        val harness = TestRepositoryHarness(hordeApi = fakeApi)
        try {
            harness.app.container.saveHordeApiKey("real-user-key-123")
            val repo = harness.createRepository(hordeApi = fakeApi)

            // 1. LOCAL_QUEUED job remains queued silently on 429 submit (until max 5 attempts)
            val queued = ActiveJobEntity(
                id = "local-1",
                requestId = "",
                status = JobStatus.LOCAL_QUEUED.name,
                prompt = "test",
                modelsJoined = "model-a",
                submittedPayloadJson = """{"prompt":"test","params":{"steps":20,"width":512,"height":512},"models":["model-a"]}""",
                total = 1,
                createdAtMillis = 1_000L,
            )
            harness.database.activeJobDao().upsert(queued)
            val dispatched = repo.dispatchLocalQueuedJob(queued)
            assertNull(dispatched)
            assertEquals(JobStatus.LOCAL_QUEUED.name, harness.database.activeJobDao().findById("local-1")?.status)

            // 2. Polling a running job does NOT become UNOBSERVABLE on HTTP 429
            val running = ActiveJobEntity(
                id = "srv-1",
                requestId = "srv-1",
                status = JobStatus.QUEUED.name,
                prompt = "test",
                modelsJoined = "model-a",
                total = 1,
                createdAtMillis = System.currentTimeMillis() - 10_000L,
            )
            harness.database.activeJobDao().upsert(running)
            val pollNotif = repo.pollVisibleRunnableJob(running)
            assertNull(pollNotif)
            assertEquals(JobStatus.QUEUED.name, harness.database.activeJobDao().findById("srv-1")?.status)

            // 3. Batch /find_user reconciliation harvests missing active jobs via getGenerationStatus
            repo.reconcileActiveJobsWithFindUser(listOf(running))
            assertEquals(1, statusCalls)

            // 4. Silent outside collector returns rateLimited = true without populating errorMessage
            val collectorSummary = repo.collectOutsideClientResults()
            assertTrue(collectorSummary.fetchResult.rateLimited)
            assertNull(collectorSummary.fetchResult.errorMessage)

            // 5. Manual fetchLiveRemoteGenerations still surfaces friendly rate limit message
            val manualResult = repo.fetchLiveRemoteGenerations(suppressRateLimitErrors = false)
            assertTrue(manualResult.rateLimited)
            assertNotNull(manualResult.errorMessage)
            assertTrue(manualResult.errorMessage!!.contains("Rate limited", ignoreCase = true))
            assertTrue(clockMs.get() > 0L)
        } finally {
            harness.close()
        }
    }

    private fun okJsonResponse(req: Request, body: String): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    private fun http429Exception(retryAfter: String): HttpException {
        val raw = Response.Builder()
            .request(Request.Builder().url("https://aihorde.net/api/v2/find_user").build())
            .protocol(Protocol.HTTP_1_1)
            .code(429)
            .message("Too Many Requests")
            .header("Retry-After", retryAfter)
            .body("""{"message":"Too many requests"}""".toResponseBody("application/json".toMediaType()))
            .build()
        return HttpException(retrofit2.Response.error<Any>(raw.body!!, raw))
    }

    private class FakeChain(
        private val request: Request,
        private val onProceed: (Request) -> Response,
    ) : Interceptor.Chain {
        override fun request(): Request = request

        override fun proceed(request: Request): Response = onProceed(request)

        override fun connection(): Connection? = null

        override fun call(): Call = throw UnsupportedOperationException("Not supported in test")

        override fun connectTimeoutMillis(): Int = 0

        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this

        override fun readTimeoutMillis(): Int = 0

        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this

        override fun writeTimeoutMillis(): Int = 0

        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }
}
