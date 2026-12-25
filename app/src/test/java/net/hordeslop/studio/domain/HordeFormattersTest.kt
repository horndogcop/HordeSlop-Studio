package net.hordeslop.studio.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class HordeFormattersTest {

    @Test
    fun formatsWholeNumbersAndSingleDecimalWithGrouping() {
        assertEquals("0", HordeFormatters.formatWhole(0.0, Locale.US))
        assertEquals("12,346", HordeFormatters.formatWhole(12345.6, Locale.US))
        assertEquals("1,500", HordeFormatters.formatWhole(1500L, Locale.US))
        assertEquals("25,000", HordeFormatters.formatWhole(25000, Locale.US))
        assertEquals("1,234.6", HordeFormatters.formatDecimal1(1234.56, Locale.US))
        assertEquals("42.0", HordeFormatters.formatDecimal1(42.0, Locale.US))
    }
}
