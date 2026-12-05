package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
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
import coil.compose.AsyncImage
import java.util.Locale
import kotlin.math.roundToInt
import net.hordeslop.studio.domain.AspectRatioPreset
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiImageMetadata
import net.hordeslop.studio.domain.CivitaiModelHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.ModelPickerFilter
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.PromptTarget
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.SizeMathEngine
import net.hordeslop.studio.domain.SliderMath
import net.hordeslop.studio.domain.StylePickerFilter
import net.hordeslop.studio.domain.StylesPickerFilterState
import net.hordeslop.studio.domain.TiInjectMode
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.ui.components.AiHordeWebViewPane
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
fun HistoryFavoritesDialog(
    mode: String,
    records: List<PromptRecord>,
    onSelect: (PromptRecord) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = records.filter { rec ->
        if (mode == "favorites" && !rec.isFavorite) return@filter false
        if (query.isBlank()) return@filter true
        val q = query.lowercase()
        rec.prompt.lowercase().contains(q) ||
            rec.model.lowercase().contains(q) ||
            (rec.title?.lowercase()?.contains(q) == true)
    }

    HordeModalDialog(
        onDismiss = onDismiss,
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
            modifier = Modifier.fillMaxWidth(),
        )
        if (filtered.isEmpty()) {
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
                items(filtered, key = { it.id }) { rec ->
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { onSelect(rec) },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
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
                                    text = rec.prompt,
                                    fontSize = 12.sp,
                                    color = HordeColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${rec.model} · ${rec.steps} steps",
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                )
                            }
                            HordeIconButton(
                                tooltip = if (rec.isFavorite) "Remove from favorites" else "Add to favorites",
                                onClick = { onToggleFavorite(rec.id, rec.isFavorite) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    if (rec.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                    contentDescription = null,
                                    tint = if (rec.isFavorite) HordeColors.AmberZone else HordeColors.TextMuted,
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
fun FullscreenPromptDialog(
    prompt: String,
    onChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialPrompt = remember { prompt }
    var draftPrompt by remember { mutableStateOf(prompt) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = HordeColors.CardSurface,
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Edit Prompt",
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = draftPrompt,
                    onValueChange = { draftPrompt = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HordeTextButton(tooltip = "Cancel", onClick = onDismiss) {
                        Text("Cancel")
                    }
                    HordeOutlinedButton(
                        tooltip = "Revert prompt to original",
                        onClick = { draftPrompt = initialPrompt },
                        enabled = draftPrompt != initialPrompt,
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
                    ) {
                        Text("OK", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SizePickerDialog(
    width: Int,
    height: Int,
    onApply: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftW by remember { mutableStateOf(width.toString()) }
    var draftH by remember { mutableStateOf(height.toString()) }
    var wRatio by remember { mutableStateOf(1) }
    var hRatio by remember { mutableStateOf(1) }
    var targetMp by remember { mutableDoubleStateOf(1.0) }

    val parsedW = SizeMathEngine.snapTo64(draftW.toIntOrNull() ?: width)
    val parsedH = SizeMathEngine.snapTo64(draftH.toIntOrNull() ?: height)

    HordeModalDialog(
        onDismiss = onDismiss,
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
                Text("Apply", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draftW,
                    onValueChange = { draftW = it },
                    label = { Text("Width") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                HordeIconButton(
                    tooltip = "Swap width and height",
                    onClick = {
                        val oldW = draftW
                        draftW = draftH
                        draftH = oldW
                    },
                ) {
                    Icon(Icons.Outlined.SwapHoriz, "Swap dimensions", tint = HordeColors.TealSoft)
                }
                OutlinedTextField(
                    value = draftH,
                    onValueChange = { draftH = it },
                    label = { Text("Height") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "64px snapped: $parsedW × $parsedH · ${SizeMathEngine.formatAspectRatioLabel(parsedW, parsedH)} · ${SizeMathEngine.formatMegapixels(parsedW, parsedH)}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TealSoft,
            )

            val activeAspectPresets = if (targetMp == 0.589824) {
                listOf(
                    AspectRatioPreset("1:1 (768x768)", 1, 1),
                    AspectRatioPreset("2:3 (512x768)", 2, 3),
                    AspectRatioPreset("3:4 (512x640)", 3, 4),
                )
            } else {
                SizeMathEngine.ASPECT_RATIO_PRESETS
            }

            fun resolveDimensions(wR: Int, hR: Int, mp: Double): Pair<Int, Int> {
                if (mp == 0.589824) {
                    return when {
                        wR == 2 && hR == 3 -> 512 to 768
                        wR == 3 && hR == 4 -> 512 to 640
                        else -> 768 to 768
                    }
                }
                return SizeMathEngine.computeNearestSizeForRatioAndMp(wR, hR, mp)
            }

            Text("Aspect Ratio", fontSize = 11.sp, color = HordeColors.TextMuted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeAspectPresets.forEach { preset ->
                    ToggleChipButton(
                        text = preset.label,
                        selected = wRatio == preset.wRatio && hRatio == preset.hRatio,
                        onClick = {
                            wRatio = preset.wRatio
                            hRatio = preset.hRatio
                            val (w, h) = resolveDimensions(wRatio, hRatio, targetMp)
                            draftW = w.toString()
                            draftH = h.toString()
                        },
                    )
                }
            }

            Text("Target Resolution", fontSize = 11.sp, color = HordeColors.TextMuted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SizeMathEngine.MP_PRESETS.forEach { mp ->
                    ToggleChipButton(
                        text = mp.label,
                        selected = targetMp == mp.megapixels,
                        onClick = {
                            targetMp = mp.megapixels
                            if (targetMp == 0.589824 && !((wRatio == 1 && hRatio == 1) || (wRatio == 2 && hRatio == 3) || (wRatio == 3 && hRatio == 4))) {
                                wRatio = 1
                                hRatio = 1
                            }
                            val (w, h) = resolveDimensions(wRatio, hRatio, targetMp)
                            draftW = w.toString()
                            draftH = h.toString()
                        },
                    )
                }
            }
        }
    }
}

object PickerDialogTestTags {
    const val MODEL_PICKER_SEARCH = "model_picker_search"
    const val MODEL_PICKER_CLEAR_SEARCH = "model_picker_clear_search"
    const val MODEL_PICKER_RESET_FILTERS = "model_picker_reset_filters"
    const val MODEL_PICKER_TWO_COLUMNS = "model_picker_two_columns"
    const val MODEL_PICKER_MULTIMODEL = "model_picker_multimodel"
    const val MODEL_PICKER_PREVIEWS = "model_picker_previews"
    const val MODEL_PICKER_GRID = "model_picker_grid"

    const val STYLES_PICKER_SEARCH = "styles_picker_search"
    const val STYLES_PICKER_CLEAR_SEARCH = "styles_picker_clear_search"
    const val STYLES_PICKER_RESET_FILTERS = "styles_picker_reset_filters"
    const val STYLES_PICKER_TWO_COLUMNS = "styles_picker_two_columns"
    const val STYLES_PICKER_MULTISTYLE = "styles_picker_multistyle"
    const val STYLES_PICKER_API_FILTER = "styles_picker_api_filter"
    const val STYLES_PICKER_REPO_FILTER = "styles_picker_repo_filter"
    const val STYLES_PICKER_PSEUDO_FILTER = "styles_picker_pseudo_filter"
    const val STYLES_PICKER_CATEGORY_BUTTON = "styles_picker_category_button"
    const val STYLES_PICKER_GRID = "styles_picker_grid"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerCheckboxOption(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    minTouchSize: Dp = 32.dp,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(start = 2.dp, end = 6.dp),
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides minTouchSize) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = fontSize,
            color = HordeColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun PickerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    fieldTestTag: String,
    clearButtonTestTag: String,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(placeholder) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                HordeIconButton(
                    tooltip = "Clear search",
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag(clearButtonTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Clear,
                        contentDescription = "Clear search",
                        tint = HordeColors.TextSecondary,
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(fieldTestTag),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerHeaderControls(
    twoColumns: Boolean,
    onToggleTwoColumns: (Boolean) -> Unit,
    twoColumnsTestTag: String,
    multiLabel: String,
    multiChecked: Boolean,
    onToggleMulti: (Boolean) -> Unit,
    multiTestTag: String,
    resetEnabled: Boolean,
    onResetFilters: () -> Unit,
    resetTestTag: String,
    extraControls: @Composable () -> Unit = {},
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(modifier = Modifier.align(Alignment.CenterVertically)) {
            extraControls()
        }
        PickerCheckboxOption(
            label = "2 columns",
            checked = twoColumns,
            onCheckedChange = onToggleTwoColumns,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .testTag(twoColumnsTestTag),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.align(Alignment.CenterVertically),
        ) {
            PickerCheckboxOption(
                label = multiLabel,
                checked = multiChecked,
                onCheckedChange = onToggleMulti,
                modifier = Modifier.testTag(multiTestTag),
            )
            HordeTextButton(
                tooltip = "Reset all filters",
                onClick = onResetFilters,
                enabled = resetEnabled,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .testTag(resetTestTag),
            ) {
                Text(
                    text = "Reset",
                    fontSize = 12.sp,
                    color = if (resetEnabled) HordeColors.TealSoft else HordeColors.TextMuted,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    filterState: ModelsPickerFilterState = ModelsPickerFilterState(),
    onFilterStateChange: (ModelsPickerFilterState) -> Unit = {},
    twoColumns: Boolean = false,
    onToggleTwoColumns: (Boolean) -> Unit = {},
) {
    var localFilters by remember { mutableStateOf(filterState) }
    LaunchedEffect(filterState) {
        if (localFilters != filterState) {
            localFilters = filterState
        }
    }
    var localTwoColumns by remember { mutableStateOf(twoColumns) }
    LaunchedEffect(twoColumns) {
        if (localTwoColumns != twoColumns) {
            localTwoColumns = twoColumns
        }
    }

    fun updateFilters(next: ModelsPickerFilterState) {
        localFilters = next
        onFilterStateChange(next)
    }

    fun toggleColumns(enabled: Boolean) {
        localTwoColumns = enabled
        onToggleTwoColumns(enabled)
    }

    val filteredPseudoModels = remember(localFilters) {
        ModelPickerFilter.filterPseudoModels(localFilters)
    }
    val filtered = remember(models, localFilters) {
        ModelPickerFilter.filterModels(models, localFilters)
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Select Models",
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                PickerHeaderControls(
                    twoColumns = localTwoColumns,
                    onToggleTwoColumns = ::toggleColumns,
                    twoColumnsTestTag = PickerDialogTestTags.MODEL_PICKER_TWO_COLUMNS,
                    multiLabel = "Multimodel",
                    multiChecked = multiModelEnabled,
                    onToggleMulti = onToggleMultiModel,
                    multiTestTag = PickerDialogTestTags.MODEL_PICKER_MULTIMODEL,
                    resetEnabled = localFilters.hasActiveFilters,
                    onResetFilters = { updateFilters(localFilters.reset()) },
                    resetTestTag = PickerDialogTestTags.MODEL_PICKER_RESET_FILTERS,
                    extraControls = {
                        PickerCheckboxOption(
                            label = "Previews",
                            checked = showModelPreviews,
                            onCheckedChange = onTogglePreviews,
                            modifier = Modifier.testTag(PickerDialogTestTags.MODEL_PICKER_PREVIEWS),
                        )
                    },
                )
            }
        },
        footer = {
            HordeTextButton(tooltip = "Done", onClick = onDismiss) { Text("Done") }
        },
    ) {
        PickerSearchField(
            query = localFilters.query,
            onQueryChange = { updateFilters(localFilters.copy(query = it)) },
            placeholder = "Search models...",
            fieldTestTag = PickerDialogTestTags.MODEL_PICKER_SEARCH,
            clearButtonTestTag = PickerDialogTestTags.MODEL_PICKER_CLEAR_SEARCH,
        )

        // Shown ONLY when multimodel is enabled and multiple models are selected
        if (multiModelEnabled && selectedModels.size > 1) {
            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Multiple models", fontSize = 11.sp, color = HordeColors.TextMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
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

        LazyVerticalGrid(
            columns = GridCells.Fixed(if (localTwoColumns) 2 else 1),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag(PickerDialogTestTags.MODEL_PICKER_GRID),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filteredPseudoModels, key = { "pseudo_${it.styleId}" }) { pseudo ->
                val selected = pseudo.displayName in selectedModels
                val groupInfo = when (pseudo) {
                    PseudoModel.LET_HORDE_DECIDE, PseudoModel.RANDOM_MODEL -> pseudo.subtitle
                    else -> {
                        val matched = PseudoModels.matchingModels(pseudo, models)
                        val activeWorkers = matched.count { it.workers > 0 }
                        "$activeWorkers active · ${matched.size} matching models · ${pseudo.subtitle}"
                    }
                }
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_picker_card_${pseudo.styleId}")
                        .border(
                            1.dp,
                            if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { onToggleModel(pseudo.displayName) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (localTwoColumns) 8.dp else 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = pseudo.displayName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                                maxLines = if (localTwoColumns) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Pseudo-model",
                                fontSize = 10.sp,
                                color = HordeColors.TealSoft,
                            )
                            Text(
                                text = groupInfo,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = if (localTwoColumns) 2 else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        CompositionLocalProvider(
                            LocalMinimumInteractiveComponentSize provides if (localTwoColumns) 32.dp else 48.dp,
                        ) {
                            RadioButton(selected = selected, onClick = { onToggleModel(pseudo.displayName) })
                        }
                    }
                }
            }
            items(filtered, key = { it.name }) { model ->
                val selected = model.name in selectedModels
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_picker_card_${model.name}")
                        .border(
                            1.dp,
                            if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { onToggleModel(model.name) },
                ) {
                    Column(
                        modifier = Modifier.padding(if (localTwoColumns) 8.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = model.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.TextPrimary,
                                    maxLines = if (localTwoColumns) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${model.baseline} · ${model.workers} workers · ${model.etaSeconds}s ETA",
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                    maxLines = if (localTwoColumns) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            CompositionLocalProvider(
                                LocalMinimumInteractiveComponentSize provides if (localTwoColumns) 32.dp else 48.dp,
                            ) {
                                if (multiModelEnabled) {
                                    Checkbox(checked = selected, onCheckedChange = { onToggleModel(model.name) })
                                } else {
                                    RadioButton(selected = selected, onClick = { onToggleModel(model.name) })
                                }
                            }
                        }
                        if (showModelPreviews && model.previewImageUrls.isNotEmpty()) {
                            AsyncImage(
                                model = model.previewImageUrls.first(),
                                contentDescription = model.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (localTwoColumns) 80.dp else 100.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HordeTooltipBox(tooltip = "Apply model defaults") {
                                Text(
                                    text = "Use defaults",
                                    fontSize = 11.sp,
                                    color = HordeColors.TealSoft,
                                    modifier = Modifier.clickable { onApplyModel(model) },
                                )
                            }
                            HordeTooltipBox(tooltip = "Save current settings as defaults for this model") {
                                Text(
                                    text = "Save ($currentSteps / $currentSampler)",
                                    fontSize = 11.sp,
                                    color = HordeColors.TextSecondary,
                                    modifier = Modifier.clickable { onSaveDefaults(model.name) },
                                )
                            }
                            HordeTooltipBox(tooltip = "Reset to original defaults") {
                                Text(
                                    text = "Reset",
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                    modifier = Modifier.clickable { onResetDefaults(model.name) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StylesPickerDialog(
    styles: List<HordeStyle>,
    selectedStyleIds: List<String>,
    multiStyleEnabled: Boolean,
    onToggleMultiStyle: (Boolean) -> Unit,
    onSelect: (HordeStyle) -> Unit,
    onDismiss: () -> Unit,
    filterState: StylesPickerFilterState = StylesPickerFilterState(),
    onFilterStateChange: (StylesPickerFilterState) -> Unit = {},
    twoColumns: Boolean = false,
    onToggleTwoColumns: (Boolean) -> Unit = {},
) {
    var localFilters by remember { mutableStateOf(filterState) }
    LaunchedEffect(filterState) {
        if (localFilters != filterState) {
            localFilters = filterState
        }
    }
    var localTwoColumns by remember { mutableStateOf(twoColumns) }
    LaunchedEffect(twoColumns) {
        if (localTwoColumns != twoColumns) {
            localTwoColumns = twoColumns
        }
    }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    fun updateFilters(next: StylesPickerFilterState) {
        localFilters = next
        onFilterStateChange(next)
    }

    fun toggleColumns(enabled: Boolean) {
        localTwoColumns = enabled
        onToggleTwoColumns(enabled)
    }

    val availableCategories = remember(styles) {
        StylePickerFilter.availableCategories(styles)
    }

    val filtered = remember(styles, localFilters) {
        StylePickerFilter.filter(styles, localFilters)
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Select Style (${filtered.count { it.id != "none" }})",
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                PickerHeaderControls(
                    twoColumns = localTwoColumns,
                    onToggleTwoColumns = ::toggleColumns,
                    twoColumnsTestTag = PickerDialogTestTags.STYLES_PICKER_TWO_COLUMNS,
                    multiLabel = "Multistyle",
                    multiChecked = multiStyleEnabled,
                    onToggleMulti = onToggleMultiStyle,
                    multiTestTag = PickerDialogTestTags.STYLES_PICKER_MULTISTYLE,
                    resetEnabled = localFilters.hasActiveFilters,
                    onResetFilters = { updateFilters(localFilters.reset()) },
                    resetTestTag = PickerDialogTestTags.STYLES_PICKER_RESET_FILTERS,
                )
            }
        },
        footer = {
            HordeTextButton(tooltip = "Done", onClick = onDismiss) { Text("Done") }
        },
    ) {
        PickerSearchField(
            query = localFilters.query,
            onQueryChange = { updateFilters(localFilters.copy(query = it)) },
            placeholder = "Search styles...",
            fieldTestTag = PickerDialogTestTags.STYLES_PICKER_SEARCH,
            clearButtonTestTag = PickerDialogTestTags.STYLES_PICKER_CLEAR_SEARCH,
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PickerCheckboxOption(
                label = "Styles API",
                checked = localFilters.showApiStyles,
                onCheckedChange = { updateFilters(localFilters.copy(showApiStyles = it)) },
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag(PickerDialogTestTags.STYLES_PICKER_API_FILTER),
            )
            PickerCheckboxOption(
                label = "Styles repo",
                checked = localFilters.showRepoStyles,
                onCheckedChange = { updateFilters(localFilters.copy(showRepoStyles = it)) },
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag(PickerDialogTestTags.STYLES_PICKER_REPO_FILTER),
            )
            PickerCheckboxOption(
                label = "Pseudo-models",
                checked = localFilters.showPseudoStyles,
                onCheckedChange = { updateFilters(localFilters.copy(showPseudoStyles = it)) },
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag(PickerDialogTestTags.STYLES_PICKER_PSEUDO_FILTER),
            )

            if (availableCategories.isNotEmpty() || localFilters.selectedCategory != StylesPickerFilterState.ALL_CATEGORY) {
                Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                    HordeTooltipBox(tooltip = "Filter styles by category") {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(HordeColors.SubCardSurface)
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .clickable { categoryMenuOpen = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag(PickerDialogTestTags.STYLES_PICKER_CATEGORY_BUTTON),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (localFilters.selectedCategory == StylesPickerFilterState.ALL_CATEGORY) {
                                    "Category: All"
                                } else {
                                    localFilters.selectedCategory
                                },
                                fontSize = 11.sp,
                                color = if (localFilters.selectedCategory == StylesPickerFilterState.ALL_CATEGORY) {
                                    HordeColors.TextSecondary
                                } else {
                                    HordeColors.TealSoft
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp),
                            )
                            Icon(
                                imageVector = Icons.Outlined.ArrowDropDown,
                                contentDescription = null,
                                tint = HordeColors.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                        modifier = Modifier.heightIn(max = 320.dp),
                    ) {
                        val allLabel = StylesPickerFilterState.ALL_CATEGORY
                        val allSelected = localFilters.selectedCategory == allLabel
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = allLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (allSelected) HordeColors.TealSoft else HordeColors.TextPrimary,
                                )
                            },
                            onClick = {
                                updateFilters(localFilters.copy(selectedCategory = allLabel))
                                categoryMenuOpen = false
                            },
                        )
                        availableCategories.forEach { cat ->
                            val selected = localFilters.selectedCategory.equals(cat, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cat,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) HordeColors.TealSoft else HordeColors.TextPrimary,
                                    )
                                },
                                onClick = {
                                    updateFilters(localFilters.copy(selectedCategory = cat))
                                    categoryMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(if (localTwoColumns) 2 else 1),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag(PickerDialogTestTags.STYLES_PICKER_GRID),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = filtered,
                key = { "${it.source}:${it.id}" },
                span = { style ->
                    if (style.id == "none") GridItemSpan(maxLineSpan) else GridItemSpan(1)
                },
            ) { style ->
                val active = style.id in selectedStyleIds
                val previews = style.previewImageUrls.ifEmpty {
                    listOfNotNull(style.previewImageUrl)
                }.take(3)
                val sourceLabel = when {
                    PseudoModels.isPseudoStyle(style) -> "Pseudo-model"
                    style.inApi && style.inRepo -> "Styles API · Repo"
                    style.inApi -> "Styles API"
                    style.inRepo -> "Styles repo"
                    else -> style.source
                }
                val subtitle = buildList {
                    add(sourceLabel)
                    if (!PseudoModels.isPseudoStyle(style)) {
                        style.model?.let { add(it) }
                    }
                    if (style.categories.isNotEmpty()) {
                        add(style.categories.take(2).joinToString(", "))
                    }
                }.joinToString(" · ")

                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("style_picker_card_${style.id}")
                        .border(
                            1.dp,
                            if (active) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelect(style) },
                ) {
                    if (localTwoColumns && style.id != "none") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (previews.isNotEmpty()) {
                                AsyncImage(
                                    model = previews.first(),
                                    contentDescription = style.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(80.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = style.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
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
                                    Text(
                                        text = subtitle,
                                        fontSize = 11.sp,
                                        color = HordeColors.TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
                                    if (multiStyleEnabled) {
                                        Checkbox(checked = active, onCheckedChange = { onSelect(style) })
                                    } else {
                                        RadioButton(selected = active, onClick = { onSelect(style) })
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (previews.isNotEmpty() && style.id != "none") {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    previews.forEach { previewUrl ->
                                        AsyncImage(
                                            model = previewUrl,
                                            contentDescription = style.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = style.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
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
                                Text(
                                    text = subtitle,
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (multiStyleEnabled && style.id != "none") {
                                Checkbox(checked = active, onCheckedChange = { onSelect(style) })
                            } else {
                                RadioButton(selected = active, onClick = { onSelect(style) })
                            }
                        }
                    }
                }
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
                    Text("Go", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
                                            Column(modifier = Modifier.weight(1f)) {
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
                                                        "M ${String.format(Locale.US, "%.2f", fav.strengthModel)} · C ${String.format(Locale.US, "%.2f", fav.strengthClip)} · #${fav.modelId} · v${fav.modelVersionId}"
                                                    is AssetFavorite.TextualInversion ->
                                                        "W ${String.format(Locale.US, "%.2f", fav.strength)} · #${fav.modelId}${if (fav.triggerText.isNotBlank()) " · ${fav.triggerText}" else ""}"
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
                                                    color = Color(0xFF020617),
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
                Text("Save", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
                sliderPosition = SliderMath.strengthToSlider(strengthModel),
                onSliderChange = { pos -> strengthModel = SliderMath.sliderToStrength(pos) },
                onManualChange = { v -> strengthModel = v },
                decimals = 2,
                zone = SliderMath.strengthZone(strengthModel),
                enabled = true,
            )

            if (favorite is AssetFavorite.Lora) {
                LogFloatSliderRow(
                    label = "Preferred CLIP weight",
                    value = strengthClip,
                    sliderPosition = SliderMath.strengthToSlider(strengthClip),
                    onSliderChange = { pos -> strengthClip = SliderMath.sliderToStrength(pos) },
                    onManualChange = { v -> strengthClip = v },
                    decimals = 2,
                    zone = SliderMath.strengthZone(strengthClip),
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
    var draft by remember(lora.id, lora.modelId) { mutableStateOf(lora) }
    LaunchedEffect(lora.versions, lora.previews, lora.description, lora.trainedWords) {
        if (lora.versions.size > draft.versions.size ||
            (draft.previews.isEmpty() && lora.previews.isNotEmpty()) ||
            (draft.description.isBlank() && lora.description.isNotBlank()) ||
            (draft.trainedWords.isEmpty() && lora.trainedWords.isNotEmpty()) ||
            (draft.baseModel.isBlank() && lora.baseModel.isNotBlank())
        ) {
            draft = draft.copy(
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
                Text(confirmLabel, color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
            Text(
                text = "Version: ${draft.versionName} (${draft.baseModel}) · v${draft.modelVersionId}$sizeSuffix",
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

            if (cleanVersionDesc.isNotBlank() || cleanModelDesc.isNotBlank()) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp)),
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (cleanVersionDesc.isNotBlank()) {
                            Text(
                                text = cleanVersionDesc,
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (cleanModelDesc.isNotBlank() && cleanModelDesc != cleanVersionDesc) {
                            Text(
                                text = cleanModelDesc,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            LogFloatSliderRow(
                label = "Model weight",
                value = draft.strengthModel,
                sliderPosition = SliderMath.strengthToSlider(draft.strengthModel),
                onSliderChange = { pos -> draft = draft.copy(strengthModel = SliderMath.sliderToStrength(pos)) },
                onManualChange = { v -> draft = draft.copy(strengthModel = v) },
                decimals = 2,
                zone = SliderMath.strengthZone(draft.strengthModel),
                enabled = true,
            )

            LogFloatSliderRow(
                label = "Clip weight",
                value = draft.strengthClip,
                sliderPosition = SliderMath.strengthToSlider(draft.strengthClip),
                onSliderChange = { pos -> draft = draft.copy(strengthClip = SliderMath.sliderToStrength(pos)) },
                onManualChange = { v -> draft = draft.copy(strengthClip = v) },
                decimals = 2,
                zone = SliderMath.strengthZone(draft.strengthClip),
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
                    Text("Select anyway", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
                    Text("Select anyway", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
    var draft by remember(ti) { mutableStateOf(ti) }
    var includeMaturePreviews by remember(ti, defaultIncludeMaturePreviews) {
        mutableStateOf(defaultIncludeMaturePreviews || ti.isNsfw)
    }
    val previews = draft.previewsForDisplay().filter { includeMaturePreviews || !it.isMature }
    val cleanVersionDesc = remember(draft.selectedVersion?.description) {
        CivitaiModelHelper.formatDescription(draft.selectedVersion?.description)
    }
    val cleanModelDesc = remember(draft.description) {
        CivitaiModelHelper.formatDescription(draft.description)
    }
    val snippet = "(embedding:${draft.modelId}:${String.format(Locale.US, "%.2f", draft.strength)})"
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
                Text(confirmLabel, color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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

            if (cleanVersionDesc.isNotBlank() || cleanModelDesc.isNotBlank()) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp)),
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (cleanVersionDesc.isNotBlank()) {
                            Text(
                                text = cleanVersionDesc,
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (cleanModelDesc.isNotBlank() && cleanModelDesc != cleanVersionDesc) {
                            Text(
                                text = cleanModelDesc,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            LogFloatSliderRow(
                label = "Weight",
                value = draft.strength,
                sliderPosition = SliderMath.strengthToSlider(draft.strength),
                onSliderChange = { pos -> draft = draft.copy(strength = SliderMath.sliderToStrength(pos)) },
                onManualChange = { v -> draft = draft.copy(strength = v) },
                decimals = 2,
                zone = SliderMath.strengthZone(draft.strength),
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
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onOpenCivitaiUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val config = LocalConfiguration.current
    val useFullScreen = config.screenWidthDp < 600 || config.screenHeightDp < 700
    var resolvedPreview by remember(target.preview.url) { mutableStateOf(target.preview) }
    var isLoadingMeta by remember(target.preview.url) { mutableStateOf(false) }

    var zoomScale by remember(target.preview.url) { mutableFloatStateOf(1f) }
    var offsetX by remember(target.preview.url) { mutableFloatStateOf(0f) }
    var offsetY by remember(target.preview.url) { mutableFloatStateOf(0f) }

    LaunchedEffect(target.preview.url) {
        if (resolvedPreview.metadata == null && !resolvedPreview.metaUnavailable) {
            isLoadingMeta = true
            resolvedPreview = onResolveMetadata(resolvedPreview, target.modelVersionId)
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    IconButton(onClick = onDismiss) {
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
                                                modifier = Modifier.size(26.dp),
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, "Copy prompt", modifier = Modifier.size(14.dp))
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
                                                modifier = Modifier.size(26.dp),
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, "Copy negative prompt", modifier = Modifier.size(14.dp))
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
                Text("In-app WebView", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
fun CivitaiWebViewDialog(
    url: String,
    onApplyParsedMetadata: (ParsedImageMetadata, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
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
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Civitai",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, "Close")
                    }
                }
                AiHordeWebViewPane(
                    onApplyParsedMetadata = onApplyParsedMetadata,
                    onShowMessage = onShowMessage,
                    initialUrl = url,
                    homeContentDescription = "Civitai Home",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

