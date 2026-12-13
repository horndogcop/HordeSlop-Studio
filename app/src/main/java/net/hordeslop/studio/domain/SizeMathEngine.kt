package net.hordeslop.studio.domain

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class AspectRatioPreset(val label: String, val wRatio: Int, val hRatio: Int)
data class MegapixelPreset(val label: String, val megapixels: Double)

object SizeMathEngine {
    const val MIN_DIMENSION = 64
    const val MAX_STEP_DIMENSION = 3072
    const val DIMENSION_STEP = 64

    val ASPECT_RATIO_PRESETS = listOf(
        AspectRatioPreset("1:1", 1, 1),
        AspectRatioPreset("3:4", 3, 4),
        AspectRatioPreset("2:3", 2, 3),
        AspectRatioPreset("16:9", 16, 9),
        AspectRatioPreset("21:9", 21, 9),
        AspectRatioPreset("2:1", 2, 1),
    )

    val MP_PRESETS = listOf(
        MegapixelPreset("0.25 MP", 0.25),
        MegapixelPreset("0.6 MP", 0.589824),
        MegapixelPreset("1 MP", 1.0),
        MegapixelPreset("1.5 MP", 1.5),
        MegapixelPreset("2 MP", 2.0),
        MegapixelPreset("2.5 MP", 2.5),
        MegapixelPreset("4 MP", 4.0),
    )

    fun snapTo64(value: Double): Int =
        (((value / 64.0).roundToInt()) * 64).coerceIn(64, 4096)

    fun snapTo64(value: Int): Int = snapTo64(value.toDouble())

    fun computeNearestSizeForRatioAndMp(
        wRatio: Int,
        hRatio: Int,
        megapixels: Double,
    ): Pair<Int, Int> {
        val safeW = wRatio.coerceAtLeast(1)
        val safeH = hRatio.coerceAtLeast(1)
        val targetPixels = megapixels * 1_000_000.0
        val idealWidth = sqrt((targetPixels * safeW) / safeH)
        val idealHeight = idealWidth * (safeH.toDouble() / safeW.toDouble())
        return snapTo64(idealWidth) to snapTo64(idealHeight)
    }

    fun computeHeightForLockedWidthAndRatio(lockedW: Int, wRatio: Int, hRatio: Int): Int =
        computeOtherDimensionForLockedRatio(lockedW, lockedRatioPart = wRatio, otherRatioPart = hRatio)

    fun computeWidthForLockedHeightAndRatio(lockedH: Int, wRatio: Int, hRatio: Int): Int =
        computeOtherDimensionForLockedRatio(lockedH, lockedRatioPart = hRatio, otherRatioPart = wRatio)

    fun computeHeightForLockedWidthAndMp(lockedW: Int, megapixels: Double): Int =
        computeOtherDimensionForLockedMp(lockedW, megapixels)

    fun computeWidthForLockedHeightAndMp(lockedH: Int, megapixels: Double): Int =
        computeOtherDimensionForLockedMp(lockedH, megapixels)

    private fun computeOtherDimensionForLockedRatio(
        lockedDim: Int,
        lockedRatioPart: Int,
        otherRatioPart: Int,
    ): Int {
        val safeLockedPart = lockedRatioPart.coerceAtLeast(1).toDouble()
        val safeOtherPart = otherRatioPart.coerceAtLeast(1).toDouble()
        val idealOther = snapTo64(lockedDim).toDouble() * (safeOtherPart / safeLockedPart)
        return snapTo64(idealOther)
    }

    private fun computeOtherDimensionForLockedMp(
        lockedDim: Int,
        megapixels: Double,
    ): Int {
        val safeLocked = snapTo64(lockedDim).coerceAtLeast(64).toDouble()
        val targetPixels = megapixels * 1_000_000.0
        val idealOther = targetPixels / safeLocked
        return snapTo64(idealOther)
    }

    fun reduceAspectRatio(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 1 to 1
        fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
        val d = gcd(width, height)
        return (width / d) to (height / d)
    }

    fun formatAspectRatioLabel(width: Int, height: Int): String {
        val (rw, rh) = reduceAspectRatio(width, height)
        return "$rw:$rh"
    }

    fun stepDimension(
        current: Int,
        deltaSteps: Int,
        minDim: Int = MIN_DIMENSION,
        maxDim: Int = MAX_STEP_DIMENSION,
    ): Int {
        val base = (((current.toDouble() / DIMENSION_STEP).roundToInt()) * DIMENSION_STEP)
            .coerceIn(minDim, maxDim)
        return (base + deltaSteps * DIMENSION_STEP).coerceIn(minDim, maxDim)
    }

    fun computeHeightForAspectRatio(
        newWidth: Int,
        targetWRatio: Int,
        targetHRatio: Int,
        minDim: Int = MIN_DIMENSION,
        maxDim: Int = MAX_STEP_DIMENSION,
    ): Int = computeNearestValidDimensionForAspectRatio(
        changedDimension = newWidth,
        changedRatioPart = targetWRatio,
        otherRatioPart = targetHRatio,
        minDim = minDim,
        maxDim = maxDim,
    )

    fun computeWidthForAspectRatio(
        newHeight: Int,
        targetWRatio: Int,
        targetHRatio: Int,
        minDim: Int = MIN_DIMENSION,
        maxDim: Int = MAX_STEP_DIMENSION,
    ): Int = computeNearestValidDimensionForAspectRatio(
        changedDimension = newHeight,
        changedRatioPart = targetHRatio,
        otherRatioPart = targetWRatio,
        minDim = minDim,
        maxDim = maxDim,
    )

    private fun computeNearestValidDimensionForAspectRatio(
        changedDimension: Int,
        changedRatioPart: Int,
        otherRatioPart: Int,
        minDim: Int = MIN_DIMENSION,
        maxDim: Int = MAX_STEP_DIMENSION,
    ): Int {
        val safeChanged = changedDimension.coerceIn(minDim, maxDim).toDouble()
        val safeChangedPart = changedRatioPart.coerceAtLeast(1).toDouble()
        val safeOtherPart = otherRatioPart.coerceAtLeast(1).toDouble()
        val targetRatio = safeChangedPart / safeOtherPart
        val idealOther = safeChanged * (safeOtherPart / safeChangedPart)

        val firstMultiple = ((minDim + DIMENSION_STEP - 1) / DIMENSION_STEP) * DIMENSION_STEP
        var bestCandidate = firstMultiple.coerceIn(minDim, maxDim)
        var bestLogError = Double.POSITIVE_INFINITY
        var bestPixelDiff = Double.POSITIVE_INFINITY

        var candidate = firstMultiple
        while (candidate <= maxDim) {
            val candidateRatio = safeChanged / candidate.toDouble()
            val logError = kotlin.math.abs(kotlin.math.ln(candidateRatio / targetRatio))
            val pixelDiff = kotlin.math.abs(candidate.toDouble() - idealOther)
            if (logError < bestLogError - 1e-12 ||
                (kotlin.math.abs(logError - bestLogError) <= 1e-12 && pixelDiff < bestPixelDiff)
            ) {
                bestLogError = logError
                bestPixelDiff = pixelDiff
                bestCandidate = candidate
            }
            candidate += DIMENSION_STEP
        }
        return bestCandidate
    }

    fun computeSizeForLockedAspectRatioAndMp(
        targetWRatio: Int,
        targetHRatio: Int,
        megapixels: Double,
        minDim: Int = MIN_DIMENSION,
        maxDim: Int = MAX_STEP_DIMENSION,
    ): Pair<Int, Int> {
        val safeWR = targetWRatio.coerceAtLeast(1).toDouble()
        val safeHR = targetHRatio.coerceAtLeast(1).toDouble()
        val targetRatio = safeWR / safeHR
        val targetPixels = (megapixels * 1_000_000.0).coerceAtLeast(1.0)

        val firstMultiple = ((minDim + DIMENSION_STEP - 1) / DIMENSION_STEP) * DIMENSION_STEP
        var bestW = firstMultiple.coerceIn(minDim, maxDim)
        var bestH = bestW
        var bestScore = Double.POSITIVE_INFINITY
        var bestPxDiff = Double.POSITIVE_INFINITY

        var w = firstMultiple
        while (w <= maxDim) {
            val idealH = w.toDouble() * (safeHR / safeWR)
            val baseH = ((idealH / DIMENSION_STEP).roundToInt() * DIMENSION_STEP).coerceIn(minDim, maxDim)
            val candidateHs = intArrayOf(
                (baseH - DIMENSION_STEP).coerceIn(minDim, maxDim),
                baseH,
                (baseH + DIMENSION_STEP).coerceIn(minDim, maxDim),
            )
            for (h in candidateHs) {
                val candidateRatio = w.toDouble() / h.toDouble()
                val ratioErr = kotlin.math.abs(kotlin.math.ln(candidateRatio / targetRatio))
                val px = w.toDouble() * h.toDouble()
                val pxErr = kotlin.math.abs(kotlin.math.ln(px / targetPixels))
                val score = 8.0 * ratioErr + pxErr
                val pxDiff = kotlin.math.abs(px - targetPixels)
                if (score < bestScore - 1e-12 ||
                    (kotlin.math.abs(score - bestScore) <= 1e-12 && pxDiff < bestPxDiff)
                ) {
                    bestScore = score
                    bestPxDiff = pxDiff
                    bestW = w
                    bestH = h
                }
            }
            w += DIMENSION_STEP
        }
        return bestW to bestH
    }

    fun formatMegapixels(width: Int, height: Int): String {
        val mp = (width.toLong() * height.toLong()) / 1_000_000.0
        return String.format(Locale.US, "%.2f MP", mp)
    }
}
