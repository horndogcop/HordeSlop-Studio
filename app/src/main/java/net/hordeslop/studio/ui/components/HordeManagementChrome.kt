package net.hordeslop.studio.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.ui.theme.HordeColors

/**
 * Renders a wrapping row of compact `"Label: Yes/No"` boolean flag badges.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusFlagPillRow(
    flags: List<Pair<String, Boolean>>,
    modifier: Modifier = Modifier,
    inactiveContainerColor: Color = HordeColors.CardSurface,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        flags.forEach { (label, active) ->
            Surface(
                color = if (active) HordeColors.TealContainer else inactiveContainerColor,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.border(
                    1.dp,
                    if (active) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                    RoundedCornerShape(6.dp),
                ),
            ) {
                Text(
                    text = "$label: ${if (active) "Yes" else "No"}",
                    fontSize = 11.sp,
                    color = if (active) HordeColors.TealSoft else HordeColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/**
 * Standard header row for AI Horde management modals with a tinted icon, title, and trailing actions.
 */
@Composable
fun ManagementModalHeaderRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = HordeColors.TealSoft)
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

/**
 * Indeterminate progress strip displayed beneath management modal headers while loading or saving.
 */
@Composable
fun ManagementLoadingBar(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (visible) {
        LinearProgressIndicator(
            modifier = modifier.fillMaxWidth(),
            color = HordeColors.TealPrimary,
            trackColor = HordeColors.SubCardSurface,
        )
    }
}
