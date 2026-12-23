package net.hordeslop.studio.data.remote

import android.os.SystemClock
import net.hordeslop.studio.domain.HordeConstants
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import java.util.concurrent.ExecutionException
import kotlin.math.max

class HordeRateLimiterInterceptor(
    private val baseUrlProvider: () -> String,
    private val apiKeyProvider: () -> String,
    private val maxConcurrentProvider: () -> Int = { HordeRateLimitBudget.OFFICIAL_CONCURRENCY_CEILING },
    private val activeImageJobsProvider: () -> Int = { 0 },
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClockMsProvider: () -> Long = { System.currentTimeMillis() },
    private val sleeper: (Long) -> Unit = { ms ->
        if (ms > 0L) {
            try {
                Thread.sleep(ms)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    },
) : Interceptor {

    val cache: HordeResponseCache = HordeResponseCache(elapsedRealtimeProvider)

    val governor: HordeRateLimitGovernor = HordeRateLimitGovernor(
        budgetProvider = { currentBudget },
        activeImageJobsProvider = activeImageJobsProvider,
        monoClockMs = elapsedRealtimeProvider,
        wallClockMs = wallClockMsProvider,
        sleeper = sleeper,
    )

    val currentBudget: HordeRateLimitBudget
        get() = HordeRateLimitBudget.forConfig(
            maxConcurrentRequests = maxConcurrentProvider(),
            isOfficialServer = HordeRateLimitBudget.isOfficialServerUrl(baseUrlProvider()),
        )

    val currentMinIntervalMs: Long
        get() = currentBudget.globalMinSpacingMs

    fun invalidateCacheCategory(category: String) {
        cache.invalidateCategory(category)
    }

    fun clearCache() {
        cache.clear()
    }

    companion object {
        fun effectiveMinIntervalMs(seconds: Int): Long {
            val clamped = seconds.coerceIn(1, 30)
            return if (clamped == 1) 1_100L else clamped * 1_000L
        }

        fun isFallbackEligible(configuredUrl: String): Boolean {
            return HordeConstants.normalizeBaseUrl(configuredUrl) == HordeConstants.DEFAULT_API_BASE_URL
        }

        fun shouldRetryWithFallback(statusCode: Int): Boolean {
            return statusCode >= 500 || statusCode == 408
        }

        fun rewriteBaseUrl(originalUrl: HttpUrl, targetBaseUrl: String): HttpUrl {
            val targetBase = HordeConstants.normalizeBaseUrl(targetBaseUrl).toHttpUrlOrNull() ?: return originalUrl
            val defaultBase = HordeConstants.DEFAULT_API_BASE_URL.toHttpUrlOrNull()
            val baseSegments = targetBase.pathSegments.filter { it.isNotEmpty() }
            val defaultSegments = defaultBase?.pathSegments?.filter { it.isNotEmpty() } ?: listOf("api", "v2")
            val relSegments = originalUrl.pathSegments.drop(defaultSegments.size)

            return originalUrl.newBuilder()
                .scheme(targetBase.scheme)
                .host(targetBase.host)
                .port(targetBase.port)
                .apply {
                    for (i in originalUrl.pathSize - 1 downTo 0) {
                        removePathSegment(0)
                    }
                    baseSegments.forEach { addPathSegment(it) }
                    relSegments.forEach { addPathSegment(it) }
                }
                .build()
        }

        fun sanitizePresignedDownloadRequest(request: Request): Request =
            request.newBuilder()
                .removeHeader("apikey")
                .removeHeader("Client-Agent")
                .build()
    }

    private fun resolveApiKey(original: Request): String {
        val explicitApiKey = original.header("apikey")?.trim()?.takeIf { it.isNotEmpty() }
        return explicitApiKey ?: apiKeyProvider().ifBlank { HordeConstants.ANONYMOUS_KEY }
    }

    private fun buildRequest(original: Request, baseUrl: String, resolvedApiKey: String): Request {
        return original.newBuilder()
            .url(rewriteBaseUrl(original.url, baseUrl))
            .removeHeader(HordeEndpointClassifier.HEADER_BYPASS_CACHE)
            .removeHeader(HordeEndpointClassifier.HEADER_BACKGROUND_REFRESH)
            .header("apikey", resolvedApiKey)
            .header("Client-Agent", HordeConstants.CLIENT_AGENT)
            .header("Accept", "application/json")
            .build()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val configuredUrl = baseUrlProvider()
        val resolvedApiKey = resolveApiKey(original)
        val primaryRequest = buildRequest(original, configuredUrl, resolvedApiKey)
        val rule = HordeEndpointClassifier.classify(
            method = original.method,
            pathSegments = original.url.pathSegments,
            configuredBaseUrl = configuredUrl,
        )

        val bypassCacheHeader = original.header(HordeEndpointClassifier.HEADER_BYPASS_CACHE)?.trim()
        val bypassCache = bypassCacheHeader.equals("true", ignoreCase = true) || bypassCacheHeader == "1"
        val isBackgroundRefresh = original.header(HordeEndpointClassifier.HEADER_BACKGROUND_REFRESH)
            ?.equals("true", ignoreCase = true) == true

        if (rule.cacheEnabled) {
            if (governor.shouldShedLane4(rule)) {
                val stale = cache.getAnyIncludingStale(rule, primaryRequest, resolvedApiKey)
                if (stale != null) {
                    return stale.toOkHttpResponse(primaryRequest, isStale = true)
                }
                if (isBackgroundRefresh) {
                    return Response.Builder()
                        .request(primaryRequest)
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(503)
                        .message("Lane 4 background refresh shed under high active job load")
                        .body("{\"message\":\"Shed under active job load\"}".toResponseBody("application/json".toMediaTypeOrNull()))
                        .build()
                }
            }
            if (!bypassCache) {
                val fresh = cache.getFreshOrNull(rule, primaryRequest, resolvedApiKey)
                if (fresh != null) {
                    return fresh.toOkHttpResponse(primaryRequest)
                }
            }
        }

        if (rule.cacheEnabled && rule.deduplicateInFlight && !bypassCache) {
            return try {
                cache.executeCoalesced(rule, primaryRequest, resolvedApiKey) {
                    val resp = executeWithRateLimitAndHttpRetry(
                        chain = chain,
                        original = original,
                        primaryRequest = primaryRequest,
                        configuredUrl = configuredUrl,
                        resolvedApiKey = resolvedApiKey,
                        rule = rule,
                    )
                    val bytes = resp.use { it.body?.bytes() ?: ByteArray(0) }
                    resp to bytes
                }
            } catch (ex: ExecutionException) {
                val cause = ex.cause
                if (cause is IOException) throw cause
                if (cause is RuntimeException) throw cause
                throw IOException(cause?.message ?: "Coalesced request failed", cause)
            }
        }

        val resp = executeWithRateLimitAndHttpRetry(
            chain = chain,
            original = original,
            primaryRequest = primaryRequest,
            configuredUrl = configuredUrl,
            resolvedApiKey = resolvedApiKey,
            rule = rule,
        )
        if (rule.cacheEnabled && resp.isSuccessful) {
            val mediaType = resp.body?.contentType() ?: "application/json".toMediaTypeOrNull()
            val bytes = resp.use { it.body?.bytes() ?: ByteArray(0) }
            cache.put(rule, primaryRequest, resolvedApiKey, resp, bytes)
            return resp.newBuilder()
                .body(bytes.toResponseBody(mediaType))
                .build()
        }
        return resp
    }

    private fun executeWithRateLimitAndHttpRetry(
        chain: Interceptor.Chain,
        original: Request,
        primaryRequest: Request,
        configuredUrl: String,
        resolvedApiKey: String,
        rule: EndpointRule,
    ): Response {
        val methodUpper = original.method.uppercase()
        val maxRetries = if (rule.autoRetryGetHead && (methodUpper == "GET" || methodUpper == "HEAD")) {
            rule.maxRetries
        } else {
            0
        }

        var attempt = 0
        while (true) {
            val response = governor.acquire(rule).use {
                proceedWithFallback(
                    chain = chain,
                    original = original,
                    primaryRequest = primaryRequest,
                    configuredUrl = configuredUrl,
                    resolvedApiKey = resolvedApiKey,
                )
            }
            val parsed429DelayMs = governor.inspectResponseHeaders(rule, response.code, response.headers)

            if (response.code == 429 && attempt < maxRetries) {
                response.close()
                val expBackoff = rule.exponentialBackoffBaseMs * (1L shl attempt)
                val sleepDuration = max(parsed429DelayMs ?: 0L, expBackoff)
                    .coerceIn(HordeRateLimitBudget.MIN_BACKOFF_MS, HordeRateLimitBudget.MAX_HONORED_BACKOFF_MS)
                sleeper(sleepDuration)
                attempt++
                continue
            }

            if (response.isSuccessful && rule.invalidatesCategories.isNotEmpty()) {
                cache.invalidateCategories(rule.invalidatesCategories)
            }
            return response
        }
    }

    private fun proceedWithFallback(
        chain: Interceptor.Chain,
        original: Request,
        primaryRequest: Request,
        configuredUrl: String,
        resolvedApiKey: String,
    ): Response {
        val allowFallback = isFallbackEligible(configuredUrl) && original.body?.isOneShot() != true
        val primaryResponse = try {
            chain.proceed(primaryRequest)
        } catch (ioEx: IOException) {
            if (!allowFallback) throw ioEx
            val fallbackRequest = buildRequest(original, HordeConstants.FALLBACK_API_BASE_URL, resolvedApiKey)
            return chain.proceed(fallbackRequest)
        }

        if (allowFallback && shouldRetryWithFallback(primaryResponse.code)) {
            primaryResponse.close()
            val fallbackRequest = buildRequest(original, HordeConstants.FALLBACK_API_BASE_URL, resolvedApiKey)
            return chain.proceed(fallbackRequest)
        }

        return primaryResponse
    }
}
