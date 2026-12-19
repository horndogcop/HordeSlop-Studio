package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightedPollingSchedulerTest {

    @Test
    fun ignoresNewJobsBeforeInitialDelayAndEnforcesMinimumPerJobInterval() {
        val scheduler = WeightedPollingScheduler()
        val submittedAt = 10_000L

        // Before 2.1s initial delay
        val early = scheduler.buildCandidate("j1", submittedAt, lastWaitTimeS = 10, processingCount = 0)
        assertNull(WeightedPollingScheduler.scoreCandidate(early, submittedAt + 2_000L))

        // At 2.1s initial delay -> eligible
        assertNotNull(WeightedPollingScheduler.scoreCandidate(early, submittedAt + 2_100L))

        // After recording check, must wait at least 4.0s
        scheduler.recordChecked("j1", submittedAt + 2_100L)
        val afterCheck = scheduler.buildCandidate("j1", submittedAt, lastWaitTimeS = 10, processingCount = 1)
        assertNull(WeightedPollingScheduler.scoreCandidate(afterCheck, submittedAt + 2_100L + 3_999L))
        assertNotNull(WeightedPollingScheduler.scoreCandidate(afterCheck, submittedAt + 2_100L + 4_000L))
    }

    @Test
    fun activeProcessingMultiplierAndEtaProximityFavorImminentActiveJobs() {
        val now = 100_000L
        val queuedFar = PollCandidate(
            jobId = "queued-far",
            submittedAtMs = now - 20_000L,
            lastCheckedAtMs = now - 10_000L,
            lastWaitTimeS = 120,
            processingCount = 0,
        )
        val processingSoon = PollCandidate(
            jobId = "processing-soon",
            submittedAtMs = now - 20_000L,
            lastCheckedAtMs = now - 10_000L,
            lastWaitTimeS = 5,
            processingCount = 1,
        )

        val selected = WeightedPollingScheduler.selectNextCandidate(listOf(queuedFar, processingSoon), now)
        assertNotNull(selected)
        assertEquals("processing-soon", selected!!.candidate.jobId)
        assertFalse(selected.isStarvationOverride)

        val sSoon = WeightedPollingScheduler.scoreCandidate(processingSoon, now)!!
        val sFar = WeightedPollingScheduler.scoreCandidate(queuedFar, now)!!
        assertTrue(sSoon.score > sFar.score)
    }

    @Test
    fun starvationOverridePreemptsEvenWhenDeferredAndBreaksTiesByOldestChecked() {
        val now = 200_000L
        val healthy = PollCandidate(
            jobId = "healthy",
            submittedAtMs = now - 30_000L,
            lastCheckedAtMs = now - 15_000L,
            lastWaitTimeS = 1,
            processingCount = 1,
        )
        val starvingRecent = PollCandidate(
            jobId = "starving-newer",
            submittedAtMs = now - 120_000L,
            lastCheckedAtMs = now - 90_000L,
            lastWaitTimeS = 60,
            processingCount = 0,
        )
        val starvingOldest = PollCandidate(
            jobId = "starving-oldest",
            submittedAtMs = now - 130_000L,
            lastCheckedAtMs = now - 100_000L,
            lastWaitTimeS = 60,
            processingCount = 0,
            deferredUntilMs = now + 50_000L, // Starvation ceiling overrides normal deferral
        )

        val selected = WeightedPollingScheduler.selectNextCandidate(
            listOf(healthy, starvingRecent, starvingOldest),
            now,
        )
        assertNotNull(selected)
        assertTrue(selected!!.isStarvationOverride)
        assertEquals("starving-oldest", selected.candidate.jobId)
    }

    @Test
    fun submit429ExponentialBackoffRespectsCapAndMaxAttempts() {
        val scheduler = WeightedPollingScheduler()
        var now = 1_000L

        assertTrue(scheduler.canDispatchLocalJob("local-1", now))

        // Attempt 1 -> 5s
        assertTrue(scheduler.recordSubmit429("local-1", now))
        assertFalse(scheduler.canDispatchLocalJob("local-1", now + 4_999L))
        assertTrue(scheduler.canDispatchLocalJob("local-1", now + 5_000L))

        // Attempt 2 -> 10s
        now += 5_000L
        assertTrue(scheduler.recordSubmit429("local-1", now))
        assertFalse(scheduler.canDispatchLocalJob("local-1", now + 9_999L))
        assertTrue(scheduler.canDispatchLocalJob("local-1", now + 10_000L))

        // Attempt 3 -> 20s
        now += 10_000L
        assertTrue(scheduler.recordSubmit429("local-1", now))
        assertFalse(scheduler.canDispatchLocalJob("local-1", now + 19_999L))
        assertTrue(scheduler.canDispatchLocalJob("local-1", now + 20_000L))

        // Attempt 4 -> 40s
        now += 20_000L
        assertTrue(scheduler.recordSubmit429("local-1", now))
        assertFalse(scheduler.canDispatchLocalJob("local-1", now + 39_999L))
        assertTrue(scheduler.canDispatchLocalJob("local-1", now + 40_000L))

        // Attempt 5 -> exhausted, returns false
        now += 40_000L
        assertFalse(scheduler.recordSubmit429("local-1", now))
    }

    @Test
    fun toMonotonicSubmittedAtMsMakesWallClockJobsEligibleAfterInitialDelay() {
        val nowWallMs = 1_766_000_000_000L
        val nowMonoMs = 300_000L
        val scheduler = WeightedPollingScheduler()

        val tooNewWall = nowWallMs - 1_000L
        val tooNewMono = WeightedPollingScheduler.toMonotonicSubmittedAtMs(tooNewWall, nowMonoMs, nowWallMs)
        assertEquals(nowMonoMs - 1_000L, tooNewMono)
        assertNull(
            WeightedPollingScheduler.scoreCandidate(
                scheduler.buildCandidate("j-new", tooNewMono, lastWaitTimeS = 10, processingCount = 0),
                nowMonoMs,
            ),
        )

        val eligibleWall = nowWallMs - 5_000L
        val eligibleMono = WeightedPollingScheduler.toMonotonicSubmittedAtMs(eligibleWall, nowMonoMs, nowWallMs)
        assertEquals(nowMonoMs - 5_000L, eligibleMono)
        assertNotNull(
            WeightedPollingScheduler.scoreCandidate(
                scheduler.buildCandidate("j-ready", eligibleMono, lastWaitTimeS = 10, processingCount = 0),
                nowMonoMs,
            ),
        )

        // Job older than device uptime clamps safely to 0L
        val olderThanBootWall = nowWallMs - (nowMonoMs + 60_000L)
        val olderThanBootMono = WeightedPollingScheduler.toMonotonicSubmittedAtMs(olderThanBootWall, nowMonoMs, nowWallMs)
        assertEquals(0L, olderThanBootMono)
        assertNotNull(
            WeightedPollingScheduler.scoreCandidate(
                scheduler.buildCandidate("j-old", olderThanBootMono, lastWaitTimeS = 10, processingCount = 0),
                nowMonoMs,
            ),
        )
    }
}
