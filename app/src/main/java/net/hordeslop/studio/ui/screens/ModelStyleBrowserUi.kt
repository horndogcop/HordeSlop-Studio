package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import net.hordeslop.studio.domain.BrowserPresentation
import net.hordeslop.studio.domain.ModelOverrideCompatibility
import net.hordeslop.studio.domain.ModelStyleBrowserEngine
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
internal fun PickerPresentationDropdown(
    selectedPresentation: BrowserPresentation,
    triggerTestTag: String,
    modifier: Modifier = Modifier,
    onSelectPresentation: (BrowserPresentation) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val latestOnSelect by rememberUpdatedState(onSelectPresentation)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        HordeTooltipBox(tooltip = "Switch card view mode") {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = 1.dp,
                        color = if (selectedPresentation == BrowserPresentation.LARGE) {
                            HordeColors.TealPrimary
                        } else {
                            HordeColors.BorderSubtle
                        },
                        shape = RoundedCornerShape(8.dp),
                    )
                    .background(HordeColors.CardSurface)
                    .clickable(
                        role = Role.DropdownList,
                        onClickLabel = "Switch view mode",
                        onClick = { menuOpen = true },
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag(triggerTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "View",
                    fontSize = 12.sp,
                    color = if (selectedPresentation == BrowserPresentation.LARGE) {
                        HordeColors.TealSoft
                    } else {
                        HordeColors.TextPrimary
                    },
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                    tint = HordeColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            BrowserPresentation.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (option == selectedPresentation) "✓ ${option.label}" else option.label,
                            fontSize = 13.sp,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        latestOnSelect(option)
                    },
                    modifier = Modifier.testTag("${triggerTestTag}_item_${option.storageKey}"),
                )
            }
        }
    }
}

@Composable
internal fun PickerColumnsDropdown(
    selectedColumns: Int,
    maxColumns: Int,
    triggerTestTag: String,
    modifier: Modifier = Modifier,
    onSelectColumns: (Int) -> Unit,
) {
    if (maxColumns <= 1) return
    var menuOpen by remember { mutableStateOf(false) }
    val latestOnSelect by rememberUpdatedState(onSelectColumns)
    val effectiveSelected = selectedColumns.coerceIn(ModelStyleBrowserEngine.MIN_COLUMNS, maxColumns)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        HordeTooltipBox(tooltip = "Choose number of columns") {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = 1.dp,
                        color = if (effectiveSelected > 1) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .background(HordeColors.CardSurface)
                    .clickable(
                        role = Role.DropdownList,
                        onClickLabel = "Choose number of columns",
                        onClick = { menuOpen = true },
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag(triggerTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Cols: $effectiveSelected",
                    fontSize = 12.sp,
                    color = if (effectiveSelected > 1) HordeColors.TealSoft else HordeColors.TextPrimary,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                    tint = HordeColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            (ModelStyleBrowserEngine.MIN_COLUMNS..maxColumns).forEach { count ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (count == effectiveSelected) "✓ $count col${if (count == 1) "" else "s"}" else "$count col${if (count == 1) "" else "s"}",
                            fontSize = 13.sp,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        latestOnSelect(count)
                    },
                    modifier = Modifier.testTag("${triggerTestTag}_item_$count"),
                )
            }
        }
    }
}

@Composable
internal fun ModelOverrideBlockedBanner(
    compatibility: ModelOverrideCompatibility,
    modifier: Modifier = Modifier,
) {
    if (compatibility.isAllowed) return
    Surface(
        color = HordeColors.CardSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.AmberText.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .testTag("model_picker_override_blocked_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = HordeColors.AmberText,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = when (compatibility) {
                    ModelOverrideCompatibility.LOCKED_BY_API_STYLE ->
                        "The active API style locks its model. Override is disabled to preserve the preset model."
                    ModelOverrideCompatibility.UNSUPPORTED_API_STYLE ->
                        "The active API style does not establish model override compatibility. Keeping the preset model."
                    ModelOverrideCompatibility.ALLOWED -> ""
                },
                fontSize = 12.sp,
                color = HordeColors.AmberText,
            )
        }
    }
}

@Composable
internal fun BrowserLargeCard(
    selected: Boolean,
    cornerRadius: Dp = 12.dp,
    previewUrl: String?,
    previewContentDescription: String,
    showEmptyPreviewPlaceholder: Boolean,
    emptyPlaceholderText: String,
    cardTestTag: String,
    previewTestTag: String,
    onClickLabel: String,
    onClick: () -> Unit,
    onClickPreview: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle
    Surface(
        color = HordeColors.SubCardSurface,
        shape = shape,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, shape)
            .clip(shape)
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .testTag(cardTestTag),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (previewUrl != null) {
                var previewLoadFailed by remember(previewUrl) { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(HordeColors.CardSurface)
                        .clickable(
                            role = Role.Image,
                            onClickLabel = "Expand preview for $previewContentDescription",
                            onClick = onClickPreview,
                        )
                        .testTag(previewTestTag),
                ) {
                    if (!previewLoadFailed) {
                        AsyncImage(
                            model = previewUrl,
                            contentDescription = "$previewContentDescription preview",
                            contentScale = ContentScale.Crop,
                            onSuccess = { previewLoadFailed = false },
                            onError = { previewLoadFailed = true },
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.38f),
                                        ),
                                    ),
                                ),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = HordeColors.TextMuted,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Preview unavailable",
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.58f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Expand",
                            fontSize = 10.sp,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            } else if (showEmptyPreviewPlaceholder) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .background(HordeColors.CardSurface.copy(alpha = 0.72f))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = HordeColors.TextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = emptyPlaceholderText,
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
internal fun BrowserCardActionButton(
    label: String,
    tooltip: String,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hasOutline: Boolean = false,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val textColor = when {
        !enabled -> HordeColors.TextMuted.copy(alpha = 0.6f)
        highlight -> HordeColors.TealSoft
        hasOutline -> Color.White
        else -> HordeColors.TextPrimary
    }
    val containerColor = when {
        !enabled -> HordeColors.CardSurface.copy(alpha = 0.5f)
        hasOutline -> Color.Black.copy(alpha = 0.52f)
        highlight -> HordeColors.TealContainer
        else -> HordeColors.CardSurface
    }
    val borderColor = when {
        !enabled -> HordeColors.BorderSubtle.copy(alpha = 0.5f)
        highlight -> HordeColors.TealPrimary.copy(alpha = 0.7f)
        else -> HordeColors.BorderSubtle
    }
    HordeTooltipBox(tooltip = tooltip) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(containerColor)
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = onClick,
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag(testTag),
        ) {
            OutlinedText(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                outlineColor = Color.Black,
                hasOutline = hasOutline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
