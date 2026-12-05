package net.hordeslop.studio.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.ui.theme.HordeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HordeTooltipBox(
    tooltip: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                if (tooltip.isNotBlank()) {
                    PlainTooltip(
                        containerColor = HordeColors.ElevatedButton,
                        contentColor = HordeColors.TextPrimary,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = tooltip,
                            fontSize = 12.sp,
                        )
                    }
                }
            },
            state = rememberTooltipState(),
            enableUserInput = enabled && tooltip.isNotBlank(),
            content = content,
        )
    }
}

@Composable
fun HordeButton(
    tooltip: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wrapperModifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    HordeTooltipBox(
        tooltip = tooltip,
        modifier = wrapperModifier,
    ) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            contentPadding = contentPadding,
            content = content,
        )
    }
}

@Composable
fun HordeOutlinedButton(
    tooltip: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wrapperModifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    HordeTooltipBox(
        tooltip = tooltip,
        modifier = wrapperModifier,
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            contentPadding = contentPadding,
            content = content,
        )
    }
}

@Composable
fun HordeTextButton(
    tooltip: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wrapperModifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    HordeTooltipBox(
        tooltip = tooltip,
        modifier = wrapperModifier,
    ) {
        TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding,
            content = content,
        )
    }
}

@Composable
fun HordeIconButton(
    tooltip: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wrapperModifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    HordeTooltipBox(
        tooltip = tooltip,
        modifier = wrapperModifier,
    ) {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
    }
}
