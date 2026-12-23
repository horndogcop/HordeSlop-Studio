package net.hordeslop.studio.domain

import java.security.MessageDigest
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class NewsSource(
    val displayLabel: String,
    val storageKey: String,
) {
    AI_HORDE("AI Horde", "ai_horde"),
    HORDE_SLOP_STUDIO("HordeSlop Studio", "horde_slop_studio"),
}

enum class NewsImportance(
    val displayLabel: String,
) {
    CRISIS("Crisis"),
    WORKERS("Workers"),
    UPCOMING("Upcoming"),
    INTEGRATION("Integration"),
    INFORMATION("Information"),
    OTHER("Other"),
    ;

    companion object {
        fun fromRaw(raw: String?): NewsImportance = when (raw?.trim()?.lowercase(Locale.US)) {
            "crisis" -> CRISIS
            "workers" -> WORKERS
            "upcoming" -> UPCOMING
            "integration" -> INTEGRATION
            "information" -> INFORMATION
            else -> OTHER
        }
    }
}

data class NewsItem(
    val id: String,
    val source: NewsSource,
    val title: String,
    val body: String,
    val datePublishedRaw: String,
    val sortEpochDay: Long?,
    val importanceLabel: String,
    val importance: NewsImportance,
    val tags: List<String> = emptyList(),
    val moreInfoUrls: List<String> = emptyList(),
)

data class NewsFetchResult(
    val items: List<NewsItem>,
    val sourceErrors: Map<NewsSource, String>,
)

data class NewsUiState(
    val items: List<NewsItem> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val sourceErrors: Map<NewsSource, String> = emptyMap(),
    val hasLoadedOnce: Boolean = false,
) {
    val latestItem: NewsItem?
        get() = items.firstOrNull()
}

sealed interface NewsTextSegment {
    val text: String

    data class PlainText(override val text: String) : NewsTextSegment

    data class Link(
        val label: String,
        val url: String,
    ) : NewsTextSegment {
        override val text: String
            get() = label
    }
}

object NewsUrlValidator {
    fun isSafeHttpUrl(rawUrl: String?): Boolean {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isEmpty()) return false
        if (candidate.any { it.isWhitespace() || it.isISOControl() }) return false
        val lower = candidate.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val parsed = candidate.toHttpUrlOrNull() ?: return false
        return (parsed.scheme == "http" || parsed.scheme == "https") && parsed.host.isNotBlank()
    }

    fun sanitizeUrls(rawUrls: List<String?>?): List<String> {
        if (rawUrls.isNullOrEmpty()) return emptyList()
        val seen = LinkedHashSet<String>()
        for (entry in rawUrls) {
            val trimmed = entry?.trim().orEmpty()
            if (trimmed.isNotEmpty() && isSafeHttpUrl(trimmed)) {
                seen += trimmed
            }
        }
        return seen.toList()
    }
}

object NewsDateParser {
    private const val MILLIS_PER_DAY = 86_400_000L
    private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    private val ISO_DATE_PREFIX_REGEX = Regex("""^(\d{4}-\d{2}-\d{2})(?:$|[T\s].*)""")

    /**
     * Parses the leading ISO calendar date (`YYYY-MM-DD`) from a date or ISO timestamp string
     * without relying on `java.time` (supporting `minSdk 24` without core library desugaring).
     */
    fun parseEpochDay(raw: String?): Long? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = ISO_DATE_PREFIX_REGEX.matchEntire(trimmed) ?: return null
        val datePart = match.groupValues[1]
        val parsedMillis = runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = UTC_TIME_ZONE
                isLenient = false
            }
            val pos = ParsePosition(0)
            val date = fmt.parse(datePart, pos)
            if (date != null && pos.index == datePart.length) date.time else null
        }.getOrNull() ?: return null
        return floorDiv(parsedMillis, MILLIS_PER_DAY)
    }

    private fun floorDiv(dividend: Long, divisor: Long): Long {
        val quotient = dividend / divisor
        return if ((dividend xor divisor) < 0L && quotient * divisor != dividend) {
            quotient - 1L
        } else {
            quotient
        }
    }
}

object NewsMarkdownParser {
    // Keep aligned with scripts/update_pages_news.py so both surfaces parse inline links identically.
    private val MARKDOWN_LINK_REGEX = Regex("""\[([^\[\]]+)\]\(([^()\s]+)\)""")

    /**
     * Parses inline `[label](url)` markdown links into safe [NewsTextSegment] spans.
     * Only `http://` and `https://` targets become [NewsTextSegment.Link]; unsafe or malformed
     * syntax falls back to [NewsTextSegment.PlainText].
     */
    fun parse(input: String): List<NewsTextSegment> {
        if (input.isEmpty()) return emptyList()
        val segments = mutableListOf<NewsTextSegment>()
        var cursor = 0

        fun appendPlain(text: String) {
            if (text.isEmpty()) return
            val last = segments.lastOrNull()
            if (last is NewsTextSegment.PlainText) {
                segments[segments.lastIndex] = NewsTextSegment.PlainText(last.text + text)
            } else {
                segments += NewsTextSegment.PlainText(text)
            }
        }

        for (match in MARKDOWN_LINK_REGEX.findAll(input)) {
            val range = match.range
            if (range.first > cursor) {
                appendPlain(input.substring(cursor, range.first))
            }
            val label = match.groupValues[1]
            val url = match.groupValues[2].trim()
            if (NewsUrlValidator.isSafeHttpUrl(url)) {
                segments += NewsTextSegment.Link(label = label, url = url)
            } else {
                appendPlain(match.value)
            }
            cursor = range.last + 1
        }
        if (cursor < input.length) {
            appendPlain(input.substring(cursor))
        }
        return segments
    }
}

object NewsIdGenerator {
    private const val FIELD_SEPARATOR = "\u0000"

    /**
     * Generates a stable lowercase SHA-256 hex ID from `(source, datePublished, title, body)`
     * so dismissal and background notification deduplication remain deterministic across restarts.
     */
    fun computeId(
        source: NewsSource,
        datePublished: String,
        title: String,
        body: String,
    ): String {
        val canonical = buildString {
            append(source.storageKey)
            append(FIELD_SEPARATOR)
            append(datePublished.trim())
            append(FIELD_SEPARATOR)
            append(title.trim())
            append(FIELD_SEPARATOR)
            append(body.trim())
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(HEX_DIGITS[value ushr 4])
                append(HEX_DIGITS[value and 0x0F])
            }
        }
    }

    private const val HEX_DIGITS = "0123456789abcdef"
}

object NewsFeedMerger {
    private val itemComparator: Comparator<NewsItem> = compareBy<NewsItem>(
        { if (it.sortEpochDay != null) 0 else 1 },
        { -(it.sortEpochDay ?: Long.MIN_VALUE) },
        { if (it.importance == NewsImportance.CRISIS) 0 else 1 },
        { if (it.source == NewsSource.HORDE_SLOP_STUDIO) 0 else 1 },
    )

    /**
     * Merges news lists newest-first with deterministic same-day tie-breaking (`Crisis` first,
     * then `HordeSlop Studio`, then stable order) and removes duplicate IDs while preserving the
     * highest-priority occurrence.
     */
    fun sortAndDeduplicate(items: List<NewsItem>): List<NewsItem> {
        if (items.isEmpty()) return emptyList()
        val sorted = items.sortedWith(itemComparator)
        val seenIds = LinkedHashSet<String>(sorted.size)
        val result = ArrayList<NewsItem>(sorted.size)
        for (item in sorted) {
            if (seenIds.add(item.id)) {
                result += item
            }
        }
        return result
    }
}
