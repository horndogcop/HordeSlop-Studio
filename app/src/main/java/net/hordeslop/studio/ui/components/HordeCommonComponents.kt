package net.hordeslop.studio.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import net.hordeslop.studio.ui.theme.HordeColors

data class ModalDialogMetrics(
    val availableWidth: Dp,
    val availableHeight: Dp,
    val supportsTwoColumns: Boolean,
    val twoColumnsActive: Boolean,
)

/**
 * Dynamic-height modal wrapper: shrinks tightly to content height and only scrolls
 * inside [content] if the screen cannot fit everything.
 */
@Composable
fun HordeModalDialog(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    maxWidth: Dp = 640.dp,
    widthFraction: Float = 0.94f,
    maxHeightFraction: Float = 0.90f,
    minVerticalMargin: Dp = 32.dp,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    HordeAdaptiveModalDialog(
        onDismiss = onDismiss,
        header = { _ -> header() },
        footer = footer,
        modifier = modifier,
        minWidth = minWidth,
        maxWidth = maxWidth,
        widthFraction = widthFraction,
        maxHeightFraction = maxHeightFraction,
        minVerticalMargin = minVerticalMargin,
        dismissOnClickOutside = dismissOnClickOutside,
        content = { _ -> content() },
    )
}

@Composable
fun HordeAdaptiveModalDialog(
    onDismiss: () -> Unit,
    header: @Composable (ModalDialogMetrics) -> Unit,
    footer: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    maxWidth: Dp = 640.dp,
    widthFraction: Float = 0.94f,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 16.dp,
    maxHeightFraction: Float = 0.90f,
    minVerticalMargin: Dp = 32.dp,
    twoColumnsRequested: Boolean = false,
    twoColumnMinWidth: Dp = 520.dp,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.(ModalDialogMetrics) -> Unit,
) {
    val config = LocalConfiguration.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnClickOutside,
        ),
    ) {
        BoxWithConstraints {
            val availableWidth = if (this.maxWidth != Dp.Infinity) this.maxWidth else config.screenWidthDp.dp
            val availableHeight = if (this.maxHeight != Dp.Infinity) this.maxHeight else config.screenHeightDp.dp
            val supportsTwoColumns = availableWidth >= twoColumnMinWidth
            val twoColumnsActive = twoColumnsRequested && supportsTwoColumns
            val isTablet = availableWidth >= 600.dp

            val effectiveWidthFraction = if (twoColumnsActive) 0.98f else widthFraction
            val effectiveMaxWidth = minOf(
                if (twoColumnsActive) maxOf(maxWidth, 980.dp) else maxWidth,
                availableWidth,
            )
            val maxSafeMinWidth = (availableWidth * 0.94f).coerceAtLeast(minOf(availableWidth, 180.dp))
            val effectiveMinWidth = minOf(minWidth.coerceAtLeast(0.dp), effectiveMaxWidth, maxSafeMinWidth)
            val targetDialogWidth = (availableWidth * effectiveWidthFraction)
                .coerceIn(effectiveMinWidth, effectiveMaxWidth)
            val effectiveHorizontalPadding = if (twoColumnsActive) 8.dp else horizontalPadding
            val effectiveVerticalMargin = if (isTablet) maxOf(minVerticalMargin, 56.dp) else minVerticalMargin
            val effectiveMaxHeightFraction = if (isTablet) minOf(maxHeightFraction, 0.80f) else maxHeightFraction

            val maxDialogHeight = minOf(
                availableHeight * effectiveMaxHeightFraction,
                (availableHeight - effectiveVerticalMargin * 2).coerceAtLeast(180.dp),
            )
            val metrics = ModalDialogMetrics(
                availableWidth = availableWidth,
                availableHeight = availableHeight,
                supportsTwoColumns = supportsTwoColumns,
                twoColumnsActive = twoColumnsActive,
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = HordeColors.CardSurface,
                modifier = modifier
                    .width(targetDialogWidth)
                    .heightIn(max = maxDialogHeight)
                    .wrapContentHeight()
                    .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = effectiveHorizontalPadding, vertical = verticalPadding)
                        .wrapContentHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    header(metrics)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = { content(metrics) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = HordeColors.TextPrimary,
    monospace: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextMuted)
        Text(
            text = value,
            fontSize = 12.sp,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = valueColor,
        )
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = HordeColors.TextPrimary,
    onClick: (() -> Unit)? = null,
    tooltip: String? = null,
    surfaceModifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(10.dp)
    val tileSurface: @Composable (Modifier) -> Unit = { outerModifier ->
        Surface(
            color = HordeColors.SubCardSurface,
            shape = tileShape,
            modifier = outerModifier
                .clip(tileShape)
                .border(1.dp, HordeColors.BorderSubtle, tileShape)
                .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
                .then(surfaceModifier),
        ) {
            Row(
                modifier = Modifier
                    .let { if (onClick != null) it.fillMaxWidth() else it }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(label, fontSize = 11.sp, color = HordeColors.TextMuted)
                    Text(value, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = valueColor)
                }
                if (onClick != null) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = label,
                        tint = HordeColors.TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
    if (onClick != null && !tooltip.isNullOrBlank()) {
        HordeTooltipBox(tooltip = tooltip, modifier = modifier) {
            tileSurface(Modifier.fillMaxWidth())
        }
    } else {
        tileSurface(modifier)
    }
}
