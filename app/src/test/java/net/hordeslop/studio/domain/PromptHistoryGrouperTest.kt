package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptHistoryGrouperTest {

    private fun record(
        id: String,
        prompt: String,
        negativePrompt: String = "",
        rawPrompt: String? = null,
        rawNegativePrompt: String? = null,
        model: String = "Deliberate",
        steps: Int = 25,
        cfg: Float = 7.0f,
        timestampMillis: Long = 1_000L,
        isFavorite: Boolean = false,
        title: String? = null,
    ): PromptRecord = PromptRecord(
        id = id,
        title = title,
        prompt = prompt,
        negativePrompt = negativePrompt,
        model = model,
        steps = steps,
        cfg = cfg,
        clipSkip = 1,
        sampler = "k_euler_a",
        scheduler = "karras",
        timestampMillis = timestampMillis,
        isFavorite = isFavorite,
        rawPrompt = rawPrompt,
        rawNegativePrompt = rawNegativePrompt,
    )

    @Test
    fun normalizeForExactKeyFoldsCaseWhitespaceAndTrailingComma() {
        assertEquals(
            "clockwork cathedral, golden hour",
            PromptHistoryGrouper.normalizeForExactKey("  Clockwork   Cathedral, golden hour ,  "),
        )
        assertEquals(
            "a cat",
            PromptHistoryGrouper.normalizeForExactKey("A Cat,, "),
        )
    }

    @Test
    fun collapsesExactDuplicatesAcrossModelsAndPreservesFavoriteAndNewest() {
        val records = listOf(
            record(
                id = "older_fav",
                prompt = "Clockwork   cathedral,  ",
                negativePrompt = "blurry",
                model = "Model A",
                steps = 20,
                timestampMillis = 1_000L,
                isFavorite = true,
            ),
            record(
                id = "newer_plain",
                prompt = "clockwork cathedral",
                negativePrompt = "Blurry,",
                model = "Model B",
                steps = 35,
                timestampMillis = 5_000L,
                isFavorite = false,
            ),
        )

        val groups = PromptHistoryGrouper.groupRecords(records)
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals("newer_plain", group.representative.id)
        assertEquals(2, group.exactDuplicates.size)
        assertEquals(2, group.totalCount)
        assertTrue(group.isFavorite)
        assertTrue(group.variants.isEmpty())
    }

    @Test
    fun prefersRawPromptWhenNonBlankForExactDeduplication() {
        val records = listOf(
            record(
                id = "r1",
                prompt = "styled lantern fox, cinematic",
                rawPrompt = "lantern fox",
                timestampMillis = 1_000L,
            ),
            record(
                id = "r2",
                prompt = "lantern fox",
                rawPrompt = null,
                timestampMillis = 2_000L,
            ),
        )

        val groups = PromptHistoryGrouper.groupRecords(records)
        assertEquals(1, groups.size)
        assertEquals("r2", groups.single().representative.id)
        assertEquals(2, groups.single().exactDuplicates.size)
    }

    @Test
    fun clustersMinorWeightAndTypoVariantsWithoutCollapsingUnrelatedPrompts() {
        val records = listOf(
            record(
                id = "v_new",
                prompt = "portrait of an astronaut, (cinematic lighting:1.3), nebula background, ultra detailed",
                negativePrompt = "blurry, watermark, lowres",
                timestampMillis = 3_000L,
            ),
            record(
                id = "v_weight",
                prompt = "portrait of an astronaut, (cinematic lighting:1.1), nebula background, ultra detailed",
                negativePrompt = "blurry, watermark, lowres",
                timestampMillis = 2_000L,
            ),
            record(
                id = "v_typo",
                prompt = "portrait of an astronaut, (cinematic lightng:1.1), nebula background, ultra detailed",
                negativePrompt = "blurry, watermark, lowres",
                timestampMillis = 1_500L,
            ),
            record(
                id = "unrelated",
                prompt = "minimalist isometric bakery with warm croissants and coffee",
                negativePrompt = "blurry, watermark, lowres",
                timestampMillis = 1_000L,
            ),
        )

        val groups = PromptHistoryGrouper.groupRecords(records)
        assertEquals(2, groups.size)
        assertEquals("v_new", groups[0].representative.id)
        assertEquals(listOf("v_weight", "v_typo"), groups[0].variants.map { it.id })
        assertEquals(3, groups[0].totalCount)
        assertFalse(groups[0].autoExpandVariants)
        assertEquals("unrelated", groups[1].representative.id)
        assertTrue(groups[1].variants.isEmpty())
    }

    @Test
    fun neverCollapsesEmptyVsNonEmptyNegativePrompts() {
        val records = listOf(
            record(id = "with_neg", prompt = "forest cabin at dusk", negativePrompt = "blurry", timestampMillis = 2_000L),
            record(id = "no_neg", prompt = "forest cabin at dusk", negativePrompt = "", timestampMillis = 1_000L),
        )

        val groups = PromptHistoryGrouper.groupRecords(records)
        assertEquals(2, groups.size)
    }

    @Test
    fun neverCollapsesDistinctSingleCharOrPunctuationPrompts() {
        val records = listOf(
            record(id = "p1", prompt = "a", timestampMillis = 3_000L),
            record(id = "p2", prompt = "b", timestampMillis = 2_000L),
            record(id = "p3", prompt = "??", timestampMillis = 1_000L),
        )

        val groups = PromptHistoryGrouper.groupRecords(records)
        assertEquals(3, groups.size)
    }

    @Test
    fun neverCollapsesDistinctSingleCharNegativePrompts() {
        val records = listOf(
            record(
                id = "n1",
                prompt = "neon city skyline at midnight, rain reflections",
                negativePrompt = "a",
                timestampMillis = 2_000L,
            ),
            record(
                id = "n2",
                prompt = "neon city skyline at midnight, rain reflections",
                negativePrompt = "b",
                timestampMillis = 1_000L,
            ),
        )

        val groups = PromptHistoryGrouper.groupRecords(records)
        assertEquals(2, groups.size)
    }

    @Test
    fun searchInsideCollapsedVariantAutoExpandsGroup() {
        val records = listOf(
            record(
                id = "primary",
                prompt = "ancient library interior, sunbeams, dusty bookshelves, painterly",
                model = "Model A",
                timestampMillis = 3_000L,
            ),
            record(
                id = "variant_unique_model",
                prompt = "ancient library interior, sunbeams, dusty bookshelves, painterly",
                rawPrompt = "ancient library interior, sunbeams, dusty bookshelves, painterly, emerald rug",
                model = "UniqueModelX",
                timestampMillis = 2_000L,
            ),
        )

        val groups = PromptHistoryGrouper.groupRecords(records, query = "emerald")
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals("primary", group.representative.id)
        assertEquals(listOf("variant_unique_model"), group.variants.map { it.id })
        assertTrue(group.autoExpandVariants)
    }

    @Test
    fun favoritesOnlyIsolatesFavoritedVariantEvenWhenPrimaryIsNotFavorited() {
        val records = listOf(
            record(
                id = "primary_unfav",
                prompt = "coastal lighthouse in storm, dramatic waves, moody lighting",
                timestampMillis = 3_000L,
                isFavorite = false,
            ),
            record(
                id = "variant_fav",
                prompt = "coastal lighthouse in storm, dramatic waves, moody lighting, golden sky",
                timestampMillis = 2_000L,
                isFavorite = true,
            ),
        )

        val favGroups = PromptHistoryGrouper.groupRecords(records, favoritesOnly = true)
        assertEquals(1, favGroups.size)
        assertEquals("variant_fav", favGroups.single().representative.id)
        assertTrue(favGroups.single().isFavorite)
    }
}
