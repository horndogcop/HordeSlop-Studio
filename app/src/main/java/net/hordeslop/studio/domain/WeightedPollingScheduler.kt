package net.hordeslop.studio.domain

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

data class PollCandidate(
    val jobId: String,
    val submittedAtMs: Long,
    val lastCheckedAtMs: Long?,
    val lastWaitTimeS: Int?,
    val processingCount: Int,
    val deferredUntilMs: Long = 0L,
)

data class ScoredPollCandidate(
    val candidate: PollCandidate,
    val score: Double,
    val isStarvationOverride: Boolean,
)

data class SubmitRetryState(
    val attempts: Int = 0,
    val nextAllowedAtMs: Long = 0L,
)

class WeightedPollingScheduler {
    private val lastCheckedAtByJobId = ConcurrentHashMap<String, Long>()
    private val deferredUntilByJobId = ConcurrentHashMap<String, Long>()
    private val submitRetriesByJobId = ConcurrentHashMap<String, SubmitRetryState>()

    fun lastCheckedAt(jobId: String): Long? = lastCheckedAtByJobId[jobId]

    fun recordChecked(jobId: String, nowMs: Long) {
        lastCheckedAtByJobId[jobId] = nowMs
        deferredUntilByJobId.remove(jobId)
    }

    fun deferJob(jobId: String, untilMs: Long) {
        deferredUntilByJobId.compute(jobId) { _, existing ->
            max(existing ?: 0L, untilMs)
        }
    }

    fun canDispatchLocalJob(jobId: String, nowMs: Long): Boolean {
        val state = submitRetriesByJobId[jobId] ?: return true
        return nowMs >= state.nextAllowedAtMs
    }

    /**
     * Records a 429 rate-limit response when dispatching a locally queued job.
     * Returns true if the job should remain in LOCAL_QUEUED for exponential backoff retry,
     * or false when max retry attempts are exhausted.
     */
    fun recordSubmit429(
        jobId: String,
        nowMs: Long,
        headerDelayMs: Long? = null,
    ): Boolean {
        val current = submitRetriesByJobId[jobId] ?: SubmitRetryState()
        val nextAttempt = current.attempts + 1
        if (nextAttempt >= SUBMIT_MAX_ATTEMPTS) {
            submitRetriesByJobId.remove(jobId)
            return false
        }
        val expDelayMs = min(
            SUBMIT_RETRY_MAX_MS,
            SUBMIT_RETRY_BASE_MS * (1L shl (nextAttempt - 1)),
        )
        val delayMs = max(headerDelayMs ?: 0L, expDelayMs).coerceAtMost(120_000L)
        submitRetriesByJobId[jobId] = SubmitRetryState(
            attempts = nextAttempt,
            nextAllowedAtMs = nowMs + delayMs,
        )
        return true
    }

    fun clearSubmitRetries(jobId: String) {
        submitRetriesByJobId.remove(jobId)
    }

    fun pruneMissingJobs(activeJobIds: Set<String>) {
        lastCheckedAtByJobId.keys.retainAll(activeJobIds)
        deferredUntilByJobId.keys.retainAll(activeJobIds)
        submitRetriesByJobId.keys.retainAll(activeJobIds)
    }

    fun buildCandidate(
        jobId: String,
        submittedAtMs: Long,
        lastWaitTimeS: Int?,
        processingCount: Int,
    ): PollCandidate = PollCandidate(
        jobId = jobId,
        submittedAtMs = submittedAtMs,
        lastCheckedAtMs = lastCheckedAtByJobId[jobId],
        lastWaitTimeS = lastWaitTimeS,
        processingCount = processingCount,
        deferredUntilMs = deferredUntilByJobId[jobId] ?: 0L,
    )

    companion object {
        const val TICK_INTERVAL_MS = 2_100L
        const val MIN_PER_JOB_CHECK_INTERVAL_MS = 4_000L
        const val MAX_PER_JOB_CHECK_INTERVAL_MS = 90_000L
        const val UNPOLLED_NEW_JOB_INITIAL_DELAY_MS = 2_100L

        const val STALENESS_WEIGHT = 1.0
        const val ETA_PROXIMITY_WEIGHT = 0.6
        const val QUEUE_AGE_WEIGHT = 0.4
        const val ACTIVE_PROCESSING_MULTIPLIER = 1.5

        const val SUBMIT_RETRY_BASE_MS = 5_000L
        const val SUBMIT_RETRY_MAX_MS = 60_000L
        const val SUBMIT_MAX_ATTEMPTS = 5

        /**
         * Converts a persisted wall-clock submission timestamp ([createdAtWallMs], e.g. from
         * `System.currentTimeMillis()`) into the monotonic clock domain used by [scoreCandidate]
         * (`SystemClock.elapsedRealtime()`). Prevents negative job ages from making jobs permanently
         * ineligible for polling.
         */
        fun toMonotonicSubmittedAtMs(
            createdAtWallMs: Long,
            nowMonoMs: Long,
            nowWallMs: Long,
        ): Long {
            val ageWallMs = (nowWallMs - createdAtWallMs).coerceAtLeast(0L)
            return (nowMonoMs - ageWallMs).coerceAtLeast(0L)
        }

        fun scoreCandidate(candidate: PollCandidate, nowMs: Long): ScoredPollCandidate? {
            val lastChecked = candidate.lastCheckedAtMs
            val starvationElapsedMs = if (lastChecked != null) {
                nowMs - lastChecked
            } else {
                nowMs - candidate.submittedAtMs
            }

            if (starvationElapsedMs >= MAX_PER_JOB_CHECK_INTERVAL_MS) {
                return ScoredPollCandidate(
                    candidate = candidate,
                    score = Double.MAX_VALUE,
                    isStarvationOverride = true,
                )
            }

            if (nowMs < candidate.deferredUntilMs) {
                return null
            }

            val isEligible = if (lastChecked == null) {
                (nowMs - candidate.submittedAtMs) >= UNPOLLED_NEW_JOB_INITIAL_DELAY_MS
            } else {
                (nowMs - lastChecked) >= MIN_PER_JOB_CHECK_INTERVAL_MS
            }
            if (!isEligible) {
                return null
            }

            val sinceLastCheckS = max(0L, nowMs - (lastChecked ?: candidate.submittedAtMs)) / 1_000.0
            val timeInQueueS = max(0L, nowMs - candidate.submittedAtMs) / 1_000.0
            val adjustedEtaS = candidate.lastWaitTimeS?.let {
                max(0.0, it.toDouble() - sinceLastCheckS)
            } ?: 60.0
            val isProcessing = candidate.processingCount > 0

            val stalenessTerm = min(sinceLastCheckS / 30.0, 3.0)
            val etaProximityTerm = 1.0 / (1.0 + (adjustedEtaS / 15.0))
            val queueAgeTerm = min(timeInQueueS / 300.0, 1.0)

            val baseScore = (STALENESS_WEIGHT * stalenessTerm) +
                (ETA_PROXIMITY_WEIGHT * etaProximityTerm) +
                (QUEUE_AGE_WEIGHT * queueAgeTerm)
            val finalScore = baseScore * if (isProcessing) ACTIVE_PROCESSING_MULTIPLIER else 1.0

            return ScoredPollCandidate(
                candidate = candidate,
                score = finalScore,
                isStarvationOverride = false,
            )
        }

        fun selectNextCandidate(
            candidates: List<PollCandidate>,
            nowMs: Long,
        ): ScoredPollCandidate? {
            if (candidates.isEmpty()) return null
            val scored = candidates.mapNotNull { scoreCandidate(it, nowMs) }
            if (scored.isEmpty()) return null

            val starving = scored.filter { it.isStarvationOverride }
            if (starving.isNotEmpty()) {
                return starving.minByOrNull {
                    it.candidate.lastCheckedAtMs ?: it.candidate.submittedAtMs
                }
            }

            return scored.maxWithOrNull { a, b ->
                val scoreCmp = a.score.compareTo(b.score)
                if (scoreCmp != 0) {
                    scoreCmp
                } else {
                    // Tie-breaker: oldest lastCheckedAtMs first -> larger value in maxWith means smaller timestamp wins
                    val aTime = a.candidate.lastCheckedAtMs ?: a.candidate.submittedAtMs
                    val bTime = b.candidate.lastCheckedAtMs ?: b.candidate.submittedAtMs
                    bTime.compareTo(aTime)
                }
            }
        }
    }
}
