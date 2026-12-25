package net.hordeslop.studio.domain

import java.util.Locale

/**
 * Localized number formatting helpers for AI Horde account, worker, team, and throughput displays.
 */
object HordeFormatters {
    fun formatWhole(value: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%,.0f", value)

    fun formatWhole(value: Long, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%,d", value)

    fun formatWhole(value: Int, locale: Locale = Locale.getDefault()): String =
        formatWhole(value.toLong(), locale)

    fun formatDecimal1(value: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%,.1f", value)
}
