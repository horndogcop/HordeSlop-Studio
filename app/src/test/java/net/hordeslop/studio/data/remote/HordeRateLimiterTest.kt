package net.hordeslop.studio.data.remote

import net.hordeslop.studio.domain.HordeConstants
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HordeRateLimiterTest {

    @Test
    fun effectiveMinIntervalMsClampsCorrectly() {
        assertEquals(1_100L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(1))
        assertEquals(2_000L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(2))
        assertEquals(30_000L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(30))
        assertEquals(30_000L, HordeRateLimiterInterceptor.effectiveMinIntervalMs(99))
    }

    @Test
    fun interceptorDynamicallyObservesConfiguredInterval() {
        var rateLimitSeconds = 3
        val interceptor = HordeRateLimiterInterceptor(
            baseUrlProvider = { HordeConstants.DEFAULT_API_BASE_URL },
            apiKeyProvider = { HordeConstants.ANONYMOUS_KEY },
            minIntervalMsProvider = {
                HordeRateLimiterInterceptor.effectiveMinIntervalMs(rateLimitSeconds)
            },
        )
        assertEquals(3_000L, interceptor.currentMinIntervalMs)

        rateLimitSeconds = 1
        assertEquals(1_100L, interceptor.currentMinIntervalMs)

        rateLimitSeconds = 5
        assertEquals(5_000L, interceptor.currentMinIntervalMs)

        rateLimitSeconds = 30
        assertEquals(30_000L, interceptor.currentMinIntervalMs)

        rateLimitSeconds = 0 // Below 1 clamps to 1 -> 1,100ms
        assertEquals(1_100L, interceptor.currentMinIntervalMs)

        rateLimitSeconds = 60 // Above 30 clamps to 30 -> 30,000ms
        assertEquals(30_000L, interceptor.currentMinIntervalMs)
    }

    @Test
    fun interceptorPacesConsecutiveRequestsUsingDynamicInterval() {
        var rateLimitSeconds = 2
        val virtualClockMs = AtomicLong(10_000L)
        val interceptor = HordeRateLimiterInterceptor(
            baseUrlProvider = { "https://aihorde.net/api/v2" },
            apiKeyProvider = { "test-api-key" },
            minIntervalMsProvider = {
                HordeRateLimiterInterceptor.effectiveMinIntervalMs(rateLimitSeconds)
            },
            elapsedRealtimeProvider = { virtualClockMs.get() },
        )

        val requestTimes = mutableListOf<Long>()
        val request = Request.Builder()
            .url("https://aihorde.net/api/v2/status/heartbeat")
            .build()
        val chain = FakeChain(request) { req ->
            requestTimes.add(virtualClockMs.get())
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }

        // First request executes immediately at 10_000ms
        interceptor.intercept(chain)
        assertEquals(10_000L, requestTimes[0])

        // Advance clock by 2,000ms (matching 2s rate limit interval) and fire request 2
        virtualClockMs.set(12_000L)
        interceptor.intercept(chain)
        assertEquals(12_000L, requestTimes[1])

        // Dynamically update rate limit setting to 5 seconds
        rateLimitSeconds = 5
        assertEquals(5_000L, interceptor.currentMinIntervalMs)

        // Advance clock by 5,000ms (matching new 5s rate limit) and fire request 3
        virtualClockMs.set(17_000L)
        interceptor.intercept(chain)
        assertEquals(17_000L, requestTimes[2])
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
