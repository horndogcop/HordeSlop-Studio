package net.hordeslop.studio.domain

import java.util.Locale
import kotlin.math.abs

enum class SummaryIndicatorTone {
    ENABLED,
    DISABLED,
    NEUTRAL,
}

data class SummaryIndicator(
    val text: String,
    val tone: SummaryIndicatorTone,
    val compactText: String? = null,
) {
    fun label(compact: Boolean): String = if (compact) compactText ?: text else text
}

object StudioSectionSummaryFormatter {

    private const val STRENGTH_EPSILON = 0.001f

    fun fallbackTone(indicators: List<SummaryIndicator>): SummaryIndicatorTone = when {
        indicators.any { it.tone == SummaryIndicatorTone.DISABLED } -> SummaryIndicatorTone.DISABLED
        indicators.any { it.tone == SummaryIndicatorTone.ENABLED } -> SummaryIndicatorTone.ENABLED
        else -> SummaryIndicatorTone.NEUTRAL
    }

    fun abbreviateFaceFixer(faceFixer: String): String = when (faceFixer) {
        "GFPGAN" -> "GFP"
        "CodeFormers" -> "CF"
        "GFPGANv1.3" -> "GFP1.3"
        "RestoreFormer" -> "RF"
        else -> faceFixer
    }

    internal fun formatStrength(value: Float): String {
        val raw = String.format(Locale.US, "%.2f", value)
        return raw.trimEnd('0').trimEnd('.')
    }

    fun formatPostProcessing(
        faceFixer: String?,
        faceFixerStrength: Float,
        upscaler: String?,
        stripBackground: Boolean,
    ): List<SummaryIndicator> = buildList {
        val fixer = faceFixer?.takeIf { it.isNotBlank() }
        if (fixer != null) {
            val code = abbreviateFaceFixer(fixer)
            val label = if (abs(faceFixerStrength - HordeConstants.DEFAULT_FACE_FIXER_STRENGTH) > STRENGTH_EPSILON) {
                "$code ${formatStrength(faceFixerStrength)}"
            } else {
                code
            }
            add(SummaryIndicator(text = label, tone = SummaryIndicatorTone.ENABLED, compactText = code))
        }
        val up = upscaler?.takeIf { it.isNotBlank() }
        if (up != null) {
            add(SummaryIndicator(text = up, tone = SummaryIndicatorTone.ENABLED, compactText = "Upscale"))
        }
        if (stripBackground) {
            add(SummaryIndicator(text = "Strip BG", tone = SummaryIndicatorTone.ENABLED))
        }
    }

    fun formatHordeSettings(
        trustedWorkers: Boolean,
        slowWorkers: Boolean,
        extraSlowWorkers: Boolean,
        allowDowngrade: Boolean,
        replacementFilter: Boolean,
    ): List<SummaryIndicator> = buildList {
        if (trustedWorkers) {
            add(SummaryIndicator(text = "Trusted", tone = SummaryIndicatorTone.ENABLED))
        }
        if (!slowWorkers) {
            add(SummaryIndicator(text = "Slow", tone = SummaryIndicatorTone.DISABLED))
        }
        if (extraSlowWorkers) {
            add(SummaryIndicator(text = "XSlow", tone = SummaryIndicatorTone.ENABLED))
        }
        if (!allowDowngrade) {
            add(SummaryIndicator(text = "Downgrade", tone = SummaryIndicatorTone.DISABLED))
        }
        if (!replacementFilter) {
            add(SummaryIndicator(text = "Filter", tone = SummaryIndicatorTone.DISABLED))
        }
    }

    fun formatAdvanced(
        seed: String,
        scheduler: String,
        clipSkip: Int,
        supportsClipSkip: Boolean,
        clipSkipInAdvanced: Boolean,
        nsfw: Boolean,
        censorNsfw: Boolean,
        hiresFix: Boolean,
        supportsHiresFix: Boolean,
        transparent: Boolean,
        supportsTransparent: Boolean,
    ): List<SummaryIndicator> = buildList {
        val trimmedSeed = seed.trim()
        if (trimmedSeed.isNotEmpty()) {
            val fullSeed = if (trimmedSeed.length <= 6) "Seed $trimmedSeed" else "Seed ${trimmedSeed.take(4)}…"
            add(SummaryIndicator(text = fullSeed, tone = SummaryIndicatorTone.NEUTRAL, compactText = "Seed"))
        }
        val trimmedScheduler = scheduler.trim()
        if (trimmedScheduler.isNotEmpty() && !trimmedScheduler.equals("normal", ignoreCase = true)) {
            add(SummaryIndicator(text = trimmedScheduler, tone = SummaryIndicatorTone.NEUTRAL))
        }
        if (supportsClipSkip && clipSkipInAdvanced && clipSkip != 1) {
            add(SummaryIndicator(text = "CS $clipSkip", tone = SummaryIndicatorTone.NEUTRAL))
        }
        if (nsfw) {
            add(SummaryIndicator(text = "NSFW", tone = SummaryIndicatorTone.ENABLED))
        } else if (!censorNsfw) {
            add(SummaryIndicator(text = "Censor", tone = SummaryIndicatorTone.DISABLED))
        }
        if (supportsHiresFix && hiresFix) {
            add(SummaryIndicator(text = "Hires", tone = SummaryIndicatorTone.ENABLED))
        }
        if (supportsTransparent && transparent) {
            add(SummaryIndicator(text = "Transp", tone = SummaryIndicatorTone.ENABLED))
        }
    }

    fun formatLorasTitle(
        loraCount: Int,
        maxLoras: Int,
        tiCount: Int,
        maxTis: Int,
    ): String {
        return if (loraCount == 0 && tiCount == 0) {
            "LoRAs & Embeddings"
        } else {
            "LoRAs & Embeddings ($loraCount/$maxLoras · $tiCount/$maxTis)"
        }
    }

    fun accessibilityDescription(indicators: List<SummaryIndicator>): String =
        indicators.joinToString(", ") { indicator ->
            if (indicator.tone == SummaryIndicatorTone.DISABLED) {
                "${indicator.text} off"
            } else {
                indicator.text
            }
        }
}
