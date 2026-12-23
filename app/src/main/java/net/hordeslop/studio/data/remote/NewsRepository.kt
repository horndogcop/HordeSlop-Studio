package net.hordeslop.studio.data.remote

import android.os.SystemClock
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.NewsDateParser
import net.hordeslop.studio.domain.NewsFeedMerger
import net.hordeslop.studio.domain.NewsFetchResult
import net.hordeslop.studio.domain.NewsIdGenerator
import net.hordeslop.studio.domain.NewsImportance
import net.hordeslop.studio.domain.NewsItem
import net.hordeslop.studio.domain.NewsSource
import net.hordeslop.studio.domain.NewsUiState
import net.hordeslop.studio.domain.NewsUrlValidator
import net.hordeslop.studio.domain.runCatchingCancellable
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException

class NewsRepository(
    private val hordeApi: HordeApiService,
    private val rawOkHttpClient: OkHttpClient,
    private val json: Json = HordeJson.app,
    private val pagesNewsUrl: String = HordeConstants.PAGES_NEWS_URL,
    private val cacheTtlMs: Long = HordeConstants.NEWS_CACHE_TTL_MS,
    private val monoClockMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private data class PagesCacheEntry(
        val etag: String?,
        val fetchedAtMonoMs: Long,
        val items: List<NewsItem>,
    )

    private val refreshMutex = Mutex()
    private val pagesCacheLock = Any()
    private var pagesCache: PagesCacheEntry? = null

    private val _uiState = MutableStateFlow(NewsUiState())
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()

    fun clearPagesCache() {
        synchronized(pagesCacheLock) {
            pagesCache = null
        }
    }

    /**
     * Fetches AI Horde `/v2/status/news` and HordeSlop Studio's GitHub Pages `news.json`
     * concurrently with independent error isolation. A failure in one source never suppresses items
     * returned by the other source.
     */
    suspend fun fetchMergedNews(force: Boolean = false): NewsFetchResult = coroutineScope {
        val hordeDeferred = async(ioDispatcher) {
            runCatchingCancellable {
                val dtos = hordeApi.getNews(
                    bypassCache = if (force) "true" else null,
                )
                dtos.mapNotNull { it.toNewsItem(NewsSource.AI_HORDE) }
            }
        }
        val pagesDeferred = async(ioDispatcher) {
            runCatchingCancellable {
                fetchPagesNews(force = force)
            }
        }

        val hordeResult = hordeDeferred.await()
        val pagesResult = pagesDeferred.await()

        val errors = LinkedHashMap<NewsSource, String>()
        val combined = mutableListOf<NewsItem>()

        pagesResult.onSuccess { combined += it }
            .onFailure { errors[NewsSource.HORDE_SLOP_STUDIO] = formatFetchError(it) }

        hordeResult.onSuccess { combined += it }
            .onFailure { errors[NewsSource.AI_HORDE] = formatFetchError(it) }

        NewsFetchResult(
            items = NewsFeedMerger.sortAndDeduplicate(combined),
            sourceErrors = errors,
        )
    }

    /**
     * Refreshes [uiState] from both news sources. When a source fails during a subsequent refresh,
     * previously loaded items for that failed source are preserved while surfacing its error.
     */
    suspend fun refresh(force: Boolean = false): NewsFetchResult = refreshMutex.withLock {
        val previous = _uiState.value
        _uiState.update {
            it.copy(
                isLoading = !previous.hasLoadedOnce,
                isRefreshing = previous.hasLoadedOnce,
            )
        }
        try {
            val result = fetchMergedNews(force = force)
            val mergedItems = if (previous.hasLoadedOnce && result.sourceErrors.isNotEmpty()) {
                val retained = previous.items.filter { it.source in result.sourceErrors.keys }
                NewsFeedMerger.sortAndDeduplicate(result.items + retained)
            } else {
                result.items
            }
            _uiState.value = NewsUiState(
                items = mergedItems,
                isLoading = false,
                isRefreshing = false,
                sourceErrors = result.sourceErrors,
                hasLoadedOnce = true,
            )
            result
        } finally {
            _uiState.update { state ->
                if (state.isLoading || state.isRefreshing) {
                    state.copy(isLoading = false, isRefreshing = false)
                } else {
                    state
                }
            }
        }
    }

    private suspend fun fetchPagesNews(force: Boolean): List<NewsItem> = withContext(ioDispatcher) {
        val snapshot = synchronized(pagesCacheLock) { pagesCache }
        val now = monoClockMs()
        if (!force && snapshot != null && (now - snapshot.fetchedAtMonoMs) in 0L until cacheTtlMs) {
            return@withContext snapshot.items
        }

        val reqBuilder = Request.Builder()
            .url(pagesNewsUrl)
            .header("Accept", "application/json")
        if (snapshot?.etag != null) {
            reqBuilder.header("If-None-Match", snapshot.etag)
        }

        rawOkHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 304) {
                if (snapshot == null) {
                    throw IOException("HTTP 304 received without cached news feed")
                }
                val refreshedEtag = response.header("ETag")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: snapshot.etag
                synchronized(pagesCacheLock) {
                    pagesCache = snapshot.copy(
                        etag = refreshedEtag,
                        fetchedAtMonoMs = monoClockMs(),
                    )
                }
                return@withContext snapshot.items
            }
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string()
                ?: throw IOException("Empty response body")
            val dtos = parseNewsArrayJson(body, json)
            val items = NewsFeedMerger.sortAndDeduplicate(
                dtos.mapNotNull { it.toNewsItem(NewsSource.HORDE_SLOP_STUDIO) },
            )
            val etag = response.header("ETag")?.trim()?.takeIf { it.isNotEmpty() }
            synchronized(pagesCacheLock) {
                pagesCache = PagesCacheEntry(
                    etag = etag,
                    fetchedAtMonoMs = monoClockMs(),
                    items = items,
                )
            }
            items
        }
    }

    companion object {
        /**
         * Decodes a JSON array of news objects tolerantly: malformed or non-object entries are
         * skipped while an invalid/non-array root throws [SerializationException].
         */
        fun parseNewsArrayJson(
            raw: String,
            json: Json = HordeJson.app,
        ): List<HordeNewsItemDto> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                throw SerializationException("News JSON response is empty")
            }
            val root = json.parseToJsonElement(trimmed)
            val array = root as? JsonArray
                ?: throw SerializationException("Expected JSON array for news feed")
            val parsed = ArrayList<HordeNewsItemDto>(array.size)
            for (element in array) {
                val obj = element as? JsonObject ?: continue
                val dto = runCatching {
                    json.decodeFromJsonElement(HordeNewsItemDto.serializer(), obj)
                }.getOrNull() ?: continue
                parsed += dto
            }
            return parsed
        }

        fun HordeNewsItemDto.toNewsItem(source: NewsSource): NewsItem? {
            val cleanTitle = title.trim()
            val cleanBody = newspiece.trim()
            if (cleanTitle.isEmpty() || cleanBody.isEmpty()) return null

            val cleanDateRaw = datePublished.trim()
            val rawImportance = importance.trim().ifEmpty { "Information" }
            val cleanTags = tags.orEmpty()
                .mapNotNull { entry -> entry?.trim()?.takeIf { it.isNotEmpty() } }
                .distinctBy { it.lowercase(Locale.US) }
            val cleanUrls = NewsUrlValidator.sanitizeUrls(moreInfoUrls)

            return NewsItem(
                id = NewsIdGenerator.computeId(
                    source = source,
                    datePublished = cleanDateRaw,
                    title = cleanTitle,
                    body = cleanBody,
                ),
                source = source,
                title = cleanTitle,
                body = cleanBody,
                datePublishedRaw = cleanDateRaw,
                sortEpochDay = NewsDateParser.parseEpochDay(cleanDateRaw),
                importanceLabel = rawImportance,
                importance = NewsImportance.fromRaw(rawImportance),
                tags = cleanTags,
                moreInfoUrls = cleanUrls,
            )
        }

        internal fun formatFetchError(throwable: Throwable): String = when (throwable) {
            is UnknownHostException -> "Unable to reach server (offline or DNS error)"
            is SocketTimeoutException -> "Request timed out"
            is HttpException -> "Server returned HTTP ${throwable.code()}"
            is SerializationException -> "Invalid news feed format"
            is IOException -> throwable.message?.takeIf { it.isNotBlank() } ?: "Network error"
            else -> throwable.message?.takeIf { it.isNotBlank() } ?: "Failed to load news"
        }
    }
}
