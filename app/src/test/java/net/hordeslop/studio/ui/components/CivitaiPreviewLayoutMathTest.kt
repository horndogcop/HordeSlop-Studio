package net.hordeslop.studio.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class CivitaiPreviewLayoutMathTest {
    @Test
    fun widePreviewApproximatelyDoublesOldHeightCapWithoutChangingPhoneSizing() {
        assertEquals(450.dp, civitaiPreviewViewportHeight(500.dp, screenWidthDp = 1000))
        assertEquals(225.dp, civitaiPreviewViewportHeight(500.dp, screenWidthDp = 412))
        assertEquals(320.dp, civitaiPreviewViewportHeight(200.dp, screenWidthDp = 600))
        assertEquals(480.dp, civitaiPreviewViewportHeight(800.dp, screenWidthDp = 1280))
    }

    @Test
    fun panIsBoundedAtCurrentZoomAndResetAtOneHundredPercent() {
        val bounded = boundedPreviewPan(
            offset = Offset(500f, -500f),
            scale = 2f,
            viewportSize = IntSize(400, 300),
        )
        assertEquals(Offset(200f, -150f), bounded)
        assertEquals(
            Offset.Zero,
            boundedPreviewPan(Offset(100f, 100f), 1f, IntSize(400, 300)),
        )
        assertEquals(
            Offset(400f, 0f),
            boundedMediaZoomOffset(Offset(500f, -500f), 2f, IntSize(600, 150), IntSize(400, 400)),
        )
    }

    @Test
    fun fittedVideoUsesSurfaceBoundsAndCentersWhenUnzoomable() {
        assertEquals(
            // 2 × 400x200 equals the 800x400 viewport exactly: no pan room.
            Offset.Zero,
            boundedMediaZoomOffset(Offset(500f, -500f), 2f, IntSize(400, 200), IntSize(800, 400)),
        )
        assertEquals(
            // 2 × 75x100 remains smaller than 400x400: stays centered.
            Offset.Zero,
            boundedMediaZoomOffset(Offset(500f, 500f), 2f, IntSize(75, 100), IntSize(400, 400)),
        )
        assertEquals(
            // 2 × 150x150 (300x300) remains smaller than 400x400: stays centered.
            Offset.Zero,
            boundedMediaZoomOffset(Offset(200f, 160f), 2f, IntSize(150, 150), IntSize(400, 400)),
        )
        assertEquals(
            // 2 × 300x400 (600x800) overflows 400x400 by ±100 horizontally and ±200 vertically.
            Offset(100f, -200f),
            boundedMediaZoomOffset(Offset(500f, -500f), 2f, IntSize(300, 400), IntSize(400, 400)),
        )
    }
}
