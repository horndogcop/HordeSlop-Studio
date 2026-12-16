package net.hordeslop.studio.domain

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

object SliderMath {
    const val STEPS_SLIDER_MAX = 50
    const val STEPS_MANUAL_MAX = 100
    const val CFG_SLIDER_MIN = 1.0f
    const val CFG_SLIDER_MAX = 20.0f
    const val CLIP_SKIP_MIN = 1
    const val CLIP_SKIP_MAX = 12
    const val STRENGTH_SLIDER_MIN = -5.0f
    const val STRENGTH_SLIDER_MAX = 5.0f
    const val DEFAULT_SUGGESTED_STRENGTH_MIN = 0.0f
    const val DEFAULT_SUGGESTED_STRENGTH_MAX = 1.5f

    private fun logInterp(c: Double, t0: Double, t1: Double, a: Double, b: Double): Double {
        val u = ((c - t0) / (t1 - t0)).coerceIn(0.0, 1.0)
        return a * (b / a).pow(u)
    }

    private fun logUninterp(v: Double, t0: Double, t1: Double, a: Double, b: Double): Double {
        val u = (ln(v / a) / ln(b / a)).coerceIn(0.0, 1.0)
        return t0 + (t1 - t0) * u
    }

    private fun shiftedLogUp(c: Double, t0: Double, t1: Double, a: Double, b: Double): Double {
        val u = ((c - t0) / (t1 - t0)).coerceIn(0.0, 1.0)
        val base = 1.0 + (b - a)
        return a + (base.pow(u) - 1.0)
    }

    private fun shiftedLogUpInverse(v: Double, t0: Double, t1: Double, a: Double, b: Double): Double {
        val base = 1.0 + (b - a)
        val arg = (1.0 + (v - a)).coerceAtLeast(1.0)
        val u = (ln(arg) / ln(base)).coerceIn(0.0, 1.0)
        return t0 + (t1 - t0) * u
    }

    private fun shiftedLogDown(c: Double, t0: Double, t1: Double, a: Double, b: Double): Double {
        val uDown = ((t1 - c) / (t1 - t0)).coerceIn(0.0, 1.0)
        val base = 1.0 + (b - a)
        return b - (base.pow(uDown) - 1.0)
    }

    private fun shiftedLogDownInverse(v: Double, t0: Double, t1: Double, a: Double, b: Double): Double {
        val base = 1.0 + (b - a)
        val arg = (1.0 + (b - v)).coerceAtLeast(1.0)
        val uDown = (ln(arg) / ln(base)).coerceIn(0.0, 1.0)
        return t1 - (t1 - t0) * uDown
    }

    private fun stepsBand(effMin: Int, effMax: Int): Pair<Double, Double> = when {
        effMax <= effMin && effMin <= 1 -> 0.0 to 0.0
        effMax <= effMin && effMin >= STEPS_SLIDER_MAX -> 1.0 to 1.0
        effMax <= effMin -> 0.5 to 0.5
        else -> (if (effMin > 1) 0.25 else 0.0) to (if (effMax < STEPS_SLIDER_MAX) 0.75 else 1.0)
    }

    // Logarithmic Steps slider: t in [0, 1] -> [1, 50], centering suggestedMinSteps..suggestedMaxSteps in the middle half
    fun sliderToSteps(
        t: Float,
        suggestedMinSteps: Int = 10,
        suggestedMaxSteps: Int = 25,
    ): Int {
        val c = if (t.isNaN()) 0.0 else t.toDouble().coerceIn(0.0, 1.0)
        val effMin = suggestedMinSteps.coerceIn(1, STEPS_SLIDER_MAX)
        val effMax = suggestedMaxSteps.coerceIn(effMin, STEPS_SLIDER_MAX)
        val (lowEnd, highStart) = stepsBand(effMin, effMax)
        val raw = when {
            effMin > 1 && lowEnd > 0.0 && c <= lowEnd ->
                logInterp(c, 0.0, lowEnd, 1.0, effMin.toDouble())
            effMax > effMin && highStart > lowEnd && c <= highStart ->
                logInterp(c, lowEnd, highStart, effMin.toDouble(), effMax.toDouble())
            effMax < STEPS_SLIDER_MAX && highStart < 1.0 ->
                logInterp(c, highStart, 1.0, effMax.toDouble(), STEPS_SLIDER_MAX.toDouble())
            else ->
                logInterp(c, 0.0, 1.0, 1.0, STEPS_SLIDER_MAX.toDouble())
        }
        return raw.roundToInt().coerceIn(1, STEPS_SLIDER_MAX)
    }

    fun stepsToSlider(
        steps: Int,
        suggestedMinSteps: Int = 10,
        suggestedMaxSteps: Int = 25,
    ): Float {
        val s = steps.coerceIn(1, STEPS_SLIDER_MAX).toDouble()
        val effMin = suggestedMinSteps.coerceIn(1, STEPS_SLIDER_MAX)
        val effMax = suggestedMaxSteps.coerceIn(effMin, STEPS_SLIDER_MAX)
        val (lowEnd, highStart) = stepsBand(effMin, effMax)
        val res = when {
            effMin > 1 && lowEnd > 0.0 && s <= effMin.toDouble() ->
                logUninterp(s, 0.0, lowEnd, 1.0, effMin.toDouble())
            effMax > effMin && highStart > lowEnd && s <= effMax.toDouble() ->
                logUninterp(s, lowEnd, highStart, effMin.toDouble(), effMax.toDouble())
            effMax < STEPS_SLIDER_MAX && highStart < 1.0 ->
                logUninterp(s, highStart, 1.0, effMax.toDouble(), STEPS_SLIDER_MAX.toDouble())
            else ->
                logUninterp(s, 0.0, 1.0, 1.0, STEPS_SLIDER_MAX.toDouble())
        }
        return res.toFloat().coerceIn(0f, 1f)
    }

    private fun cfgBand(effMin: Double, effMax: Double): Pair<Double, Double> {
        val minD = CFG_SLIDER_MIN.toDouble()
        val maxD = CFG_SLIDER_MAX.toDouble()
        return when {
            effMax <= effMin && effMin <= minD -> 0.0 to 0.0
            effMax <= effMin && effMin >= maxD -> 1.0 to 1.0
            effMax <= effMin -> 0.5 to 0.5
            effMin <= minD -> 0.0 to (if (effMax < maxD) 2.0 / 3.0 else 1.0)
            else -> 0.25 to (if (effMax < maxD) 0.75 else 1.0)
        }
    }

    // Logarithmic CFG slider: t in [0, 1] -> [1.0, 20.0], centering suggestedMinCfg..suggestedMaxCfg (0.5 step)
    fun sliderToCfg(
        t: Float,
        suggestedMinCfg: Float = 1.0f,
        suggestedMaxCfg: Float = 6.0f,
    ): Float {
        val minD = CFG_SLIDER_MIN.toDouble()
        val maxD = CFG_SLIDER_MAX.toDouble()
        val c = if (t.isNaN()) 0.0 else t.toDouble().coerceIn(0.0, 1.0)
        val effMin = if (suggestedMinCfg.isNaN()) minD else suggestedMinCfg.toDouble().coerceIn(minD, maxD)
        val effMax = if (suggestedMaxCfg.isNaN()) maxD else suggestedMaxCfg.toDouble().coerceIn(effMin, maxD)
        val (lowEnd, highStart) = cfgBand(effMin, effMax)
        val raw = when {
            effMin > minD && lowEnd > 0.0 && c <= lowEnd ->
                logInterp(c, 0.0, lowEnd, minD, effMin)
            effMax > effMin && highStart > lowEnd && c <= highStart ->
                logInterp(c, lowEnd, highStart, effMin, effMax)
            effMax < maxD && highStart < 1.0 ->
                logInterp(c, highStart, 1.0, effMax, maxD)
            else ->
                logInterp(c, 0.0, 1.0, minD, maxD)
        }
        return ((raw * 2.0).roundToInt() / 2.0f).coerceIn(CFG_SLIDER_MIN, CFG_SLIDER_MAX)
    }

    fun cfgToSlider(
        cfg: Float,
        suggestedMinCfg: Float = 1.0f,
        suggestedMaxCfg: Float = 6.0f,
    ): Float {
        val minD = CFG_SLIDER_MIN.toDouble()
        val maxD = CFG_SLIDER_MAX.toDouble()
        val v = if (cfg.isNaN()) minD else cfg.toDouble().coerceIn(minD, maxD)
        val effMin = if (suggestedMinCfg.isNaN()) minD else suggestedMinCfg.toDouble().coerceIn(minD, maxD)
        val effMax = if (suggestedMaxCfg.isNaN()) maxD else suggestedMaxCfg.toDouble().coerceIn(effMin, maxD)
        val (lowEnd, highStart) = cfgBand(effMin, effMax)
        val res = when {
            effMin > minD && lowEnd > 0.0 && v <= effMin ->
                logUninterp(v, 0.0, lowEnd, minD, effMin)
            effMax > effMin && highStart > lowEnd && v <= effMax ->
                logUninterp(v, lowEnd, highStart, effMin, effMax)
            effMax < maxD && highStart < 1.0 ->
                logUninterp(v, highStart, 1.0, effMax, maxD)
            else ->
                logUninterp(v, 0.0, 1.0, minD, maxD)
        }
        return res.toFloat().coerceIn(0f, 1f)
    }

    private fun strengthBand(effMin: Double, effMax: Double): Pair<Double, Double> {
        val minD = STRENGTH_SLIDER_MIN.toDouble()
        val maxD = STRENGTH_SLIDER_MAX.toDouble()
        return when {
            effMax <= effMin && effMin <= minD -> 0.0 to 0.0
            effMax <= effMin && effMin >= maxD -> 1.0 to 1.0
            effMax <= effMin -> 0.5 to 0.5
            else -> (if (effMin > minD) 1.0 / 3.0 else 0.0) to (if (effMax < maxD) 2.0 / 3.0 else 1.0)
        }
    }

    // Logarithmic LoRA & Embedding strength slider:
    // t in [0, 1] -> [-5, 5], middle third [1/3, 2/3] maps suggestedMin..suggestedMax (default 0.0..1.5), 0.05 step
    fun sliderToStrength(
        t: Float,
        suggestedMin: Float = DEFAULT_SUGGESTED_STRENGTH_MIN,
        suggestedMax: Float = DEFAULT_SUGGESTED_STRENGTH_MAX,
    ): Float {
        val minD = STRENGTH_SLIDER_MIN.toDouble()
        val maxD = STRENGTH_SLIDER_MAX.toDouble()
        val c = if (t.isNaN()) 0.0 else t.toDouble().coerceIn(0.0, 1.0)
        val effMin = if (suggestedMin.isNaN()) {
            DEFAULT_SUGGESTED_STRENGTH_MIN.toDouble()
        } else {
            suggestedMin.toDouble().coerceIn(minD, maxD)
        }
        val effMax = if (suggestedMax.isNaN()) {
            DEFAULT_SUGGESTED_STRENGTH_MAX.toDouble().coerceAtLeast(effMin)
        } else {
            suggestedMax.toDouble().coerceIn(effMin, maxD)
        }
        val (lowEnd, highStart) = strengthBand(effMin, effMax)
        val raw = when {
            effMin > minD && lowEnd > 0.0 && c <= lowEnd ->
                shiftedLogDown(c, 0.0, lowEnd, minD, effMin)
            effMax > effMin && highStart > lowEnd && c <= highStart ->
                shiftedLogUp(c, lowEnd, highStart, effMin, effMax)
            effMax < maxD && highStart < 1.0 ->
                shiftedLogUp(c, highStart, 1.0, effMax, maxD)
            else ->
                shiftedLogUp(c, 0.0, 1.0, minD, maxD)
        }
        val snapped = ((raw * 20.0).roundToInt() / 20.0f).coerceIn(STRENGTH_SLIDER_MIN, STRENGTH_SLIDER_MAX)
        return if (snapped == 0f) 0f else snapped
    }

    fun strengthToSlider(
        value: Float,
        suggestedMin: Float = DEFAULT_SUGGESTED_STRENGTH_MIN,
        suggestedMax: Float = DEFAULT_SUGGESTED_STRENGTH_MAX,
    ): Float {
        val minD = STRENGTH_SLIDER_MIN.toDouble()
        val maxD = STRENGTH_SLIDER_MAX.toDouble()
        val v = if (value.isNaN()) 0.0 else value.toDouble().coerceIn(minD, maxD)
        val effMin = if (suggestedMin.isNaN()) {
            DEFAULT_SUGGESTED_STRENGTH_MIN.toDouble()
        } else {
            suggestedMin.toDouble().coerceIn(minD, maxD)
        }
        val effMax = if (suggestedMax.isNaN()) {
            DEFAULT_SUGGESTED_STRENGTH_MAX.toDouble().coerceAtLeast(effMin)
        } else {
            suggestedMax.toDouble().coerceIn(effMin, maxD)
        }
        val (lowEnd, highStart) = strengthBand(effMin, effMax)
        val res = when {
            effMin > minD && lowEnd > 0.0 && v <= effMin ->
                shiftedLogDownInverse(v, 0.0, lowEnd, minD, effMin)
            effMax > effMin && highStart > lowEnd && v <= effMax ->
                shiftedLogUpInverse(v, lowEnd, highStart, effMin, effMax)
            effMax < maxD && highStart < 1.0 ->
                shiftedLogUpInverse(v, highStart, 1.0, effMax, maxD)
            else ->
                shiftedLogUpInverse(v, 0.0, 1.0, minD, maxD)
        }
        return res.toFloat().coerceIn(0f, 1f)
    }

    fun stepsZone(steps: Int, suggestedMin: Int, suggestedMax: Int): SliderZone {
        val effMin = suggestedMin.coerceAtLeast(1)
        val effMax = suggestedMax.coerceAtLeast(effMin)
        return when {
            steps > STEPS_SLIDER_MAX || steps < 1 -> SliderZone.RED
            steps < effMin || steps > effMax -> SliderZone.YELLOW
            else -> SliderZone.NORMAL
        }
    }

    fun cfgZone(cfg: Float, suggestedMin: Float, suggestedMax: Float): SliderZone {
        val effMin = if (suggestedMin.isNaN()) CFG_SLIDER_MIN else suggestedMin.coerceIn(CFG_SLIDER_MIN, CFG_SLIDER_MAX)
        val effMax = if (suggestedMax.isNaN()) CFG_SLIDER_MAX else suggestedMax.coerceIn(effMin, CFG_SLIDER_MAX)
        return when {
            cfg.isNaN() || cfg < CFG_SLIDER_MIN || cfg > CFG_SLIDER_MAX -> SliderZone.RED
            cfg < effMin || cfg > effMax -> SliderZone.YELLOW
            else -> SliderZone.NORMAL
        }
    }

    fun clipSkipZone(clipSkip: Int): SliderZone = when {
        clipSkip < CLIP_SKIP_MIN || clipSkip > CLIP_SKIP_MAX -> SliderZone.RED
        clipSkip > 4 -> SliderZone.YELLOW
        else -> SliderZone.NORMAL
    }

    fun strengthZone(
        value: Float,
        suggestedMin: Float = DEFAULT_SUGGESTED_STRENGTH_MIN,
        suggestedMax: Float = DEFAULT_SUGGESTED_STRENGTH_MAX,
    ): SliderZone {
        val effMin = if (suggestedMin.isNaN()) {
            DEFAULT_SUGGESTED_STRENGTH_MIN
        } else {
            suggestedMin.coerceIn(STRENGTH_SLIDER_MIN, STRENGTH_SLIDER_MAX)
        }
        val effMax = if (suggestedMax.isNaN()) {
            DEFAULT_SUGGESTED_STRENGTH_MAX.coerceAtLeast(effMin)
        } else {
            suggestedMax.coerceIn(effMin, STRENGTH_SLIDER_MAX)
        }
        return when {
            value.isNaN() || value < STRENGTH_SLIDER_MIN || value > STRENGTH_SLIDER_MAX -> SliderZone.RED
            value < effMin || value > effMax -> SliderZone.YELLOW
            else -> SliderZone.NORMAL
        }
    }
}
