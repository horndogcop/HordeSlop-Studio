package net.hordeslop.studio.domain

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

object ImageMetadataTimestamp {
    const val JSON_KEY_CREATED_AT_MILLIS = "created_at_millis"
    const val EXIF_DATE_PATTERN = "yyyy:MM:dd HH:mm:ss"

    private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    private val EPOCH_DIGITS_REGEX = Regex("""^\d{10,}$""")
    private val COLON_OFFSET_REGEX = Regex("""([+-]\d{2}):(\d{2})$""")

    private val EXIF_PARSE_PATTERNS = listOf(
        EXIF_DATE_PATTERN,
        "yyyy:MM:dd HH:mm:ssZ",
        "yyyy:MM:dd HH:mm:ss.SSS",
        "yyyy:MM:dd HH:mm:ss.SSSZ",
    )

    private val ALL_PARSE_PATTERNS = EXIF_PARSE_PATTERNS + listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss.SSS",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ssZ",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd",
    )

    fun normalizeEpochMillis(epochMillis: Long?): Long? =
        epochMillis?.takeIf { it > 0L }

    fun formatExifDateTime(epochMillis: Long): String? {
        val normalized = normalizeEpochMillis(epochMillis) ?: return null
        return SimpleDateFormat(EXIF_DATE_PATTERN, Locale.US).apply {
            timeZone = UTC_TIME_ZONE
            isLenient = false
        }.format(Date(normalized))
    }

    fun parseExifDateTimeMillis(raw: String?): Long? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return parseStrictPatterns(normalizeDateString(trimmed), EXIF_PARSE_PATTERNS)
    }

    fun parseTimestampMillis(raw: String?): Long? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (EPOCH_DIGITS_REGEX.matches(trimmed)) {
            return trimmed.toLongOrNull()?.takeIf { it > 0L }
        }
        return parseStrictPatterns(normalizeDateString(trimmed), ALL_PARSE_PATTERNS)
    }

    fun parseFromJsonElement(element: JsonElement?): Long? {
        val primitive = element as? JsonPrimitive ?: return null
        primitive.longOrNull?.let { return normalizeEpochMillis(it) }
        return parseTimestampMillis(primitive.contentOrNull)
    }

    fun extractFromJson(
        root: JsonObject?,
        rawFields: Map<String, String> = emptyMap(),
    ): Long? {
        if (root != null) {
            val responseObj = root["generation_response"] as? JsonObject
            val candidates = listOf(
                root[JSON_KEY_CREATED_AT_MILLIS],
                root["created_at"],
                root["timestamp_millis"],
                root["timestamp"],
                responseObj?.get(JSON_KEY_CREATED_AT_MILLIS),
                responseObj?.get("created_at"),
                responseObj?.get("timestamp"),
            )
            for (candidate in candidates) {
                parseFromJsonElement(candidate)?.let { return it }
            }
        }
        return extractFromRawFields(rawFields)
    }

    fun extractFromRawFields(rawFields: Map<String, String>): Long? {
        val candidates = listOf(
            rawFields[JSON_KEY_CREATED_AT_MILLIS],
            rawFields["created_at"],
            rawFields["DateTimeOriginal"],
            rawFields["DateTime"],
            rawFields["Creation Time"],
        )
        for (candidate in candidates) {
            parseTimestampMillis(candidate)?.let { return it }
        }
        return null
    }

    private fun normalizeDateString(raw: String): String {
        val zNormalized = if (raw.endsWith("Z") || raw.endsWith("z")) {
            raw.dropLast(1) + "+0000"
        } else {
            raw
        }
        return COLON_OFFSET_REGEX.replace(zNormalized, "$1$2")
    }

    private fun parseStrictPatterns(normalized: String, patterns: List<String>): Long? {
        for (pattern in patterns) {
            val parsed = runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = UTC_TIME_ZONE
                    isLenient = false
                }
                val pos = ParsePosition(0)
                val date = fmt.parse(normalized, pos)
                if (date != null && pos.index == normalized.length) {
                    date.time.takeIf { it > 0L }
                } else {
                    null
                }
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
