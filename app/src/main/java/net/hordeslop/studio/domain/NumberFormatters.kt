package net.hordeslop.studio.domain

import java.util.Locale

/**
 * Shared `Locale.US` decimal formatting helpers with consistent fixed-precision and
 * trailing-zero trimming behavior across domain and UI layers.
 */
object NumberFormatters {

    fun formatFixed(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return value.toString()
        val safeDecimals = decimals.coerceAtLeast(0)
        val normalized = if (value == 0.0) 0.0 else value
        return String.format(Locale.US, "%.${safeDecimals}f", normalized)
    }

    fun formatFixed(value: Float, decimals: Int = 2): String =
        formatFixed(value.toDouble(), decimals)

    fun formatTrimmed(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return value.toString()
        val raw = formatFixed(value, decimals)
        val trimmed = if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
        return if (trimmed == "-0") "0" else trimmed
    }

    fun formatTrimmed(value: Float, decimals: Int = 2): String =
        formatTrimmed(value.toDouble(), decimals)

    fun formatMegapixels(megapixels: Double, decimals: Int = 2): String =
        "${formatFixed(megapixels, decimals)} MP"

    fun formatMegapixels(megapixels: Float, decimals: Int = 2): String =
        formatMegapixels(megapixels.toDouble(), decimals)

    fun formatStrengthPair(modelWeight: Float, clipWeight: Float): String =
        "${formatFixed(modelWeight, 2)} / ${formatFixed(clipWeight, 2)}"
}
