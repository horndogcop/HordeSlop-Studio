package net.hordeslop.studio.data.remote

import okhttp3.Headers
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class HordeRateLimitGovernor(
    private val budgetProvider: () -> HordeRateLimitBudget,
    private val activeImageJobsProvider: () -> Int = { 0 },
    private val monoClockMs: () -> Long,
    private val wallClockMs: () -> Long = { System.currentTimeMillis() },
    private val sleeper: (Long) -> Unit = { ms ->
        if (ms > 0L) {
            try {
                Thread.sleep(ms)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    },
) {
    private val lock = Object()

    // Tier 2 global token bucket state
    private var availableTokens: Double = Double.NaN
    private var lastRefillMonoMs: Long = Long.MIN_VALUE
    private var nextGlobalSlotMonoMs: Long = 0L

    // 429 circuit breaker & cooldown state
    private var globalLanes234PausedUntilMonoMs: Long = 0L
    private var cooldownEndMonoMs: Long = 0L

    // Tier 1 per-bucket sliding window & spacing state
    private val bucketTimestamps = ConcurrentHashMap<EndpointBucketId, ArrayDeque<Long>>()
    private val bucketLastCallMonoMs = ConcurrentHashMap<EndpointBucketId, Long>()
    private val bucketPausedUntilMonoMs = ConcurrentHashMap<EndpointBucketId, Long>()
    private val bucketInFlightCounts = ConcurrentHashMap<EndpointBucketId, Int>()

    // Dynamic header-calibrated ceiling overrides (scoped by active window reset expiry)
    private data class DynamicCeiling(val ceiling: Int, val expiresAtMonoMs: Long)
    private val dynamicCeilings = ConcurrentHashMap<EndpointBucketId, DynamicCeiling>()

    // Scheduler coordination backoffs (polling + /find_user)
    private var checkSchedulerPausedUntilMonoMs: Long = 0L
    private var findUserPausedUntilMonoMs: Long = 0L

    interface Permit : AutoCloseable {
        override fun close()
    }

    fun currentBudget(): HordeRateLimitBudget = budgetProvider()

    fun shouldShedLane4(rule: EndpointRule): Boolean {
        val budget = budgetProvider()
        if (!budget.isOfficialServer) return false
        if (rule.lane != PriorityLane.BACKGROUND_METADATA) return false
        return activeImageJobsProvider() >= HordeRateLimitBudget.LANE_4_SHED_ACTIVE_JOBS_THRESHOLD
    }

    fun isInPostRecoveryCooldown(nowMonoMs: Long = monoClockMs()): Boolean =
        synchronized(lock) { nowMonoMs < cooldownEndMonoMs }

    fun getGlobalPauseRemainingMs(lane: PriorityLane, nowMonoMs: Long = monoClockMs()): Long =
        synchronized(lock) {
            if (lane.bypassBackpressure && lane == PriorityLane.CRITICAL_MUTATIONS) {
                0L
            } else {
                max(0L, globalLanes234PausedUntilMonoMs - nowMonoMs)
            }
        }

    fun getBucketPauseRemainingMs(bucket: EndpointBucketId, nowMonoMs: Long = monoClockMs()): Long =
        synchronized(lock) {
            max(0L, (bucketPausedUntilMonoMs[bucket] ?: 0L) - nowMonoMs)
        }

    fun getCheckSchedulerBackoffRemainingMs(nowMonoMs: Long = monoClockMs()): Long =
        synchronized(lock) {
            val globalPause = max(0L, globalLanes234PausedUntilMonoMs - nowMonoMs)
            val bucketPause = max(0L, (bucketPausedUntilMonoMs[EndpointBucketId.GENERATE_CHECK] ?: 0L) - nowMonoMs)
            val checkPause = max(0L, checkSchedulerPausedUntilMonoMs - nowMonoMs)
            maxOf(globalPause, bucketPause, checkPause)
        }

    fun getFindUserBackoffRemainingMs(nowMonoMs: Long = monoClockMs()): Long =
        synchronized(lock) {
            val globalPause = max(0L, globalLanes234PausedUntilMonoMs - nowMonoMs)
            val bucketPause = max(0L, (bucketPausedUntilMonoMs[EndpointBucketId.ACCOUNT_RECONCILE] ?: 0L) - nowMonoMs)
            val findPause = max(0L, findUserPausedUntilMonoMs - nowMonoMs)
            maxOf(globalPause, bucketPause, findPause)
        }

    fun isSubmitBucketPaused(nowMonoMs: Long = monoClockMs()): Long =
        synchronized(lock) {
            val globalPause = max(0L, globalLanes234PausedUntilMonoMs - nowMonoMs)
            val bucketPause = max(0L, (bucketPausedUntilMonoMs[EndpointBucketId.GENERATE_SUBMIT] ?: 0L) - nowMonoMs)
            maxOf(globalPause, bucketPause)
        }

    fun acquire(rule: EndpointRule): Permit {
        val bucket = rule.bucket
        while (true) {
            var sleepMs = 0L
            var grantedPermit: Permit? = null
            synchronized(lock) {
                val now = monoClockMs()
                val budget = budgetProvider()
                ensureTokensInitializedLocked(budget, now)
                refillTokensLocked(budget, now)

                val limit = budget.limitFor(bucket)
                val maxInFlight = limit.maxConcurrentInFlight
                val currentInFlight = bucketInFlightCounts[bucket] ?: 0
                if (maxInFlight != null && currentInFlight >= maxInFlight) {
                    sleepMs = 25L
                    return@synchronized
                }

                // 1. Check 429 global circuit breaker (Lanes 2, 3, 4 pause; Lane 1 stays open)
                if (rule.lane != PriorityLane.CRITICAL_MUTATIONS && now < globalLanes234PausedUntilMonoMs) {
                    sleepMs = globalLanes234PausedUntilMonoMs - now
                    return@synchronized
                }

                // 2. Check endpoint bucket pause (from X-RateLimit-Remaining <= 1 or 429)
                val bucketPauseUntil = bucketPausedUntilMonoMs[bucket] ?: 0L
                if (now < bucketPauseUntil) {
                    sleepMs = bucketPauseUntil - now
                    return@synchronized
                }

                // 3. Check Tier 1 per-endpoint sliding window & minSpacingMs
                val deque = bucketTimestamps.getOrPut(bucket) { ArrayDeque() }
                val windowStart = now - limit.windowMs
                while (deque.isNotEmpty() && deque.first() <= windowStart) {
                    deque.removeFirst()
                }
                val dynCeiling = dynamicCeilings[bucket]?.let {
                    if (now < it.expiresAtMonoMs) it.ceiling else {
                        dynamicCeilings.remove(bucket)
                        null
                    }
                }
                val effectiveWindowMax = if (dynCeiling != null) {
                    min(limit.maxRequests, dynCeiling)
                } else {
                    limit.maxRequests
                }

                var tier1WaitMs = 0L
                val lastBucketCall = bucketLastCallMonoMs[bucket] ?: Long.MIN_VALUE
                if (limit.minSpacingMs > 0L && lastBucketCall != Long.MIN_VALUE) {
                    val elapsedSinceLast = now - lastBucketCall
                    if (elapsedSinceLast < limit.minSpacingMs) {
                        tier1WaitMs = max(tier1WaitMs, limit.minSpacingMs - elapsedSinceLast)
                    }
                }
                if (deque.size >= effectiveWindowMax && deque.isNotEmpty()) {
                    val oldestExitTime = deque.first() + limit.windowMs
                    if (oldestExitTime > now) {
                        tier1WaitMs = max(tier1WaitMs, oldestExitTime - now)
                    }
                }
                if (tier1WaitMs > 0L) {
                    sleepMs = tier1WaitMs
                    return@synchronized
                }

                // 4. Check Tier 2 global token bucket & minGlobalSpacingMs
                var tier2WaitMs = 0L
                if (now < nextGlobalSlotMonoMs) {
                    tier2WaitMs = max(tier2WaitMs, nextGlobalSlotMonoMs - now)
                }
                val reservedTokensForLane1 = if (rule.lane == PriorityLane.CRITICAL_MUTATIONS) {
                    0.0
                } else {
                    max(1.0, floor(budget.globalCapacity * budget.lane1ReservedFraction))
                }
                val minimumTokensRequired = 1.0 + reservedTokensForLane1
                if (availableTokens < minimumTokensRequired) {
                    val deficit = minimumTokensRequired - availableTokens
                    val tokensPerMs = effectiveRefillTokensPerMs(budget, now)
                    val waitForRefill = if (tokensPerMs > 0.0) {
                        kotlin.math.ceil(deficit / tokensPerMs).toLong().coerceAtLeast(1L)
                    } else {
                        100L
                    }
                    tier2WaitMs = max(tier2WaitMs, waitForRefill)
                }

                if (tier2WaitMs > 0L) {
                    sleepMs = tier2WaitMs
                    return@synchronized
                }

                // Both Tier 1 and Tier 2 have capacity: consume atomically!
                availableTokens = max(0.0, availableTokens - 1.0)
                nextGlobalSlotMonoMs = now + budget.globalMinSpacingMs
                deque.addLast(now)
                bucketLastCallMonoMs[bucket] = now
                bucketInFlightCounts[bucket] = currentInFlight + 1

                grantedPermit = object : Permit {
                    private var released = false
                    override fun close() {
                        synchronized(lock) {
                            if (!released) {
                                released = true
                                val current = bucketInFlightCounts[bucket] ?: 0
                                bucketInFlightCounts[bucket] = max(0, current - 1)
                            }
                        }
                    }
                }
            }

            grantedPermit?.let { return it }
            if (sleepMs > 0L) {
                sleeper(sleepMs)
            }
        }
    }

    fun inspectResponseHeaders(
        rule: EndpointRule,
        statusCode: Int,
        headers: Headers,
    ): Long? {
        val nowMono = monoClockMs()
        val nowWall = wallClockMs()
        val budget = budgetProvider()
        val bucket = rule.bucket

        val parsedLimit = headers["X-RateLimit-Limit"]?.trim()?.toIntOrNull()
        val parsedRemaining = headers["X-RateLimit-Remaining"]?.trim()?.toIntOrNull()
        val resetDelayMs = parseResetDelayMs(headers["X-RateLimit-Reset"], nowWall)
        val retryAfterMs = parseRetryAfterMs(headers["Retry-After"], nowWall)

        var resolvedBackoffMs: Long? = null

        synchronized(lock) {
            val baseMax = budget.limitFor(bucket).maxRequests
            if (parsedLimit != null && parsedLimit > 0 && parsedLimit < baseMax) {
                val adjustedCeiling = max(1, floor(parsedLimit * 0.9).toInt())
                val expiryMs = (resetDelayMs ?: budget.limitFor(bucket).windowMs) +
                    HordeRateLimitBudget.PREEMPTIVE_SAFETY_BUFFER_MS
                dynamicCeilings[bucket] = DynamicCeiling(
                    ceiling = adjustedCeiling,
                    expiresAtMonoMs = nowMono + expiryMs,
                )
            }

            if (parsedRemaining != null && parsedRemaining <= 1) {
                val holdMs = (resetDelayMs ?: 1_000L) + HordeRateLimitBudget.PREEMPTIVE_SAFETY_BUFFER_MS
                val holdUntil = nowMono + holdMs.coerceIn(
                    HordeRateLimitBudget.MIN_BACKOFF_MS,
                    HordeRateLimitBudget.MAX_HONORED_BACKOFF_MS,
                )
                val existing = bucketPausedUntilMonoMs[bucket] ?: 0L
                if (holdUntil > existing) {
                    bucketPausedUntilMonoMs[bucket] = holdUntil
                }
                if (parsedRemaining == 0) {
                    // Reconcile local sliding window pressure conservatively
                    val deque = bucketTimestamps.getOrPut(bucket) { ArrayDeque() }
                    val targetMax = dynamicCeilings[bucket]?.ceiling ?: baseMax
                    while (deque.size < targetMax) {
                        deque.addLast(nowMono)
                    }
                }
            }

            if (statusCode == 429) {
                val headerDelayMs = retryAfterMs ?: resetDelayMs
                val globalDelayMs = (headerDelayMs ?: HordeRateLimitBudget.DEFAULT_429_BACKOFF_MS)
                    .coerceIn(HordeRateLimitBudget.MIN_BACKOFF_MS, HordeRateLimitBudget.MAX_HONORED_BACKOFF_MS)
                val bucketDelayMs = (headerDelayMs ?: rule.on429BucketBackoffMs)
                    .coerceIn(HordeRateLimitBudget.MIN_BACKOFF_MS, HordeRateLimitBudget.MAX_HONORED_BACKOFF_MS)

                resolvedBackoffMs = globalDelayMs

                val globalPauseUntil = nowMono + globalDelayMs
                if (globalPauseUntil > globalLanes234PausedUntilMonoMs) {
                    globalLanes234PausedUntilMonoMs = globalPauseUntil
                }
                val cooldownUntil = globalPauseUntil + HordeRateLimitBudget.POST_RECOVERY_COOLDOWN_MS
                if (cooldownUntil > cooldownEndMonoMs) {
                    cooldownEndMonoMs = cooldownUntil
                }

                val bucketPauseUntil = nowMono + bucketDelayMs
                val existingBucketPause = bucketPausedUntilMonoMs[bucket] ?: 0L
                if (bucketPauseUntil > existingBucketPause) {
                    bucketPausedUntilMonoMs[bucket] = bucketPauseUntil
                }

                if (bucket == EndpointBucketId.GENERATE_CHECK) {
                    checkSchedulerPausedUntilMonoMs = max(checkSchedulerPausedUntilMonoMs, nowMono + bucketDelayMs)
                }
                if (bucket == EndpointBucketId.ACCOUNT_RECONCILE) {
                    findUserPausedUntilMonoMs = max(
                        findUserPausedUntilMonoMs,
                        nowMono + max(60_000L, bucketDelayMs),
                    )
                }
            }
        }
        return resolvedBackoffMs
    }

    private fun ensureTokensInitializedLocked(budget: HordeRateLimitBudget, now: Long) {
        if (availableTokens.isNaN()) {
            availableTokens = budget.globalCapacity.toDouble()
            lastRefillMonoMs = now
        } else if (availableTokens > budget.globalCapacity.toDouble()) {
            availableTokens = budget.globalCapacity.toDouble()
        }
    }

    private fun refillTokensLocked(budget: HordeRateLimitBudget, now: Long) {
        if (lastRefillMonoMs == Long.MIN_VALUE || now <= lastRefillMonoMs) {
            lastRefillMonoMs = now
            return
        }
        val elapsedMs = now - lastRefillMonoMs
        val ratePerMs = effectiveRefillTokensPerMs(budget, now)
        availableTokens = min(
            budget.globalCapacity.toDouble(),
            availableTokens + elapsedMs * ratePerMs,
        )
        lastRefillMonoMs = now
    }

    private fun effectiveRefillTokensPerMs(budget: HordeRateLimitBudget, now: Long): Double {
        val basePerMs = budget.globalRefillTokensPerMinute / 60_000.0
        return if (now < cooldownEndMonoMs) {
            basePerMs * HordeRateLimitBudget.POST_RECOVERY_REFILL_MULTIPLIER
        } else {
            basePerMs
        }
    }

    companion object {
        fun parseRetryAfterMs(headerValue: String?, nowWallMs: Long): Long? {
            val raw = headerValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            raw.toDoubleOrNull()?.let { seconds ->
                return max(HordeRateLimitBudget.MIN_BACKOFF_MS, (seconds * 1_000.0).toLong())
            }
            val parsedEpochMs = parseHttpDateMillis(raw) ?: return null
            return max(HordeRateLimitBudget.MIN_BACKOFF_MS, parsedEpochMs - nowWallMs)
        }

        fun parseResetDelayMs(headerValue: String?, nowWallMs: Long): Long? {
            val raw = headerValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val epochSeconds = raw.toDoubleOrNull() ?: return null
            return max(HordeRateLimitBudget.MIN_BACKOFF_MS, (epochSeconds * 1_000.0).toLong() - nowWallMs)
        }

        private fun parseHttpDateMillis(dateStr: String): Long? {
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                "EEEE, dd-MMM-yy HH:mm:ss zzz",
                "EEE MMM d HH:mm:ss yyyy",
            )
            for (pattern in patterns) {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("GMT")
                    isLenient = false
                }
                val parsed = runCatching { fmt.parse(dateStr) }.getOrNull()
                if (parsed != null) return parsed.time
            }
            return null
        }
    }
}
