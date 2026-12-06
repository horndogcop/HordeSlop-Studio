package net.hordeslop.studio.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    maxWidth: Dp = 580.dp,
    maxHeightFraction: Float = 0.90f,
    minVerticalMargin: Dp = 32.dp,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxDialogHeight = minOf(
        screenHeight * maxHeightFraction,
        (screenHeight - minVerticalMargin * 2).coerceAtLeast(180.dp),
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnClickOutside,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = HordeColors.CardSurface,
            modifier = modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = maxWidth)
                .heightIn(max = maxDialogHeight)
                .wrapContentHeight()
                .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .wrapContentHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                header()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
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
) {
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, fontSize = 11.sp, color = HordeColors.TextMuted)
            Text(value, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = valueColor)
        }
    }
}
