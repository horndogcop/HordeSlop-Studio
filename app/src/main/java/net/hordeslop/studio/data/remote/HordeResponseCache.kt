package net.hordeslop.studio.data.remote

import okhttp3.Headers
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

data class CachedHttpPayload(
    val code: Int,
    val message: String,
    val headers: Headers,
    val bodyBytes: ByteArray,
    val mediaType: MediaType?,
    val storedAtMonoMs: Long,
    val expiresAtMonoMs: Long,
) {
    fun toOkHttpResponse(request: Request, isStale: Boolean = false): Response {
        val builder = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .headers(headers)
            .body(bodyBytes.toResponseBody(mediaType))
        if (isStale) {
            builder.header("X-Horde-Cache-Status", "stale")
        }
        return builder.build()
    }
}

class HordeResponseCache(
    private val monoClockMs: () -> Long,
) {
    private data class CacheKey(
        val method: String,
        val pathKey: String,
        val urlPart: String,
        val queryPart: String,
        val apiKeyPart: String,
        val ifNoneMatchPart: String,
    )

    private data class StoredEntry(
        val category: String?,
        val payload: CachedHttpPayload,
    )

    private val entries = ConcurrentHashMap<CacheKey, StoredEntry>()
    private val inFlight = ConcurrentHashMap<CacheKey, CompletableFuture<CachedHttpPayload>>()

    internal fun buildKeyString(rule: EndpointRule, request: Request, resolvedApiKey: String): String {
        val key = buildCacheKey(rule, request, resolvedApiKey)
        return "${key.method}|${key.pathKey}|${key.urlPart}|${key.queryPart}|${key.apiKeyPart}|${key.ifNoneMatchPart}"
    }

    private fun buildCacheKey(
        rule: EndpointRule,
        request: Request,
        resolvedApiKey: String,
    ): CacheKey {
        val httpUrl = request.url
        val urlPart = if (rule.keyByUrl) {
            "${httpUrl.scheme}://${httpUrl.host}:${httpUrl.port}${httpUrl.encodedPath}"
        } else {
            ""
        }
        val queryPart = if (rule.keyByQuery) {
            httpUrl.encodedQuery.orEmpty()
        } else {
            ""
        }
        val apiKeyPart = if (rule.keyByApiKey) resolvedApiKey else ""
        val ifNoneMatchPart = request.header("If-None-Match").orEmpty()
        return CacheKey(
            method = rule.method,
            pathKey = rule.pathKey,
            urlPart = urlPart,
            queryPart = queryPart,
            apiKeyPart = apiKeyPart,
            ifNoneMatchPart = ifNoneMatchPart,
        )
    }

    fun getFreshOrNull(rule: EndpointRule, request: Request, resolvedApiKey: String): CachedHttpPayload? {
        if (!rule.cacheEnabled) return null
        val key = buildCacheKey(rule, request, resolvedApiKey)
        val stored = entries[key] ?: return null
        val now = monoClockMs()
        return if (now < stored.payload.expiresAtMonoMs) stored.payload else null
    }

    fun getAnyIncludingStale(rule: EndpointRule, request: Request, resolvedApiKey: String): CachedHttpPayload? {
        if (!rule.cacheEnabled) return null
        val key = buildCacheKey(rule, request, resolvedApiKey)
        return entries[key]?.payload
    }

    fun put(
        rule: EndpointRule,
        request: Request,
        resolvedApiKey: String,
        response: Response,
        bodyBytes: ByteArray,
    ): CachedHttpPayload {
        val now = monoClockMs()
        val mediaType = response.body?.contentType()
            ?: response.header("Content-Type")?.toMediaTypeOrNull()
            ?: "application/json".toMediaTypeOrNull()
        val payload = CachedHttpPayload(
            code = response.code,
            message = response.message,
            headers = response.headers,
            bodyBytes = bodyBytes,
            mediaType = mediaType,
            storedAtMonoMs = now,
            expiresAtMonoMs = now + rule.cacheTtlMs,
        )
        if (rule.cacheEnabled && response.isSuccessful) {
            val key = buildCacheKey(rule, request, resolvedApiKey)
            entries[key] = StoredEntry(category = rule.category, payload = payload)
        }
        return payload
    }

    fun invalidateCategories(categories: Set<String>) {
        if (categories.isEmpty()) return
        val iter = entries.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (entry.value.category in categories) {
                iter.remove()
            }
        }
    }

    fun invalidateCategory(category: String) {
        invalidateCategories(setOf(category))
    }

    fun clear() {
        entries.clear()
    }

    /**
     * Executes [networkCall] with single-flight coalescing when [EndpointRule.deduplicateInFlight] is enabled.
     * Waiters receive a cloned [Response] backed by the fetched payload bytes.
     */
    fun executeCoalesced(
        rule: EndpointRule,
        request: Request,
        resolvedApiKey: String,
        networkCall: () -> Pair<Response, ByteArray>,
    ): Response {
        if (!rule.deduplicateInFlight) {
            val (resp, bytes) = networkCall()
            if (rule.cacheEnabled && resp.isSuccessful) {
                put(rule, request, resolvedApiKey, resp, bytes)
            }
            return resp.newBuilder()
                .body(bytes.toResponseBody(resp.body?.contentType() ?: "application/json".toMediaTypeOrNull()))
                .build()
        }

        val key = buildCacheKey(rule, request, resolvedApiKey)
        val createdFuture = CompletableFuture<CachedHttpPayload>()
        val existingFuture = inFlight.putIfAbsent(key, createdFuture)
        if (existingFuture != null) {
            val sharedPayload = existingFuture.get()
            return sharedPayload.toOkHttpResponse(request)
        }

        return try {
            val (resp, bytes) = networkCall()
            val payload = put(rule, request, resolvedApiKey, resp, bytes)
            createdFuture.complete(payload)
            payload.toOkHttpResponse(request)
        } catch (t: Throwable) {
            createdFuture.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(key, createdFuture)
        }
    }
}
