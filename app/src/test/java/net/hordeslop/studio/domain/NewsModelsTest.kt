package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsModelsTest {

    @Test
    fun idGeneratorIsDeterministicAndSeparatesFieldsAndSources() {
        val base = NewsIdGenerator.computeId(
            source = NewsSource.AI_HORDE,
            datePublished = "2026-12-22",
            title = "Server update",
            body = "Maintenance window tonight.",
        )
        val repeated = NewsIdGenerator.computeId(
            source = NewsSource.AI_HORDE,
            datePublished = " 2026-12-22 ",
            title = " Server update ",
            body = " Maintenance window tonight. ",
        )
        val otherSource = NewsIdGenerator.computeId(
            source = NewsSource.HORDE_SLOP_STUDIO,
            datePublished = "2026-12-22",
            title = "Server update",
            body = "Maintenance window tonight.",
        )
        val boundaryA = NewsIdGenerator.computeId(
            source = NewsSource.AI_HORDE,
            datePublished = "2026-12-22",
            title = "a",
            body = "bc",
        )
        val boundaryB = NewsIdGenerator.computeId(
            source = NewsSource.AI_HORDE,
            datePublished = "2026-12-22",
            title = "ab",
            body = "c",
        )

        assertEquals(64, base.length)
        assertEquals(base, repeated)
        assertNotEquals(base, otherSource)
        assertNotEquals(boundaryA, boundaryB)
    }

    @Test
    fun dateParserHandlesIsoDatesTimestampsLeapDaysAndRejectsInvalidDates() {
        assertEquals(0L, NewsDateParser.parseEpochDay("1970-01-01"))
        assertEquals(-1L, NewsDateParser.parseEpochDay("1969-12-31"))
        assertEquals(
            NewsDateParser.parseEpochDay("2026-12-22"),
            NewsDateParser.parseEpochDay("2026-12-22T18:30:00Z"),
        )
        assertEquals(
            NewsDateParser.parseEpochDay("2026-12-22"),
            NewsDateParser.parseEpochDay("2026-12-22 10:15:00+02:00"),
        )
        assertTrue(NewsDateParser.parseEpochDay("2024-02-29") != null)
        assertNull(NewsDateParser.parseEpochDay("2026-02-30"))
        assertNull(NewsDateParser.parseEpochDay("2026-13-01"))
        assertNull(NewsDateParser.parseEpochDay("not-a-date"))
        assertNull(NewsDateParser.parseEpochDay("   "))
        assertNull(NewsDateParser.parseEpochDay(null))
    }

    @Test
    fun importanceMappingCoversKnownValuesAndFallback() {
        assertEquals(NewsImportance.CRISIS, NewsImportance.fromRaw("Crisis"))
        assertEquals(NewsImportance.WORKERS, NewsImportance.fromRaw(" workers "))
        assertEquals(NewsImportance.UPCOMING, NewsImportance.fromRaw("UPCOMING"))
        assertEquals(NewsImportance.INTEGRATION, NewsImportance.fromRaw("integration"))
        assertEquals(NewsImportance.INFORMATION, NewsImportance.fromRaw("Information"))
        assertEquals(NewsImportance.OTHER, NewsImportance.fromRaw("ReleaseNote"))
        assertEquals(NewsImportance.OTHER, NewsImportance.fromRaw(null))
    }

    @Test
    fun urlValidatorAllowsOnlyHttpAndHttpsAndSanitizesList() {
        assertTrue(NewsUrlValidator.isSafeHttpUrl("https://haidra.net/donate/"))
        assertTrue(NewsUrlValidator.isSafeHttpUrl("http://example.com/news?a=1"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl("data:text/html,hi"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl("/api/v2/status/news"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl("https://"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl("https://example.com/a b"))
        assertFalse(NewsUrlValidator.isSafeHttpUrl(null))

        val sanitized = NewsUrlValidator.sanitizeUrls(
            listOf(
                "https://haidra.net/donate/",
                "javascript:alert(1)",
                null,
                "   ",
                "https://haidra.net/donate/",
                "/relative/path",
                "http://example.com/ok",
            ),
        )
        assertEquals(
            listOf("https://haidra.net/donate/", "http://example.com/ok"),
            sanitized,
        )
    }

    @Test
    fun markdownParserParsesSafeLinksAndFallsBackOnUnsafeOrMalformedSyntax() {
        assertEquals(emptyList<NewsTextSegment>(), NewsMarkdownParser.parse(""))

        val mixed = NewsMarkdownParser.parse(
            "Visit [AI Horde](https://aihorde.net) or [HTTP](http://example.com/a?x=1#y).",
        )
        assertEquals(
            listOf(
                NewsTextSegment.PlainText("Visit "),
                NewsTextSegment.Link("AI Horde", "https://aihorde.net"),
                NewsTextSegment.PlainText(" or "),
                NewsTextSegment.Link("HTTP", "http://example.com/a?x=1#y"),
                NewsTextSegment.PlainText("."),
            ),
            mixed,
        )

        val unsafe = NewsMarkdownParser.parse(
            "Ignore [bad](javascript:alert(1)), [local](file:///tmp/x), and [rel](/api/v2/status/news).",
        )
        assertEquals(
            listOf(
                NewsTextSegment.PlainText(
                    "Ignore [bad](javascript:alert(1)), [local](file:///tmp/x), and [rel](/api/v2/status/news).",
                ),
            ),
            unsafe,
        )

        val malformed = NewsMarkdownParser.parse(
            "Broken [unclosed](https://example.com still parses [Rockbandit](https://mastodon.world/@davely) cleanly.",
        )
        assertEquals(
            listOf(
                NewsTextSegment.PlainText("Broken [unclosed](https://example.com still parses "),
                NewsTextSegment.Link("Rockbandit", "https://mastodon.world/@davely"),
                NewsTextSegment.PlainText(" cleanly."),
            ),
            malformed,
        )
    }

    @Test
    fun mergerSortsNewestFirstWithCrisisAndSourceTieBreakingAndDeduplicates() {
        fun item(
            id: String,
            source: NewsSource,
            date: String,
            importance: NewsImportance = NewsImportance.INFORMATION,
        ): NewsItem = NewsItem(
            id = id,
            source = source,
            title = id,
            body = "body-$id",
            datePublishedRaw = date,
            sortEpochDay = NewsDateParser.parseEpochDay(date),
            importanceLabel = importance.displayLabel,
            importance = importance,
        )

        val input = listOf(
            item("old-studio", NewsSource.HORDE_SLOP_STUDIO, "2026-12-20"),
            item("today-horde-info-1", NewsSource.AI_HORDE, "2026-12-22"),
            item("today-horde-info-2", NewsSource.AI_HORDE, "2026-12-22"),
            item("today-studio-info", NewsSource.HORDE_SLOP_STUDIO, "2026-12-22"),
            item("today-horde-crisis", NewsSource.AI_HORDE, "2026-12-22", NewsImportance.CRISIS),
            item("today-horde-crisis", NewsSource.AI_HORDE, "2026-12-22", NewsImportance.CRISIS),
            item("today-studio-crisis", NewsSource.HORDE_SLOP_STUDIO, "2026-12-22", NewsImportance.CRISIS),
            item("undated", NewsSource.HORDE_SLOP_STUDIO, "invalid-date"),
            item("future-horde", NewsSource.AI_HORDE, "2026-12-25"),
        )

        val merged = NewsFeedMerger.sortAndDeduplicate(input)
        assertEquals(
            listOf(
                "future-horde",
                "today-studio-crisis",
                "today-horde-crisis",
                "today-studio-info",
                "today-horde-info-1",
                "today-horde-info-2",
                "old-studio",
                "undated",
            ),
            merged.map { it.id },
        )
    }
}
