package net.hordeslop.studio.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModalDialogMetricsTest {

    @Test
    fun phoneLayoutUsesStandardWidthAndHeightLimits() {
        val layout = computeModalDialogLayout(
            availableWidth = 400.dp,
            availableHeight = 800.dp,
            maxWidth = 640.dp,
        )
        assertFalse(layout.isTablet)
        assertFalse(layout.metrics.supportsTwoColumns)
        assertFalse(layout.metrics.twoColumnsActive)
        assertEquals(376.dp.value, layout.targetDialogWidth.value, 0.01f)
        assertEquals(720.dp.value, layout.maxDialogHeight.value, 0.01f)
        assertEquals(16.dp.value, layout.effectiveHorizontalPadding.value, 0.01f)
    }

    @Test
    fun tabletLayoutCapsHeightAndEnablesTwoColumnsWhenRequested() {
        val layout = computeModalDialogLayout(
            availableWidth = 900.dp,
            availableHeight = 800.dp,
            maxWidth = 640.dp,
            twoColumnsRequested = true,
        )
        assertTrue(layout.isTablet)
        assertTrue(layout.metrics.supportsTwoColumns)
        assertTrue(layout.metrics.twoColumnsActive)
        assertEquals(882.dp.value, layout.targetDialogWidth.value, 0.01f)
        assertEquals(640.dp.value, layout.maxDialogHeight.value, 0.01f)
        assertEquals(8.dp.value, layout.effectiveHorizontalPadding.value, 0.01f)
    }

    @Test
    fun narrowScreenClampsMinWidthAndHeightSafely() {
        val layout = computeModalDialogLayout(
            availableWidth = 200.dp,
            availableHeight = 160.dp,
            minWidth = 360.dp,
            maxWidth = 640.dp,
        )
        assertFalse(layout.isTablet)
        assertTrue(layout.targetDialogWidth.value <= 200f)
        assertTrue(layout.maxDialogHeight.value <= 160f)
    }

    @Test
    fun shouldUseFullScreenModalChecksTabletWidthAndHeightThresholds() {
        assertTrue(shouldUseFullScreenModal(screenWidthDp = 412, screenHeightDp = 915))
        assertTrue(shouldUseFullScreenModal(screenWidthDp = 800, screenHeightDp = 640))
        assertFalse(shouldUseFullScreenModal(screenWidthDp = 600, screenHeightDp = 700))
    }
}
