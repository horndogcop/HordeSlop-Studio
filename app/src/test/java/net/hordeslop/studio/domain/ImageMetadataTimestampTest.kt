package net.hordeslop.studio.domain

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageMetadataTimestampTest {

    private fun utcMillis(iso: String): Long =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }.parse(iso.replace("Z", "+0000"))!!.time

    @Test
    fun formatExifDateTimeUsesUtcLocaleUsAndRejectsNonPositiveValues() {
        val sampleMillis = utcMillis("2026-12-22T10:30:45.789Z")
        assertEquals("2026:12:22 10:30:45", ImageMetadataTimestamp.formatExifDateTime(sampleMillis))
        assertNull(ImageMetadataTimestamp.formatExifDateTime(0L))
        assertNull(ImageMetadataTimestamp.formatExifDateTime(-5_000L))
    }

    @Test
    fun parseTimestampMillisHandlesEpochIsoAndExifFormats() {
        val expectedWithMs = utcMillis("2026-12-22T10:30:45.789Z")
        val expectedWholeSec = utcMillis("2026-12-22T10:30:45.000Z")

        assertEquals(expectedWithMs, ImageMetadataTimestamp.parseTimestampMillis(expectedWithMs.toString()))
        assertEquals(expectedWithMs, ImageMetadataTimestamp.parseTimestampMillis("2026-12-22T10:30:45.789Z"))
        assertEquals(expectedWholeSec, ImageMetadataTimestamp.parseTimestampMillis("2026-12-22T10:30:45Z"))
        assertEquals(expectedWholeSec, ImageMetadataTimestamp.parseTimestampMillis("2026-12-22T12:30:45+02:00"))
        assertEquals(expectedWholeSec, ImageMetadataTimestamp.parseTimestampMillis("2026:12:22 10:30:45"))
        assertEquals(expectedWholeSec, ImageMetadataTimestamp.parseExifDateTimeMillis("2026:12:22 10:30:45"))
    }

    @Test
    fun parseTimestampMillisRejectsBlankZeroNegativeAndMalformedInputs() {
        listOf(
            null,
            "",
            "   ",
            "0",
            "-1734850000000",
            "2026",
            "not-a-date",
            "0000:00:00 00:00:00",
            "2026:13:45 99:99:99",
            "2026-02-30T10:00:00Z",
            "2026-12-22 garbage",
        ).forEach { invalid ->
            assertNull("Expected null for '$invalid'", ImageMetadataTimestamp.parseTimestampMillis(invalid))
        }
    }

    @Test
    fun parseFromJsonElementHandlesNumbersStringsAndRejectsInvalidTypes() {
        val sampleMillis = utcMillis("2026-12-22T10:30:45.123Z")
        assertEquals(sampleMillis, ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive(sampleMillis)))
        assertEquals(sampleMillis, ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive(sampleMillis.toString())))
        assertEquals(sampleMillis, ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive("2026-12-22T10:30:45.123Z")))
        assertNull(ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive(0L)))
        assertNull(ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive(-100L)))
        assertNull(ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive(true)))
        assertNull(ImageMetadataTimestamp.parseFromJsonElement(JsonPrimitive("invalid")))
        assertNull(ImageMetadataTimestamp.parseFromJsonElement(null))
    }

    @Test
    fun extractFromJsonPrefersCreatedAtMillisThenIsoThenExifFallback() {
        val jsonMs = utcMillis("2026-12-22T11:00:00.555Z")
        val responseMs = utcMillis("2026-12-22T10:00:00.222Z")
        val exifOriginalMs = utcMillis("2026-12-22T09:00:00.000Z")
        val exifDateMs = utcMillis("2026-12-22T08:00:00.000Z")

        val withExplicit = buildJsonObject {
            put(ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS, jsonMs)
        }
        assertEquals(
            jsonMs,
            ImageMetadataTimestamp.extractFromJson(
                withExplicit,
                mapOf("DateTimeOriginal" to "2026:12:22 09:00:00", "DateTime" to "2026:12:22 08:00:00"),
            ),
        )

        val withZeroAndResponse = buildJsonObject {
            put(ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS, 0L)
            put("generation_response", buildJsonObject {
                put(ImageMetadataTimestamp.JSON_KEY_CREATED_AT_MILLIS, responseMs)
            })
        }
        assertEquals(responseMs, ImageMetadataTimestamp.extractFromJson(withZeroAndResponse))

        assertEquals(
            exifOriginalMs,
            ImageMetadataTimestamp.extractFromJson(
                null,
                mapOf("DateTimeOriginal" to "2026:12:22 09:00:00", "DateTime" to "2026:12:22 08:00:00"),
            ),
        )
        assertEquals(
            exifDateMs,
            ImageMetadataTimestamp.extractFromJson(
                null,
                mapOf("DateTimeOriginal" to "bad-date", "DateTime" to "2026:12:22 08:00:00"),
            ),
        )
    }

    @Test
    fun interpretFieldsParsesTimestampFromHordeJsonAndExifFallback() {
        val sampleMs = utcMillis("2026-12-22T14:25:36.789Z")
        val hordeJson = """
            {
              "generator": "HordeSlop Studio",
              "prompt": "neon alleyway",
              "created_at_millis": $sampleMs,
              "models": ["SDXL 1.0 Base"],
              "params": {"steps": 25, "cfg_scale": 6.5}
            }
        """.trimIndent()

        val parsedJson = ImageMetadataExtractor.interpretFields(
            format = "WebP",
            rawFields = mapOf("UserComment" to hordeJson, "DateTime" to "2026:01:01 00:00:00"),
        )
        assertEquals(sampleMs, parsedJson.timestampMillis)

        val exifOnlyMs = utcMillis("2026-11-05T18:15:30.000Z")
        val parsedExif = ImageMetadataExtractor.interpretFields(
            format = "JPEG",
            rawFields = mapOf("Description" to "mountain dawn", "DateTime" to "2026:11:05 18:15:30"),
        )
        assertEquals(exifOnlyMs, parsedExif.timestampMillis)

        val parsedInvalid = ImageMetadataExtractor.interpretFields(
            format = "PNG",
            rawFields = mapOf("Description" to "plain image", "DateTime" to "0000:00:00 00:00:00"),
        )
        assertNull(parsedInvalid.timestampMillis)
    }

    @Test
    fun mergeSavedImageFallbackPreservesExtractedTimestampAndFallsBackToRequest() {
        val extractedMs = utcMillis("2026-12-20T10:00:00.123Z")
        val reqMs = utcMillis("2026-12-21T10:00:00.456Z")
        val reqJson = """{"prompt":"castle","created_at_millis":$reqMs,"params":{"steps":20}}"""

        val extractedWithTimestamp = ParsedImageMetadata(
            format = "WebP",
            generatorSource = "HordeSlop Studio",
            prompt = "castle",
            timestampMillis = extractedMs,
        )
        val kept = ImageMetadataExtractor.mergeSavedImageFallback(
            extracted = extractedWithTimestamp,
            requestJson = reqJson,
            styleId = null,
            styleName = null,
            rawPrompt = null,
            rawNegativePrompt = null,
        )
        assertEquals(extractedMs, kept.timestampMillis)

        val extractedWithoutTimestamp = extractedWithTimestamp.copy(timestampMillis = null)
        val backfilled = ImageMetadataExtractor.mergeSavedImageFallback(
            extracted = extractedWithoutTimestamp,
            requestJson = reqJson,
            styleId = null,
            styleName = null,
            rawPrompt = null,
            rawNegativePrompt = null,
        )
        assertEquals(reqMs, backfilled.timestampMillis)
    }
}
