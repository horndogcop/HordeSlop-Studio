package net.hordeslop.studio.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class HordePromptAndNumberFormattersTest {

    @Test
    fun splitCombinedPromptHandlesNullBlankPositiveAndNegativeVariants() {
        assertEquals("" to "", HordePromptFormat.splitCombinedPrompt(null))
        assertEquals("" to "", HordePromptFormat.splitCombinedPrompt(""))
        assertEquals("" to "", HordePromptFormat.splitCombinedPrompt("   \n\t "))

        assertEquals(
            "misty forest, dawn" to "",
            HordePromptFormat.splitCombinedPrompt("  misty forest, dawn  "),
        )
        assertEquals(
            "misty forest" to "blurry, watermark",
            HordePromptFormat.splitCombinedPrompt("  misty forest  ###  blurry, watermark  "),
        )
        assertEquals(
            "" to "blurry, watermark",
            HordePromptFormat.splitCombinedPrompt("### blurry, watermark"),
        )
        assertEquals(
            "cat on roof" to "",
            HordePromptFormat.splitCombinedPrompt("cat on roof ###   "),
        )
        assertEquals(
            "first part" to "neg ### extra",
            HordePromptFormat.splitCombinedPrompt("first part ### neg ### extra"),
        )
    }

    @Test
    fun splitPromptTemplatePreservesDefaultNegativePlaceholderWhenDelimiterMissing() {
        assertEquals("{p}" to "{np}", HordePromptFormat.splitPromptTemplate(null))
        assertEquals("{p}" to "{np}", HordePromptFormat.splitPromptTemplate("   "))
        assertEquals(
            "{p}, cinematic lighting" to "lowres, {np}",
            HordePromptFormat.splitPromptTemplate("  {p}, cinematic lighting ### lowres, {np}  "),
        )
        assertEquals(
            "{p}, watercolor" to "{np}",
            HordePromptFormat.splitPromptTemplate("{p}, watercolor"),
        )
        assertEquals(
            "{p}, photo" to "",
            HordePromptFormat.splitPromptTemplate("{p}, photo###"),
        )
    }

    @Test
    fun joinCombinedPromptFormatsCanonicalStringsAndOmitsBlankSegments() {
        assertEquals(
            "sunlit canyon ### blurry, text",
            HordePromptFormat.joinCombinedPrompt("  sunlit canyon  ", "  blurry, text "),
        )
        assertEquals(
            "sunlit canyon",
            HordePromptFormat.joinCombinedPrompt("  sunlit canyon ", "   "),
        )
        assertEquals(
            "### blurry, text",
            HordePromptFormat.joinCombinedPrompt("   ", "  blurry, text "),
        )
        assertEquals(
            "",
            HordePromptFormat.joinCombinedPrompt("", "  \n "),
        )
    }

    @Test
    fun numberFormattersUseLocaleUsRegardlessOfSystemDefaultLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)

            assertEquals("7.50", NumberFormatters.formatFixed(7.5, decimals = 2))
            assertEquals("7.50", NumberFormatters.formatFixed(7.5f, decimals = 2))
            assertEquals("1.250", NumberFormatters.formatFixed(1.25, decimals = 3))
            assertEquals("12", NumberFormatters.formatFixed(12.4, decimals = 0))
            assertEquals("12", NumberFormatters.formatFixed(12.4, decimals = -2))
            assertEquals("0.00", NumberFormatters.formatFixed(-0.0, decimals = 2))
            assertEquals("NaN", NumberFormatters.formatFixed(Double.NaN, decimals = 2))
            assertEquals("Infinity", NumberFormatters.formatFixed(Float.POSITIVE_INFINITY, decimals = 2))

            assertEquals("7", NumberFormatters.formatTrimmed(7.0f, decimals = 2))
            assertEquals("1.5", NumberFormatters.formatTrimmed(1.50f, decimals = 2))
            assertEquals("0.125", NumberFormatters.formatTrimmed(0.125f, decimals = 3))
            assertEquals("0", NumberFormatters.formatTrimmed(-0.0001, decimals = 2))
            assertEquals("NaN", NumberFormatters.formatTrimmed(Double.NaN, decimals = 2))

            assertEquals("1.05 MP", NumberFormatters.formatMegapixels(1.048576))
            assertEquals("0.80 MP", NumberFormatters.formatMegapixels(0.8f))
            assertEquals("0.85 / 0.70", NumberFormatters.formatStrengthPair(0.85f, 0.7f))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
