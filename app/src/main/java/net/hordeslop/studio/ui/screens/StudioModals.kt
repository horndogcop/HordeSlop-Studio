package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import net.hordeslop.studio.domain.DimensionLockPolicy
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import net.hordeslop.studio.ui.components.ConfigureEdgeToEdgeDialogWindow
import net.hordeslop.studio.ui.components.HordeAdaptiveModalDialog
import net.hordeslop.studio.ui.components.rememberActivitySystemBarInsets
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.shouldUseFullScreenModal
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import net.hordeslop.studio.domain.NumberFormatters
import kotlin.math.roundToInt
import net.hordeslop.studio.domain.AspectRatioPreset
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiImageMetadata
import net.hordeslop.studio.domain.CivitaiMetadataFetchResult
import net.hordeslop.studio.domain.CivitaiModelHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.MegapixelPreset
import net.hordeslop.studio.domain.ModelBaselines
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.PromptHistoryGrouper
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.domain.PromptTarget
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.SizeMathEngine
import net.hordeslop.studio.domain.SliderMath
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.ui.components.AiHordeWebViewPane
import net.hordeslop.studio.ui.components.DetailRow
import net.hordeslop.studio.ui.components.ModalDialogMetrics
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
private fun PromptHistoryRecordCard(
    rec: PromptRecord,
    isFavoriteDisplay: Boolean,
    exactDuplicateCount: Int = 1,
    variantCount: Int = 0,
    variantsExpanded: Boolean = false,
    onToggleVariants: (() -> Unit)? = null,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayPrompt = PromptHistoryGrouper.effectivePrompt(rec)
    val displayNegative = PromptHistoryGrouper.effectiveNegative(rec).trim()
    val cardShape = RoundedCornerShape(10.dp)
    Surface(
        color = HordeColors.SubCardSurface,
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .border(1.dp, HordeColors.BorderSubtle, cardShape)
            .testTag("history_record_${rec.id}")
            .clickable(onClick = onSelect),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = if (variantCount > 0) 4.dp else 8.dp, end = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!rec.title.isNullOrBlank()) {
                        Text(
                            text = "Style: ${rec.title}",
                            fontSize = 10.sp,
                            color = HordeColors.TealSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = displayPrompt,
                        fontSize = 12.sp,
                        color = HordeColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (displayNegative.isNotBlank()) {
                        Text(
                            text = "Neg: $displayNegative",
                            fontSize = 11.sp,
                            color = HordeColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val countSuffix = if (exactDuplicateCount > 1) " · ×$exactDuplicateCount" else ""
                    Text(
                        text = "${rec.model} · ${rec.steps} steps$countSuffix",
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                    )
                }
                HordeIconButton(
                    tooltip = if (isFavoriteDisplay) "Remove from favorites" else "Add to favorites",
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("history_favorite_toggle_${rec.id}"),
                ) {
                    Icon(
                        if (isFavoriteDisplay) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavoriteDisplay) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavoriteDisplay) HordeColors.AmberZone else HordeColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (variantCount > 0 && onToggleVariants != null) {
                val label = if (variantCount == 1) "1 variant" else "$variantCount variants"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onToggleVariants)
                        .padding(horizontal = 10.dp)
                        .testTag("history_variants_toggle_${rec.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        if (variantsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = HordeColors.TealSoft,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (variantsExpanded) "Hide $label" else "Show $label",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = HordeColors.TealSoft,
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryFavoritesDialog(
    mode: String,
    records: List<PromptRecord>,
    onSelect: (PromptRecord) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val expandedGroups = remember(mode, query) { mutableStateMapOf<String, Boolean>() }
    val grouped = remember(mode, records, query) {
        PromptHistoryGrouper.groupRecords(
            records = records,
            favoritesOnly = mode == "favorites",
            query = query,
        )
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        modifier = Modifier.testTag("history_favorites_dialog"),
        header = {
            Text(
                text = if (mode == "favorites") "Favorite Prompts" else "Prompt History",
                color = HordeColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        footer = {
            HordeTextButton(tooltip = "Close", onClick = onDismiss) { Text("Close") }
        },
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search prompts...") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_favorites_search_input"),
        )
        if (grouped.isEmpty()) {
            Text(
                text = if (mode == "favorites") "No favorite prompts yet." else "No prompt history yet.",
                fontSize = 12.sp,
                color = HordeColors.TextMuted,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(grouped, key = { it.id }) { group ->
                    val rec = group.representative
                    val isExpanded = expandedGroups[group.id] ?: group.autoExpandVariants
                    val primaryFav = group.exactDuplicates.any { it.isFavorite }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PromptHistoryRecordCard(
                            rec = rec,
                            isFavoriteDisplay = primaryFav,
                            exactDuplicateCount = group.exactDuplicates.size,
                            variantCount = group.variants.size,
                            variantsExpanded = isExpanded,
                            onToggleVariants = if (group.variants.isNotEmpty()) {
                                { expandedGroups[group.id] = !isExpanded }
                            } else {
                                null
                            },
                            onSelect = { onSelect(rec) },
                            onToggleFavorite = {
                                if (primaryFav) {
                                    group.exactDuplicates
                                        .filter { it.isFavorite }
                                        .forEach { dup -> onToggleFavorite(dup.id, true) }
                                } else {
                                    onToggleFavorite(rec.id, false)
                                }
                            },
                        )
                        if (isExpanded && group.variants.isNotEmpty()) {
                            group.variants.forEach { variant ->
                                PromptHistoryRecordCard(
                                    rec = variant,
                                    isFavoriteDisplay = variant.isFavorite,
                                    onSelect = { onSelect(variant) },
                                    onToggleFavorite = { onToggleFavorite(variant.id, variant.isFavorite) },
                                    modifier = Modifier.padding(start = 16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = HordeColors.TextPrimary,
    outlineColor: Color = Color.Black,
    strokeWidth: Float = 3f,
    hasOutline: Boolean = true,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    if (!hasOutline) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
        )
    } else {
        Box(modifier = modifier) {
            Text(
                text = text,
                color = outlineColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                maxLines = maxLines,
                overflow = overflow,
                style = LocalTextStyle.current.copy(
                    drawStyle = Stroke(
                        width = strokeWidth,
                        join = StrokeJoin.Round,
                    ),
                ),
            )
            Text(
                text = text,
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                maxLines = maxLines,
                overflow = overflow,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResponsiveSearchAndFilters(
    modifier: Modifier = Modifier,
    searchField: @Composable () -> Unit,
    filterControls: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 580.dp
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    searchField()
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    filterControls()
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    filterControls()
                }
                searchField()
            }
        }
    }
}

@Composable
fun EnlargedPreviewDialog(
    title: String,
    previewUrl: String,
    onDismiss: () -> Unit,
) {
    HordeModalDialog(
        modifier = Modifier.testTag("enlarged_preview_dialog"),
        onDismiss = onDismiss,
        maxWidth = 720.dp,
        header = {
            Text(
                text = title,
                color = HordeColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        footer = {
            HordeTextButton(
                tooltip = "Close enlarged preview",
                onClick = onDismiss,
                modifier = Modifier.testTag("enlarged_preview_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = previewUrl,
                contentDescription = "$title enlarged preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .testTag("enlarged_preview_image"),
            )
        }
    }
}

@Composable
fun FullscreenPromptDialog(
    prompt: String,
    onChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialPrompt = remember { prompt }
    var draftPrompt by remember { mutableStateOf(prompt) }
    val hasUnsavedChanges = draftPrompt != initialPrompt

    HordeModalDialog(
        onDismiss = onDismiss,
        hasUnsavedChanges = hasUnsavedChanges,
        unsavedChangesTitle = "Discard prompt changes?",
        unsavedChangesMessage = "You have unsaved prompt edits. Keep editing or discard them?",
        header = {
            Text(
                text = "Edit Prompt",
                color = HordeColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("fullscreen_prompt_dialog_title"),
            )
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HordeTextButton(
                    tooltip = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.testTag("fullscreen_prompt_cancel_button"),
                ) {
                    Text("Cancel")
                }
                HordeOutlinedButton(
                    tooltip = "Revert prompt to original",
                    onClick = { draftPrompt = initialPrompt },
                    enabled = hasUnsavedChanges,
                    modifier = Modifier.testTag("fullscreen_prompt_revert_button"),
                ) {
                    Text("Revert")
                }
                HordeButton(
                    tooltip = "Apply prompt",
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                    onClick = {
                        onChange(draftPrompt)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("fullscreen_prompt_ok_button"),
                ) {
                    Text("OK", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        OutlinedTextField(
            value = draftPrompt,
            onValueChange = { draftPrompt = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp)
                .testTag("fullscreen_prompt_input"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SizePickerDialog(
    width: Int,
    height: Int,
    widthPolicy: DimensionLockPolicy = DimensionLockPolicy.UNSET,
    heightPolicy: DimensionLockPolicy = DimensionLockPolicy.UNSET,
    aspectRatioLocked: Boolean = false,
    onAspectRatioLockedChange: ((Boolean) -> Unit)? = null,
    targetResolutionLocked: Boolean = false,
    onTargetResolutionLockedChange: ((Boolean) -> Unit)? = null,
    lockedAspectRatio: Pair<Int, Int>? = null,
    onLockedAspectRatioChange: ((Pair<Int, Int>?) -> Unit)? = null,
    lockedTargetMp: Double? = null,
    onLockedTargetMpChange: ((Double?) -> Unit)? = null,
    onApply: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialW = SizeMathEngine.snapTo64(width)
    val initialH = SizeMathEngine.snapTo64(height)
    val (initRatioW, initRatioH) = SizeMathEngine.reduceAspectRatio(initialW, initialH)
    val initActualMp = (initialW.toLong() * initialH.toLong()) / 1_000_000.0

    val initialLockedRatio = if (aspectRatioLocked && lockedAspectRatio != null) {
        SizeMathEngine.reduceAspectRatio(lockedAspectRatio.first, lockedAspectRatio.second)
    } else {
        initRatioW to initRatioH
    }
    val initialMatchingAspectPreset = SizeMathEngine.ASPECT_RATIO_PRESETS.firstOrNull {
        it.wRatio == initialLockedRatio.first && it.hRatio == initialLockedRatio.second
    }

    val initialLockedMpValue = if (targetResolutionLocked && lockedTargetMp != null) {
        lockedTargetMp
    } else {
        initActualMp
    }
    val initialMpTolerance = if (targetResolutionLocked && lockedTargetMp != null) 1e-6 else 1e-4
    val initialMatchingMpPreset = SizeMathEngine.MP_PRESETS.firstOrNull {
        kotlin.math.abs(it.megapixels - initialLockedMpValue) < initialMpTolerance
    }

    var draftW by remember { mutableStateOf(width.toString()) }
    var draftH by remember { mutableStateOf(height.toString()) }

    var localAspectRatioLocked by remember { mutableStateOf(aspectRatioLocked) }
    val isAspectRatioLocked = if (onAspectRatioLockedChange != null) aspectRatioLocked else localAspectRatioLocked

    var localTargetResolutionLocked by remember { mutableStateOf(targetResolutionLocked) }
    val isTargetResolutionLocked = if (onTargetResolutionLockedChange != null) targetResolutionLocked else localTargetResolutionLocked

    var selectedAspectPreset by remember { mutableStateOf<AspectRatioPreset?>(initialMatchingAspectPreset) }
    var lockedAspectW by remember { mutableIntStateOf(initialMatchingAspectPreset?.wRatio ?: initialLockedRatio.first) }
    var lockedAspectH by remember { mutableIntStateOf(initialMatchingAspectPreset?.hRatio ?: initialLockedRatio.second) }

    var selectedMpPreset by remember { mutableStateOf<MegapixelPreset?>(initialMatchingMpPreset) }
    var lockedTargetMpState by remember { mutableDoubleStateOf(initialMatchingMpPreset?.megapixels ?: initialLockedMpValue) }

    val parsedW = SizeMathEngine.snapTo64(draftW.toIntOrNull() ?: width)
    val parsedH = SizeMathEngine.snapTo64(draftH.toIntOrNull() ?: height)
    val (currentRatioW, currentRatioH) = SizeMathEngine.reduceAspectRatio(parsedW, parsedH)
    val currentActualMp = (parsedW.toLong() * parsedH.toLong()) / 1_000_000.0

    val isWidthHardLocked = widthPolicy == DimensionLockPolicy.HARD_LOCKED
    val isHeightHardLocked = heightPolicy == DimensionLockPolicy.HARD_LOCKED
    val isWidthSoftLocked = widthPolicy == DimensionLockPolicy.SOFT_LOCKED
    val isHeightSoftLocked = heightPolicy == DimensionLockPolicy.SOFT_LOCKED
    val anyDimensionHardLocked = isWidthHardLocked || isHeightHardLocked
    val effectiveAspectRatioLocked = isAspectRatioLocked && !anyDimensionHardLocked
    val effectiveTargetResolutionLocked = isTargetResolutionLocked && !anyDimensionHardLocked
    val isCustomAspectSelectedAndLocked = effectiveAspectRatioLocked && selectedAspectPreset == null
    val isCustomMpSelectedAndLocked = effectiveTargetResolutionLocked && selectedMpPreset == null

    val widthAlpha = when (widthPolicy) {
        DimensionLockPolicy.HARD_LOCKED -> 0.75f
        DimensionLockPolicy.SOFT_LOCKED -> 0.85f
        DimensionLockPolicy.UNSET -> 1.0f
    }
    val heightAlpha = when (heightPolicy) {
        DimensionLockPolicy.HARD_LOCKED -> 0.75f
        DimensionLockPolicy.SOFT_LOCKED -> 0.85f
        DimensionLockPolicy.UNSET -> 1.0f
    }

    val widthStateDesc = when (widthPolicy) {
        DimensionLockPolicy.HARD_LOCKED -> "Locked by style policy at $parsedW"
        DimensionLockPolicy.SOFT_LOCKED -> "Style default $parsedW, editable"
        DimensionLockPolicy.UNSET -> "Width $parsedW"
    }
    val heightStateDesc = when (heightPolicy) {
        DimensionLockPolicy.HARD_LOCKED -> "Locked by style policy at $parsedH"
        DimensionLockPolicy.SOFT_LOCKED -> "Style default $parsedH, editable"
        DimensionLockPolicy.UNSET -> "Height $parsedH"
    }

    val swapEnabled = !isWidthHardLocked && !isHeightHardLocked

    val toggleAspectRatioLock: (Boolean) -> Unit = { checked ->
        if (!anyDimensionHardLocked) {
            if (checked) {
                val targetW = selectedAspectPreset?.wRatio ?: currentRatioW
                val targetH = selectedAspectPreset?.hRatio ?: currentRatioH
                lockedAspectW = targetW
                lockedAspectH = targetH
                onLockedAspectRatioChange?.invoke(targetW to targetH)
            } else {
                onLockedAspectRatioChange?.invoke(null)
            }
            localAspectRatioLocked = checked
            onAspectRatioLockedChange?.invoke(checked)
        }
    }

    val toggleTargetResolutionLock: (Boolean) -> Unit = { checked ->
        if (!anyDimensionHardLocked) {
            if (checked) {
                val targetMpValue = selectedMpPreset?.megapixels ?: currentActualMp
                lockedTargetMpState = targetMpValue
                onLockedTargetMpChange?.invoke(targetMpValue)
            } else {
                onLockedTargetMpChange?.invoke(null)
            }
            localTargetResolutionLocked = checked
            onTargetResolutionLockedChange?.invoke(checked)
        }
    }

    fun syncUnlockedPresetsForDimensions(w: Int, h: Int) {
        if (!effectiveAspectRatioLocked) {
            val (rw, rh) = SizeMathEngine.reduceAspectRatio(w, h)
            selectedAspectPreset = SizeMathEngine.ASPECT_RATIO_PRESETS.firstOrNull {
                it.wRatio == rw && it.hRatio == rh
            }
        }
        if (!effectiveTargetResolutionLocked) {
            val actualMp = (w.toLong() * h.toLong()) / 1_000_000.0
            selectedMpPreset = SizeMathEngine.MP_PRESETS.firstOrNull {
                kotlin.math.abs(it.megapixels - actualMp) < 1e-4
            }
        }
    }

    fun syncPartnerForWidth(snappedW: Int): Int {
        val nextH = if (effectiveAspectRatioLocked) {
            SizeMathEngine.computeHeightForAspectRatio(
                newWidth = snappedW,
                targetWRatio = lockedAspectW,
                targetHRatio = lockedAspectH,
            )
        } else if (effectiveTargetResolutionLocked) {
            SizeMathEngine.computeHeightForLockedWidthAndMp(
                lockedW = snappedW,
                megapixels = lockedTargetMpState,
            )
        } else {
            parsedH
        }
        if (effectiveAspectRatioLocked || effectiveTargetResolutionLocked) {
            draftH = nextH.toString()
        }
        return nextH
    }

    fun syncPartnerForHeight(snappedH: Int): Int {
        val nextW = if (effectiveAspectRatioLocked) {
            SizeMathEngine.computeWidthForAspectRatio(
                newHeight = snappedH,
                targetWRatio = lockedAspectW,
                targetHRatio = lockedAspectH,
            )
        } else if (effectiveTargetResolutionLocked) {
            SizeMathEngine.computeWidthForLockedHeightAndMp(
                lockedH = snappedH,
                megapixels = lockedTargetMpState,
            )
        } else {
            parsedW
        }
        if (effectiveAspectRatioLocked || effectiveTargetResolutionLocked) {
            draftW = nextW.toString()
        }
        return nextW
    }

    fun stepWidth(deltaSteps: Int) {
        if (isWidthHardLocked) return
        val nextW = SizeMathEngine.stepDimension(parsedW, deltaSteps)
        draftW = nextW.toString()
        val nextH = syncPartnerForWidth(nextW)
        syncUnlockedPresetsForDimensions(nextW, nextH)
    }

    fun stepHeight(deltaSteps: Int) {
        if (isHeightHardLocked) return
        val nextH = SizeMathEngine.stepDimension(parsedH, deltaSteps)
        draftH = nextH.toString()
        val nextW = syncPartnerForHeight(nextH)
        syncUnlockedPresetsForDimensions(nextW, nextH)
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        modifier = Modifier.testTag("size_picker_dialog"),
        minWidth = 280.dp,
        maxWidth = 380.dp,
        widthFraction = 0.90f,
        header = {
            Text(
                text = "Image Size",
                color = HordeColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        footer = {
            HordeOutlinedButton(tooltip = "Cancel", onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Apply size",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = { onApply(parsedW, parsedH) },
            ) {
                Text("Apply", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = draftW,
                        onValueChange = { raw ->
                            if (!isWidthHardLocked) {
                                draftW = raw
                                raw.toIntOrNull()?.takeIf { it > 0 }?.let { typedW ->
                                    val snappedW = SizeMathEngine.snapTo64(typedW)
                                        .coerceAtMost(SizeMathEngine.MAX_STEP_DIMENSION)
                                    val nextH = syncPartnerForWidth(snappedW)
                                    syncUnlockedPresetsForDimensions(snappedW, nextH)
                                }
                            }
                        },
                        readOnly = isWidthHardLocked,
                        enabled = !isWidthHardLocked,
                        label = { Text("Width") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = if (isWidthHardLocked) {
                            {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = "Width locked",
                                    tint = HordeColors.TextMuted,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .testTag("size_picker_width_lock_icon"),
                                )
                            }
                        } else null,
                        colors = if (isWidthSoftLocked) {
                            OutlinedTextFieldDefaults.colors(
                                unfocusedTextColor = HordeColors.TextSecondary,
                                focusedTextColor = HordeColors.TextPrimary,
                                unfocusedBorderColor = HordeColors.BorderSubtle,
                            )
                        } else {
                            OutlinedTextFieldDefaults.colors()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(widthAlpha)
                            .testTag("size_picker_width_field")
                            .semantics {
                                stateDescription = widthStateDesc
                            },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedButton(
                            onClick = { stepWidth(-1) },
                            enabled = !isWidthHardLocked && parsedW > SizeMathEngine.MIN_DIMENSION,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .testTag("size_picker_width_minus"),
                        ) {
                            Icon(
                                Icons.Outlined.Remove,
                                contentDescription = "Decrease width",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = { stepWidth(1) },
                            enabled = !isWidthHardLocked && parsedW < SizeMathEngine.MAX_STEP_DIMENSION,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .testTag("size_picker_width_plus"),
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "Increase width",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                HordeIconButton(
                    tooltip = if (swapEnabled) "Swap width and height" else "Swap disabled (dimension locked)",
                    enabled = swapEnabled,
                    wrapperModifier = Modifier.padding(top = 12.dp),
                    modifier = Modifier.testTag("size_picker_swap_button"),
                    onClick = {
                        if (swapEnabled) {
                            val oldW = draftW
                            draftW = draftH
                            draftH = oldW
                            if (effectiveAspectRatioLocked) {
                                val swappedWR = lockedAspectH
                                val swappedHR = lockedAspectW
                                lockedAspectW = swappedWR
                                lockedAspectH = swappedHR
                                selectedAspectPreset = SizeMathEngine.ASPECT_RATIO_PRESETS.firstOrNull {
                                    it.wRatio == swappedWR && it.hRatio == swappedHR
                                }
                                onLockedAspectRatioChange?.invoke(swappedWR to swappedHR)
                            } else {
                                val baseWR = selectedAspectPreset?.wRatio ?: currentRatioW
                                val baseHR = selectedAspectPreset?.hRatio ?: currentRatioH
                                selectedAspectPreset = SizeMathEngine.ASPECT_RATIO_PRESETS.firstOrNull {
                                    it.wRatio == baseHR && it.hRatio == baseWR
                                }
                            }
                        }
                    },
                ) {
                    Icon(
                        Icons.Outlined.SwapHoriz,
                        contentDescription = "Swap dimensions",
                        tint = if (swapEnabled) HordeColors.TealSoft else HordeColors.TextMuted.copy(alpha = 0.5f),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = draftH,
                        onValueChange = { raw ->
                            if (!isHeightHardLocked) {
                                draftH = raw
                                raw.toIntOrNull()?.takeIf { it > 0 }?.let { typedH ->
                                    val snappedH = SizeMathEngine.snapTo64(typedH)
                                        .coerceAtMost(SizeMathEngine.MAX_STEP_DIMENSION)
                                    val nextW = syncPartnerForHeight(snappedH)
                                    syncUnlockedPresetsForDimensions(nextW, snappedH)
                                }
                            }
                        },
                        readOnly = isHeightHardLocked,
                        enabled = !isHeightHardLocked,
                        label = { Text("Height") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = if (isHeightHardLocked) {
                            {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = "Height locked",
                                    tint = HordeColors.TextMuted,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .testTag("size_picker_height_lock_icon"),
                                )
                            }
                        } else null,
                        colors = if (isHeightSoftLocked) {
                            OutlinedTextFieldDefaults.colors(
                                unfocusedTextColor = HordeColors.TextSecondary,
                                focusedTextColor = HordeColors.TextPrimary,
                                unfocusedBorderColor = HordeColors.BorderSubtle,
                            )
                        } else {
                            OutlinedTextFieldDefaults.colors()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(heightAlpha)
                            .testTag("size_picker_height_field")
                            .semantics {
                                stateDescription = heightStateDesc
                            },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedButton(
                            onClick = { stepHeight(-1) },
                            enabled = !isHeightHardLocked && parsedH > SizeMathEngine.MIN_DIMENSION,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .testTag("size_picker_height_minus"),
                        ) {
                            Icon(
                                Icons.Outlined.Remove,
                                contentDescription = "Decrease height",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = { stepHeight(1) },
                            enabled = !isHeightHardLocked && parsedH < SizeMathEngine.MAX_STEP_DIMENSION,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .testTag("size_picker_height_plus"),
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "Increase height",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = "64px snapped: $parsedW × $parsedH · ${SizeMathEngine.formatAspectRatioLabel(parsedW, parsedH)} · ${SizeMathEngine.formatMegapixels(parsedW, parsedH)}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TealSoft,
            )

            val activeTargetMp = if (effectiveTargetResolutionLocked) {
                lockedTargetMpState
            } else {
                selectedMpPreset?.megapixels ?: currentActualMp
            }
            val activeAspectW = if (effectiveAspectRatioLocked) {
                lockedAspectW
            } else {
                selectedAspectPreset?.wRatio ?: currentRatioW
            }
            val activeAspectH = if (effectiveAspectRatioLocked) {
                lockedAspectH
            } else {
                selectedAspectPreset?.hRatio ?: currentRatioH
            }

            Text("Aspect Ratio", fontSize = 11.sp, color = HordeColors.TextMuted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LockToggleIconButton(
                    locked = effectiveAspectRatioLocked,
                    enabled = !anyDimensionHardLocked,
                    contentDescription = "Lock aspect ratio",
                    stateDescriptionText = if (effectiveAspectRatioLocked) {
                        "Aspect ratio locked at ${SizeMathEngine.formatAspectRatioLabel(lockedAspectW, lockedAspectH)}"
                    } else {
                        "Aspect ratio unlocked"
                    },
                    testTag = "size_picker_aspect_ratio_lock",
                    onToggle = toggleAspectRatioLock,
                )
                SizeMathEngine.ASPECT_RATIO_PRESETS.forEach { preset ->
                    ToggleChipButton(
                        text = preset.label,
                        selected = selectedAspectPreset == preset,
                        onClick = {
                            selectedAspectPreset = preset
                            if (isAspectRatioLocked) {
                                lockedAspectW = preset.wRatio
                                lockedAspectH = preset.hRatio
                                onLockedAspectRatioChange?.invoke(preset.wRatio to preset.hRatio)
                            }
                            when {
                                isWidthHardLocked && isHeightHardLocked -> {
                                    // Both dimensions hard-locked: preserve both
                                }
                                isWidthHardLocked -> {
                                    val newH = SizeMathEngine.computeHeightForLockedWidthAndRatio(
                                        parsedW,
                                        preset.wRatio,
                                        preset.hRatio,
                                    )
                                    draftH = newH.toString()
                                }
                                isHeightHardLocked -> {
                                    val newW = SizeMathEngine.computeWidthForLockedHeightAndRatio(
                                        parsedH,
                                        preset.wRatio,
                                        preset.hRatio,
                                    )
                                    draftW = newW.toString()
                                }
                                effectiveAspectRatioLocked -> {
                                    val (w, h) = SizeMathEngine.computeSizeForLockedAspectRatioAndMp(
                                        preset.wRatio,
                                        preset.hRatio,
                                        activeTargetMp,
                                    )
                                    draftW = w.toString()
                                    draftH = h.toString()
                                }
                                else -> {
                                    val (w, h) = SizeMathEngine.computeNearestSizeForRatioAndMp(
                                        preset.wRatio,
                                        preset.hRatio,
                                        activeTargetMp,
                                    )
                                    draftW = w.toString()
                                    draftH = h.toString()
                                }
                            }
                        },
                    )
                }
                val (displayCustomRatioW, displayCustomRatioH) = if (isCustomAspectSelectedAndLocked) {
                    SizeMathEngine.reduceAspectRatio(lockedAspectW, lockedAspectH)
                } else {
                    currentRatioW to currentRatioH
                }
                ToggleChipButton(
                    text = "Custom $displayCustomRatioW:$displayCustomRatioH",
                    selected = !effectiveAspectRatioLocked || selectedAspectPreset == null,
                    enabled = !anyDimensionHardLocked,
                    modifier = Modifier.testTag("size_picker_aspect_ratio_custom"),
                    onClick = {
                        if (!anyDimensionHardLocked && !isCustomAspectSelectedAndLocked) {
                            lockedAspectW = currentRatioW
                            lockedAspectH = currentRatioH
                            selectedAspectPreset = null
                            onLockedAspectRatioChange?.invoke(currentRatioW to currentRatioH)
                            if (!isAspectRatioLocked) {
                                localAspectRatioLocked = true
                                onAspectRatioLockedChange?.invoke(true)
                            }
                        }
                    },
                )
            }

            Text("Target Resolution", fontSize = 11.sp, color = HordeColors.TextMuted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LockToggleIconButton(
                    locked = effectiveTargetResolutionLocked,
                    enabled = !anyDimensionHardLocked,
                    contentDescription = "Lock target resolution",
                    stateDescriptionText = if (effectiveTargetResolutionLocked) {
                        val lockedLabel = selectedMpPreset?.label
                            ?: NumberFormatters.formatMegapixels(lockedTargetMpState)
                        "Target resolution locked at $lockedLabel"
                    } else {
                        "Target resolution unlocked"
                    },
                    testTag = "size_picker_target_resolution_lock",
                    onToggle = toggleTargetResolutionLock,
                )
                SizeMathEngine.MP_PRESETS.forEach { mp ->
                    ToggleChipButton(
                        text = mp.label,
                        selected = selectedMpPreset == mp,
                        onClick = {
                            selectedMpPreset = mp
                            if (isTargetResolutionLocked) {
                                lockedTargetMpState = mp.megapixels
                                onLockedTargetMpChange?.invoke(mp.megapixels)
                            }
                            when {
                                isWidthHardLocked && isHeightHardLocked -> {
                                    // Both dimensions hard-locked: preserve both
                                }
                                isWidthHardLocked -> {
                                    val newH = SizeMathEngine.computeHeightForLockedWidthAndMp(parsedW, mp.megapixels)
                                    draftH = newH.toString()
                                }
                                isHeightHardLocked -> {
                                    val newW = SizeMathEngine.computeWidthForLockedHeightAndMp(parsedH, mp.megapixels)
                                    draftW = newW.toString()
                                }
                                effectiveAspectRatioLocked -> {
                                    val (w, h) = SizeMathEngine.computeSizeForLockedAspectRatioAndMp(
                                        activeAspectW,
                                        activeAspectH,
                                        mp.megapixels,
                                    )
                                    draftW = w.toString()
                                    draftH = h.toString()
                                }
                                else -> {
                                    val (w, h) = SizeMathEngine.computeNearestSizeForRatioAndMp(
                                        activeAspectW,
                                        activeAspectH,
                                        mp.megapixels,
                                    )
                                    draftW = w.toString()
                                    draftH = h.toString()
                                }
                            }
                        },
                    )
                }
                val displayCustomMp = if (isCustomMpSelectedAndLocked) lockedTargetMpState else currentActualMp
                ToggleChipButton(
                    text = "Custom ${NumberFormatters.formatMegapixels(displayCustomMp)}",
                    selected = !effectiveTargetResolutionLocked || selectedMpPreset == null,
                    enabled = !anyDimensionHardLocked,
                    modifier = Modifier.testTag("size_picker_target_resolution_custom"),
                    onClick = {
                        if (!anyDimensionHardLocked && !isCustomMpSelectedAndLocked) {
                            lockedTargetMpState = currentActualMp
                            selectedMpPreset = null
                            onLockedTargetMpChange?.invoke(currentActualMp)
                            if (!isTargetResolutionLocked) {
                                localTargetResolutionLocked = true
                                onTargetResolutionLockedChange?.invoke(true)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LockToggleIconButton(
    locked: Boolean,
    enabled: Boolean,
    contentDescription: String,
    stateDescriptionText: String,
    testTag: String,
    onToggle: (Boolean) -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (locked) HordeColors.TealContainer else HordeColors.ElevatedButton)
            .border(
                1.dp,
                if (locked) HordeColors.TealPrimary.copy(alpha = 0.6f) else HordeColors.BorderSubtle,
                RoundedCornerShape(8.dp),
            )
            .alpha(if (enabled) 1.0f else 0.5f)
            .toggleable(
                value = locked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onToggle,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .semantics {
                stateDescription = stateDescriptionText
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> HordeColors.TextMuted
                locked -> HordeColors.TealSoft
                else -> HordeColors.TextSecondary
            },
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun PickerSearchField(
    query: String,
    placeholder: String,
    searchTestTag: String,
    clearTestTag: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(placeholder) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                HordeTooltipBox(tooltip = "Clear search") {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag(clearTestTag),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = HordeColors.TextSecondary,
                        )
                    }
                }
            }
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(searchTestTag),
    )
}

@Composable
private fun PickerFilterCheckbox(
    label: String,
    checked: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 6.dp)
            .testTag(testTag),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 11.sp, color = HordeColors.TextSecondary)
    }
}

@Composable
private fun PickerCategoryDropdown(
    selectedCategory: String,
    availableCategories: List<String>,
    triggerTestTag: String,
    modifier: Modifier = Modifier,
    onSelectCategory: (String) -> Unit,
) {
    if (availableCategories.isEmpty()) return
    var menuOpen by remember { mutableStateOf(false) }
    val latestOnSelectCategory by rememberUpdatedState(onSelectCategory)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        HordeTooltipBox(tooltip = "Filter by category") {
            Row(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(HordeColors.SubCardSurface)
                    .border(
                        width = 1.dp,
                        color = if (selectedCategory == "All") HordeColors.BorderSubtle else HordeColors.TealPrimary,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable { menuOpen = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag(triggerTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (selectedCategory == "All") "Category: All" else selectedCategory,
                    fontSize = 11.sp,
                    color = if (selectedCategory == "All") HordeColors.TextSecondary else HordeColors.TealSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(min = 72.dp, max = 140.dp),
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = "Select category",
                    tint = HordeColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            DropdownMenuItem(
                text = { Text("All", fontSize = 12.sp) },
                onClick = {
                    latestOnSelectCategory("All")
                    menuOpen = false
                },
            )
            availableCategories.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat, fontSize = 12.sp) },
                    modifier = Modifier.testTag("${triggerTestTag}_item_$cat"),
                    onClick = {
                        latestOnSelectCategory(cat)
                        menuOpen = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelPickerDialog(
    models: List<HordeModel>,
    selectedModels: List<String>,
    multiModelEnabled: Boolean,
    dispatchMode: MultiModelDispatchMode,
    showModelPreviews: Boolean,
    currentSteps: Int,
    currentSampler: String,
    currentScheduler: String,
    currentClipSkip: Int,
    onToggleMultiModel: (Boolean) -> Unit,
    onToggleModel: (String) -> Unit,
    onChangeDispatchMode: (MultiModelDispatchMode) -> Unit,
    onTogglePreviews: (Boolean) -> Unit,
    onSaveDefaults: (String) -> Unit,
    onResetDefaults: (String) -> Unit,
    onApplyModel: (HordeModel) -> Unit,
    onDismiss: () -> Unit,
    filterState: ModelsPickerFilterState? = null,
    onFilterStateChange: ((ModelsPickerFilterState) -> Unit)? = null,
    onTapModel: ((HordeModel) -> Unit)? = null,
    pinNonSdModels: Boolean = false,
    onViewModelWorkers: ((HordeModel) -> Unit)? = null,
    modelsAvailabilityStale: Boolean = false,
    modelsFetchError: String? = null,
    onRefreshModels: (() -> Unit)? = null,
) {
    var localFilter by remember { mutableStateOf(filterState ?: ModelsPickerFilterState()) }
    val activeFilter = filterState ?: localFilter
    val latestFilter by rememberUpdatedState(activeFilter)
    val latestOnFilterStateChange by rememberUpdatedState(onFilterStateChange)
    val updateFilter: ((ModelsPickerFilterState) -> ModelsPickerFilterState) -> Unit = { transform ->
        val next = transform(latestFilter)
        localFilter = next
        latestOnFilterStateChange?.invoke(next)
    }

    val effectiveFilter = remember(activeFilter) {
        if (!activeFilter.filterPseudo &&
            activeFilter.selectedCategory.equals(PseudoModels.STYLE_CATEGORY, ignoreCase = true)
        ) {
            activeFilter.copy(selectedCategory = "All")
        } else {
            activeFilter
        }
    }

    var inspectedModel by remember { mutableStateOf<HordeModel?>(null) }
    val availableCategories = remember(models, effectiveFilter.filterPseudo) {
        ModelsPickerFilterState.availableCategories(models, includePseudo = effectiveFilter.filterPseudo)
    }
    val filteredPseudoModels = remember(effectiveFilter) {
        effectiveFilter.filterPseudoModels()
    }
    val filtered = remember(models, effectiveFilter, pinNonSdModels) {
        effectiveFilter.filterModels(models, pinNonSdModels = pinNonSdModels)
    }

    inspectedModel?.let { model ->
        ModelInfoDialog(
            model = model,
            onDismiss = { inspectedModel = null },
            onViewModelWorkers = onViewModelWorkers,
            modelsAvailabilityStale = modelsAvailabilityStale,
        )
    }

    HordeAdaptiveModalDialog(
        modifier = Modifier.testTag("model_picker_dialog"),
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        twoColumnsRequested = effectiveFilter.twoColumns,
        header = { metrics ->
            ModelBrowserHeader(
                title = "Select Models (${filteredPseudoModels.size + filtered.size})",
                selectable = true,
                multiModelEnabled = multiModelEnabled,
                showModelPreviews = showModelPreviews,
                twoColumns = effectiveFilter.twoColumns,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                supportsTwoColumns = metrics.supportsTwoColumns,
                onToggleMultiModel = onToggleMultiModel,
                onTogglePreviews = onTogglePreviews,
                onToggleTwoColumns = { checked -> updateFilter { it.copy(twoColumns = checked) } },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
        },
        footer = {
            HordeTextButton(tooltip = "Done", onClick = onDismiss) { Text("Done") }
        },
    ) { metrics ->
        ModelBrowserBody(
            models = models,
            filteredPseudoModels = filteredPseudoModels,
            filteredModels = filtered,
            selectedModels = selectedModels,
            selectable = true,
            multiModelEnabled = multiModelEnabled,
            dispatchMode = dispatchMode,
            showModelPreviews = showModelPreviews,
            currentSteps = currentSteps,
            currentSampler = currentSampler,
            currentScheduler = currentScheduler,
            currentClipSkip = currentClipSkip,
            activeFilter = effectiveFilter,
            availableCategories = availableCategories,
            twoColumnsActive = metrics.twoColumnsActive,
            gridModifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            onUpdateFilter = updateFilter,
            onToggleModel = onToggleModel,
            onChangeDispatchMode = onChangeDispatchMode,
            onSaveDefaults = onSaveDefaults,
            onResetDefaults = onResetDefaults,
            onApplyModel = onApplyModel,
            onTapModel = { model ->
                if (onTapModel != null) {
                    onTapModel(model)
                } else {
                    inspectedModel = model
                }
            },
            modelsAvailabilityStale = modelsAvailabilityStale,
            modelsFetchError = modelsFetchError,
            onRefreshModels = onRefreshModels,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelBrowserContent(
    models: List<HordeModel>,
    selectedModels: List<String> = emptyList(),
    multiModelEnabled: Boolean = false,
    dispatchMode: MultiModelDispatchMode = MultiModelDispatchMode.COMBINED,
    showModelPreviews: Boolean = true,
    currentSteps: Int = 30,
    currentSampler: String = "k_euler",
    currentScheduler: String = "normal",
    currentClipSkip: Int = 1,
    onToggleMultiModel: (Boolean) -> Unit = {},
    onToggleModel: (String) -> Unit = {},
    onChangeDispatchMode: (MultiModelDispatchMode) -> Unit = {},
    onTogglePreviews: (Boolean) -> Unit = {},
    onSaveDefaults: (String) -> Unit = {},
    onResetDefaults: (String) -> Unit = {},
    onApplyModel: (HordeModel) -> Unit = {},
    selectable: Boolean = false,
    modifier: Modifier = Modifier,
    filterState: ModelsPickerFilterState? = null,
    onFilterStateChange: ((ModelsPickerFilterState) -> Unit)? = null,
    onTapModel: ((HordeModel) -> Unit)? = null,
    pinNonSdModels: Boolean = false,
    onViewModelWorkers: ((HordeModel) -> Unit)? = null,
    modelsAvailabilityStale: Boolean = false,
    modelsFetchError: String? = null,
    onRefreshModels: (() -> Unit)? = null,
) {
    var localFilter by remember { mutableStateOf(filterState ?: ModelsPickerFilterState()) }
    val activeFilter = filterState ?: localFilter
    val latestFilter by rememberUpdatedState(activeFilter)
    val latestOnFilterStateChange by rememberUpdatedState(onFilterStateChange)
    val updateFilter: ((ModelsPickerFilterState) -> ModelsPickerFilterState) -> Unit = { transform ->
        val next = transform(latestFilter)
        localFilter = next
        latestOnFilterStateChange?.invoke(next)
    }

    val effectiveFilter = remember(activeFilter) {
        if (!activeFilter.filterPseudo &&
            activeFilter.selectedCategory.equals(PseudoModels.STYLE_CATEGORY, ignoreCase = true)
        ) {
            activeFilter.copy(selectedCategory = "All")
        } else {
            activeFilter
        }
    }

    var inspectedModel by remember { mutableStateOf<HordeModel?>(null) }
    var inspectedPseudoModel by remember { mutableStateOf<PseudoModel?>(null) }
    val availableCategories = remember(models, effectiveFilter.filterPseudo) {
        ModelsPickerFilterState.availableCategories(models, includePseudo = effectiveFilter.filterPseudo)
    }
    val filteredPseudoModels = remember(effectiveFilter) {
        effectiveFilter.filterPseudoModels()
    }
    val filtered = remember(models, effectiveFilter, selectable, pinNonSdModels) {
        val matches = effectiveFilter.filterModels(models, pinNonSdModels = pinNonSdModels)
        if (!selectable) {
            matches.filter { !PseudoModels.isPseudoModelName(it.name) }
        } else {
            matches
        }
    }

    inspectedModel?.let { model ->
        ModelInfoDialog(
            model = model,
            onDismiss = { inspectedModel = null },
            onViewModelWorkers = onViewModelWorkers,
            modelsAvailabilityStale = modelsAvailabilityStale,
        )
    }

    inspectedPseudoModel?.let { pseudo ->
        PseudoModelInfoDialog(
            pseudo = pseudo,
            models = models,
            onDismiss = { inspectedPseudoModel = null },
            modelsAvailabilityStale = modelsAvailabilityStale,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (selectable) "models_browser_selectable" else "models_fullscreen_browser"),
    ) {
        val availableWidth = if (maxWidth != Dp.Infinity) maxWidth else LocalConfiguration.current.screenWidthDp.dp
        val supportsTwoColumns = availableWidth >= 520.dp
        val twoColumnsActive = effectiveFilter.twoColumns && supportsTwoColumns

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModelBrowserHeader(
                title = if (selectable) {
                    "Select Models (${filteredPseudoModels.size + filtered.size})"
                } else {
                    "Models (${filteredPseudoModels.size + filtered.size})"
                },
                availabilitySummary = HordeModelAvailability.formatBrowserSummary(
                    models = filtered,
                    isStale = modelsAvailabilityStale,
                ),
                selectable = selectable,
                multiModelEnabled = multiModelEnabled,
                showModelPreviews = showModelPreviews,
                twoColumns = effectiveFilter.twoColumns,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                supportsTwoColumns = supportsTwoColumns,
                onToggleMultiModel = onToggleMultiModel,
                onTogglePreviews = onTogglePreviews,
                onToggleTwoColumns = { checked -> updateFilter { it.copy(twoColumns = checked) } },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
            ModelBrowserBody(
                models = models,
                filteredPseudoModels = filteredPseudoModels,
                filteredModels = filtered,
                selectedModels = selectedModels,
                selectable = selectable,
                multiModelEnabled = multiModelEnabled,
                dispatchMode = dispatchMode,
                showModelPreviews = showModelPreviews,
                currentSteps = currentSteps,
                currentSampler = currentSampler,
                currentScheduler = currentScheduler,
                currentClipSkip = currentClipSkip,
                activeFilter = effectiveFilter,
                availableCategories = availableCategories,
                twoColumnsActive = twoColumnsActive,
                gridModifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                onUpdateFilter = updateFilter,
                onToggleModel = onToggleModel,
                onChangeDispatchMode = onChangeDispatchMode,
                onSaveDefaults = onSaveDefaults,
                onResetDefaults = onResetDefaults,
                onApplyModel = onApplyModel,
                onTapModel = { model ->
                    if (onTapModel != null) {
                        onTapModel(model)
                    } else {
                        inspectedModel = model
                    }
                },
                onTapPseudoModel = { pseudo ->
                    inspectedPseudoModel = pseudo
                },
                modelsAvailabilityStale = modelsAvailabilityStale,
                modelsFetchError = modelsFetchError,
                onRefreshModels = onRefreshModels,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelBrowserHeader(
    title: String,
    availabilitySummary: String? = null,
    selectable: Boolean,
    multiModelEnabled: Boolean,
    showModelPreviews: Boolean,
    twoColumns: Boolean,
    hasActiveFilters: Boolean,
    supportsTwoColumns: Boolean,
    onToggleMultiModel: (Boolean) -> Unit,
    onTogglePreviews: (Boolean) -> Unit,
    onToggleTwoColumns: (Boolean) -> Unit,
    onResetFilters: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            color = HordeColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (!availabilitySummary.isNullOrBlank()) {
            Text(
                text = availabilitySummary,
                color = HordeColors.TealSoft,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.testTag("model_browser_worker_summary"),
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (selectable) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = multiModelEnabled,
                            role = Role.Checkbox,
                            onValueChange = onToggleMultiModel,
                        )
                        .padding(horizontal = 6.dp),
                ) {
                    Checkbox(checked = multiModelEnabled, onCheckedChange = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Multimodel", fontSize = 12.sp, color = HordeColors.TextSecondary)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(
                        value = showModelPreviews,
                        role = Role.Checkbox,
                        onValueChange = onTogglePreviews,
                    )
                    .padding(horizontal = 6.dp),
            ) {
                Checkbox(checked = showModelPreviews, onCheckedChange = null)
                Spacer(Modifier.width(6.dp))
                Text("Previews", fontSize = 12.sp, color = HordeColors.TextSecondary)
            }
            if (supportsTwoColumns) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = twoColumns,
                            role = Role.Checkbox,
                            onValueChange = onToggleTwoColumns,
                        )
                        .padding(horizontal = 6.dp)
                        .testTag("models_two_columns_checkbox"),
                ) {
                    Checkbox(
                        checked = twoColumns,
                        onCheckedChange = null,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("2 columns", fontSize = 12.sp, color = HordeColors.TextSecondary)
                }
            }
            HordeTextButton(
                tooltip = "Reset all filters",
                enabled = hasActiveFilters,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                onClick = onResetFilters,
                wrapperModifier = Modifier.align(Alignment.CenterVertically),
                modifier = Modifier.testTag("models_reset_filters_button"),
            ) {
                Text("Reset", fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelBrowserBody(
    models: List<HordeModel>,
    filteredPseudoModels: List<PseudoModel>,
    filteredModels: List<HordeModel>,
    selectedModels: List<String>,
    selectable: Boolean,
    multiModelEnabled: Boolean,
    dispatchMode: MultiModelDispatchMode,
    showModelPreviews: Boolean,
    currentSteps: Int,
    currentSampler: String,
    currentScheduler: String,
    currentClipSkip: Int,
    activeFilter: ModelsPickerFilterState,
    availableCategories: List<String>,
    twoColumnsActive: Boolean,
    gridModifier: Modifier,
    onUpdateFilter: ((ModelsPickerFilterState) -> ModelsPickerFilterState) -> Unit,
    onToggleModel: (String) -> Unit,
    onChangeDispatchMode: (MultiModelDispatchMode) -> Unit,
    onSaveDefaults: (String) -> Unit,
    onResetDefaults: (String) -> Unit,
    onApplyModel: (HordeModel) -> Unit,
    onTapModel: (HordeModel) -> Unit,
    onTapPseudoModel: (PseudoModel) -> Unit = {},
    modelsAvailabilityStale: Boolean = false,
    modelsFetchError: String? = null,
    onRefreshModels: (() -> Unit)? = null,
) {
    ResponsiveSearchAndFilters(
        searchField = {
            PickerSearchField(
                query = activeFilter.query,
                placeholder = "Search models...",
                searchTestTag = "models_search_input",
                clearTestTag = "models_search_clear_button",
                onQueryChange = { next -> onUpdateFilter { it.copy(query = next) } },
            )
        },
        filterControls = {
            PickerFilterCheckbox(
                label = "Pseudo-models",
                checked = activeFilter.filterPseudo,
                testTag = "models_filter_pseudo_checkbox",
                onCheckedChange = { checked ->
                    onUpdateFilter { current ->
                        current.copy(
                            filterPseudo = checked,
                            selectedCategory = if (!checked &&
                                current.selectedCategory.equals(PseudoModels.STYLE_CATEGORY, ignoreCase = true)
                            ) {
                                "All"
                            } else {
                                current.selectedCategory
                            },
                        )
                    }
                },
            )
            if (availableCategories.isNotEmpty()) {
                PickerCategoryDropdown(
                    selectedCategory = activeFilter.selectedCategory,
                    availableCategories = availableCategories,
                    triggerTestTag = "models_category_dropdown",
                    onSelectCategory = { cat -> onUpdateFilter { it.copy(selectedCategory = cat) } },
                )
            }
        },
    )

    if (modelsAvailabilityStale) {
        Surface(
            color = HordeColors.AmberZone.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .testTag("models_availability_stale_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = modelsFetchError?.takeIf { it.isNotBlank() }
                        ?: "Showing cached model availability — live worker refresh failed",
                    fontSize = 11.sp,
                    color = HordeColors.AmberText,
                    modifier = Modifier.weight(1f),
                )
                if (onRefreshModels != null) {
                    Spacer(Modifier.width(8.dp))
                    HordeTextButton(
                        tooltip = "Retry loading live model worker counts",
                        onClick = onRefreshModels,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("models_availability_retry_button"),
                    ) {
                        Text(
                            text = "Retry",
                            fontSize = 11.sp,
                            color = HordeColors.AmberText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    // Shown ONLY when selectable + multimodel is enabled and multiple models are selected
    if (selectable && multiModelEnabled && selectedModels.size > 1) {
        Surface(
            color = HordeColors.SubCardSurface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Multiple models", fontSize = 11.sp, color = HordeColors.TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MultiModelDispatchMode.entries.forEach { mode ->
                        ToggleChipButton(
                            text = mode.label,
                            selected = dispatchMode == mode,
                            onClick = { onChangeDispatchMode(mode) },
                        )
                    }
                }
            }
        }
    }

    val gridState = rememberLazyGridState()
    var lastFilterPseudo by remember { mutableStateOf(activeFilter.filterPseudo) }
    var lastQuery by remember { mutableStateOf(activeFilter.query) }
    var lastSelectedCategory by remember { mutableStateOf(activeFilter.selectedCategory) }
    LaunchedEffect(activeFilter.filterPseudo, activeFilter.query, activeFilter.selectedCategory) {
        if (lastFilterPseudo != activeFilter.filterPseudo ||
            lastQuery != activeFilter.query ||
            lastSelectedCategory != activeFilter.selectedCategory
        ) {
            lastFilterPseudo = activeFilter.filterPseudo
            lastQuery = activeFilter.query
            lastSelectedCategory = activeFilter.selectedCategory
            gridState.scrollToItem(0)
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(if (twoColumnsActive) 2 else 1),
        modifier = gridModifier
            .testTag(if (twoColumnsActive) "models_picker_grid_2col" else "models_picker_grid_1col"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        gridItems(filteredPseudoModels, key = { "pseudo_${it.styleId}" }) { pseudo ->
            val selected = selectable && pseudo.displayName in selectedModels
            val matchedForBadge = when (pseudo) {
                PseudoModel.LET_HORDE_DECIDE -> models
                else -> PseudoModels.matchingModels(pseudo, models)
            }
            val groupInfo = when (pseudo) {
                PseudoModel.LET_HORDE_DECIDE -> pseudo.subtitle
                else -> {
                    if (pseudo == PseudoModel.RANDOM_MODEL && matchedForBadge.isEmpty()) {
                        pseudo.subtitle
                    } else {
                        HordeModelAvailability.formatPseudoCardSubtitle(
                            matched = matchedForBadge,
                            subtitle = pseudo.subtitle,
                            isStale = modelsAvailabilityStale,
                        )
                    }
                }
            }
            val cardPadding = if (twoColumnsActive) 8.dp else 10.dp
            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                        RoundedCornerShape(12.dp),
                    )
                    .clickable {
                        if (selectable) {
                            onToggleModel(pseudo.displayName)
                        } else {
                            onTapPseudoModel(pseudo)
                        }
                    }
                    .testTag("pseudo_model_card_${pseudo.styleId}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(cardPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                pseudo.displayName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                                maxLines = if (twoColumnsActive) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                            Text(
                                text = "Pseudo-model",
                                fontSize = 10.sp,
                                color = HordeColors.TealSoft,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                        Text(
                            text = groupInfo,
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                            maxLines = if (twoColumnsActive) 2 else 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (matchedForBadge.isNotEmpty()) {
                            val totalPseudoWorkers = matchedForBadge.sumOf { it.workers.coerceAtLeast(0) }
                            val activePseudoModels = matchedForBadge.count { it.workers > 0 }
                            val staleTag = if (modelsAvailabilityStale && totalPseudoWorkers > 0) " (cached)" else ""
                            val badgeText = "${HordeModelAvailability.formatWorkerCount(totalPseudoWorkers)}$staleTag · $activePseudoModels/${matchedForBadge.size} active"
                            Surface(
                                color = if (totalPseudoWorkers > 0) HordeColors.TealContainer else HordeColors.CardSurface,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(top = 2.dp),
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (totalPseudoWorkers > 0) HordeColors.TealSoft else HordeColors.AmberText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("pseudo_model_worker_badge_${pseudo.styleId}"),
                                )
                            }
                        }
                    }
                    if (selectable) {
                        RadioButton(
                            selected = selected,
                            onClick = { onToggleModel(pseudo.displayName) },
                            modifier = Modifier.testTag("pseudo_model_select_control_${pseudo.styleId}"),
                        )
                    }
                }
            }
        }
        gridItems(filteredModels, key = { it.name }) { model ->
            val selected = selectable && model.name in selectedModels
            val cardPadding = if (twoColumnsActive) 8.dp else 10.dp
            val hasPreview = showModelPreviews && model.previewImageUrls.isNotEmpty()
            val previewUrl = model.previewImageUrls.firstOrNull()

            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                        RoundedCornerShape(12.dp),
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        onClickLabel = if (selectable) {
                            if (selected) "Deselect ${model.name}" else "Select ${model.name}"
                        } else {
                            "Inspect ${model.name} details"
                        },
                    ) {
                        if (selectable) {
                            onToggleModel(model.name)
                        } else {
                            onTapModel(model)
                        }
                    }
                    .testTag("model_card_${model.name}"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (hasPreview) 96.dp else Dp.Unspecified),
                ) {
                    if (hasPreview && previewUrl != null) {
                        AsyncImage(
                            model = previewUrl,
                            contentDescription = model.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("model_card_preview_bg_${model.name}"),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.52f),
                                            Color.Black.copy(alpha = 0.75f),
                                        ),
                                    ),
                                ),
                        )
                    }

                    Column(modifier = Modifier.padding(cardPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "Inspect ${model.name} details",
                                            onClick = { onTapModel(model) },
                                        )
                                        .padding(top = 4.dp, bottom = 4.dp, end = 6.dp)
                                        .testTag("model_name_button_${model.name}"),
                                ) {
                                    OutlinedText(
                                        text = model.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (hasPreview) Color.White else HordeColors.TextPrimary,
                                        outlineColor = Color.Black,
                                        hasOutline = hasPreview,
                                        maxLines = if (twoColumnsActive) 2 else Int.MAX_VALUE,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Inspect ${model.name}",
                                        tint = if (hasPreview) Color.White.copy(alpha = 0.9f) else HordeColors.TealSoft,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                OutlinedText(
                                    text = HordeModelAvailability.formatCardSubtitle(
                                        model = model,
                                        isStale = modelsAvailabilityStale,
                                    ),
                                    fontSize = 11.sp,
                                    color = when {
                                        hasPreview -> Color.White.copy(alpha = 0.9f)
                                        model.workers <= 0 && model.availabilityKnown -> HordeColors.AmberText
                                        else -> HordeColors.TextMuted
                                    },
                                    outlineColor = Color.Black,
                                    hasOutline = hasPreview,
                                    maxLines = if (twoColumnsActive) 2 else Int.MAX_VALUE,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val isUnknownAvailability = !model.availabilityKnown && model.workers <= 0
                                val isOfflineModel = model.availabilityKnown && model.workers <= 0
                                val workerBadgeLabel = when {
                                    isUnknownAvailability -> "Availability unknown"
                                    isOfflineModel -> "0 workers · Offline"
                                    modelsAvailabilityStale || !model.availabilityKnown ->
                                        "${HordeModelAvailability.formatWorkerCount(model.workers)} (cached)"
                                    else -> HordeModelAvailability.formatWorkerCount(model.workers)
                                }
                                Surface(
                                    color = when {
                                        hasPreview -> Color.Black.copy(alpha = 0.65f)
                                        isOfflineModel -> HordeColors.CardSurface
                                        isUnknownAvailability -> HordeColors.CardSurface
                                        else -> HordeColors.TealContainer
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.padding(top = 3.dp),
                                ) {
                                    Text(
                                        text = workerBadgeLabel,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isOfflineModel -> HordeColors.AmberText
                                            isUnknownAvailability -> HordeColors.TextMuted
                                            hasPreview -> Color.White
                                            else -> HordeColors.TealSoft
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("model_worker_badge_${model.name}"),
                                    )
                                }
                            }
                            if (selectable) {
                                if (multiModelEnabled) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { onToggleModel(model.name) },
                                        modifier = Modifier.testTag("model_select_control_${model.name}"),
                                    )
                                } else {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onToggleModel(model.name) },
                                        modifier = Modifier.testTag("model_select_control_${model.name}"),
                                    )
                                }
                            }
                        }
                        if (selectable) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HordeTooltipBox(tooltip = "Apply model defaults") {
                                    OutlinedText(
                                        text = "Use defaults",
                                        fontSize = 11.sp,
                                        color = HordeColors.TealSoft,
                                        outlineColor = Color.Black,
                                        hasOutline = hasPreview,
                                        modifier = Modifier
                                            .clickable { onApplyModel(model) }
                                            .testTag("model_use_defaults_button_${model.name}"),
                                    )
                                }
                                HordeTooltipBox(tooltip = "Save current settings as defaults for this model") {
                                    OutlinedText(
                                        text = "Save ($currentSteps / $currentSampler)",
                                        fontSize = 11.sp,
                                        color = if (hasPreview) Color.White.copy(alpha = 0.9f) else HordeColors.TextSecondary,
                                        outlineColor = Color.Black,
                                        hasOutline = hasPreview,
                                        modifier = Modifier
                                            .clickable { onSaveDefaults(model.name) }
                                            .testTag("model_save_defaults_button_${model.name}"),
                                    )
                                }
                                HordeTooltipBox(tooltip = "Reset to original defaults") {
                                    OutlinedText(
                                        text = "Reset",
                                        fontSize = 11.sp,
                                        color = if (hasPreview) Color.White.copy(alpha = 0.75f) else HordeColors.TextMuted,
                                        outlineColor = Color.Black,
                                        hasOutline = hasPreview,
                                        modifier = Modifier
                                            .clickable { onResetDefaults(model.name) }
                                            .testTag("model_reset_defaults_button_${model.name}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModelInfoDialog(
    model: HordeModel,
    onDismiss: () -> Unit,
    onViewModelWorkers: ((HordeModel) -> Unit)? = null,
    modelsAvailabilityStale: Boolean = false,
) {
    val fullDescription = model.description.ifBlank { model.showcaseText }
    var enlargedPreviewUrl by remember { mutableStateOf<String?>(null) }

    enlargedPreviewUrl?.let { url ->
        EnlargedPreviewDialog(
            title = model.name,
            previewUrl = url,
            onDismiss = { enlargedPreviewUrl = null },
        )
    }

    HordeModalDialog(
        modifier = Modifier.testTag("model_info_dialog"),
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = model.name,
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = HordeModelAvailability.formatCardSubtitle(
                        model = model,
                        isStale = modelsAvailabilityStale,
                    ),
                    color = if (model.workers <= 0 && model.availabilityKnown) HordeColors.AmberText else HordeColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
        },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onViewModelWorkers != null) {
                    HordeOutlinedButton(
                        tooltip = "View AI Horde workers currently serving this model",
                        onClick = {
                            onDismiss()
                            onViewModelWorkers(model)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("model_info_view_workers_button"),
                    ) {
                        Text("View Workers", fontSize = 12.sp)
                    }
                }
                HordeTextButton(
                    tooltip = "Close model info",
                    onClick = onDismiss,
                    modifier = Modifier.testTag("model_info_close_button"),
                ) {
                    Text("Close", color = HordeColors.TealSoft)
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (model.previewImageUrls.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("model_previews_horizontal_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    model.previewImageUrls.forEachIndexed { idx, url ->
                        AsyncImage(
                            model = url,
                            contentDescription = "${model.name} preview $idx",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 180.dp, height = 140.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("model_preview_thumbnail_$idx")
                                .clickable { enlargedPreviewUrl = url },
                        )
                    }
                }
            }

            if (fullDescription.isNotBlank()) {
                DetailRow(label = "Description", value = fullDescription)
            }
            DetailRow(label = "Baseline", value = model.baseline)
            if (model.modelStyle.isNotBlank()) {
                DetailRow(label = "Style", value = model.modelStyle)
            }
            if (model.tags.isNotEmpty()) {
                DetailRow(label = "Tags", value = model.tags.joinToString(", "))
            }
            DetailRow(
                label = "Live Horde Status",
                value = HordeModelAvailability.formatInfoLiveStatus(
                    model = model,
                    isStale = modelsAvailabilityStale,
                ),
                valueColor = if (model.workers <= 0 && model.availabilityKnown) HordeColors.AmberText else HordeColors.TextPrimary,
                monospace = true,
            )
            val supportsClipSkip = ModelBaselines.supportsClipSkip(model)
            DetailRow(
                label = "Default Sampling",
                value = buildString {
                    append("${model.defaultSteps} steps · ${model.defaultSampler} · ${model.defaultScheduler}")
                    if (supportsClipSkip) {
                        append(" · Clip skip ${model.defaultClipSkip}")
                    }
                },
                monospace = true,
            )
            DetailRow(
                label = "Suggested Steps",
                value = "${model.suggestedMinSteps} – ${model.suggestedMaxSteps}",
                monospace = true,
            )
            DetailRow(
                label = "Suggested CFG",
                value = "${model.suggestedMinCfg} – ${model.suggestedMaxCfg}",
                monospace = true,
            )
            DetailRow(
                label = "Suggested Resolution",
                value = "${model.suggestedWidth} × ${model.suggestedHeight}",
                monospace = true,
            )
        }
    }
}

@Composable
fun PseudoModelInfoDialog(
    pseudo: PseudoModel,
    models: List<HordeModel>,
    onDismiss: () -> Unit,
    modelsAvailabilityStale: Boolean = false,
) {
    HordeModalDialog(
        modifier = Modifier.testTag("pseudo_model_info_dialog"),
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = pseudo.displayName,
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Pseudo-model",
                    color = HordeColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close pseudo-model info",
                onClick = onDismiss,
                modifier = Modifier.testTag("pseudo_model_info_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DetailRow(label = "Description", value = pseudo.subtitle)
            DetailRow(label = "Category", value = PseudoModels.STYLE_CATEGORY)
            DetailRow(
                label = "Selection Behavior",
                value = if (pseudo == PseudoModel.LET_HORDE_DECIDE) {
                    "Omits models from the request and keeps all your current settings"
                } else {
                    "Enables Multi-Model (Any selected model), selects matching models, and applies editable starting defaults"
                },
            )
            if (pseudo != PseudoModel.LET_HORDE_DECIDE) {
                val matched = PseudoModels.matchingModels(pseudo, models)
                val defaults = PseudoModels.resolveGroupDefaults(pseudo)
                DetailRow(
                    label = "Matching Models",
                    value = HordeModelAvailability.formatPseudoCountsSummary(
                        matched = matched,
                        isStale = modelsAvailabilityStale,
                    ),
                )
                DetailRow(
                    label = "Default Sampling",
                    value = "${defaults.steps} steps · CFG ${defaults.cfg} · ${defaults.sampler} · ${defaults.scheduler} · Clip skip ${defaults.clipSkip} · ${defaults.width} × ${defaults.height}",
                    monospace = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylesPickerDialog(
    styles: List<HordeStyle>,
    selectedStyleIds: List<String>,
    multiStyleEnabled: Boolean,
    onToggleMultiStyle: (Boolean) -> Unit,
    onSelect: (HordeStyle) -> Unit,
    onDismiss: () -> Unit,
    filterState: StylesPickerFilterState? = null,
    onFilterStateChange: ((StylesPickerFilterState) -> Unit)? = null,
    onTapStyle: ((HordeStyle) -> Unit)? = null,
) {
    var localFilter by remember { mutableStateOf(filterState ?: StylesPickerFilterState()) }
    val activeFilter = filterState ?: localFilter
    val latestFilter by rememberUpdatedState(activeFilter)
    val latestOnFilterStateChange by rememberUpdatedState(onFilterStateChange)
    val updateFilter: ((StylesPickerFilterState) -> StylesPickerFilterState) -> Unit = { transform ->
        val next = transform(latestFilter)
        localFilter = next
        latestOnFilterStateChange?.invoke(next)
    }

    val effectiveFilter = remember(activeFilter) {
        if (activeFilter.selectedCategory.equals(PseudoModels.STYLE_CATEGORY, ignoreCase = true)) {
            activeFilter.copy(selectedCategory = "All")
        } else {
            activeFilter
        }
    }

    var inspectedStyle by remember { mutableStateOf<HordeStyle?>(null) }
    val availableCategories = remember(styles) {
        StylesPickerFilterState.availableCategories(styles)
    }
    val filtered = remember(styles, effectiveFilter) {
        effectiveFilter.filterStyles(styles)
    }

    inspectedStyle?.let { style ->
        StyleInfoDialog(
            style = style,
            onDismiss = { inspectedStyle = null },
        )
    }

    HordeAdaptiveModalDialog(
        modifier = Modifier.testTag("styles_picker_dialog"),
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        twoColumnsRequested = effectiveFilter.twoColumns,
        header = { metrics ->
            StylesBrowserHeader(
                title = "Select Style (${filtered.count { it.id != "none" }})",
                selectable = true,
                multiStyleEnabled = multiStyleEnabled,
                twoColumns = effectiveFilter.twoColumns,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                supportsTwoColumns = metrics.supportsTwoColumns,
                onToggleMultiStyle = onToggleMultiStyle,
                onToggleTwoColumns = { checked -> updateFilter { it.copy(twoColumns = checked) } },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
        },
        footer = {
            HordeTextButton(tooltip = "Done", onClick = onDismiss) { Text("Done") }
        },
    ) { metrics ->
        StylesBrowserBody(
            filteredStyles = filtered,
            selectedStyleIds = selectedStyleIds,
            selectable = true,
            multiStyleEnabled = multiStyleEnabled,
            activeFilter = effectiveFilter,
            availableCategories = availableCategories,
            twoColumnsActive = metrics.twoColumnsActive,
            gridModifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            onUpdateFilter = updateFilter,
            onSelect = onSelect,
            onTapStyle = { style ->
                if (style.id == "none") {
                    onSelect(style)
                } else if (onTapStyle != null) {
                    onTapStyle(style)
                } else {
                    inspectedStyle = style
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylesBrowserContent(
    styles: List<HordeStyle>,
    selectedStyleIds: List<String> = emptyList(),
    multiStyleEnabled: Boolean = false,
    onToggleMultiStyle: (Boolean) -> Unit = {},
    onSelect: (HordeStyle) -> Unit = {},
    selectable: Boolean = false,
    modifier: Modifier = Modifier,
    filterState: StylesPickerFilterState? = null,
    onFilterStateChange: ((StylesPickerFilterState) -> Unit)? = null,
    onTapStyle: ((HordeStyle) -> Unit)? = null,
) {
    var localFilter by remember { mutableStateOf(filterState ?: StylesPickerFilterState()) }
    val activeFilter = filterState ?: localFilter
    val latestFilter by rememberUpdatedState(activeFilter)
    val latestOnFilterStateChange by rememberUpdatedState(onFilterStateChange)
    val updateFilter: ((StylesPickerFilterState) -> StylesPickerFilterState) -> Unit = { transform ->
        val next = transform(latestFilter)
        localFilter = next
        latestOnFilterStateChange?.invoke(next)
    }

    val effectiveFilter = remember(activeFilter) {
        if (activeFilter.selectedCategory.equals(PseudoModels.STYLE_CATEGORY, ignoreCase = true)) {
            activeFilter.copy(selectedCategory = "All")
        } else {
            activeFilter
        }
    }

    var inspectedStyle by remember { mutableStateOf<HordeStyle?>(null) }
    val availableCategories = remember(styles) {
        StylesPickerFilterState.availableCategories(styles)
    }
    val filtered = remember(styles, effectiveFilter, selectable) {
        val matches = effectiveFilter.filterStyles(styles)
        if (selectable) {
            matches
        } else {
            matches.filterNot { it.id == "none" }
        }
    }

    inspectedStyle?.let { style ->
        StyleInfoDialog(
            style = style,
            onDismiss = { inspectedStyle = null },
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (selectable) "styles_browser_selectable" else "styles_fullscreen_browser"),
    ) {
        val availableWidth = if (maxWidth != Dp.Infinity) maxWidth else LocalConfiguration.current.screenWidthDp.dp
        val supportsTwoColumns = availableWidth >= 520.dp
        val twoColumnsActive = effectiveFilter.twoColumns && supportsTwoColumns

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StylesBrowserHeader(
                title = if (selectable) {
                    "Select Style (${filtered.count { it.id != "none" }})"
                } else {
                    "Styles (${filtered.size})"
                },
                selectable = selectable,
                multiStyleEnabled = multiStyleEnabled,
                twoColumns = effectiveFilter.twoColumns,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                supportsTwoColumns = supportsTwoColumns,
                onToggleMultiStyle = onToggleMultiStyle,
                onToggleTwoColumns = { checked -> updateFilter { it.copy(twoColumns = checked) } },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
            StylesBrowserBody(
                filteredStyles = filtered,
                selectedStyleIds = selectedStyleIds,
                selectable = selectable,
                multiStyleEnabled = multiStyleEnabled,
                activeFilter = effectiveFilter,
                availableCategories = availableCategories,
                twoColumnsActive = twoColumnsActive,
                gridModifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                onUpdateFilter = updateFilter,
                onSelect = onSelect,
                onTapStyle = { style ->
                    if (selectable && style.id == "none") {
                        onSelect(style)
                    } else if (onTapStyle != null) {
                        onTapStyle(style)
                    } else {
                        inspectedStyle = style
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StylesBrowserHeader(
    title: String,
    selectable: Boolean,
    multiStyleEnabled: Boolean,
    twoColumns: Boolean,
    hasActiveFilters: Boolean,
    supportsTwoColumns: Boolean,
    onToggleMultiStyle: (Boolean) -> Unit,
    onToggleTwoColumns: (Boolean) -> Unit,
    onResetFilters: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            color = HordeColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 8.dp)
                .testTag("styles_browser_title"),
        )
        FlowRow(
            modifier = Modifier.align(Alignment.CenterVertically),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (selectable) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = multiStyleEnabled,
                            role = Role.Checkbox,
                            onValueChange = onToggleMultiStyle,
                        )
                        .padding(horizontal = 4.dp)
                        .testTag("styles_multistyle_checkbox"),
                ) {
                    Checkbox(checked = multiStyleEnabled, onCheckedChange = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Multistyle", fontSize = 12.sp, color = HordeColors.TextSecondary)
                }
            }
            if (supportsTwoColumns) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = twoColumns,
                            role = Role.Checkbox,
                            onValueChange = onToggleTwoColumns,
                        )
                        .padding(horizontal = 4.dp)
                        .testTag("styles_two_columns_checkbox"),
                ) {
                    Checkbox(
                        checked = twoColumns,
                        onCheckedChange = null,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Columns", fontSize = 12.sp, color = HordeColors.TextSecondary)
                }
            }
            HordeIconButton(
                tooltip = "Reset all filters",
                enabled = hasActiveFilters,
                onClick = onResetFilters,
                wrapperModifier = Modifier.align(Alignment.CenterVertically),
                modifier = Modifier.testTag("styles_reset_filters_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = "Reset all filters",
                    tint = if (hasActiveFilters) HordeColors.TealPrimary else HordeColors.TextMuted.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StylesBrowserBody(
    filteredStyles: List<HordeStyle>,
    selectedStyleIds: List<String>,
    selectable: Boolean,
    multiStyleEnabled: Boolean,
    activeFilter: StylesPickerFilterState,
    availableCategories: List<String>,
    twoColumnsActive: Boolean,
    gridModifier: Modifier,
    onUpdateFilter: ((StylesPickerFilterState) -> StylesPickerFilterState) -> Unit,
    onSelect: (HordeStyle) -> Unit,
    onTapStyle: (HordeStyle) -> Unit,
) {
    ResponsiveSearchAndFilters(
        searchField = {
            PickerSearchField(
                query = activeFilter.query,
                placeholder = "Search name, model, tag, creator, or ID...",
                searchTestTag = "styles_search_input",
                clearTestTag = "styles_search_clear_button",
                onQueryChange = { next -> onUpdateFilter { it.copy(query = next) } },
            )
        },
        filterControls = {
            PickerFilterCheckbox(
                label = "Styles API",
                checked = activeFilter.filterApi,
                testTag = "styles_filter_api_checkbox",
                onCheckedChange = { checked -> onUpdateFilter { it.copy(filterApi = checked) } },
            )
            PickerFilterCheckbox(
                label = "Styles repo",
                checked = activeFilter.filterRepo,
                testTag = "styles_filter_repo_checkbox",
                onCheckedChange = { checked -> onUpdateFilter { it.copy(filterRepo = checked) } },
            )
            PickerCategoryDropdown(
                selectedCategory = activeFilter.selectedCategory,
                availableCategories = availableCategories,
                triggerTestTag = "styles_category_dropdown",
                onSelectCategory = { cat -> onUpdateFilter { it.copy(selectedCategory = cat) } },
            )
        },
    )

    val styleGridKeys = remember(filteredStyles) {
        val seen = HashMap<String, Int>(filteredStyles.size)
        filteredStyles.map { style ->
            val base = "${style.source}:${style.id}"
            val count = seen.getOrDefault(base, 0)
            seen[base] = count + 1
            if (count == 0) base else "$base#$count"
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(if (twoColumnsActive) 2 else 1),
        modifier = gridModifier
            .testTag(if (twoColumnsActive) "styles_picker_grid_2col" else "styles_picker_grid_1col"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(count = filteredStyles.size, key = { styleGridKeys[it] }) { idx ->
            val style = filteredStyles[idx]
            val active = selectable && style.id in selectedStyleIds
            val previews = style.previewImageUrls.ifEmpty {
                listOfNotNull(style.previewImageUrl)
            }
            val previewUrl = previews.firstOrNull()
            val hasPreview = previewUrl != null && style.id != "none"
            val sourceLabel = when {
                style.inApi && style.inRepo -> "Styles API · Repo"
                style.inApi -> "Styles API"
                style.inRepo -> "Styles repo"
                else -> style.source
            }
            val subtitle = buildList {
                add(sourceLabel)
                style.model?.let { add(it) }
                if (style.categories.isNotEmpty()) {
                    add(style.categories.take(2).joinToString(", "))
                }
            }.joinToString(" · ")
            val cardPadding = if (twoColumnsActive) 8.dp else 10.dp

            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (active) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                        RoundedCornerShape(10.dp),
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        onClickLabel = when {
                            selectable && active && multiStyleEnabled && style.id != "none" -> "Deselect ${style.name}"
                            selectable -> "Select ${style.name}"
                            else -> "Inspect ${style.name} details"
                        },
                    ) {
                        if (selectable) {
                            onSelect(style)
                        } else if (style.id != "none") {
                            onTapStyle(style)
                        }
                    }
                    .testTag("style_card_${style.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (hasPreview) 80.dp else Dp.Unspecified),
                ) {
                    if (hasPreview && previewUrl != null) {
                        AsyncImage(
                            model = previewUrl,
                            contentDescription = style.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("style_card_preview_bg_${style.id}"),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.52f),
                                            Color.Black.copy(alpha = 0.75f),
                                        ),
                                    ),
                                ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(cardPadding),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (style.id != "none") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(
                                                role = Role.Button,
                                                onClickLabel = "Inspect ${style.name} details",
                                                onClick = { onTapStyle(style) },
                                            )
                                            .padding(top = 4.dp, bottom = 4.dp, end = 6.dp)
                                            .testTag("style_name_button_${style.id}"),
                                    ) {
                                        OutlinedText(
                                            text = style.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (hasPreview) Color.White else HordeColors.TextPrimary,
                                            outlineColor = Color.Black,
                                            hasOutline = hasPreview,
                                            maxLines = if (twoColumnsActive) 2 else 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = "Inspect ${style.name}",
                                            tint = if (hasPreview) Color.White.copy(alpha = 0.9f) else HordeColors.TealSoft,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                } else {
                                    OutlinedText(
                                        text = style.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TextPrimary,
                                        outlineColor = Color.Black,
                                        hasOutline = false,
                                        maxLines = if (twoColumnsActive) 2 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                if (style.isUserCreated) {
                                    Text(
                                        text = "Yours",
                                        fontSize = 10.sp,
                                        color = HordeColors.TealSoft,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(HordeColors.TealContainer)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            OutlinedText(
                                text = subtitle,
                                fontSize = 11.sp,
                                color = if (hasPreview) Color.White.copy(alpha = 0.9f) else HordeColors.TextMuted,
                                outlineColor = Color.Black,
                                hasOutline = hasPreview,
                                maxLines = if (twoColumnsActive) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selectable) {
                            if (multiStyleEnabled && style.id != "none") {
                                Checkbox(
                                    checked = active,
                                    onCheckedChange = { onSelect(style) },
                                    modifier = Modifier.testTag("style_select_control_${style.id}"),
                                )
                            } else {
                                RadioButton(
                                    selected = active,
                                    onClick = { onSelect(style) },
                                    modifier = Modifier.testTag("style_select_control_${style.id}"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StyleInfoDialog(
    style: HordeStyle,
    onDismiss: () -> Unit,
) {
    var enlargedPreviewUrl by remember { mutableStateOf<String?>(null) }

    enlargedPreviewUrl?.let { url ->
        EnlargedPreviewDialog(
            title = style.name,
            previewUrl = url,
            onDismiss = { enlargedPreviewUrl = null },
        )
    }

    val sourceLabel = when {
        PseudoModels.isPseudoStyle(style) -> "Pseudo-model"
        style.inApi && style.inRepo -> "Styles API · Repo"
        style.inApi -> "Styles API"
        style.inRepo -> "Styles repo"
        else -> style.source
    }
    val previews = style.previewImageUrls.ifEmpty { listOfNotNull(style.previewImageUrl) }
    val parameterSummary = buildList {
        style.steps?.let { add("Steps: $it") }
        style.cfg?.let { add("CFG: $it") }
        style.sampler?.takeIf { it.isNotBlank() }?.let { add("Sampler: $it") }
        style.scheduler?.takeIf { it.isNotBlank() }?.let { add("Scheduler: $it") }
        style.clipSkip?.let { add("Clip skip: $it") }
        if (style.width != null && style.height != null) {
            add("Size: ${style.width} × ${style.height}")
        } else if (style.width != null) {
            add("Width: ${style.width}")
        } else if (style.height != null) {
            add("Height: ${style.height}")
        }
    }

    HordeModalDialog(
        modifier = Modifier.testTag("style_info_dialog"),
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = style.name,
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = sourceLabel,
                    color = HordeColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close style info",
                onClick = onDismiss,
                modifier = Modifier.testTag("style_info_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (previews.isNotEmpty() && style.id != "none") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("style_previews_horizontal_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    previews.forEachIndexed { idx, url ->
                        AsyncImage(
                            model = url,
                            contentDescription = "${style.name} preview $idx",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 160.dp, height = 130.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("style_preview_thumbnail_$idx")
                                .clickable { enlargedPreviewUrl = url },
                        )
                    }
                }
            }

            DetailRow(label = "Source", value = sourceLabel)
            style.creator?.takeIf { it.isNotBlank() }?.let {
                DetailRow(label = "Creator", value = it)
            }
            style.model?.takeIf { it.isNotBlank() }?.let {
                DetailRow(label = "Model", value = it)
            }
            if (style.categories.isNotEmpty()) {
                DetailRow(label = "Categories", value = style.categories.joinToString(", "))
            }
            if (style.promptTemplate.isNotBlank()) {
                DetailRow(label = "Prompt Template", value = style.promptTemplate, monospace = true)
            }
            style.negativeTemplate.takeIf { it.isNotBlank() && it != "{np}" }?.let {
                DetailRow(label = "Negative Prompt Template", value = it, monospace = true)
            }
            style.rawPromptTemplate?.takeIf { it.isNotBlank() && it != style.promptTemplate }?.let {
                DetailRow(label = "Raw Prompt Template", value = it, monospace = true)
            }
            if (parameterSummary.isNotEmpty()) {
                DetailRow(
                    label = "Style Parameters",
                    value = parameterSummary.joinToString(" · "),
                    monospace = true,
                )
            }
            if (style.lockedFields.isNotEmpty()) {
                DetailRow(
                    label = "Locked Fields",
                    value = style.lockedFields.joinToString(", ") { it.name },
                )
            }
        }
    }
}

data class CivitaiTabFilterState(
    val query: String = "",
    val allModels: Boolean = true,
    val groupIds: Set<String> = emptySet(),
    val nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
)

data class PreviewDetailTarget(
    val preview: CivitaiPreview,
    val modelId: Long,
    val modelVersionId: Long,
    val assetName: String,
    val versionLabel: String = "",
    val modelDescription: String = "",
    val versionDescription: String = "",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CivitaiSearchDialog(
    tab: String,
    loras: List<AttachedLora>,
    tis: List<AttachedTi>,
    favorites: List<AssetFavorite> = emptyList(),
    attachedLoraIds: Set<Long> = emptySet(),
    attachedTiIds: Set<Long> = emptySet(),
    loading: Boolean,
    loraFilterState: CivitaiTabFilterState? = null,
    onLoraFilterStateChange: ((CivitaiTabFilterState) -> Unit)? = null,
    tiFilterState: CivitaiTabFilterState? = null,
    onTiFilterStateChange: ((CivitaiTabFilterState) -> Unit)? = null,
    favNsfwFilter: TriStateNsfwFilter? = null,
    onFavNsfwFilterChange: ((TriStateNsfwFilter) -> Unit)? = null,
    onSearchLoras: (String, Boolean, Set<String>, TriStateNsfwFilter) -> Unit,
    onSearchTis: (String, Boolean, Set<String>, TriStateNsfwFilter) -> Unit,
    onSelectLora: (AttachedLora) -> Unit,
    onSelectTi: (AttachedTi) -> Unit,
    onToggleFavoriteLora: (AttachedLora) -> Unit = {},
    onToggleFavoriteTi: (AttachedTi) -> Unit = {},
    onApplyFavorite: (AssetFavorite) -> Unit = {},
    onViewFavoriteDetails: (AssetFavorite) -> Unit = {},
    onEditFavorite: (AssetFavorite) -> Unit = {},
    onRemoveFavorite: (AssetFavorite) -> Unit = {},
    onMoveFavorite: (String, Int) -> Unit = { _, _ -> },
    onOpenPreview: (PreviewDetailTarget) -> Unit = {},
    onOpenCivitaiUrl: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var activeTab by remember(tab) { mutableStateOf(tab) }
    var internalLoraFilter by remember { mutableStateOf(loraFilterState ?: CivitaiTabFilterState()) }
    var internalTiFilter by remember { mutableStateOf(tiFilterState ?: CivitaiTabFilterState()) }
    var internalFavNsfwFilter by remember { mutableStateOf(favNsfwFilter ?: TriStateNsfwFilter.BOTH) }
    var favQuery by remember { mutableStateOf("") }
    var favFilterType by remember { mutableStateOf<AssetFavoriteType?>(null) }
    var dropdownOpen by remember { mutableStateOf(false) }

    val activeLoraFilter = loraFilterState ?: internalLoraFilter
    val activeTiFilter = tiFilterState ?: internalTiFilter
    val activeFavNsfwFilter = favNsfwFilter ?: internalFavNsfwFilter

    fun updateLoraFilter(next: CivitaiTabFilterState) {
        internalLoraFilter = next
        onLoraFilterStateChange?.invoke(next)
    }

    fun updateTiFilter(next: CivitaiTabFilterState) {
        internalTiFilter = next
        onTiFilterStateChange?.invoke(next)
    }

    fun updateFavNsfwFilter(next: TriStateNsfwFilter) {
        internalFavNsfwFilter = next
        onFavNsfwFilterChange?.invoke(next)
    }

    val currentFilter = if (activeTab == "lora") activeLoraFilter else activeTiFilter
    val groups = if (activeTab == "lora") HordeConstants.CIVITAI_LORA_GROUPS else HordeConstants.CIVITAI_TI_GROUPS

    fun triggerSearchForTab(
        targetTab: String = activeTab,
        filterOverride: CivitaiTabFilterState? = null,
    ) {
        when (targetTab) {
            "lora" -> {
                val f = filterOverride ?: activeLoraFilter
                onSearchLoras(f.query, f.allModels, f.groupIds, f.nsfwFilter)
            }
            "ti" -> {
                val f = filterOverride ?: activeTiFilter
                onSearchTis(f.query, f.allModels, f.groupIds, f.nsfwFilter)
            }
        }
    }

    LaunchedEffect(activeTab) {
        if (activeTab == "lora" || activeTab == "ti") {
            triggerSearchForTab(activeTab)
        }
    }

    val filteredFavorites = remember(favorites, favQuery, favFilterType, activeFavNsfwFilter) {
        AssetFavoritePolicy.filterFavorites(
            favorites = favorites,
            typeFilter = favFilterType,
            nsfwFilter = activeFavNsfwFilter,
            query = favQuery,
        )
    }

    val activeModelFilterLabel = remember(currentFilter.allModels, currentFilter.groupIds, groups) {
        if (currentFilter.allModels || currentFilter.groupIds.isEmpty()) {
            "All models"
        } else {
            val selectedLabels = groups.filter { it.id in currentFilter.groupIds }.map { it.label }
            when {
                selectedLabels.isEmpty() -> "${currentFilter.groupIds.size} model filter(s)"
                selectedLabels.size <= 2 -> selectedLabels.joinToString(", ")
                else -> "${selectedLabels.size} model filters"
            }
        }
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when (activeTab) {
                        "lora" -> "Find LoRA"
                        "ti" -> "Find Embedding"
                        else -> "Favorite LoRAs & Embeddings"
                    },
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToggleChipButton(
                        text = "LoRAs",
                        selected = activeTab == "lora",
                        onClick = { activeTab = "lora" },
                    )
                    ToggleChipButton(
                        text = "Embeddings",
                        selected = activeTab == "ti",
                        onClick = { activeTab = "ti" },
                    )
                    ToggleChipButton(
                        text = "Favorites (${favorites.size})",
                        selected = activeTab == "favorites",
                        onClick = { activeTab = "favorites" },
                    )
                }
            }
        },
        footer = {
            HordeTextButton(tooltip = "Close", onClick = onDismiss) { Text("Close") }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val fieldValue = if (activeTab == "favorites") favQuery else currentFilter.query
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { next ->
                    when (activeTab) {
                        "favorites" -> favQuery = next
                        "lora" -> updateLoraFilter(activeLoraFilter.copy(query = next))
                        else -> updateTiFilter(activeTiFilter.copy(query = next))
                    }
                },
                singleLine = true,
                placeholder = {
                    Text(if (activeTab == "favorites") "Filter favorites..." else "Name or ID...")
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = if (activeTab == "favorites") ImeAction.Done else ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (activeTab != "favorites") triggerSearchForTab(activeTab)
                    },
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("civitai_search_input")
                    .onPreviewKeyEvent { ev ->
                        if (activeTab != "favorites" &&
                            ev.type == KeyEventType.KeyUp &&
                            (ev.key == Key.Enter || ev.key == Key.NumPadEnter)
                        ) {
                            triggerSearchForTab(activeTab)
                            true
                        } else {
                            false
                        }
                    },
            )
            if (activeTab != "favorites") {
                HordeButton(
                    tooltip = "Search Civitai",
                    onClick = { triggerSearchForTab(activeTab) },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                    modifier = Modifier.testTag("civitai_search_go_button"),
                ) {
                    Text("Go", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (activeTab == "favorites") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ToggleChipButton(
                    text = "All",
                    selected = favFilterType == null,
                    onClick = { favFilterType = null },
                )
                ToggleChipButton(
                    text = "LoRAs",
                    selected = favFilterType == AssetFavoriteType.LORA,
                    onClick = { favFilterType = AssetFavoriteType.LORA },
                )
                ToggleChipButton(
                    text = "Embeddings",
                    selected = favFilterType == AssetFavoriteType.TEXTUAL_INVERSION,
                    onClick = { favFilterType = AssetFavoriteType.TEXTUAL_INVERSION },
                )
                TriStateNsfwFilter.entries.forEach { nsfwOpt ->
                    ToggleChipButton(
                        text = nsfwOpt.label,
                        selected = activeFavNsfwFilter == nsfwOpt,
                        modifier = Modifier.testTag("civitai_fav_nsfw_filter_${nsfwOpt.storageKey}"),
                        onClick = { updateFavNsfwFilter(nsfwOpt) },
                    )
                }
            }
        } else {
            // Multi-select base model filter dropdown with "All models" bypass checkbox
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(HordeColors.SubCardSurface)
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { dropdownOpen = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("civitai_model_filter_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activeModelFilterLabel,
                        fontSize = 12.sp,
                        color = HordeColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Outlined.ArrowDropDown, null, tint = HordeColors.TextMuted)
                }
                DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = currentFilter.allModels,
                                    onCheckedChange = { checked ->
                                        val updated = currentFilter.copy(
                                            allModels = checked,
                                            groupIds = if (checked) emptySet() else currentFilter.groupIds,
                                        )
                                        if (activeTab == "lora") updateLoraFilter(updated) else updateTiFilter(updated)
                                    },
                                )
                                Text("All models (disable filter)")
                            }
                        },
                        onClick = {
                            val next = !currentFilter.allModels
                            val updated = currentFilter.copy(
                                allModels = next,
                                groupIds = if (next) emptySet() else currentFilter.groupIds,
                            )
                            if (activeTab == "lora") updateLoraFilter(updated) else updateTiFilter(updated)
                        },
                    )
                    HorizontalDivider()
                    groups.forEach { g ->
                        val checked = g.id in currentFilter.groupIds
                        DropdownMenuItem(
                            enabled = !currentFilter.allModels,
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked && !currentFilter.allModels,
                                        enabled = !currentFilter.allModels,
                                        onCheckedChange = {
                                            if (!currentFilter.allModels) {
                                                val nextGroups = if (checked) currentFilter.groupIds - g.id else currentFilter.groupIds + g.id
                                                val updated = currentFilter.copy(groupIds = nextGroups)
                                                if (activeTab == "lora") updateLoraFilter(updated) else updateTiFilter(updated)
                                            }
                                        },
                                    )
                                    Text(g.label, fontSize = 12.sp)
                                }
                            },
                            onClick = {
                                if (!currentFilter.allModels) {
                                    val nextGroups = if (checked) currentFilter.groupIds - g.id else currentFilter.groupIds + g.id
                                    val updated = currentFilter.copy(groupIds = nextGroups)
                                    if (activeTab == "lora") updateLoraFilter(updated) else updateTiFilter(updated)
                                }
                            },
                        )
                    }
                }
            }

            // Tri-state NSFW filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Safety:", fontSize = 11.sp, color = HordeColors.TextMuted)
                TriStateNsfwFilter.entries.forEach { nsfwOpt ->
                    ToggleChipButton(
                        text = nsfwOpt.label,
                        selected = currentFilter.nsfwFilter == nsfwOpt,
                        modifier = Modifier.testTag("civitai_nsfw_filter_${nsfwOpt.storageKey}"),
                        onClick = {
                            val updated = currentFilter.copy(nsfwFilter = nsfwOpt)
                            if (activeTab == "lora") updateLoraFilter(updated) else updateTiFilter(updated)
                            triggerSearchForTab(activeTab, updated)
                        },
                    )
                }
            }
        }

        if (activeTab != "favorites" && loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (activeTab) {
                    "favorites" -> {
                        if (filteredFavorites.isEmpty()) {
                            item(key = "empty_favs") {
                                Surface(
                                    color = HordeColors.SubCardSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                                ) {
                                    Text(
                                        text = if (favorites.isEmpty()) {
                                            "No favorite LoRAs or embeddings yet. Tap the star icon on any asset to save it here."
                                        } else {
                                            "No favorites match the current filter."
                                        },
                                        fontSize = 12.sp,
                                        color = HordeColors.TextMuted,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        } else {
                            val canReorder = favFilterType == null && favQuery.isBlank() && activeFavNsfwFilter == TriStateNsfwFilter.BOTH
                            items(filteredFavorites.size, key = { idx -> filteredFavorites[idx].id }) { idx ->
                                val fav = filteredFavorites[idx]
                                val available = AssetFavoritePolicy.isAvailableInCatalog(fav, loras, tis)
                                val isSelected = when (fav) {
                                    is AssetFavorite.Lora -> fav.modelId in attachedLoraIds
                                    is AssetFavorite.TextualInversion -> fav.modelId in attachedTiIds
                                }
                                val canViewDetails = fav.modelId > 0L || fav.modelVersionId > 0L
                                Surface(
                                    color = HordeColors.SubCardSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            when {
                                                !available -> HordeColors.RoseText.copy(alpha = 0.6f)
                                                isSelected -> HordeColors.TealPrimary
                                                else -> HordeColors.BorderSubtle
                                            },
                                            RoundedCornerShape(10.dp),
                                        ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable(enabled = canViewDetails) { onViewFavoriteDetails(fav) }
                                                    .padding(end = 4.dp)
                                                    .testTag("favorite_card_info_${fav.id}"),
                                            ) {
                                                Text(
                                                    text = fav.name,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = HordeColors.TextPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val typeLabel = if (fav.type == AssetFavoriteType.LORA) "LoRA" else "Embedding"
                                                val statusBits = buildList {
                                                    add(typeLabel)
                                                    if (fav.isNsfw) add("NSFW")
                                                    if (fav.assetName.isNotBlank() && fav.assetName != fav.name) {
                                                        add(fav.assetName)
                                                    }
                                                    if (isSelected) add("Selected")
                                                    if (!available) add("Unavailable")
                                                }
                                                Text(
                                                    text = statusBits.joinToString(" · "),
                                                    fontSize = 11.sp,
                                                    color = if (!available) HordeColors.RoseText else HordeColors.TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val metaText = when (fav) {
                                                    is AssetFavorite.Lora ->
                                                        "M ${NumberFormatters.formatFixed(fav.strengthModel, 2)} · C ${NumberFormatters.formatFixed(fav.strengthClip, 2)} · #${fav.modelId} · v${fav.modelVersionId}"
                                                    is AssetFavorite.TextualInversion ->
                                                        "W ${NumberFormatters.formatFixed(fav.strength, 2)} · #${fav.modelId}${if (fav.triggerText.isNotBlank()) " · ${fav.triggerText}" else ""}"
                                                }
                                                Text(
                                                    text = metaText,
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = HordeColors.TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            HordeIconButton(
                                                tooltip = "View ${fav.name} details",
                                                enabled = canViewDetails,
                                                onClick = { onViewFavoriteDetails(fav) },
                                                modifier = Modifier.testTag("favorite_view_details_${fav.id}"),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Info,
                                                    contentDescription = "View ${fav.name} details",
                                                    tint = if (canViewDetails) HordeColors.TealSoft else HordeColors.TextMuted,
                                                )
                                            }
                                            if (canReorder) {
                                                Column {
                                                    HordeIconButton(
                                                        tooltip = "Move favorite up",
                                                        onClick = { onMoveFavorite(fav.id, -1) },
                                                        enabled = idx > 0,
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.ArrowUpward, "Move favorite up", modifier = Modifier.size(16.dp))
                                                    }
                                                    HordeIconButton(
                                                        tooltip = "Move favorite down",
                                                        onClick = { onMoveFavorite(fav.id, 1) },
                                                        enabled = idx < filteredFavorites.lastIndex,
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.ArrowDownward, "Move favorite down", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            HordeButton(
                                                tooltip = if (available) "Apply favorite to current draft" else "Unavailable",
                                                onClick = { onApplyFavorite(fav) },
                                                enabled = available,
                                                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                                                wrapperModifier = Modifier.weight(1f),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = if (available) "Apply favorite" else "Unavailable",
                                                    color = HordeColors.OnPrimaryInk,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                            HordeIconButton(
                                                tooltip = "Open ${fav.name} on Civitai",
                                                onClick = {
                                                    val url = fav.sourceUrl.ifBlank {
                                                        CivitaiModelHelper.modelUrl(fav.modelId, fav.modelVersionId)
                                                    }
                                                    onOpenCivitaiUrl(url)
                                                },
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Outlined.OpenInNew,
                                                    contentDescription = "Open ${fav.name} on Civitai",
                                                    tint = HordeColors.TextSecondary,
                                                )
                                            }
                                            HordeIconButton(tooltip = "Edit favorite", onClick = { onEditFavorite(fav) }) {
                                                Icon(Icons.Outlined.Edit, "Edit favorite", tint = HordeColors.TealSoft)
                                            }
                                            HordeIconButton(tooltip = "Remove favorite", onClick = { onRemoveFavorite(fav) }) {
                                                Icon(Icons.Outlined.Delete, "Remove favorite", tint = HordeColors.RoseText)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "lora" -> {
                        items(loras, key = { it.modelId }) { item ->
                            val isFav = favorites.any {
                                it.type == AssetFavoriteType.LORA &&
                                    it.modelId == item.modelId &&
                                    it.modelVersionId == item.modelVersionId
                            }
                            val sizeRange = CivitaiModelHelper.formatMinMaxSizes(item.versions)
                            val hasOversized = item.versions.any { CivitaiModelHelper.isOversized(it.sizeKb) } ||
                                CivitaiModelHelper.isOversized(item.selectedVersion?.sizeKb)
                            val showMatureInThumb = activeLoraFilter.nsfwFilter == TriStateNsfwFilter.NSFW ||
                                activeLoraFilter.nsfwFilter == TriStateNsfwFilter.BOTH
                            val thumbs = item.previewsForSelectedVersion()
                                .filter { showMatureInThumb || !it.isMature }
                                .take(3)

                            Surface(
                                color = HordeColors.SubCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (hasOversized) HordeColors.AmberZone.copy(alpha = 0.5f) else HordeColors.BorderSubtle,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable { onSelectLora(item) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = item.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = HordeColors.TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${item.baseModel} · #${item.modelId} · v${item.modelVersionId}",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HordeColors.TextMuted,
                                            )
                                            if (sizeRange != null || hasOversized) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    if (sizeRange != null) {
                                                        Text(
                                                            text = "Size: $sizeRange",
                                                            fontSize = 10.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = if (hasOversized) HordeColors.AmberText else HordeColors.TextSecondary,
                                                        )
                                                    }
                                                    if (hasOversized) {
                                                        Text(
                                                            text = ">400 MB",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = HordeColors.AmberText,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(HordeColors.AmberZone.copy(alpha = 0.16f))
                                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        HordeIconButton(
                                            tooltip = "Open ${item.name} on Civitai",
                                            onClick = {
                                                onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(item.modelId, item.modelVersionId))
                                            },
                                            modifier = Modifier.testTag("civitai_open_lora_${item.modelId}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                                contentDescription = "Open ${item.name} on Civitai",
                                                tint = HordeColors.TextSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        HordeIconButton(
                                            tooltip = if (isFav) "Remove favorite" else "Add to favorites",
                                            onClick = { onToggleFavoriteLora(item) },
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                                contentDescription = if (isFav) "Remove favorite" else "Add to favorites",
                                                tint = if (isFav) HordeColors.TealPrimary else HordeColors.TextMuted,
                                            )
                                        }
                                    }

                                    if (thumbs.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            thumbs.forEachIndexed { idx, p ->
                                                AsyncImage(
                                                    model = p.url,
                                                    contentDescription = "Preview for ${item.name}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(width = 64.dp, height = 80.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                                                        .testTag("civitai_preview_thumb_${item.modelId}_$idx")
                                                        .clickable {
                                                            onOpenPreview(
                                                                PreviewDetailTarget(
                                                                    preview = p,
                                                                    modelId = item.modelId,
                                                                    modelVersionId = item.modelVersionId,
                                                                    assetName = item.name,
                                                                    versionLabel = item.versionName,
                                                                    modelDescription = item.description,
                                                                    versionDescription = item.selectedVersion?.description.orEmpty(),
                                                                ),
                                                            )
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        items(tis, key = { it.modelId }) { item ->
                            val isFav = favorites.any {
                                it.type == AssetFavoriteType.TEXTUAL_INVERSION &&
                                    it.modelId == item.modelId &&
                                    it.modelVersionId == item.modelVersionId
                            }
                            val showMatureInThumb = activeTiFilter.nsfwFilter == TriStateNsfwFilter.NSFW ||
                                activeTiFilter.nsfwFilter == TriStateNsfwFilter.BOTH
                            val thumbs = item.previewsForDisplay()
                                .filter { showMatureInThumb || !it.isMature }
                                .take(3)

                            Surface(
                                color = HordeColors.SubCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { onSelectTi(item) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = item.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = HordeColors.TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${item.baseModel} · #${item.modelId}",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HordeColors.TextMuted,
                                            )
                                            if (item.versions.size > 1) {
                                                Text(
                                                    text = "${item.versions.size} versions on Civitai · AI Horde uses model ID",
                                                    fontSize = 10.sp,
                                                    color = HordeColors.TealSoft,
                                                )
                                            }
                                        }
                                        HordeIconButton(
                                            tooltip = "Open ${item.name} on Civitai",
                                            onClick = { onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(item.modelId)) },
                                            modifier = Modifier.testTag("civitai_open_ti_${item.modelId}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                                contentDescription = "Open ${item.name} on Civitai",
                                                tint = HordeColors.TextSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        HordeIconButton(
                                            tooltip = if (isFav) "Remove favorite" else "Add to favorites",
                                            onClick = { onToggleFavoriteTi(item) },
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                                contentDescription = if (isFav) "Remove favorite" else "Add to favorites",
                                                tint = if (isFav) HordeColors.TealPrimary else HordeColors.TextMuted,
                                            )
                                        }
                                    }

                                    if (thumbs.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            thumbs.forEachIndexed { idx, p ->
                                                AsyncImage(
                                                    model = p.url,
                                                    contentDescription = "Preview for ${item.name}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(width = 64.dp, height = 80.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                                                        .testTag("civitai_ti_preview_thumb_${item.modelId}_$idx")
                                                        .clickable {
                                                            onOpenPreview(
                                                                PreviewDetailTarget(
                                                                    preview = p,
                                                                    modelId = item.modelId,
                                                                    modelVersionId = item.modelVersionId,
                                                                    assetName = item.name,
                                                                    versionLabel = item.versionLabel,
                                                                    modelDescription = item.description,
                                                                    versionDescription = item.selectedVersion?.description.orEmpty(),
                                                                ),
                                                            )
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditAssetFavoriteDialog(
    favorite: AssetFavorite,
    isAvailable: Boolean = favorite.isAvailable,
    onViewDetails: ((AssetFavorite) -> Unit)? = null,
    onSave: (AssetFavorite) -> Unit,
    onRemove: (AssetFavorite) -> Unit,
    onDismiss: () -> Unit,
) {
    var displayName by remember(favorite) { mutableStateOf(favorite.name) }
    var isNsfw by remember(favorite) { mutableStateOf(favorite.isNsfw) }
    var strengthModel by remember(favorite) {
        mutableStateOf(
            when (favorite) {
                is AssetFavorite.Lora -> favorite.strengthModel
                is AssetFavorite.TextualInversion -> favorite.strength
            },
        )
    }
    var strengthClip by remember(favorite) {
        mutableStateOf(
            when (favorite) {
                is AssetFavorite.Lora -> favorite.strengthClip
                is AssetFavorite.TextualInversion -> 1.0f
            },
        )
    }
    var triggerText by remember(favorite) {
        mutableStateOf(
            when (favorite) {
                is AssetFavorite.TextualInversion -> favorite.triggerText
                is AssetFavorite.Lora -> ""
            },
        )
    }

    val nameError = if (displayName.trim().isEmpty()) "Display name cannot be empty or whitespace" else null
    val weightError = when {
        !AssetFavoritePolicy.isWeightValid(strengthModel) ->
            "Weight must be between ${SliderMath.STRENGTH_SLIDER_MIN} and ${SliderMath.STRENGTH_SLIDER_MAX}"
        favorite is AssetFavorite.Lora && !AssetFavoritePolicy.isWeightValid(strengthClip) ->
            "CLIP weight must be between ${SliderMath.STRENGTH_SLIDER_MIN} and ${SliderMath.STRENGTH_SLIDER_MAX}"
        else -> null
    }
    val canSave = nameError == null && weightError == null

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Edit favorite",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
                HordeIconButton(tooltip = "Close", onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
            }
        },
        footer = {
            HordeTextButton(tooltip = "Remove favorite", onClick = { onRemove(favorite) }) {
                Text("Remove favorite", color = HordeColors.RoseText)
            }
            Spacer(Modifier.weight(1f))
            HordeOutlinedButton(tooltip = "Cancel", onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Save changes",
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = {
                    val updated = when (favorite) {
                        is AssetFavorite.Lora -> favorite.copy(
                            name = displayName.trim(),
                            strengthModel = strengthModel,
                            strengthClip = strengthClip,
                            isNsfw = isNsfw,
                        )
                        is AssetFavorite.TextualInversion -> favorite.copy(
                            name = displayName.trim(),
                            strength = strengthModel,
                            triggerText = triggerText.trim(),
                            isNsfw = isNsfw,
                        )
                    }
                    onSave(updated)
                },
            ) {
                Text("Save", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Asset: ${favorite.assetName.ifBlank { favorite.name }} (#${favorite.modelId}${if (favorite.modelVersionId > 0) " · v${favorite.modelVersionId}" else ""})",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextMuted,
            )
            val canViewDetails = onViewDetails != null && (favorite.modelId > 0L || favorite.modelVersionId > 0L)
            if (canViewDetails) {
                HordeOutlinedButton(
                    tooltip = if (favorite.type == AssetFavoriteType.LORA) {
                        "Open LoRA details viewer"
                    } else {
                        "Open embedding details viewer"
                    },
                    onClick = { onViewDetails?.invoke(favorite) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_favorite_view_details_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "View details",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (!isAvailable) {
                Surface(
                    color = HordeColors.RoseText.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "This saved asset or version is currently unavailable. Saved settings are preserved and will not be replaced automatically.",
                        fontSize = 11.sp,
                        color = HordeColors.RoseText,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Favorite display name") },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err, color = HordeColors.RoseText) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { isNsfw = !isNsfw },
            ) {
                Checkbox(checked = isNsfw, onCheckedChange = { isNsfw = it })
                Text("Mark favorite as NSFW", fontSize = 12.sp, color = HordeColors.TextSecondary)
            }

            LogFloatSliderRow(
                label = if (favorite is AssetFavorite.Lora) "Preferred model weight" else "Preferred weight",
                value = strengthModel,
                sliderPosition = SliderMath.strengthToSlider(
                    value = strengthModel,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                onSliderChange = { pos ->
                    strengthModel = SliderMath.sliderToStrength(
                        t = pos,
                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                    )
                },
                onManualChange = { v -> strengthModel = v },
                decimals = 2,
                zone = SliderMath.strengthZone(
                    value = strengthModel,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                enabled = true,
            )

            if (favorite is AssetFavorite.Lora) {
                LogFloatSliderRow(
                    label = "Preferred CLIP weight",
                    value = strengthClip,
                    sliderPosition = SliderMath.strengthToSlider(
                        value = strengthClip,
                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                    ),
                    onSliderChange = { pos ->
                        strengthClip = SliderMath.sliderToStrength(
                            t = pos,
                            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                        )
                    },
                    onManualChange = { v -> strengthClip = v },
                    decimals = 2,
                    zone = SliderMath.strengthZone(
                        value = strengthClip,
                        suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                        suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                    ),
                    enabled = true,
                )
            } else if (favorite is AssetFavorite.TextualInversion) {
                OutlinedTextField(
                    value = triggerText,
                    onValueChange = { triggerText = it },
                    label = { Text("Trigger / invocation text") },
                    placeholder = { Text("(embedding:${favorite.modelId}:1.00)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (weightError != null) {
                Text(
                    text = weightError,
                    fontSize = 11.sp,
                    color = HordeColors.RoseText,
                )
            }
        }
    }
}

@Composable
internal fun AssetDescriptionCard(
    versionDescription: String,
    modelDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    if (versionDescription.isBlank() && modelDescription.isBlank()) return
    val hasDistinctModelDesc = modelDescription.isNotBlank() && modelDescription != versionDescription
    val showSectionLabels = versionDescription.isNotBlank() && hasDistinctModelDesc
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (versionDescription.isNotBlank()) {
                if (showSectionLabels) {
                    Text(
                        text = "Version description",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                }
                Text(
                    text = versionDescription,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = HordeColors.TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTag}_version"),
                )
            }
            if (hasDistinctModelDesc) {
                if (showSectionLabels) {
                    Text(
                        text = "Model description",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                }
                Text(
                    text = modelDescription,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = HordeColors.TextMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTag}_model"),
                )
            }
        }
    }
}

@Composable
fun LoraDetailDialog(
    lora: AttachedLora,
    selectedModels: List<String>,
    isFavorite: Boolean = false,
    confirmLabel: String = "Add LoRA",
    defaultIncludeMaturePreviews: Boolean = false,
    onToggleFavorite: (AttachedLora) -> Unit = {},
    onAttachOrSave: (AttachedLora) -> Unit,
    onInsertPrompt: (List<String>) -> Unit,
    onInsertNegative: (List<String>) -> Unit,
    onOpenPreview: (PreviewDetailTarget) -> Unit = {},
    onOpenCivitaiUrl: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var draft by remember(lora.id, lora.modelId, lora.modelVersionId) { mutableStateOf(lora) }
    LaunchedEffect(
        lora.name,
        lora.modelId,
        lora.versionName,
        lora.versions,
        lora.previews,
        lora.description,
        lora.trainedWords,
    ) {
        if (lora.versions.size > draft.versions.size ||
            (draft.previews.isEmpty() && lora.previews.isNotEmpty()) ||
            (draft.description.isBlank() && lora.description.isNotBlank()) ||
            (draft.trainedWords.isEmpty() && lora.trainedWords.isNotEmpty()) ||
            (draft.baseModel.isBlank() && lora.baseModel.isNotBlank()) ||
            (draft.modelId <= 0L && lora.modelId > 0L) ||
            ((draft.name.isBlank() || draft.name.toLongOrNull() != null) && lora.name.isNotBlank() && lora.name.toLongOrNull() == null)
        ) {
            draft = draft.copy(
                modelId = if (draft.modelId > 0L) draft.modelId else lora.modelId,
                name = if (draft.name.isBlank() || draft.name.toLongOrNull() != null) lora.name else draft.name,
                versionName = if (draft.versionName.isBlank() || draft.versionName.startsWith("v${draft.modelVersionId}")) lora.versionName else draft.versionName,
                versions = lora.versions.ifEmpty { draft.versions },
                previews = lora.previews.ifEmpty { draft.previews },
                description = draft.description.ifBlank { lora.description },
                trainedWords = draft.trainedWords.ifEmpty { lora.trainedWords },
                baseModel = draft.baseModel.ifBlank { lora.baseModel },
            )
        }
    }
    var includeMaturePreviews by remember(lora.id, lora.modelId, defaultIncludeMaturePreviews) {
        mutableStateOf(defaultIncludeMaturePreviews || lora.isNsfw)
    }
    var versionMenuOpen by remember { mutableStateOf(false) }
    var acknowledgedOversizedVersionId by remember(lora.id, lora.modelId) { mutableStateOf<Long?>(null) }
    var pendingOversizedVersion by remember { mutableStateOf<CivitaiVersion?>(null) }
    var confirmSubmitOversized by remember { mutableStateOf(false) }

    val selectedVersion = draft.selectedVersion
    val activeVersionSizeLabel = CivitaiModelHelper.formatFileSize(selectedVersion?.sizeKb)
    val activeIsOversized = CivitaiModelHelper.isOversized(selectedVersion?.sizeKb)
    val versionPreviews = draft.previewsForSelectedVersion()
    val visiblePreviews = versionPreviews.filter { includeMaturePreviews || !it.isMature }

    val cleanVersionDesc = remember(selectedVersion?.description) {
        CivitaiModelHelper.formatDescription(selectedVersion?.description)
    }
    val cleanModelDesc = remember(draft.description) {
        CivitaiModelHelper.formatDescription(draft.description)
    }

    fun applyVersionSelection(v: CivitaiVersion) {
        draft = draft.copy(
            modelVersionId = v.id,
            versionName = v.name,
            baseModel = v.baseModel,
            trainedWords = v.trainedWords.ifEmpty { draft.trainedWords },
            useModelId = false,
        )
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = draft.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                HordeIconButton(
                    tooltip = "Open ${draft.name} on Civitai",
                    onClick = { onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(draft.modelId, draft.modelVersionId)) },
                    modifier = Modifier.testTag("lora_detail_open_civitai"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Open ${draft.name} on Civitai",
                        tint = HordeColors.TextSecondary,
                    )
                }
                HordeIconButton(
                    tooltip = if (isFavorite) "Remove favorite" else "Add to favorites",
                    onClick = { onToggleFavorite(draft) },
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                        tint = if (isFavorite) HordeColors.TealPrimary else HordeColors.TextMuted,
                    )
                }
                HordeIconButton(tooltip = "Close", onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
            }
        },
        footer = {
            HordeOutlinedButton(tooltip = "Cancel", onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Confirm LoRA settings",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                modifier = Modifier.testTag("lora_detail_confirm_button"),
                onClick = {
                    if (activeIsOversized && acknowledgedOversizedVersionId != draft.modelVersionId) {
                        confirmSubmitOversized = true
                    } else {
                        onAttachOrSave(draft)
                    }
                },
            ) {
                Text(confirmLabel, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Previews (${visiblePreviews.size})", fontSize = 12.sp, color = HordeColors.TextMuted)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { includeMaturePreviews = !includeMaturePreviews },
                ) {
                    Checkbox(checked = includeMaturePreviews, onCheckedChange = { includeMaturePreviews = it })
                    Text("Include mature previews", fontSize = 11.sp, color = HordeColors.TextSecondary)
                }
            }

            if (visiblePreviews.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visiblePreviews.forEachIndexed { idx, p ->
                        AsyncImage(
                            model = p.url,
                            contentDescription = "Preview for ${draft.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 120.dp, height = 150.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                .testTag("lora_detail_preview_$idx")
                                .clickable {
                                    onOpenPreview(
                                        PreviewDetailTarget(
                                            preview = p,
                                            modelId = draft.modelId,
                                            modelVersionId = draft.modelVersionId,
                                            assetName = draft.name,
                                            versionLabel = draft.versionName,
                                            modelDescription = draft.description,
                                            versionDescription = selectedVersion?.description.orEmpty(),
                                        ),
                                    )
                                },
                        )
                    }
                }
            } else {
                Text(
                    text = "No previews available for this version.",
                    fontSize = 11.sp,
                    color = HordeColors.TextMuted,
                )
            }

            // Active version summary + size
            val sizeSuffix = activeVersionSizeLabel?.let { " · $it" } ?: ""
            val versionSummary = if (draft.useModelId && draft.modelId > 0L) {
                "Model ID: ${draft.modelId} (${draft.baseModel})$sizeSuffix"
            } else {
                "Version: ${draft.versionName} (${draft.baseModel}) · v${draft.modelVersionId}$sizeSuffix"
            }
            Text(
                text = versionSummary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = if (activeIsOversized) HordeColors.AmberText else HordeColors.TextSecondary,
            )

            if (activeIsOversized) {
                Surface(
                    color = HordeColors.AmberZone.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Warning,
                            contentDescription = null,
                            tint = HordeColors.AmberText,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Over 400 MB${activeVersionSizeLabel?.let { " ($it)" } ?: ""}. Official AI Horde workers may not download oversized LoRAs.",
                            fontSize = 11.sp,
                            color = HordeColors.AmberText,
                        )
                    }
                }
            }

            // Version selector: only shown when multiple versions exist
            if (draft.versions.size > 1) {
                Box {
                    HordeOutlinedButton(
                        tooltip = "Switch LoRA version",
                        onClick = { versionMenuOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lora_version_picker_button"),
                    ) {
                        Text(
                            text = "Switch version (${draft.versions.size}): ${draft.versionName} · v${draft.modelVersionId}$sizeSuffix",
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    DropdownMenu(expanded = versionMenuOpen, onDismissRequest = { versionMenuOpen = false }) {
                        draft.versions.forEach { v ->
                            val vSize = CivitaiModelHelper.formatFileSize(v.sizeKb)
                            val vOversized = CivitaiModelHelper.isOversized(v.sizeKb)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = buildString {
                                            append("${v.name} · v${v.id}")
                                            if (vSize != null) append(" · $vSize")
                                            if (vOversized) append(" (>400 MB)")
                                        },
                                        fontSize = 12.sp,
                                        color = if (vOversized) HordeColors.AmberText else HordeColors.TextPrimary,
                                    )
                                },
                                onClick = {
                                    versionMenuOpen = false
                                    if (vOversized && acknowledgedOversizedVersionId != v.id) {
                                        pendingOversizedVersion = v
                                    } else {
                                        applyVersionSelection(v)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            AssetDescriptionCard(
                versionDescription = cleanVersionDesc,
                modelDescription = cleanModelDesc,
                testTag = "lora_detail_description",
            )

            LogFloatSliderRow(
                label = "Model weight",
                value = draft.strengthModel,
                sliderPosition = SliderMath.strengthToSlider(
                    value = draft.strengthModel,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                onSliderChange = { pos ->
                    draft = draft.copy(
                        strengthModel = SliderMath.sliderToStrength(
                            t = pos,
                            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                        ),
                    )
                },
                onManualChange = { v -> draft = draft.copy(strengthModel = v) },
                decimals = 2,
                zone = SliderMath.strengthZone(
                    value = draft.strengthModel,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                enabled = true,
            )

            LogFloatSliderRow(
                label = "Clip weight",
                value = draft.strengthClip,
                sliderPosition = SliderMath.strengthToSlider(
                    value = draft.strengthClip,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                onSliderChange = { pos ->
                    draft = draft.copy(
                        strengthClip = SliderMath.sliderToStrength(
                            t = pos,
                            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                        ),
                    )
                },
                onManualChange = { v -> draft = draft.copy(strengthClip = v) },
                decimals = 2,
                zone = SliderMath.strengthZone(
                    value = draft.strengthClip,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                enabled = true,
            )

            if (draft.trainedWords.isNotEmpty()) {
                LoraTriggerControls(
                    lora = draft,
                    selectedModels = selectedModels,
                    onUpdateLora = { transform -> draft = transform(draft) },
                    onInsertPrompt = onInsertPrompt,
                    onInsertNegative = onInsertNegative,
                )
            }
        }
    }

    pendingOversizedVersion?.let { v ->
        val sizeText = CivitaiModelHelper.formatFileSize(v.sizeKb) ?: ">400 MB"
        AlertDialog(
            onDismissRequest = { pendingOversizedVersion = null },
            containerColor = HordeColors.CardSurface,
            title = { Text("LoRA version over 400 MB", color = HordeColors.AmberText) },
            text = {
                Text(
                    text = "${v.name} (v${v.id}) is $sizeText. Official AI Horde workers may not download LoRAs larger than 400 MB. Select this version anyway?",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
            },
            dismissButton = {
                HordeTextButton(tooltip = "Cancel", onClick = { pendingOversizedVersion = null }) { Text("Cancel") }
            },
            confirmButton = {
                HordeButton(
                    tooltip = "Select version anyway",
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                    modifier = Modifier.testTag("lora_oversized_confirm_button"),
                    onClick = {
                        acknowledgedOversizedVersionId = v.id
                        applyVersionSelection(v)
                        pendingOversizedVersion = null
                    },
                ) {
                    Text("Select anyway", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    if (confirmSubmitOversized) {
        val sizeText = activeVersionSizeLabel ?: ">400 MB"
        AlertDialog(
            onDismissRequest = { confirmSubmitOversized = false },
            containerColor = HordeColors.CardSurface,
            title = { Text("LoRA over 400 MB", color = HordeColors.AmberText) },
            text = {
                Text(
                    text = "This LoRA version (${draft.versionName}) is $sizeText. Official AI Horde workers may not download LoRAs larger than 400 MB. Add it anyway?",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
            },
            dismissButton = {
                HordeTextButton(tooltip = "Cancel", onClick = { confirmSubmitOversized = false }) { Text("Cancel") }
            },
            confirmButton = {
                HordeButton(
                    tooltip = "Select version anyway",
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                    modifier = Modifier.testTag("lora_oversized_confirm_button"),
                    onClick = {
                        acknowledgedOversizedVersionId = draft.modelVersionId
                        confirmSubmitOversized = false
                        onAttachOrSave(draft)
                    },
                ) {
                    Text("Select anyway", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
fun TiDetailDialog(
    ti: AttachedTi,
    isFavorite: Boolean = false,
    confirmLabel: String = "Add Embedding",
    defaultIncludeMaturePreviews: Boolean = false,
    onToggleFavorite: (AttachedTi) -> Unit = {},
    onAttachOrSave: (AttachedTi) -> Unit,
    onInsertPrompt: (String) -> Unit,
    onInsertNegative: (String) -> Unit,
    onOpenPreview: (PreviewDetailTarget) -> Unit = {},
    onOpenCivitaiUrl: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var draft by remember(ti.id, ti.modelId, ti.modelVersionId) { mutableStateOf(ti) }
    LaunchedEffect(
        ti.name,
        ti.modelId,
        ti.modelVersionId,
        ti.versionLabel,
        ti.versions,
        ti.previews,
        ti.description,
    ) {
        if (ti.versions.size > draft.versions.size ||
            (draft.previews.isEmpty() && ti.previews.isNotEmpty()) ||
            (draft.description.isBlank() && ti.description.isNotBlank()) ||
            (draft.baseModel.isBlank() && ti.baseModel.isNotBlank()) ||
            (draft.modelVersionId <= 0L && ti.modelVersionId > 0L) ||
            (draft.versionLabel.isBlank() && ti.versionLabel.isNotBlank()) ||
            ((draft.name.isBlank() || draft.name.toLongOrNull() != null) && ti.name.isNotBlank() && ti.name.toLongOrNull() == null)
        ) {
            draft = draft.copy(
                name = if (draft.name.isBlank() || draft.name.toLongOrNull() != null) ti.name else draft.name,
                modelVersionId = if (draft.modelVersionId > 0L) draft.modelVersionId else ti.modelVersionId,
                versionLabel = draft.versionLabel.ifBlank { ti.versionLabel },
                versions = ti.versions.ifEmpty { draft.versions },
                previews = ti.previews.ifEmpty { draft.previews },
                description = draft.description.ifBlank { ti.description },
                baseModel = draft.baseModel.ifBlank { ti.baseModel },
            )
        }
    }
    var includeMaturePreviews by remember(ti.id, ti.modelId, defaultIncludeMaturePreviews) {
        mutableStateOf(defaultIncludeMaturePreviews || ti.isNsfw)
    }
    val previews = draft.previewsForDisplay().filter { includeMaturePreviews || !it.isMature }
    val cleanVersionDesc = remember(draft.selectedVersion?.description) {
        CivitaiModelHelper.formatDescription(draft.selectedVersion?.description)
    }
    val cleanModelDesc = remember(draft.description) {
        CivitaiModelHelper.formatDescription(draft.description)
    }
    val snippet = "(embedding:${draft.modelId}:${NumberFormatters.formatFixed(draft.strength, 2)})"
    val apiActive = draft.injectTi != TiInjectMode.NONE

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = draft.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                HordeIconButton(
                    tooltip = "Open ${draft.name} on Civitai",
                    onClick = { onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(draft.modelId)) },
                    modifier = Modifier.testTag("ti_detail_open_civitai"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Open ${draft.name} on Civitai",
                        tint = HordeColors.TextSecondary,
                    )
                }
                HordeIconButton(
                    tooltip = if (isFavorite) "Remove favorite" else "Add to favorites",
                    onClick = { onToggleFavorite(draft) },
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                        tint = if (isFavorite) HordeColors.TealPrimary else HordeColors.TextMuted,
                    )
                }
                HordeIconButton(tooltip = "Close", onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
            }
        },
        footer = {
            HordeOutlinedButton(tooltip = "Cancel", onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Confirm embedding settings",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                modifier = Modifier.testTag("ti_detail_confirm_button"),
                onClick = { onAttachOrSave(draft) },
            ) {
                Text(confirmLabel, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Previews (${previews.size})", fontSize = 12.sp, color = HordeColors.TextMuted)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { includeMaturePreviews = !includeMaturePreviews },
                ) {
                    Checkbox(checked = includeMaturePreviews, onCheckedChange = { includeMaturePreviews = it })
                    Text("Include mature previews", fontSize = 11.sp, color = HordeColors.TextSecondary)
                }
            }

            if (previews.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    previews.forEachIndexed { idx, p ->
                        AsyncImage(
                            model = p.url,
                            contentDescription = "Preview for ${draft.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 120.dp, height = 150.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                .testTag("ti_detail_preview_$idx")
                                .clickable {
                                    onOpenPreview(
                                        PreviewDetailTarget(
                                            preview = p,
                                            modelId = draft.modelId,
                                            modelVersionId = draft.modelVersionId,
                                            assetName = draft.name,
                                            versionLabel = draft.versionLabel,
                                            modelDescription = draft.description,
                                            versionDescription = draft.selectedVersion?.description.orEmpty(),
                                        ),
                                    )
                                },
                        )
                    }
                }
            }

            Text(
                text = "${draft.baseModel} · Model #${draft.modelId}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextSecondary,
            )

            // Explain AI Horde does not support selecting embedding versions when multiple versions exist
            if (draft.versions.size > 1) {
                Surface(
                    color = HordeColors.TealContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.TealPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .testTag("ti_multiversion_note"),
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = HordeColors.TealSoft,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "This embedding has ${draft.versions.size} versions on Civitai, but AI Horde does not support selecting embedding versions (it always uses model ID #${draft.modelId}).",
                            fontSize = 11.sp,
                            color = HordeColors.TealSoft,
                        )
                    }
                }
            }

            AssetDescriptionCard(
                versionDescription = cleanVersionDesc,
                modelDescription = cleanModelDesc,
                testTag = "ti_detail_description",
            )

            LogFloatSliderRow(
                label = "Weight",
                value = draft.strength,
                sliderPosition = SliderMath.strengthToSlider(
                    value = draft.strength,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                onSliderChange = { pos ->
                    draft = draft.copy(
                        strength = SliderMath.sliderToStrength(
                            t = pos,
                            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                        ),
                    )
                },
                onManualChange = { v -> draft = draft.copy(strength = v) },
                decimals = 2,
                zone = SliderMath.strengthZone(
                    value = draft.strength,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
                enabled = true,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToggleChipButton(
                    text = "API",
                    selected = apiActive,
                    onClick = {
                        draft = if (draft.injectTi == TiInjectMode.NONE) {
                            draft.copy(
                                injectTi = if (draft.lastTarget == PromptTarget.PROMPT) TiInjectMode.PROMPT else TiInjectMode.NEGPROMPT,
                            )
                        } else {
                            draft.copy(injectTi = TiInjectMode.NONE)
                        }
                    },
                )
                ToggleChipButton(
                    text = if (apiActive) "Prompt" else "+ Prompt",
                    selected = apiActive && draft.injectTi == TiInjectMode.PROMPT,
                    onClick = {
                        if (apiActive) {
                            draft = draft.copy(injectTi = TiInjectMode.PROMPT, lastTarget = PromptTarget.PROMPT)
                        } else {
                            onInsertPrompt(snippet)
                        }
                    },
                )
                ToggleChipButton(
                    text = if (apiActive) "Neg" else "+ Neg",
                    selected = apiActive && draft.injectTi == TiInjectMode.NEGPROMPT,
                    onClick = {
                        if (apiActive) {
                            draft = draft.copy(injectTi = TiInjectMode.NEGPROMPT, lastTarget = PromptTarget.NEGPROMPT)
                        } else {
                            onInsertNegative(snippet)
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CivitaiPreviewDetailDialog(
    target: PreviewDetailTarget,
    onResolveMetadata: suspend (CivitaiPreview, Long) -> CivitaiPreview = { preview, _ -> preview },
    onResolveMetadataResult: (suspend (CivitaiPreview, Long) -> CivitaiMetadataFetchResult)? = null,
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onOpenCivitaiUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val config = LocalConfiguration.current
    val useFullScreen = shouldUseFullScreenModal(config.screenWidthDp, config.screenHeightDp)
    var resolvedPreview by remember(target.preview.url) { mutableStateOf(target.preview) }
    var isLoadingMeta by remember(target.preview.url) { mutableStateOf(false) }
    var metaError by remember(target.preview.url) { mutableStateOf<String?>(null) }
    var retryNonce by remember(target.preview.url) { mutableIntStateOf(0) }

    var zoomScale by remember(target.preview.url) { mutableFloatStateOf(1f) }
    var offsetX by remember(target.preview.url) { mutableFloatStateOf(0f) }
    var offsetY by remember(target.preview.url) { mutableFloatStateOf(0f) }

    LaunchedEffect(target.preview.url, retryNonce) {
        if (resolvedPreview.metadata == null && !resolvedPreview.metaUnavailable) {
            metaError = null
            isLoadingMeta = true
            if (onResolveMetadataResult != null) {
                when (val result = onResolveMetadataResult(resolvedPreview, target.modelVersionId)) {
                    is CivitaiMetadataFetchResult.Found -> resolvedPreview = result.preview
                    CivitaiMetadataFetchResult.NotAvailable -> {
                        resolvedPreview = resolvedPreview.copy(metaUnavailable = true)
                    }
                    is CivitaiMetadataFetchResult.Error -> {
                        metaError = result.message
                    }
                }
            } else {
                resolvedPreview = onResolveMetadata(resolvedPreview, target.modelVersionId)
            }
            isLoadingMeta = false
        }
    }

    val cleanVersionDesc = remember(target.versionDescription) {
        CivitaiModelHelper.formatDescription(target.versionDescription)
    }
    val cleanModelDesc = remember(target.modelDescription) {
        CivitaiModelHelper.formatDescription(target.modelDescription)
    }
    val meta: CivitaiImageMetadata? = resolvedPreview.metadata
    val civitaiImageUrl = remember(resolvedPreview, target.modelId, target.modelVersionId) {
        CivitaiModelHelper.imagePageUrl(resolvedPreview, target.modelId, target.modelVersionId)
    }

    val activitySystemBarInsets = rememberActivitySystemBarInsets()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        ConfigureEdgeToEdgeDialogWindow(
            dialogWindow = dialogWindow,
            view = view,
            fillWindowBounds = useFullScreen,
        )
        val safeSystemInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .union(activitySystemBarInsets)

        Box(
            modifier = if (useFullScreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .windowInsetsPadding(safeSystemInsets)
                    .consumeWindowInsets(safeSystemInsets)
                    .imePadding()
            },
            contentAlignment = Alignment.Center,
        ) {
        Surface(
            color = HordeColors.CardSurface,
            shape = if (useFullScreen) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
            modifier = (
                if (useFullScreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 900.dp)
                        .fillMaxHeight(0.92f)
                        .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(20.dp))
                }
            ).testTag("civitai_preview_detail_dialog"),
        ) {
            Column(
                modifier = (
                    if (useFullScreen) {
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(safeSystemInsets)
                            .consumeWindowInsets(safeSystemInsets)
                            .imePadding()
                            .padding(14.dp)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    }
                ).testTag("preview_detail_content_column"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_detail_topbar"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.assetName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (target.versionLabel.isNotBlank()) {
                            Text(
                                text = target.versionLabel,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onOpenCivitaiUrl(civitaiImageUrl) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("preview_detail_open_civitai"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Open on Civitai", fontSize = 11.sp)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("preview_detail_close_button"),
                    ) {
                        Icon(Icons.Outlined.Close, "Close")
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 460.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF070A0E))
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp))
                            .clipToBounds()
                            .testTag("preview_detail_zoom_viewport")
                            .pointerInput(resolvedPreview.url) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoomScale > 1.05f) {
                                            zoomScale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            zoomScale = 2.5f
                                        }
                                    },
                                )
                            }
                            .pointerInput(resolvedPreview.url) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (zoomScale * zoom).coerceIn(1f, 5f)
                                    zoomScale = nextScale
                                    if (nextScale <= 1f) {
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = resolvedPreview.url,
                            contentDescription = "Preview of ${target.assetName}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp, max = 460.dp)
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = offsetX,
                                    translationY = offsetY,
                                ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_zoom_controls"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                                    zoomScale = next
                                    if (next <= 1f) {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                },
                                enabled = zoomScale > 1f,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("preview_zoom_out"),
                            ) {
                                Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("preview_zoom_reset"),
                            ) {
                                Text("${(zoomScale * 100).roundToInt()}%", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                            OutlinedButton(
                                onClick = { zoomScale = (zoomScale + 0.5f).coerceAtMost(5f) },
                                enabled = zoomScale < 5f,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("preview_zoom_in"),
                            ) {
                                Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(16.dp))
                            }
                        }

                        val dims = meta?.dimensionsLabel ?: if (resolvedPreview.width != null && resolvedPreview.height != null) {
                            "${resolvedPreview.width} × ${resolvedPreview.height}"
                        } else {
                            null
                        }
                        if (dims != null) {
                            Text(
                                text = dims,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HordeColors.TextMuted,
                            )
                        }
                    }

                    // Generation metadata (#70 integration)
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Generation Metadata",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                            )

                            when {
                                meta != null -> {
                                    if (meta.prompt.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("Prompt", fontSize = 11.sp, color = HordeColors.TextMuted)
                                            IconButton(
                                                onClick = { onCopyText("prompt", meta.prompt) },
                                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, "Copy prompt", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(meta.prompt, fontSize = 12.sp, color = HordeColors.TextPrimary)
                                    }

                                    if (meta.negativePrompt.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("Negative Prompt", fontSize = 11.sp, color = HordeColors.TextMuted)
                                            IconButton(
                                                onClick = { onCopyText("negative prompt", meta.negativePrompt) },
                                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, "Copy negative prompt", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(meta.negativePrompt, fontSize = 12.sp, color = HordeColors.TextSecondary)
                                    }

                                    val specRows = buildList {
                                        meta.model?.let { add("Model" to it) }
                                        meta.version?.let { add("Version" to it) }
                                        meta.modelHash?.let { add("Model Hash" to it) }
                                        meta.sampler?.let { add("Sampler" to it) }
                                        meta.scheduler?.let { add("Scheduler" to it) }
                                        meta.steps?.let { add("Steps" to it.toString()) }
                                        meta.cfgScale?.let { add("CFG Scale" to it.toString()) }
                                        meta.clipSkip?.let { add("Clip Skip" to it.toString()) }
                                        meta.seed?.let { add("Seed" to it) }
                                        meta.dimensionsLabel?.let { add("Size" to it) }
                                    }
                                    if (specRows.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            specRows.forEach { (k, v) ->
                                                Surface(
                                                    color = HordeColors.ElevatedButton,
                                                    shape = RoundedCornerShape(6.dp),
                                                ) {
                                                    Text(
                                                        text = "$k: $v",
                                                        fontSize = 11.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = HordeColors.TextPrimary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (meta.resources.isNotEmpty()) {
                                        Text("Resources", fontSize = 11.sp, color = HordeColors.TextMuted)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            meta.resources.forEach { res ->
                                                val resText = buildString {
                                                    append(res.name)
                                                    if (res.type.isNotBlank()) append(" (${res.type})")
                                                    if (res.weight != null) append(" @ ${res.weight}")
                                                }
                                                Text(
                                                    text = resText,
                                                    fontSize = 11.sp,
                                                    color = HordeColors.TealSoft,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(HordeColors.TealContainer)
                                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (meta.extraFields.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            meta.extraFields.forEach { (k, v) ->
                                                Text(
                                                    text = "$k: $v",
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = HordeColors.TextMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                                isLoadingMeta -> {
                                    Text(
                                        text = "Loading generation metadata from Civitai...",
                                        fontSize = 12.sp,
                                        color = HordeColors.TextMuted,
                                    )
                                }
                                metaError != null -> {
                                    Text(
                                        text = metaError ?: "Failed to load generation metadata from Civitai.",
                                        fontSize = 12.sp,
                                        color = HordeColors.RoseText,
                                        modifier = Modifier.testTag("preview_meta_error"),
                                    )
                                    OutlinedButton(
                                        onClick = { retryNonce += 1 },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("preview_meta_retry"),
                                    ) {
                                        Text("Retry", fontSize = 12.sp)
                                    }
                                }
                                else -> {
                                    Text(
                                        text = "No Civitai generation metadata available for this preview.",
                                        fontSize = 12.sp,
                                        color = HordeColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }

                    // Model / version description
                    if (cleanVersionDesc.isNotBlank() || cleanModelDesc.isNotBlank()) {
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (cleanVersionDesc.isNotBlank()) {
                                    Text(
                                        text = "Version Description",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HordeColors.TextPrimary,
                                    )
                                    Text(
                                        text = cleanVersionDesc,
                                        fontSize = 12.sp,
                                        color = HordeColors.TextSecondary,
                                    )
                                }
                                if (cleanModelDesc.isNotBlank() && cleanModelDesc != cleanVersionDesc) {
                                    Text(
                                        text = "About ${target.assetName}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HordeColors.TextPrimary,
                                    )
                                    Text(
                                        text = cleanModelDesc,
                                        fontSize = 12.sp,
                                        color = HordeColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun CivitaiLinkChooserDialog(
    url: String,
    onChooseWebView: () -> Unit,
    onChooseBrowser: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("Open Civitai link", color = HordeColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Choose how to open Civitai links. Your choice is saved and can be changed anytime in Settings → Civitai.",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
                Text(
                    text = url,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                OutlinedButton(
                    onClick = onChooseBrowser,
                    modifier = Modifier.testTag("civitai_choose_browser"),
                ) {
                    Text("External browser")
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = onChooseWebView,
                modifier = Modifier.testTag("civitai_choose_webview"),
            ) {
                Text("In-app WebView", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CivitaiWebViewDialog(
    url: String,
    onApplyParsedMetadata: (ParsedImageMetadata, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val activitySystemBarInsets = rememberActivitySystemBarInsets()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        ConfigureEdgeToEdgeDialogWindow(
            dialogWindow = dialogWindow,
            view = view,
            fillWindowBounds = true,
        )
        val safeSystemInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .union(activitySystemBarInsets)
        val bottomAndHorizontalInsets = safeSystemInsets.only(
            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
        )

        Surface(
            color = HordeColors.CardSurface,
            modifier = Modifier
                .fillMaxSize()
                .testTag("civitai_webview_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HordeColors.BarSurface)
                        .windowInsetsPadding(
                            safeSystemInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("civitai_webview_topbar"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Civitai",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("civitai_webview_close_button"),
                    ) {
                        Icon(Icons.Outlined.Close, "Close")
                    }
                }
                AiHordeWebViewPane(
                    onApplyParsedMetadata = onApplyParsedMetadata,
                    onShowMessage = onShowMessage,
                    initialUrl = url,
                    homeContentDescription = "Civitai Home",
                    restrictToHordeDomains = false,
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(bottomAndHorizontalInsets)
                        .consumeWindowInsets(bottomAndHorizontalInsets)
                        .imePadding()
                        .testTag("civitai_webview_pane"),
                )
            }
        }
    }
}

