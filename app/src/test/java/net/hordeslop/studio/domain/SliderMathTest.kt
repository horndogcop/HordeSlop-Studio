package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SliderMathTest {
    @Test
    fun stepsSliderCentersDefaultAndModelSuggestedRanges() {
        // Default 10..25 occupies middle half [0.25, 0.75]
        assertEquals(1, SliderMath.sliderToSteps(0f))
        assertEquals(10, SliderMath.sliderToSteps(0.25f))
        assertEquals(25, SliderMath.sliderToSteps(0.75f))
        assertEquals(50, SliderMath.sliderToSteps(1f))
        assertEquals(0.25f, SliderMath.stepsToSlider(10), 0.01f)
        assertEquals(0.75f, SliderMath.stepsToSlider(25), 0.01f)

        // Flux Schnell (4..10) centers in middle half [0.25, 0.75]
        assertEquals(1, SliderMath.sliderToSteps(0f, suggestedMinSteps = 4, suggestedMaxSteps = 10))
        assertEquals(4, SliderMath.sliderToSteps(0.25f, suggestedMinSteps = 4, suggestedMaxSteps = 10))
        assertEquals(6, SliderMath.sliderToSteps(0.5f, suggestedMinSteps = 4, suggestedMaxSteps = 10))
        assertEquals(10, SliderMath.sliderToSteps(0.75f, suggestedMinSteps = 4, suggestedMaxSteps = 10))
        assertEquals(50, SliderMath.sliderToSteps(1f, suggestedMinSteps = 4, suggestedMaxSteps = 10))
        assertEquals(0.25f, SliderMath.stepsToSlider(4, suggestedMinSteps = 4, suggestedMaxSteps = 10), 0.01f)
        assertEquals(0.75f, SliderMath.stepsToSlider(10, suggestedMinSteps = 4, suggestedMaxSteps = 10), 0.01f)

        // SDXL (20..40) centers in middle half [0.25, 0.75]
        assertEquals(20, SliderMath.sliderToSteps(0.25f, suggestedMinSteps = 20, suggestedMaxSteps = 40))
        assertEquals(28, SliderMath.sliderToSteps(0.5f, suggestedMinSteps = 20, suggestedMaxSteps = 40))
        assertEquals(40, SliderMath.sliderToSteps(0.75f, suggestedMinSteps = 20, suggestedMaxSteps = 40))
        assertEquals(0.25f, SliderMath.stepsToSlider(20, suggestedMinSteps = 20, suggestedMaxSteps = 40), 0.01f)
        assertEquals(0.75f, SliderMath.stepsToSlider(40, suggestedMinSteps = 20, suggestedMaxSteps = 40), 0.01f)
    }

    @Test
    fun stepsSliderHandlesEdgeBoundsAndRoundTripsMonotonically() {
        // Lower bound at min (1..10) collapses lower tail cleanly
        assertEquals(1, SliderMath.sliderToSteps(0f, suggestedMinSteps = 1, suggestedMaxSteps = 10))
        assertEquals(10, SliderMath.sliderToSteps(0.75f, suggestedMinSteps = 1, suggestedMaxSteps = 10))
        assertEquals(50, SliderMath.sliderToSteps(1f, suggestedMinSteps = 1, suggestedMaxSteps = 10))

        // Upper bound >= STEPS_SLIDER_MAX (10..60) clamps to 50 and collapses upper tail cleanly
        assertEquals(10, SliderMath.sliderToSteps(0.25f, suggestedMinSteps = 10, suggestedMaxSteps = 60))
        assertEquals(50, SliderMath.sliderToSteps(1f, suggestedMinSteps = 10, suggestedMaxSteps = 60))

        // Degenerate single point (20..20) & inverted bounds (25..10) & NaN
        assertEquals(20, SliderMath.sliderToSteps(0.5f, suggestedMinSteps = 20, suggestedMaxSteps = 20))
        assertEquals(25, SliderMath.sliderToSteps(0.5f, suggestedMinSteps = 25, suggestedMaxSteps = 10))
        assertEquals(1, SliderMath.sliderToSteps(Float.NaN, suggestedMinSteps = 4, suggestedMaxSteps = 10))

        val profiles = listOf(10 to 25, 4 to 10, 20 to 40, 1 to 10, 10 to 60, 1 to 50, 20 to 20, 25 to 10)
        for ((minS, maxS) in profiles) {
            var prev = 0
            for (i in 0..100) {
                val v = SliderMath.sliderToSteps(i / 100f, minS, maxS)
                assertTrue("Monotonic steps failed for ($minS,$maxS)", v >= prev)
                prev = v
            }
            for (s in 1..SliderMath.STEPS_SLIDER_MAX) {
                val pos = SliderMath.stepsToSlider(s, minS, maxS)
                assertFalse(pos.isNaN())
                assertTrue(pos in 0f..1f)
                assertEquals("Round-trip failed for step=$s ($minS,$maxS)", s, SliderMath.sliderToSteps(pos, minS, maxS))
            }
        }
    }

    @Test
    fun cfgSliderCentersDefaultAndModelSuggestedRanges() {
        // Default 1.0..6.0 collapses lower tail and maps 1..6 to [0, 2/3]
        assertEquals(1.0f, SliderMath.sliderToCfg(0f), 0.01f)
        assertEquals(6.0f, SliderMath.sliderToCfg(2f / 3f), 0.01f)
        assertEquals(20.0f, SliderMath.sliderToCfg(1f), 0.01f)
        assertEquals(2f / 3f, SliderMath.cfgToSlider(6.0f), 0.01f)

        // Flux Schnell (1.0..4.0) collapses lower tail and spans [0, 2/3]
        assertEquals(1.0f, SliderMath.sliderToCfg(0f, suggestedMinCfg = 1f, suggestedMaxCfg = 4f), 0.01f)
        assertEquals(4.0f, SliderMath.sliderToCfg(2f / 3f, suggestedMinCfg = 1f, suggestedMaxCfg = 4f), 0.01f)
        assertEquals(20.0f, SliderMath.sliderToCfg(1f, suggestedMinCfg = 1f, suggestedMaxCfg = 4f), 0.01f)
        assertEquals(2f / 3f, SliderMath.cfgToSlider(4.0f, suggestedMinCfg = 1f, suggestedMaxCfg = 4f), 0.01f)

        // SDXL (4.0..10.0) centers in middle half [0.25, 0.75]
        assertEquals(1.0f, SliderMath.sliderToCfg(0f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
        assertEquals(4.0f, SliderMath.sliderToCfg(0.25f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
        assertEquals(6.5f, SliderMath.sliderToCfg(0.5f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
        assertEquals(10.0f, SliderMath.sliderToCfg(0.75f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
        assertEquals(20.0f, SliderMath.sliderToCfg(1f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
        assertEquals(0.25f, SliderMath.cfgToSlider(4.0f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
        assertEquals(0.75f, SliderMath.cfgToSlider(10.0f, suggestedMinCfg = 4f, suggestedMaxCfg = 10f), 0.01f)
    }

    @Test
    fun cfgSliderHandlesEdgeBoundsNaNAndRoundTrips() {
        assertEquals(4.0f, SliderMath.sliderToCfg(0.25f, suggestedMinCfg = 4f, suggestedMaxCfg = 25f), 0.01f)
        assertEquals(20.0f, SliderMath.sliderToCfg(1f, suggestedMinCfg = 4f, suggestedMaxCfg = 25f), 0.01f)
        assertEquals(7.0f, SliderMath.sliderToCfg(0.5f, suggestedMinCfg = 7f, suggestedMaxCfg = 7f), 0.01f)
        assertEquals(10.0f, SliderMath.sliderToCfg(0.5f, suggestedMinCfg = 10f, suggestedMaxCfg = 4f), 0.01f)
        assertEquals(1.0f, SliderMath.sliderToCfg(Float.NaN, Float.NaN, Float.NaN), 0.01f)
        assertEquals(0.0f, SliderMath.cfgToSlider(Float.NaN, 4f, 10f), 0.01f)

        val profiles = listOf(1f to 6f, 1f to 4f, 4f to 10f, 3.5f to 9.5f, 4f to 25f, 7f to 7f, 10f to 4f)
        for ((minC, maxC) in profiles) {
            var prev = 0f
            for (i in 0..100) {
                val v = SliderMath.sliderToCfg(i / 100f, minC, maxC)
                assertTrue("Monotonic CFG failed for ($minC,$maxC)", v >= prev)
                prev = v
            }
            for (half in 2..40) {
                val cfg = half / 2f
                val pos = SliderMath.cfgToSlider(cfg, minC, maxC)
                assertFalse(pos.isNaN())
                assertTrue(pos in 0f..1f)
                assertEquals("Round-trip failed for cfg=$cfg ($minC,$maxC)", cfg, SliderMath.sliderToCfg(pos, minC, maxC), 0.01f)
            }
        }
    }

    @Test
    fun strengthSliderCentersSuggestedRangeAndHandlesEdgeCases() {
        // Default suggested range 0.0..1.5 aligns with strengthZone in middle third [1/3, 2/3]
        assertEquals(-5.0f, SliderMath.sliderToStrength(0f), 0.01f)
        assertEquals(0.0f, SliderMath.sliderToStrength(1f / 3f), 0.01f)
        assertEquals(0.6f, SliderMath.sliderToStrength(0.5f), 0.01f)
        assertEquals(1.5f, SliderMath.sliderToStrength(2f / 3f), 0.01f)
        assertEquals(5.0f, SliderMath.sliderToStrength(1f), 0.01f)
        assertEquals(1f / 3f, SliderMath.strengthToSlider(0.0f), 0.01f)
        assertEquals(2f / 3f, SliderMath.strengthToSlider(1.5f), 0.01f)

        // Custom negative-to-positive suggested range (-1.0..1.0)
        assertEquals(-1.0f, SliderMath.sliderToStrength(1f / 3f, -1.0f, 1.0f), 0.01f)
        assertEquals(1.0f, SliderMath.sliderToStrength(2f / 3f, -1.0f, 1.0f), 0.01f)

        // Edge / degenerate / NaN bounds
        assertEquals(-5.0f, SliderMath.sliderToStrength(0f, -5.0f, 1.5f), 0.01f)
        assertEquals(1.5f, SliderMath.sliderToStrength(2f / 3f, -5.0f, 1.5f), 0.01f)
        assertEquals(5.0f, SliderMath.sliderToStrength(1f, 0.0f, 5.0f), 0.01f)
        assertEquals(0.5f, SliderMath.sliderToStrength(0.5f, 0.5f, 0.5f), 0.01f)
        assertFalse(SliderMath.sliderToStrength(Float.NaN, Float.NaN, Float.NaN).isNaN())
        assertFalse(SliderMath.strengthToSlider(Float.NaN, Float.NaN, Float.NaN).isNaN())

        val profiles = listOf(0.0f to 1.5f, -1.0f to 1.0f, -5.0f to 1.5f, 0.0f to 5.0f, 0.5f to 0.5f, 2.0f to -1.0f)
        for ((minW, maxW) in profiles) {
            var prev = -5.1f
            for (i in 0..100) {
                val v = SliderMath.sliderToStrength(i / 100f, minW, maxW)
                assertTrue("Monotonic strength failed for ($minW,$maxW)", v >= prev)
                prev = v
            }
            for (q in -100..100) {
                val w = q / 20f
                val pos = SliderMath.strengthToSlider(w, minW, maxW)
                assertFalse(pos.isNaN())
                assertTrue(pos in 0f..1f)
                assertEquals("Round-trip failed for w=$w ($minW,$maxW)", w, SliderMath.sliderToStrength(pos, minW, maxW), 0.01f)
            }
        }
    }

    @Test
    fun colorZonesReflectSuggestedAndSliderBounds() {
        assertEquals(SliderZone.NORMAL, SliderMath.stepsZone(28, 20, 40))
        assertEquals(SliderZone.YELLOW, SliderMath.stepsZone(45, 20, 40))
        assertEquals(SliderZone.RED, SliderMath.stepsZone(75, 20, 40))
        assertEquals(SliderZone.NORMAL, SliderMath.cfgZone(6.5f, 4.0f, 10.0f))
        assertEquals(SliderZone.YELLOW, SliderMath.cfgZone(2.5f, 4.0f, 10.0f))
        assertEquals(SliderZone.RED, SliderMath.cfgZone(22.0f, 4.0f, 10.0f))
        assertEquals(SliderZone.NORMAL, SliderMath.strengthZone(1.5f))
        assertEquals(SliderZone.YELLOW, SliderMath.strengthZone(-0.5f))
        assertEquals(SliderZone.RED, SliderMath.strengthZone(6.5f))
        assertEquals(SliderZone.RED, SliderMath.strengthZone(Float.NaN))
    }
}
