package net.hordeslop.studio.data.remote

import net.hordeslop.studio.domain.ConcurrentRequestPolicy
import net.hordeslop.studio.domain.HordeConstants
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

enum class PriorityLane(
    val level: Int,
    val bypassBackpressure: Boolean,
) {
    CRITICAL_MUTATIONS(level = 1, bypassBackpressure = true),
    HARVEST_AND_SUBMIT(level = 2, bypassBackpressure = true),
    ACTIVE_JOB_TRACKING(level = 3, bypassBackpressure = false),
    BACKGROUND_METADATA(level = 4, bypassBackpressure = false),
}

enum class EndpointBucketId(
    val baseMaxRequests: Int,
    val baseWindowMs: Long,
    val baseMinSpacingMs: Long,
    val priorityLane: PriorityLane,
    val maxConcurrentInFlight: Int? = null,
) {
    GENERATE_SUBMIT(
        baseMaxRequests = 9,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 1_000L,
        priorityLane = PriorityLane.HARVEST_AND_SUBMIT,
    ),
    GENERATE_CHECK(
        baseMaxRequests = 1,
        baseWindowMs = 2_100L,
        baseMinSpacingMs = 2_100L,
        priorityLane = PriorityLane.ACTIVE_JOB_TRACKING,
    ),
    GENERATE_STATUS(
        baseMaxRequests = 9,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 1_500L,
        priorityLane = PriorityLane.HARVEST_AND_SUBMIT,
    ),
    GENERATE_CANCEL(
        baseMaxRequests = 25,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 250L,
        priorityLane = PriorityLane.CRITICAL_MUTATIONS,
    ),
    ACCOUNT_RECONCILE(
        baseMaxRequests = 6,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 10_000L,
        priorityLane = PriorityLane.ACTIVE_JOB_TRACKING,
    ),
    USER_MUTATIONS(
        baseMaxRequests = 12,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 2_000L,
        priorityLane = PriorityLane.CRITICAL_MUTATIONS,
    ),
    WORKER_MUTATIONS(
        baseMaxRequests = 15,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 1_000L,
        priorityLane = PriorityLane.CRITICAL_MUTATIONS,
        maxConcurrentInFlight = 1,
    ),
    WORKER_DETAIL_READ(
        baseMaxRequests = 20,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 500L,
        priorityLane = PriorityLane.BACKGROUND_METADATA,
        maxConcurrentInFlight = 2,
    ),
    METADATA_READ(
        baseMaxRequests = 30,
        baseWindowMs = 60_000L,
        baseMinSpacingMs = 300L,
        priorityLane = PriorityLane.BACKGROUND_METADATA,
        maxConcurrentInFlight = 3,
    ),
}

data class EndpointRule(
    val method: String,
    val pathKey: String,
    val bucket: EndpointBucketId,
    val lane: PriorityLane = bucket.priorityLane,
    val cacheEnabled: Boolean = false,
    val cacheTtlMs: Long = 0L,
    val keyByUrl: Boolean = true,
    val keyByQuery: Boolean = false,
    val keyByApiKey: Boolean = false,
    val deduplicateInFlight: Boolean = false,
    val category: String? = null,
    val invalidatesCategories: Set<String> = emptySet(),
    val autoRetryGetHead: Boolean = false,
    val maxRetries: Int = 0,
    val exponentialBackoffBaseMs: Long = 2_000L,
    val on429BucketBackoffMs: Long = 15_000L,
)

data class ScaledBucketLimit(
    val maxRequests: Int,
    val windowMs: Long,
    val minSpacingMs: Long,
    val maxConcurrentInFlight: Int?,
)

data class HordeRateLimitBudget(
    val maxConcurrentRequests: Int,
    val shareRatio: Double,
    val isOfficialServer: Boolean,
    val globalCapacity: Int,
    val globalRefillTokensPerMinute: Double,
    val globalMinSpacingMs: Long,
    val lane1ReservedFraction: Double,
    val checkTickIntervalMs: Long,
    val reconcileActiveIntervalMs: Long,
    val reconcileIdleIntervalMs: Long,
    val bucketLimits: Map<EndpointBucketId, ScaledBucketLimit>,
) {
    fun limitFor(bucket: EndpointBucketId): ScaledBucketLimit =
        bucketLimits[bucket] ?: ScaledBucketLimit(
            maxRequests = bucket.baseMaxRequests,
            windowMs = bucket.baseWindowMs,
            minSpacingMs = bucket.baseMinSpacingMs,
            maxConcurrentInFlight = bucket.maxConcurrentInFlight,
        )

    companion object {
        const val OFFICIAL_CONCURRENCY_CEILING = ConcurrentRequestPolicy.MAX_LIMIT
        const val BASE_GLOBAL_CAPACITY = 8
        const val BASE_GLOBAL_REFILL_PER_MINUTE = 70.0
        const val BASE_GLOBAL_MIN_SPACING_MS = 300L
        const val LANE_1_RESERVED_FRACTION = 0.25
        const val BASE_CHECK_TICK_MS = 2_100L
        const val BASE_RECONCILE_ACTIVE_MS = 10_000L
        const val BASE_RECONCILE_IDLE_MS = 60_000L
        const val LANE_4_SHED_ACTIVE_JOBS_THRESHOLD = 15

        const val DEFAULT_429_BACKOFF_MS = 15_000L
        const val MAX_HONORED_BACKOFF_MS = 120_000L
        const val MIN_BACKOFF_MS = 1_000L
        const val PREEMPTIVE_SAFETY_BUFFER_MS = 250L
        const val POST_RECOVERY_COOLDOWN_MS = 180_000L
        const val POST_RECOVERY_REFILL_MULTIPLIER = 0.75

        fun isOfficialServerUrl(configuredUrl: String): Boolean {
            val normalized = HordeConstants.normalizeBaseUrl(configuredUrl)
            val host = normalized.toHttpUrlOrNull()?.host?.lowercase() ?: return true
            return host == "aihorde.net" || host.endsWith(".aihorde.net") ||
                host == "stablehorde.net" || host.endsWith(".stablehorde.net")
        }

        fun forConfig(
            maxConcurrentRequests: Int,
            isOfficialServer: Boolean,
        ): HordeRateLimitBudget {
            val clamped = ConcurrentRequestPolicy.clampLimit(maxConcurrentRequests)
            val shareRatio = clamped.toDouble() / OFFICIAL_CONCURRENCY_CEILING.toDouble()

            if (!isOfficialServer) {
                val relaxedBuckets = EndpointBucketId.entries.associateWith { bucket ->
                    ScaledBucketLimit(
                        maxRequests = max(bucket.baseMaxRequests * 4, 24),
                        windowMs = bucket.baseWindowMs,
                        minSpacingMs = if (bucket.priorityLane == PriorityLane.CRITICAL_MUTATIONS) 50L else 0L,
                        maxConcurrentInFlight = bucket.maxConcurrentInFlight?.let { it * 2 },
                    )
                }
                return HordeRateLimitBudget(
                    maxConcurrentRequests = clamped,
                    shareRatio = shareRatio,
                    isOfficialServer = false,
                    globalCapacity = 32,
                    globalRefillTokensPerMinute = 600.0,
                    globalMinSpacingMs = 50L,
                    lane1ReservedFraction = LANE_1_RESERVED_FRACTION,
                    checkTickIntervalMs = BASE_CHECK_TICK_MS,
                    reconcileActiveIntervalMs = BASE_RECONCILE_ACTIVE_MS,
                    reconcileIdleIntervalMs = BASE_RECONCILE_IDLE_MS,
                    bucketLimits = relaxedBuckets,
                )
            }

            val globalCapacity = if (clamped >= OFFICIAL_CONCURRENCY_CEILING) {
                BASE_GLOBAL_CAPACITY
            } else {
                max(2, ceil(BASE_GLOBAL_CAPACITY * shareRatio).toInt())
            }
            val globalRefill = if (clamped >= OFFICIAL_CONCURRENCY_CEILING) {
                BASE_GLOBAL_REFILL_PER_MINUTE
            } else {
                max(4.0, BASE_GLOBAL_REFILL_PER_MINUTE * shareRatio)
            }
            val globalSpacing = if (clamped >= OFFICIAL_CONCURRENCY_CEILING) {
                BASE_GLOBAL_MIN_SPACING_MS
            } else {
                max(
                    BASE_GLOBAL_MIN_SPACING_MS,
                    (BASE_GLOBAL_MIN_SPACING_MS / shareRatio).roundToLong().coerceAtMost(3_000L),
                )
            }

            val checkTickMs = if (clamped >= OFFICIAL_CONCURRENCY_CEILING) {
                BASE_CHECK_TICK_MS
            } else {
                (BASE_CHECK_TICK_MS / shareRatio).roundToLong().coerceIn(BASE_CHECK_TICK_MS, 12_000L)
            }
            val reconcileActiveMs = if (clamped >= OFFICIAL_CONCURRENCY_CEILING) {
                BASE_RECONCILE_ACTIVE_MS
            } else {
                (BASE_RECONCILE_ACTIVE_MS / shareRatio).roundToLong().coerceIn(BASE_RECONCILE_ACTIVE_MS, 60_000L)
            }

            val scaledBuckets = EndpointBucketId.entries.associateWith { bucket ->
                if (clamped >= OFFICIAL_CONCURRENCY_CEILING) {
                    ScaledBucketLimit(
                        maxRequests = bucket.baseMaxRequests,
                        windowMs = bucket.baseWindowMs,
                        minSpacingMs = bucket.baseMinSpacingMs,
                        maxConcurrentInFlight = bucket.maxConcurrentInFlight,
                    )
                } else {
                    when (bucket) {
                        EndpointBucketId.GENERATE_CHECK -> ScaledBucketLimit(
                            maxRequests = 1,
                            windowMs = checkTickMs,
                            minSpacingMs = checkTickMs,
                            maxConcurrentInFlight = bucket.maxConcurrentInFlight,
                        )
                        EndpointBucketId.GENERATE_CANCEL,
                        EndpointBucketId.USER_MUTATIONS,
                        EndpointBucketId.WORKER_MUTATIONS,
                        -> {
                            // Keep Lane 1 mutations/cancellations responsive while still honoring multi-UI ratio
                            val mutationRatio = max(0.5, shareRatio)
                            ScaledBucketLimit(
                                maxRequests = max(2, floor(bucket.baseMaxRequests * mutationRatio).toInt()),
                                windowMs = bucket.baseWindowMs,
                                minSpacingMs = bucket.baseMinSpacingMs,
                                maxConcurrentInFlight = bucket.maxConcurrentInFlight,
                            )
                        }
                        else -> {
                            val scaledMax = max(1, floor(bucket.baseMaxRequests * shareRatio).toInt())
                            val scaledSpacing = (bucket.baseMinSpacingMs / shareRatio)
                                .roundToLong()
                                .coerceIn(bucket.baseMinSpacingMs, 60_000L)
                            ScaledBucketLimit(
                                maxRequests = scaledMax,
                                windowMs = bucket.baseWindowMs,
                                minSpacingMs = scaledSpacing,
                                maxConcurrentInFlight = bucket.maxConcurrentInFlight,
                            )
                        }
                    }
                }
            }

            return HordeRateLimitBudget(
                maxConcurrentRequests = clamped,
                shareRatio = shareRatio,
                isOfficialServer = true,
                globalCapacity = globalCapacity,
                globalRefillTokensPerMinute = globalRefill,
                globalMinSpacingMs = globalSpacing,
                lane1ReservedFraction = LANE_1_RESERVED_FRACTION,
                checkTickIntervalMs = checkTickMs,
                reconcileActiveIntervalMs = reconcileActiveMs,
                reconcileIdleIntervalMs = BASE_RECONCILE_IDLE_MS,
                bucketLimits = scaledBuckets,
            )
        }
    }
}

object HordeEndpointClassifier {
    const val HEADER_BYPASS_CACHE = "X-Horde-Bypass-Cache"
    const val HEADER_BACKGROUND_REFRESH = "X-Horde-Background-Refresh"

    private val defaultBaseSegments = listOf("api", "v2")

    fun extractRelativeSegments(pathSegments: List<String>, configuredBaseUrl: String? = null): List<String> {
        val nonEmpty = pathSegments.filter { it.isNotEmpty() }
        val baseSegments = configuredBaseUrl
            ?.let { HordeConstants.normalizeBaseUrl(it).toHttpUrlOrNull()?.pathSegments?.filter { seg -> seg.isNotEmpty() } }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultBaseSegments

        return if (nonEmpty.size >= baseSegments.size && nonEmpty.take(baseSegments.size) == baseSegments) {
            nonEmpty.drop(baseSegments.size)
        } else {
            val v2Idx = nonEmpty.indexOf("v2")
            if (v2Idx >= 0) nonEmpty.drop(v2Idx + 1) else nonEmpty
        }
    }

    fun classify(
        method: String,
        pathSegments: List<String>,
        configuredBaseUrl: String? = null,
    ): EndpointRule {
        val upperMethod = method.uppercase()
        val rel = extractRelativeSegments(pathSegments, configuredBaseUrl)
        val seg0 = rel.getOrNull(0)?.lowercase().orEmpty()
        val seg1 = rel.getOrNull(1)?.lowercase()
        val seg2 = rel.getOrNull(2)?.lowercase()

        return when (seg0) {
            "generate" -> when (seg1) {
                "async" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/generate/async",
                    bucket = EndpointBucketId.GENERATE_SUBMIT,
                    autoRetryGetHead = false,
                    on429BucketBackoffMs = 15_000L,
                )
                "check" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/generate/check/:id",
                    bucket = EndpointBucketId.GENERATE_CHECK,
                    autoRetryGetHead = false,
                    on429BucketBackoffMs = 15_000L,
                )
                "status" -> if (upperMethod == "DELETE") {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/generate/status/:id",
                        bucket = EndpointBucketId.GENERATE_CANCEL,
                        autoRetryGetHead = false,
                        maxRetries = 1,
                        on429BucketBackoffMs = 5_000L,
                    )
                } else {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/generate/status/:id",
                        bucket = EndpointBucketId.GENERATE_STATUS,
                        autoRetryGetHead = true,
                        maxRetries = 2,
                        exponentialBackoffBaseMs = 2_000L,
                        on429BucketBackoffMs = 15_000L,
                    )
                }
                "request" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/generate/request/:id",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 300_000L,
                    keyByUrl = true,
                    deduplicateInFlight = true,
                    category = "requests",
                    autoRetryGetHead = upperMethod == "GET" || upperMethod == "HEAD",
                    maxRetries = 2,
                )
                else -> defaultMetadataOrMutation(upperMethod, rel)
            }

            "find_user" -> EndpointRule(
                method = upperMethod,
                pathKey = "/find_user",
                bucket = EndpointBucketId.ACCOUNT_RECONCILE,
                cacheEnabled = true,
                cacheTtlMs = 120_000L,
                keyByUrl = true,
                keyByApiKey = true,
                deduplicateInFlight = true,
                category = "user",
                autoRetryGetHead = false,
                on429BucketBackoffMs = 60_000L,
            )

            "users" -> if (upperMethod in setOf("PUT", "DELETE", "PATCH", "POST")) {
                EndpointRule(
                    method = upperMethod,
                    pathKey = "/users/:id",
                    bucket = EndpointBucketId.USER_MUTATIONS,
                    invalidatesCategories = setOf("user", "users"),
                    autoRetryGetHead = false,
                )
            } else if (seg1 != null) {
                EndpointRule(
                    method = upperMethod,
                    pathKey = "/users/:id",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 120_000L,
                    keyByUrl = true,
                    keyByApiKey = true,
                    deduplicateInFlight = true,
                    category = "users",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
            } else {
                EndpointRule(
                    method = upperMethod,
                    pathKey = "/users",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 120_000L,
                    keyByUrl = true,
                    keyByQuery = true,
                    deduplicateInFlight = true,
                    category = "users",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
            }

            "kudos" -> EndpointRule(
                method = upperMethod,
                pathKey = "/kudos/transfer",
                bucket = EndpointBucketId.USER_MUTATIONS,
                invalidatesCategories = setOf("user"),
                autoRetryGetHead = false,
            )

            "status" -> when (seg1) {
                "models" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/status/models",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 300_000L,
                    keyByUrl = true,
                    keyByQuery = true,
                    deduplicateInFlight = true,
                    category = "models",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
                "workers" -> if (seg2 != null) {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/status/workers/:id",
                        bucket = EndpointBucketId.WORKER_DETAIL_READ,
                        cacheEnabled = true,
                        cacheTtlMs = 30_000L,
                        keyByUrl = true,
                        keyByApiKey = true,
                        deduplicateInFlight = true,
                        category = "workers",
                        autoRetryGetHead = true,
                        maxRetries = 2,
                    )
                } else {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/status/workers",
                        bucket = EndpointBucketId.METADATA_READ,
                        cacheEnabled = true,
                        cacheTtlMs = 30_000L,
                        keyByUrl = true,
                        keyByQuery = true,
                        deduplicateInFlight = true,
                        category = "workers",
                        autoRetryGetHead = true,
                        maxRetries = 2,
                    )
                }
                "news" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/status/news",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = upperMethod == "GET",
                    cacheTtlMs = HordeConstants.NEWS_CACHE_TTL_MS,
                    keyByUrl = true,
                    deduplicateInFlight = true,
                    category = "news",
                    autoRetryGetHead = upperMethod == "GET" || upperMethod == "HEAD",
                    maxRetries = 2,
                )
                else -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/status/${seg1 ?: ""}",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = upperMethod == "GET",
                    cacheTtlMs = 60_000L,
                    keyByUrl = true,
                    keyByQuery = true,
                    deduplicateInFlight = true,
                    category = "models",
                    autoRetryGetHead = upperMethod == "GET" || upperMethod == "HEAD",
                    maxRetries = 2,
                )
            }

            "workers" -> when (seg1) {
                "messages" -> if (upperMethod in setOf("POST", "PUT", "PATCH", "DELETE")) {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/workers/messages",
                        bucket = EndpointBucketId.WORKER_MUTATIONS,
                        invalidatesCategories = setOf("worker_messages"),
                        autoRetryGetHead = false,
                    )
                } else if (seg2 != null) {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/workers/messages/:id",
                        bucket = EndpointBucketId.WORKER_DETAIL_READ,
                        cacheEnabled = true,
                        cacheTtlMs = 300_000L,
                        keyByUrl = true,
                        keyByApiKey = true,
                        deduplicateInFlight = true,
                        category = "worker_messages",
                        autoRetryGetHead = true,
                        maxRetries = 2,
                    )
                } else {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/workers/messages",
                        bucket = EndpointBucketId.WORKER_DETAIL_READ,
                        cacheEnabled = true,
                        cacheTtlMs = 60_000L,
                        keyByUrl = true,
                        keyByQuery = true,
                        keyByApiKey = true,
                        deduplicateInFlight = true,
                        category = "worker_messages",
                        autoRetryGetHead = true,
                        maxRetries = 2,
                    )
                }
                "mine" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/workers/mine",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 30_000L,
                    keyByUrl = true,
                    keyByApiKey = true,
                    deduplicateInFlight = true,
                    category = "workers",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
                "page" -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/workers/page",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 30_000L,
                    keyByUrl = true,
                    keyByQuery = true,
                    keyByApiKey = true,
                    deduplicateInFlight = true,
                    category = "workers",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
                null -> EndpointRule(
                    method = upperMethod,
                    pathKey = "/workers",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 30_000L,
                    keyByUrl = true,
                    keyByQuery = true,
                    keyByApiKey = true,
                    deduplicateInFlight = true,
                    category = "workers",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
                else -> if (upperMethod in setOf("PUT", "DELETE", "PATCH", "POST")) {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/workers/:id",
                        bucket = EndpointBucketId.WORKER_MUTATIONS,
                        invalidatesCategories = setOf("workers"),
                        autoRetryGetHead = false,
                    )
                } else {
                    EndpointRule(
                        method = upperMethod,
                        pathKey = "/workers/:id",
                        bucket = EndpointBucketId.WORKER_DETAIL_READ,
                        cacheEnabled = true,
                        cacheTtlMs = 30_000L,
                        keyByUrl = true,
                        keyByApiKey = true,
                        deduplicateInFlight = true,
                        category = "workers",
                        autoRetryGetHead = true,
                        maxRetries = 2,
                    )
                }
            }

            "styles" -> if (seg1 == "image" && seg2 != null) {
                EndpointRule(
                    method = upperMethod,
                    pathKey = "/styles/image/:id",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 600_000L,
                    keyByUrl = true,
                    deduplicateInFlight = true,
                    category = "styles",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
            } else {
                EndpointRule(
                    method = upperMethod,
                    pathKey = "/styles/image",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 600_000L,
                    keyByUrl = true,
                    keyByQuery = true,
                    deduplicateInFlight = true,
                    category = "styles",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
            }

            "sharedkeys" -> if (upperMethod in setOf("PUT", "PATCH", "DELETE", "POST")) {
                EndpointRule(
                    method = upperMethod,
                    pathKey = if (seg1 != null) "/sharedkeys/:id" else "/sharedkeys",
                    bucket = EndpointBucketId.USER_MUTATIONS,
                    invalidatesCategories = setOf("sharedkeys"),
                    autoRetryGetHead = false,
                )
            } else {
                EndpointRule(
                    method = upperMethod,
                    pathKey = if (seg1 != null) "/sharedkeys/:id" else "/sharedkeys",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 30_000L,
                    keyByUrl = true,
                    keyByApiKey = true,
                    deduplicateInFlight = true,
                    category = "sharedkeys",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
            }

            "teams" -> if (upperMethod in setOf("POST", "PUT", "PATCH", "DELETE")) {
                EndpointRule(
                    method = upperMethod,
                    pathKey = if (seg1 != null) "/teams/:id" else "/teams",
                    bucket = EndpointBucketId.USER_MUTATIONS,
                    invalidatesCategories = setOf("teams"),
                    autoRetryGetHead = false,
                )
            } else {
                EndpointRule(
                    method = upperMethod,
                    pathKey = if (seg1 != null) "/teams/:id" else "/teams",
                    bucket = EndpointBucketId.METADATA_READ,
                    cacheEnabled = true,
                    cacheTtlMs = 300_000L,
                    keyByUrl = true,
                    deduplicateInFlight = true,
                    category = "teams",
                    autoRetryGetHead = true,
                    maxRetries = 2,
                )
            }

            else -> defaultMetadataOrMutation(upperMethod, rel)
        }
    }

    private fun defaultMetadataOrMutation(method: String, relSegments: List<String>): EndpointRule {
        val isMutation = method in setOf("POST", "PUT", "PATCH", "DELETE")
        return if (isMutation) {
            EndpointRule(
                method = method,
                pathKey = "/" + relSegments.joinToString("/"),
                bucket = EndpointBucketId.USER_MUTATIONS,
                autoRetryGetHead = false,
            )
        } else {
            EndpointRule(
                method = method,
                pathKey = "/" + relSegments.joinToString("/"),
                bucket = EndpointBucketId.METADATA_READ,
                cacheEnabled = false,
                autoRetryGetHead = method == "GET" || method == "HEAD",
                maxRetries = 2,
            )
        }
    }
}
