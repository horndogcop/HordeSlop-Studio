package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioSectionSummaryFormatterTest {

    @Test
    fun narrowFallbackTonePreservesNegativeIndicatorColor() {
        assertEquals(
            SummaryIndicatorTone.DISABLED,
            StudioSectionSummaryFormatter.fallbackTone(
                listOf(SummaryIndicator("Slow", SummaryIndicatorTone.DISABLED)),
            ),
        )
        assertEquals(
            SummaryIndicatorTone.DISABLED,
            StudioSectionSummaryFormatter.fallbackTone(
                listOf(
                    SummaryIndicator("Trusted", SummaryIndicatorTone.ENABLED),
                    SummaryIndicator("Slow", SummaryIndicatorTone.DISABLED),
                ),
            ),
        )
        assertEquals(
            SummaryIndicatorTone.NEUTRAL,
            StudioSectionSummaryFormatter.fallbackTone(
                listOf(SummaryIndicator("Seed", SummaryIndicatorTone.NEUTRAL)),
            ),
        )
    }

    @Test
    fun defaultsProduceEmptySummaries() {
        assertTrue(
            StudioSectionSummaryFormatter.formatPostProcessing(
                faceFixer = null,
                faceFixerStrength = HordeConstants.DEFAULT_FACE_FIXER_STRENGTH,
                upscaler = null,
                stripBackground = false,
            ).isEmpty(),
        )
        assertTrue(
            StudioSectionSummaryFormatter.formatHordeSettings(
                trustedWorkers = false,
                slowWorkers = true,
                extraSlowWorkers = false,
                allowDowngrade = true,
                replacementFilter = true,
            ).isEmpty(),
        )
        assertTrue(
            StudioSectionSummaryFormatter.formatAdvanced(
                seed = "",
                scheduler = "normal",
                clipSkip = 1,
                supportsClipSkip = true,
                clipSkipInAdvanced = true,
                nsfw = false,
                censorNsfw = true,
                hiresFix = false,
                supportsHiresFix = true,
                transparent = false,
                supportsTransparent = true,
            ).isEmpty(),
        )
    }

    @Test
    fun postProcessingAbbreviatesFaceFixersAndSuppressesStrengthWhenDisabled() {
        assertEquals("GFP", StudioSectionSummaryFormatter.abbreviateFaceFixer("GFPGAN"))
        assertEquals("CF", StudioSectionSummaryFormatter.abbreviateFaceFixer("CodeFormers"))
        assertEquals("GFP1.3", StudioSectionSummaryFormatter.abbreviateFaceFixer("GFPGANv1.3"))
        assertEquals("RF", StudioSectionSummaryFormatter.abbreviateFaceFixer("RestoreFormer"))

        // Non-default strength MUST be ignored when faceFixer is null.
        val strengthOnly = StudioSectionSummaryFormatter.formatPostProcessing(
            faceFixer = null,
            faceFixerStrength = 0.4f,
            upscaler = null,
            stripBackground = false,
        )
        assertTrue(strengthOnly.isEmpty())

        val combined = StudioSectionSummaryFormatter.formatPostProcessing(
            faceFixer = "GFPGAN",
            faceFixerStrength = 0.6f,
            upscaler = "4xNomos2_realplksr_dysample",
            stripBackground = true,
        )
        assertEquals(
            listOf(
                SummaryIndicator("GFP 0.6", SummaryIndicatorTone.ENABLED, compactText = "GFP"),
                SummaryIndicator("4xNomos2_realplksr_dysample", SummaryIndicatorTone.ENABLED, compactText = "Upscale"),
                SummaryIndicator("Strip BG", SummaryIndicatorTone.ENABLED),
            ),
            combined,
        )
    }

    @Test
    fun hordeSettingsUsesEnabledAndDisabledTonesWithoutSayingNo() {
        val summary = StudioSectionSummaryFormatter.formatHordeSettings(
            trustedWorkers = true,
            slowWorkers = false,
            extraSlowWorkers = true,
            allowDowngrade = false,
            replacementFilter = false,
        )
        assertEquals(
            listOf(
                SummaryIndicator("Trusted", SummaryIndicatorTone.ENABLED),
                SummaryIndicator("Slow", SummaryIndicatorTone.DISABLED),
                SummaryIndicator("XSlow", SummaryIndicatorTone.ENABLED),
                SummaryIndicator("Downgrade", SummaryIndicatorTone.DISABLED),
                SummaryIndicator("Filter", SummaryIndicatorTone.DISABLED),
            ),
            summary,
        )
        assertEquals(
            "Trusted, Slow off, XSlow, Downgrade off, Filter off",
            StudioSectionSummaryFormatter.accessibilityDescription(summary),
        )
        assertTrue(summary.none { it.text.lowercase().contains("no ") })
    }

    @Test
    fun advancedRespectsCapabilityFlagsAndNsfwCensorSemantics() {
        val withCaps = StudioSectionSummaryFormatter.formatAdvanced(
            seed = "123456789",
            scheduler = "karras",
            clipSkip = 2,
            supportsClipSkip = true,
            clipSkipInAdvanced = true,
            nsfw = true,
            censorNsfw = false,
            hiresFix = true,
            supportsHiresFix = true,
            transparent = true,
            supportsTransparent = true,
        )
        assertEquals(
            listOf(
                SummaryIndicator("Seed 1234…", SummaryIndicatorTone.NEUTRAL, compactText = "Seed"),
                SummaryIndicator("karras", SummaryIndicatorTone.NEUTRAL),
                SummaryIndicator("CS 2", SummaryIndicatorTone.NEUTRAL),
                SummaryIndicator("NSFW", SummaryIndicatorTone.ENABLED),
                SummaryIndicator("Hires", SummaryIndicatorTone.ENABLED),
                SummaryIndicator("Transp", SummaryIndicatorTone.ENABLED),
            ),
            withCaps,
        )

        val censorOffOnly = StudioSectionSummaryFormatter.formatAdvanced(
            seed = "",
            scheduler = "normal",
            clipSkip = 2,
            supportsClipSkip = false,
            clipSkipInAdvanced = true,
            nsfw = false,
            censorNsfw = false,
            hiresFix = true,
            supportsHiresFix = false,
            transparent = true,
            supportsTransparent = false,
        )
        assertEquals(
            listOf(SummaryIndicator("Censor", SummaryIndicatorTone.DISABLED)),
            censorOffOnly,
        )

        val clipSkipOutsideAdvanced = StudioSectionSummaryFormatter.formatAdvanced(
            seed = "",
            scheduler = "normal",
            clipSkip = 3,
            supportsClipSkip = true,
            clipSkipInAdvanced = false,
            nsfw = false,
            censorNsfw = true,
            hiresFix = false,
            supportsHiresFix = false,
            transparent = false,
            supportsTransparent = false,
        )
        assertTrue(clipSkipOutsideAdvanced.isEmpty())
    }

    @Test
    fun formatLorasTitleOmitsZeroCountsWhenEmpty() {
        assertEquals("LoRAs & Embeddings", StudioSectionSummaryFormatter.formatLorasTitle(0, 5, 0, 5))
        assertEquals("LoRAs & Embeddings (2/5 · 0/5)", StudioSectionSummaryFormatter.formatLorasTitle(2, 5, 0, 5))
        assertEquals("LoRAs & Embeddings (1/5 · 3/5)", StudioSectionSummaryFormatter.formatLorasTitle(1, 5, 3, 5))
    }
}
