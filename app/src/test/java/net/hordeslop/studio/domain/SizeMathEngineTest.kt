package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SizeMathEngineTest {
    @Test
    fun snapTo64EnforcesValidMultiples() {
        assertEquals(64, SizeMathEngine.snapTo64(10))
        assertEquals(1024, SizeMathEngine.snapTo64(1020))
        assertEquals(512, SizeMathEngine.snapTo64(512))
        assertEquals(4096, SizeMathEngine.snapTo64(8000))
    }

    @Test
    fun computesOneMegapixelSizesCleanly() {
        val (w1, h1) = SizeMathEngine.computeNearestSizeForRatioAndMp(1, 1, 1.0)
        assertEquals(1024, w1)
        assertEquals(1024, h1)

        val (w2, h2) = SizeMathEngine.computeNearestSizeForRatioAndMp(16, 9, 1.0)
        assertEquals(0, w2 % 64)
        assertEquals(0, h2 % 64)
    }

    @Test
    fun formatsReducedAspectRatioLabel() {
        assertEquals("1:1", SizeMathEngine.formatAspectRatioLabel(1024, 1024))
        assertEquals("2:3", SizeMathEngine.formatAspectRatioLabel(512, 768))
    }

    @Test
    fun includesOnePointFiveAndTwoMegapixelPresets() {
        val mps = SizeMathEngine.MP_PRESETS.map { it.megapixels }
        org.junit.Assert.assertTrue(1.5 in mps)
        org.junit.Assert.assertTrue(2.0 in mps)

        val (w15, h15) = SizeMathEngine.computeNearestSizeForRatioAndMp(1, 1, 1.5)
        assertEquals(0, w15 % 64)
        assertEquals(0, h15 % 64)

        val (w20, h20) = SizeMathEngine.computeNearestSizeForRatioAndMp(3, 4, 2.0)
        assertEquals(0, w20 % 64)
        assertEquals(0, h20 % 64)
    }

    @Test
    fun stepDimensionEnforcesStep64And3072Bounds() {
        assertEquals(576, SizeMathEngine.stepDimension(512, 1))
        assertEquals(448, SizeMathEngine.stepDimension(512, -1))
        assertEquals(64, SizeMathEngine.stepDimension(64, -1))
        assertEquals(3072, SizeMathEngine.stepDimension(3072, 1))
        assertEquals(3008, SizeMathEngine.stepDimension(3072, -1))
    }

    @Test
    fun lockedAspectRatioComputesNearestValidMultipleOf64Within64To3072() {
        // 2:3 ratio (512 x 768)
        assertEquals(896, SizeMathEngine.computeHeightForAspectRatio(576, 512, 768))
        assertEquals(960, SizeMathEngine.computeHeightForAspectRatio(640, 512, 768))
        assertEquals(1536, SizeMathEngine.computeHeightForAspectRatio(1024, 512, 768))
        // Clamped to 3072 max
        assertEquals(3072, SizeMathEngine.computeHeightForAspectRatio(3072, 512, 768))
        // Clamped to 64 min
        assertEquals(64, SizeMathEngine.computeHeightForAspectRatio(64, 1, 1))

        // Reverse direction: height -> width for 2:3
        assertEquals(640, SizeMathEngine.computeWidthForAspectRatio(960, 512, 768))
        assertEquals(512, SizeMathEngine.computeWidthForAspectRatio(768, 512, 768))
    }

    @Test
    fun lockedAspectRatioAndMpPreservesAspectRatioAcrossTargetResolutions() {
        assertEquals(384 to 576, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(512, 768, 0.25))
        assertEquals(768 to 1152, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(512, 768, 1.0))
        assertEquals(1024 to 1536, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(512, 768, 1.5))
        assertEquals(1664 to 2496, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(512, 768, 4.0))

        assertEquals(384 to 512, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(3, 4, 0.25))
        assertEquals(960 to 1280, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(3, 4, 1.0))
        assertEquals(1344 to 1792, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(3, 4, 2.5))

        assertEquals(1024 to 576, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(16, 9, 0.589824))
        assertEquals(2048 to 1152, SizeMathEngine.computeSizeForLockedAspectRatioAndMp(16, 9, 2.5))
    }
}
