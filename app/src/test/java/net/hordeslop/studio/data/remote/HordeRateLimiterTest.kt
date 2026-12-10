package net.hordeslop.studio.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
