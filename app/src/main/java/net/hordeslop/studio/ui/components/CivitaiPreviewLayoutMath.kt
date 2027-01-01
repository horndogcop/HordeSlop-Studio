package net.hordeslop.studio.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue

/** Only the Civitai detail viewer uses this sizing; dedicated image details are unaffected. */
internal fun civitaiPreviewViewportHeight(maxPagerHeight: Dp, screenWidthDp: Int): Dp =
    if (screenWidthDp >= 600) {
        (maxPagerHeight * 0.90f).coerceIn(320.dp, 480.dp)
    } else {
        (maxPagerHeight * 0.45f).coerceIn(120.dp, 240.dp)
    }

/** Page swipes are disabled above 100%, so a transformed surface can only pan inside its viewport. */
internal fun boundedPreviewPan(offset: Offset, scale: Float, viewportSize: IntSize): Offset {
    if (scale <= 1f || viewportSize.width <= 0 || viewportSize.height <= 0) return Offset.Zero
    val boundedScale = scale.coerceIn(1f, 5f)
    val maxX = viewportSize.width * (boundedScale - 1f) / 2f
    val maxY = viewportSize.height * (boundedScale - 1f) / 2f
    return Offset(
        x = if (maxX > 0f) offset.x.coerceIn(-maxX.absoluteValue, maxX.absoluteValue) else 0f,
        y = if (maxY > 0f) offset.y.coerceIn(-maxY.absoluteValue, maxY.absoluteValue) else 0f,
    )
}

/** Bound zoom against the actual fitted TextureView rather than its outer letterboxed container. */
internal fun boundedMediaZoomOffset(
    desired: Offset,
    scale: Float,
    mediaSize: IntSize,
    viewportSize: IntSize,
): Offset {
    if (scale <= 1f) return Offset.Zero
    fun limitFor(surfaceSize: Int, viewportSize: Int): Float = when {
        surfaceSize <= 0 -> 0f
        viewportSize <= 0 -> surfaceSize * (scale - 1f) / 2f
        else -> ((surfaceSize * scale - viewportSize).coerceAtLeast(0)) / 2f
    }
    return Offset(
        x = desired.x.coerceIn(-limitFor(mediaSize.width, viewportSize.width), limitFor(mediaSize.width, viewportSize.width)),
        y = desired.y.coerceIn(-limitFor(mediaSize.height, viewportSize.height), limitFor(mediaSize.height, viewportSize.height)),
    )
}
