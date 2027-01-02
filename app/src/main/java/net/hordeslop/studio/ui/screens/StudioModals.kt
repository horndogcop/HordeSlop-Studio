package net.hordeslop.studio.ui.screens

import android.os.Build

import net.hordeslop.studio.data.remote.StylesRepositoryNames as RepositoryNames
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import net.hordeslop.studio.domain.DimensionLockPolicy
import net.hordeslop.studio.domain.BrowserPresentation
import net.hordeslop.studio.domain.ModelOverrideCompatibility
import net.hordeslop.studio.domain.ModelStyleBrowserEngine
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
import androidx.compose.material3.LinearProgressIndicator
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
import net.hordeslop.studio.ui.components.MediaViewerDialogShell
import net.hordeslop.studio.ui.components.CivitaiPreviewThumbnail
import net.hordeslop.studio.ui.components.CivitaiPreviewBlurOverlay
import net.hordeslop.studio.ui.components.CivitaiVideoPreviewPlayer
import net.hordeslop.studio.ui.components.boundedPreviewPan
import net.hordeslop.studio.ui.components.boundedMediaZoomOffset
import net.hordeslop.studio.ui.components.civitaiPreviewViewportHeight
import net.hordeslop.studio.ui.components.MediaViewerPagerChevrons
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import net.hordeslop.studio.domain.NumberFormatters
import kotlin.math.roundToInt
import net.hordeslop.studio.domain.AspectRatioPreset
import net.hordeslop.studio.domain.BrowserPaginationEngine
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.CivitaiBaseModelGroup
import net.hordeslop.studio.domain.CivitaiLinkOpenPreference
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.StyleAssetResolver
import net.hordeslop.studio.domain.runCatchingCancellable
import net.hordeslop.studio.domain.CivitaiImageMetadata
import net.hordeslop.studio.domain.CivitaiMetadataFetchResult
import net.hordeslop.studio.domain.CivitaiModelHelper
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.domain.CivitaiPreviewDisplayPolicy
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.CivitaiVersion
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeModelAvailability
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.MegapixelPreset
import net.hordeslop.studio.domain.ModelBaselines
import net.hordeslop.studio.domain.ModelsPickerFilterState
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.ModelPresetResolver
import net.hordeslop.studio.domain.ModelSelectionDispatchMode
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.UserModelPreset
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
import net.hordeslop.studio.ui.components.BrowserPaginationBar
import net.hordeslop.studio.ui.components.PagedScrollToggleChip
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
    fontFamily: FontFamily? = null,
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
            fontFamily = fontFamily,
            maxLines = maxLines,
            overflow = overflow,
        )
    } else {
        Box(modifier = modifier) {
            Text(
                text = text,
                modifier = Modifier.clearAndSetSemantics {},
                color = outlineColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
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
                fontFamily = fontFamily,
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
        val isWide = maxWidth >= 700.dp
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
        var loadFailed by remember(previewUrl) { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            if (!loadFailed) {
                AsyncImage(
                    model = previewUrl,
                    contentDescription = "$title enlarged preview",
                    contentScale = ContentScale.Fit,
                    onSuccess = { loadFailed = false },
                    onError = { loadFailed = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .testTag("enlarged_preview_image"),
                )
            } else {
                Text(
                    text = "Preview unavailable",
                    color = HordeColors.TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(24.dp)
                        .testTag("enlarged_preview_fallback"),
                )
            }
        }
    }
}

@Composable
private fun <T> rememberSyncedFilterState(
    defaultValue: () -> T,
    externalState: T?,
    onExternalStateChange: ((T) -> Unit)?,
): Pair<T, ((T) -> T) -> Unit> {
    var localFilter by remember { mutableStateOf(externalState ?: defaultValue()) }
    val activeFilter = externalState ?: localFilter
    val latestFilter by rememberUpdatedState(activeFilter)
    val latestOnChange by rememberUpdatedState(onExternalStateChange)
    val updateFilter: ((T) -> T) -> Unit = remember {
        { transform ->
            val next = transform(latestFilter)
            localFilter = next
            latestOnChange?.invoke(next)
        }
    }
    return activeFilter to updateFilter
}

@Composable
private fun PickerHeaderToggleCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 6.dp,
    spacerWidth: Dp = 6.dp,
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
            .padding(horizontal = horizontalPadding),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(spacerWidth))
        Text(label, fontSize = 12.sp, color = HordeColors.TextSecondary)
    }
}

@Composable
private fun PreviewOverlayCard(
    selected: Boolean,
    cornerRadius: Dp,
    minPreviewHeight: Dp,
    previewUrl: String?,
    previewContentDescription: String,
    cardTestTag: String,
    previewBgTestTag: String,
    onClickLabel: String,
    onClick: () -> Unit,
    blurPreview: Boolean = false,
    previewBlurTag: String? = null,
    onRevealPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    fillHeight: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val hasPreview = previewUrl != null
    val resolvedBorder = borderColor ?: if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle
    Surface(
        color = HordeColors.SubCardSurface,
        shape = shape,
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                resolvedBorder,
                shape,
            )
            .clip(shape)
            .clickable(onClickLabel = onClickLabel, onClick = if (blurPreview && onRevealPreview != null) onRevealPreview else onClick)
            .testTag(cardTestTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .let { base ->
                    if (fillHeight) base.fillMaxHeight()
                    else base.heightIn(min = if (hasPreview) minPreviewHeight else Dp.Unspecified)
                },
        ) {
            if (previewUrl != null) {
                AsyncImage(
                    model = previewUrl,
                    contentDescription = previewContentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(shape)
                        .then(
                            if (blurPreview && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(24.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                            } else {
                                Modifier
                            },
                        )
                        .testTag(previewBgTestTag),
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
            if (blurPreview) {
                CivitaiPreviewBlurOverlay(
                    modifier = Modifier.matchParentSize(),
                    testTag = previewBlurTag,
                )
            }
            content()
        }
    }
}

@Composable
private fun AssetPreviewStrip(
    assetName: String,
    previewUrls: List<String>,
    thumbnailWidth: Dp,
    thumbnailHeight: Dp,
    rowTestTag: String,
    thumbnailTagPrefix: String,
    onPreviewClick: (String) -> Unit,
) {
    if (previewUrls.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag(rowTestTag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        previewUrls.forEachIndexed { idx, url ->
            AsyncImage(
                model = url,
                contentDescription = "$assetName preview $idx",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = thumbnailWidth, height = thumbnailHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .testTag("${thumbnailTagPrefix}_$idx")
                    .clickable { onPreviewClick(url) },
            )
        }
    }
}

@Composable
private fun AssetInfoModalScaffold(
    title: String,
    subtitle: String?,
    subtitleColor: Color,
    dialogTestTag: String,
    closeTooltip: String,
    closeTestTag: String,
    previewUrls: List<String>,
    thumbnailWidth: Dp,
    thumbnailHeight: Dp,
    previewRowTestTag: String,
    previewTagPrefix: String,
    onDismiss: () -> Unit,
    extraFooterAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var enlargedPreviewUrl by remember { mutableStateOf<String?>(null) }

    enlargedPreviewUrl?.let { url ->
        EnlargedPreviewDialog(
            title = title,
            previewUrl = url,
            onDismiss = { enlargedPreviewUrl = null },
        )
    }

    HordeModalDialog(
        modifier = Modifier.testTag(dialogTestTag),
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = subtitleColor,
                        fontSize = 11.sp,
                    )
                }
            }
        },
        footer = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                extraFooterAction?.invoke()
                HordeTextButton(
                    tooltip = closeTooltip,
                    onClick = onDismiss,
                    modifier = Modifier.testTag(closeTestTag),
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
            AssetPreviewStrip(
                assetName = title,
                previewUrls = previewUrls,
                thumbnailWidth = thumbnailWidth,
                thumbnailHeight = thumbnailHeight,
                rowTestTag = previewRowTestTag,
                thumbnailTagPrefix = previewTagPrefix,
                onPreviewClick = { enlargedPreviewUrl = it },
            )
            content()
        }
    }
}

@Composable
private fun AxisDimensionControl(
    label: String,
    draftValue: String,
    parsedValue: Int,
    isHardLocked: Boolean,
    isSoftLocked: Boolean,
    alpha: Float,
    stateDescriptionText: String,
    fieldTestTag: String,
    lockIconTestTag: String,
    minusTestTag: String,
    plusTestTag: String,
    onValueChange: (String) -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lowerLabel = label.lowercase()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedTextField(
            value = draftValue,
            onValueChange = { raw ->
                if (!isHardLocked) {
                    onValueChange(raw)
                }
            },
            readOnly = isHardLocked,
            enabled = !isHardLocked,
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = if (isHardLocked) {
                {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = "$label locked",
                        tint = HordeColors.TextMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .testTag(lockIconTestTag),
                    )
                }
            } else null,
            colors = if (isSoftLocked) {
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
                .alpha(alpha)
                .testTag(fieldTestTag)
                .semantics {
                    stateDescription = stateDescriptionText
                },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(
                onClick = { onStep(-1) },
                enabled = !isHardLocked && parsedValue > SizeMathEngine.MIN_DIMENSION,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag(minusTestTag),
            ) {
                Icon(
                    Icons.Outlined.Remove,
                    contentDescription = "Decrease $lowerLabel",
                    modifier = Modifier.size(16.dp),
                )
            }
            OutlinedButton(
                onClick = { onStep(1) },
                enabled = !isHardLocked && parsedValue < SizeMathEngine.MAX_STEP_DIMENSION,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag(plusTestTag),
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "Increase $lowerLabel",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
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

    fun stepAxis(
        isHardLocked: Boolean,
        current: Int,
        deltaSteps: Int,
        applyPrimary: (Int) -> Unit,
        syncPartner: (Int) -> Pair<Int, Int>,
    ) {
        if (isHardLocked) return
        val next = SizeMathEngine.stepDimension(current, deltaSteps)
        applyPrimary(next)
        val (nextW, nextH) = syncPartner(next)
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
                AxisDimensionControl(
                    label = "Width",
                    draftValue = draftW,
                    parsedValue = parsedW,
                    isHardLocked = isWidthHardLocked,
                    isSoftLocked = isWidthSoftLocked,
                    alpha = widthAlpha,
                    stateDescriptionText = widthStateDesc,
                    fieldTestTag = "size_picker_width_field",
                    lockIconTestTag = "size_picker_width_lock_icon",
                    minusTestTag = "size_picker_width_minus",
                    plusTestTag = "size_picker_width_plus",
                    onValueChange = { raw ->
                        draftW = raw
                        raw.toIntOrNull()?.takeIf { it > 0 }?.let { typedW ->
                            val snappedW = SizeMathEngine.snapTo64(typedW)
                                .coerceAtMost(SizeMathEngine.MAX_STEP_DIMENSION)
                            val nextH = syncPartnerForWidth(snappedW)
                            syncUnlockedPresetsForDimensions(snappedW, nextH)
                        }
                    },
                    onStep = { delta ->
                        stepAxis(
                            isHardLocked = isWidthHardLocked,
                            current = parsedW,
                            deltaSteps = delta,
                            applyPrimary = { draftW = it.toString() },
                            syncPartner = { nextW -> nextW to syncPartnerForWidth(nextW) },
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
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
                AxisDimensionControl(
                    label = "Height",
                    draftValue = draftH,
                    parsedValue = parsedH,
                    isHardLocked = isHeightHardLocked,
                    isSoftLocked = isHeightSoftLocked,
                    alpha = heightAlpha,
                    stateDescriptionText = heightStateDesc,
                    fieldTestTag = "size_picker_height_field",
                    lockIconTestTag = "size_picker_height_lock_icon",
                    minusTestTag = "size_picker_height_minus",
                    plusTestTag = "size_picker_height_plus",
                    onValueChange = { raw ->
                        draftH = raw
                        raw.toIntOrNull()?.takeIf { it > 0 }?.let { typedH ->
                            val snappedH = SizeMathEngine.snapTo64(typedH)
                                .coerceAtMost(SizeMathEngine.MAX_STEP_DIMENSION)
                            val nextW = syncPartnerForHeight(snappedH)
                            syncUnlockedPresetsForDimensions(nextW, snappedH)
                        }
                    },
                    onStep = { delta ->
                        stepAxis(
                            isHardLocked = isHeightHardLocked,
                            current = parsedH,
                            deltaSteps = delta,
                            applyPrimary = { draftH = it.toString() },
                            syncPartner = { nextH -> syncPartnerForHeight(nextH) to nextH },
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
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
    onTogglePreviews: ((Boolean) -> Unit)? = null,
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
    defaultPagedMode: Boolean = false,
    currentCfg: Float = 7.0f,
    currentWidth: Int = 1024,
    currentHeight: Int = 1024,
    modelPresets: Map<String, UserModelPreset> = emptyMap(),
    categoryPresets: Map<ModelBaselineKind, UserModelPreset> = emptyMap(),
    modelSelectionDispatchMode: ModelSelectionDispatchMode = ModelSelectionDispatchMode.HORDE_CHOSEN,
    isModelOverride: Boolean = false,
    modelOverrideCompatibility: ModelOverrideCompatibility = ModelOverrideCompatibility.ALLOWED,
) {
    var pagedMode by remember(defaultPagedMode) { mutableStateOf(defaultPagedMode) }
    val (activeFilter, updateFilter) = rememberSyncedFilterState(
        defaultValue = { ModelsPickerFilterState() },
        externalState = filterState,
        onExternalStateChange = onFilterStateChange,
    )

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
    val filtered = remember(models, effectiveFilter, pinNonSdModels) {
        effectiveFilter.filterModels(models, pinNonSdModels = pinNonSdModels)
    }
    val selectionAllowed = !isModelOverride || modelOverrideCompatibility.isAllowed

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

    HordeAdaptiveModalDialog(
        modifier = Modifier.testTag("model_picker_dialog"),
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        twoColumnsRequested = effectiveFilter.effectiveColumns() >= 2,
        header = { metrics ->
            ModelBrowserHeader(
                title = "Select Models (${filteredPseudoModels.size + filtered.size})",
                selectable = true,
                multiModelEnabled = multiModelEnabled,
                showModelPreviews = showModelPreviews,
                pagedMode = pagedMode,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                onToggleMultiModel = onToggleMultiModel,
                onTogglePreviews = onTogglePreviews,
                onTogglePagedMode = { pagedMode = !pagedMode },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
        },
        footer = {
            val actionLabel = if (multiModelEnabled) "Confirm" else "Done"
            HordeTextButton(
                tooltip = actionLabel,
                onClick = onDismiss,
                modifier = Modifier.testTag("model_picker_confirm_button"),
            ) {
                Text(actionLabel)
            }
        },
    ) { metrics ->
        val maxColumns = ModelStyleBrowserEngine.maxColumnsForWidth(metrics.availableWidth.value)
        val resolvedColumns = ModelStyleBrowserEngine.clampColumns(
            requested = effectiveFilter.effectiveColumns(),
            availableWidthDp = metrics.availableWidth.value,
        )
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
            resolvedColumns = resolvedColumns,
            maxColumns = maxColumns,
            gridModifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            onUpdateFilter = updateFilter,
            onToggleModel = { modelName ->
                if (selectionAllowed) {
                    onToggleModel(modelName)
                }
            },
            onChangeDispatchMode = onChangeDispatchMode,
            onSaveDefaults = onSaveDefaults,
            onResetDefaults = onResetDefaults,
            onApplyModel = { model ->
                if (selectionAllowed) {
                    onApplyModel(model)
                }
            },
            onTapModel = { model ->
                if (onTapModel != null) {
                    onTapModel(model)
                } else {
                    inspectedModel = model
                }
            },
            onTapPseudoModel = { pseudo -> inspectedPseudoModel = pseudo },
            modelsAvailabilityStale = modelsAvailabilityStale,
            modelsFetchError = modelsFetchError,
            onRefreshModels = onRefreshModels,
            pagedMode = pagedMode,
            pinNonSdModels = pinNonSdModels,
            currentCfg = currentCfg,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            modelPresets = modelPresets,
            categoryPresets = categoryPresets,
            modelSelectionDispatchMode = modelSelectionDispatchMode,
            isModelOverride = isModelOverride,
            modelOverrideCompatibility = modelOverrideCompatibility,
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
    onTogglePreviews: ((Boolean) -> Unit)? = null,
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
    defaultPagedMode: Boolean = false,
    currentCfg: Float = 7.0f,
    currentWidth: Int = 1024,
    currentHeight: Int = 1024,
    modelPresets: Map<String, UserModelPreset> = emptyMap(),
    categoryPresets: Map<ModelBaselineKind, UserModelPreset> = emptyMap(),
    modelSelectionDispatchMode: ModelSelectionDispatchMode = ModelSelectionDispatchMode.HORDE_CHOSEN,
    isModelOverride: Boolean = false,
    modelOverrideCompatibility: ModelOverrideCompatibility = ModelOverrideCompatibility.ALLOWED,
    onUseModel: ((HordeModel) -> Unit)? = null,
    onUsePseudoModel: ((PseudoModel) -> Unit)? = null,
    onFilterGalleryModel: ((HordeModel) -> Unit)? = null,
) {
    var pagedMode by remember(defaultPagedMode) { mutableStateOf(defaultPagedMode) }
    val (activeFilter, updateFilter) = rememberSyncedFilterState(
        defaultValue = { ModelsPickerFilterState() },
        externalState = filterState,
        onExternalStateChange = onFilterStateChange,
    )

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
        val maxColumns = ModelStyleBrowserEngine.maxColumnsForWidth(availableWidth.value)
        val resolvedColumns = ModelStyleBrowserEngine.clampColumns(
            requested = effectiveFilter.effectiveColumns(),
            availableWidthDp = availableWidth.value,
        )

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
                pagedMode = pagedMode,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                onToggleMultiModel = onToggleMultiModel,
                onTogglePreviews = onTogglePreviews,
                onTogglePagedMode = { pagedMode = !pagedMode },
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
                resolvedColumns = resolvedColumns,
                maxColumns = maxColumns,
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
                pagedMode = pagedMode,
                pinNonSdModels = pinNonSdModels,
                currentCfg = currentCfg,
                currentWidth = currentWidth,
                currentHeight = currentHeight,
                modelPresets = modelPresets,
                categoryPresets = categoryPresets,
                modelSelectionDispatchMode = modelSelectionDispatchMode,
                isModelOverride = isModelOverride,
                modelOverrideCompatibility = modelOverrideCompatibility,
                onUseModel = onUseModel,
                onUsePseudoModel = onUsePseudoModel,
                onFilterGalleryModel = onFilterGalleryModel,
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
    pagedMode: Boolean,
    hasActiveFilters: Boolean,
    onToggleMultiModel: (Boolean) -> Unit,
    onTogglePreviews: ((Boolean) -> Unit)?,
    onTogglePagedMode: () -> Unit,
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
            if (onTogglePreviews != null) {
                PickerHeaderToggleCheckbox(
                    label = "Previews",
                    checked = showModelPreviews,
                    onCheckedChange = onTogglePreviews,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            PagedScrollToggleChip(
                paged = pagedMode,
                pagedTooltip = "Switch to scrolling models list",
                scrollTooltip = "Switch to paged models list",
                onToggle = onTogglePagedMode,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("models_paged_toggle"),
            )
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
    resolvedColumns: Int,
    maxColumns: Int,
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
    pagedMode: Boolean = false,
    pinNonSdModels: Boolean = false,
    pageSize: Int = BrowserPaginationEngine.DEFAULT_BROWSER_PAGE_SIZE,
    currentCfg: Float = 7.0f,
    currentWidth: Int = 1024,
    currentHeight: Int = 1024,
    modelPresets: Map<String, UserModelPreset> = emptyMap(),
    categoryPresets: Map<ModelBaselineKind, UserModelPreset> = emptyMap(),
    modelSelectionDispatchMode: ModelSelectionDispatchMode = ModelSelectionDispatchMode.HORDE_CHOSEN,
    isModelOverride: Boolean = false,
    modelOverrideCompatibility: ModelOverrideCompatibility = ModelOverrideCompatibility.ALLOWED,
    onUseModel: ((HordeModel) -> Unit)? = null,
    onUsePseudoModel: ((PseudoModel) -> Unit)? = null,
    onFilterGalleryModel: ((HordeModel) -> Unit)? = null,
) {
    val twoColumnsActive = resolvedColumns >= 2
    val selectionAllowed = !isModelOverride || modelOverrideCompatibility.isAllowed
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val hasFullPageActions = !selectable && (onUseModel != null || onFilterGalleryModel != null)
    val compactCardHeight = when {
        (selectable || hasFullPageActions) && twoColumnsActive -> 228.dp * fontScale
        selectable || hasFullPageActions -> 192.dp * fontScale
        else -> 142.dp * fontScale
    }

    var enlargedPreview by remember { mutableStateOf<Pair<String, String>?>(null) }
    enlargedPreview?.let { (title, url) ->
        EnlargedPreviewDialog(
            title = title,
            previewUrl = url,
            onDismiss = { enlargedPreview = null },
        )
    }
    var currentPage by rememberSaveable(
        pagedMode,
        activeFilter.filterPseudo,
        activeFilter.query,
        activeFilter.selectedCategory,
        pinNonSdModels,
    ) { mutableIntStateOf(1) }
    val totalModelEntries = filteredPseudoModels.size + filteredModels.size
    val pageRange = if (pagedMode) {
        BrowserPaginationEngine.paginateRange(
            totalItems = totalModelEntries,
            page = currentPage,
            pageSize = pageSize,
        )
    } else {
        null
    }
    val displayedPseudoModels = if (pageRange != null) {
        val pseudoEnd = filteredPseudoModels.size
        val start = pageRange.startIndex.coerceAtMost(pseudoEnd)
        val end = pageRange.endIndex.coerceAtMost(pseudoEnd)
        if (start < end) filteredPseudoModels.subList(start, end) else emptyList()
    } else {
        filteredPseudoModels
    }
    val displayedModels = if (pageRange != null) {
        val offset = filteredPseudoModels.size
        val start = (pageRange.startIndex - offset).coerceIn(0, filteredModels.size)
        val end = (pageRange.endIndex - offset).coerceIn(0, filteredModels.size)
        if (start < end) filteredModels.subList(start, end) else emptyList()
    } else {
        filteredModels
    }

    if (isModelOverride && !modelOverrideCompatibility.isAllowed) {
        ModelOverrideBlockedBanner(compatibility = modelOverrideCompatibility)
    }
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
            PickerPresentationDropdown(
                selectedPresentation = activeFilter.effectivePresentation(),
                triggerTestTag = "models_view_dropdown",
                onSelectPresentation = { mode -> onUpdateFilter { it.withPresentation(mode) } },
            )
            if (maxColumns > 1) {
                PickerColumnsDropdown(
                    selectedColumns = resolvedColumns,
                    maxColumns = maxColumns,
                    triggerTestTag = "models_columns_dropdown",
                    onSelectColumns = { cols -> onUpdateFilter { it.withColumns(cols) } },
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
                if (modelSelectionDispatchMode == ModelSelectionDispatchMode.APP_CHOSEN) {
                    Text(
                        text = if (dispatchMode == MultiModelDispatchMode.COMBINED) {
                            "Chosen by App active: app picks 1 random model & auto-applies model/category preset"
                        } else {
                            "Fan-out active: sends 1 request per selected model"
                        },
                        fontSize = 10.sp,
                        color = HordeColors.TealSoft,
                        modifier = Modifier.testTag("multi_model_app_chosen_hint"),
                    )
                }
            }
        }
    }

    val gridState = rememberLazyGridState()
    var lastFilterPseudo by remember { mutableStateOf(activeFilter.filterPseudo) }
    var lastQuery by remember { mutableStateOf(activeFilter.query) }
    var lastSelectedCategory by remember { mutableStateOf(activeFilter.selectedCategory) }
    var lastPagedMode by remember { mutableStateOf(pagedMode) }
    var lastPageNumber by remember { mutableIntStateOf(pageRange?.pageNumber ?: 1) }
    val activePageNumber = pageRange?.pageNumber ?: 1
    LaunchedEffect(activeFilter.filterPseudo, activeFilter.query, activeFilter.selectedCategory, pagedMode, activePageNumber) {
        if (lastFilterPseudo != activeFilter.filterPseudo ||
            lastQuery != activeFilter.query ||
            lastSelectedCategory != activeFilter.selectedCategory ||
            lastPagedMode != pagedMode ||
            lastPageNumber != activePageNumber
        ) {
            lastFilterPseudo = activeFilter.filterPseudo
            lastQuery = activeFilter.query
            lastSelectedCategory = activeFilter.selectedCategory
            lastPagedMode = pagedMode
            lastPageNumber = activePageNumber
            gridState.scrollToItem(0)
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(resolvedColumns),
        modifier = gridModifier
            .testTag("models_picker_grid_${resolvedColumns}col"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        gridItems(displayedPseudoModels, key = { "pseudo_${it.styleId}" }) { pseudo ->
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
                            if (selectionAllowed) {
                                onToggleModel(pseudo.displayName)
                            }
                        } else {
                            onTapPseudoModel(pseudo)
                        }
                    }
                    .testTag("pseudo_model_card_${pseudo.styleId}"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(cardPadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            HordeIconButton(
                                tooltip = "Inspect ${pseudo.displayName} details",
                                onClick = { onTapPseudoModel(pseudo) },
                                modifier = Modifier.testTag("pseudo_model_info_button_${pseudo.styleId}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Inspect ${pseudo.displayName}",
                                    tint = HordeColors.TealSoft,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (selectable) {
                                RadioButton(
                                    selected = selected,
                                    enabled = selectionAllowed,
                                    onClick = {
                                        if (selectionAllowed) {
                                            onToggleModel(pseudo.displayName)
                                        }
                                    },
                                    modifier = Modifier.testTag("pseudo_model_select_control_${pseudo.styleId}"),
                                )
                            }
                        }
                    }
                    if (!selectable && onUsePseudoModel != null) {
                        BrowserCardActionButton(
                            label = "Use",
                            tooltip = "Use ${pseudo.displayName} in Image Generation",
                            testTag = "pseudo_model_use_button_${pseudo.styleId}",
                            enabled = selectionAllowed,
                            highlight = true,
                            onClick = { onUsePseudoModel(pseudo) },
                        )
                    }
                }
            }
        }
        gridItems(displayedModels, key = { it.name }) { model ->
            val selected = selectable && model.name in selectedModels
            val cardPadding = if (twoColumnsActive) 8.dp else 10.dp
            val isLargePresentation = activeFilter.effectivePresentation() == BrowserPresentation.LARGE
            val previewUrl = model.previewImageUrls.firstOrNull()
            val hasCompactPreview = !isLargePresentation && showModelPreviews && previewUrl != null
            val hasLargeOutline = false
            val textOutline = if (isLargePresentation) hasLargeOutline else hasCompactPreview

            val cardInnerContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .let { base -> if (!isLargePresentation) base.fillMaxHeight() else base.fillMaxWidth() }
                        .padding(cardPadding),
                    verticalArrangement = if (!isLargePresentation) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp),
                ) {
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
                                    color = if (textOutline) Color.White else HordeColors.TextPrimary,
                                    outlineColor = Color.Black,
                                    hasOutline = textOutline,
                                    maxLines = if (!isLargePresentation || twoColumnsActive) 2 else Int.MAX_VALUE,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Inspect ${model.name}",
                                    tint = if (textOutline) Color.White.copy(alpha = 0.9f) else HordeColors.TealSoft,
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
                                    textOutline -> Color.White.copy(alpha = 0.9f)
                                    model.workers <= 0 && model.availabilityKnown -> HordeColors.AmberText
                                    else -> HordeColors.TextMuted
                                },
                                outlineColor = Color.Black,
                                hasOutline = textOutline,
                                maxLines = if (!isLargePresentation || twoColumnsActive) 2 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isLargePresentation && model.description.isNotBlank()) {
                                Text(
                                    text = model.description,
                                    fontSize = 11.sp,
                                    color = HordeColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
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
                                    textOutline -> Color.Black.copy(alpha = 0.65f)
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
                                        textOutline -> Color.White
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
                            val normKey = ModelPresetResolver.normalizeModelKey(model.name)
                            val hasModelPreset = modelPresets.keys.any { ModelPresetResolver.normalizeModelKey(it) == normKey }
                            val kind = ModelBaselines.classifyModel(model)
                            val hasCategoryPreset = categoryPresets.containsKey(kind)
                            if (hasModelPreset || hasCategoryPreset) {
                                OutlinedText(
                                    text = if (hasModelPreset) "Preset saved" else "${kind.displayLabel} preset",
                                    fontSize = 10.sp,
                                    color = HordeColors.TealSoft,
                                    outlineColor = Color.Black,
                                    hasOutline = textOutline,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .testTag("model_preset_badge_${model.name}"),
                                )
                            }
                        }
                        if (selectable) {
                            if (multiModelEnabled) {
                                Checkbox(
                                    checked = selected,
                                    enabled = selectionAllowed,
                                    onCheckedChange = {
                                        if (selectionAllowed) {
                                            onToggleModel(model.name)
                                        }
                                    },
                                    modifier = Modifier.testTag("model_select_control_${model.name}"),
                                )
                            } else {
                                RadioButton(
                                    selected = selected,
                                    enabled = selectionAllowed,
                                    onClick = {
                                        if (selectionAllowed) {
                                            onToggleModel(model.name)
                                        }
                                    },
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
                                    color = if (selectionAllowed) HordeColors.TealSoft else HordeColors.TextMuted.copy(alpha = 0.6f),
                                    outlineColor = Color.Black,
                                    hasOutline = textOutline,
                                    modifier = Modifier
                                        .clickable(enabled = selectionAllowed) { onApplyModel(model) }
                                        .testTag("model_use_defaults_button_${model.name}"),
                                )
                            }
                            val cfgStr = String.format(java.util.Locale.US, "%.1f", currentCfg)
                            HordeTooltipBox(tooltip = "Save preset (${currentSteps}s, CFG $cfgStr, $currentSampler/$currentScheduler, clip $currentClipSkip, ${currentWidth}×${currentHeight})") {
                                OutlinedText(
                                    text = "Save ($currentSteps / $currentSampler)",
                                    fontSize = 11.sp,
                                    color = if (textOutline) Color.White.copy(alpha = 0.9f) else HordeColors.TextSecondary,
                                    outlineColor = Color.Black,
                                    hasOutline = textOutline,
                                    modifier = Modifier
                                        .clickable { onSaveDefaults(model.name) }
                                        .testTag("model_save_defaults_button_${model.name}"),
                                )
                            }
                            HordeTooltipBox(tooltip = "Reset to original defaults") {
                                OutlinedText(
                                    text = "Reset",
                                    fontSize = 11.sp,
                                    color = if (textOutline) Color.White.copy(alpha = 0.75f) else HordeColors.TextMuted,
                                    outlineColor = Color.Black,
                                    hasOutline = textOutline,
                                    modifier = Modifier
                                        .clickable { onResetDefaults(model.name) }
                                        .testTag("model_reset_defaults_button_${model.name}"),
                                )
                            }
                        }
                    } else if (hasFullPageActions) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (onUseModel != null) {
                                BrowserCardActionButton(
                                    label = "Use",
                                    tooltip = "Use ${model.name} without overwriting your current settings",
                                    testTag = "model_use_button_${model.name}",
                                    enabled = selectionAllowed,
                                    hasOutline = textOutline,
                                    highlight = true,
                                    onClick = { onUseModel(model) },
                                )
                            }
                            if (onFilterGalleryModel != null) {
                                BrowserCardActionButton(
                                    label = "Filter gallery",
                                    tooltip = "Show Gallery images produced by ${model.name}",
                                    testTag = "model_filter_gallery_button_${model.name}",
                                    hasOutline = textOutline,
                                    onClick = { onFilterGalleryModel(model) },
                                )
                            }
                        }
                    }
                }
            }

            if (isLargePresentation) {
                BrowserLargeCard(
                    selected = selected,
                    cornerRadius = 12.dp,
                    previewUrl = if (showModelPreviews) previewUrl else null,
                    previewContentDescription = model.name,
                    showEmptyPreviewPlaceholder = showModelPreviews,
                    emptyPlaceholderText = model.baseline.ifBlank { "Model" },
                    cardTestTag = "model_card_${model.name}",
                    previewTestTag = "model_large_preview_${model.name}",
                    onClickLabel = if (selectable) {
                        if (selected) "Deselect ${model.name}" else "Select ${model.name}"
                    } else {
                        "Inspect ${model.name} details"
                    },
                    onClick = {
                        if (selectable) {
                            if (selectionAllowed) {
                                onToggleModel(model.name)
                            }
                        } else {
                            onTapModel(model)
                        }
                    },
                    onClickPreview = {
                        if (previewUrl != null) {
                            enlargedPreview = model.name to previewUrl
                        }
                    },
                    content = cardInnerContent,
                )
            } else {
                PreviewOverlayCard(
                    selected = selected,
                    cornerRadius = 12.dp,
                    minPreviewHeight = 96.dp,
                    previewUrl = if (hasCompactPreview) previewUrl else null,
                    previewContentDescription = model.name,
                    cardTestTag = "model_card_${model.name}",
                    previewBgTestTag = "model_card_preview_bg_${model.name}",
                    onClickLabel = if (selectable) {
                        if (selected) "Deselect ${model.name}" else "Select ${model.name}"
                    } else {
                        "Inspect ${model.name} details"
                    },
                    onClick = {
                        if (selectable) {
                            if (selectionAllowed) {
                                onToggleModel(model.name)
                            }
                        } else {
                            onTapModel(model)
                        }
                    },
                    modifier = Modifier.heightIn(min = compactCardHeight),
                    fillHeight = true,
                    content = cardInnerContent,
                )
            }
        }
    }
    if (pageRange != null && pageRange.totalItems > 0) {
        BrowserPaginationBar(
            pageNumber = pageRange.pageNumber,
            totalPages = pageRange.totalPages,
            startIndex = pageRange.startIndex,
            endIndex = pageRange.endIndex,
            totalItems = pageRange.totalItems,
            onFirstPage = { currentPage = 1 },
            onPreviousPage = { currentPage = (pageRange.pageNumber - 1).coerceAtLeast(1) },
            onNextPage = { currentPage = (pageRange.pageNumber + 1).coerceAtMost(pageRange.totalPages) },
            onLastPage = { currentPage = pageRange.totalPages },
            tagPrefix = "models",
        )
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
    AssetInfoModalScaffold(
        title = model.name,
        subtitle = HordeModelAvailability.formatCardSubtitle(
            model = model,
            isStale = modelsAvailabilityStale,
        ),
        subtitleColor = if (model.workers <= 0 && model.availabilityKnown) HordeColors.AmberText else HordeColors.TextMuted,
        dialogTestTag = "model_info_dialog",
        closeTooltip = "Close model info",
        closeTestTag = "model_info_close_button",
        previewUrls = model.previewImageUrls,
        thumbnailWidth = 180.dp,
        thumbnailHeight = 140.dp,
        previewRowTestTag = "model_previews_horizontal_row",
        previewTagPrefix = "model_preview_thumbnail",
        onDismiss = onDismiss,
        extraFooterAction = onViewModelWorkers?.let { viewWorkers ->
            @Composable {
                HordeOutlinedButton(
                    tooltip = "View AI Horde workers currently serving this model",
                    onClick = {
                        onDismiss()
                        viewWorkers(model)
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("model_info_view_workers_button"),
                ) {
                    Text("View Workers", fontSize = 12.sp)
                }
            }
        },
    ) {
        if (fullDescription.isNotBlank()) {
                DetailRow(label = "Description", value = fullDescription)
            }
            val cleanHomepage = model.homepage.trim()
            if (cleanHomepage.isNotEmpty()) {
                val uriHandler = LocalUriHandler.current
                val isWebUrl = cleanHomepage.startsWith("https://", ignoreCase = true) ||
                    cleanHomepage.startsWith("http://", ignoreCase = true)
                DetailRow(
                    label = "Homepage",
                    value = cleanHomepage,
                    valueColor = if (isWebUrl) HordeColors.TealSoft else HordeColors.TextPrimary,
                    onClick = if (isWebUrl) {
                        { runCatching { uriHandler.openUri(cleanHomepage) } }
                    } else {
                        null
                    },
                    tooltip = if (isWebUrl) "Open model homepage" else null,
                    onClickLabel = if (isWebUrl) "Open homepage for ${model.name}" else null,
                    valueTestTag = "model_info_homepage_row",
                )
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
    defaultPagedMode: Boolean = false,
    onInspectCreator: ((String) -> Unit)? = null,
    repositoryNameForStyle: (HordeStyle) -> String? = { null },
    onApplyStyleSettings: ((HordeStyle) -> Unit)? = null,
    attachedLoras: List<AttachedLora> = emptyList(),
    catalogLoras: List<AttachedLora> = emptyList(),
    attachedTis: List<AttachedTi> = emptyList(),
    catalogTis: List<AttachedTi> = emptyList(),
    onInspectLora: ((AttachedLora) -> Unit)? = null,
    onInspectTi: ((AttachedTi) -> Unit)? = null,
) {
    var pagedMode by remember(defaultPagedMode) { mutableStateOf(defaultPagedMode) }
    val (activeFilter, updateFilter) = rememberSyncedFilterState(
        defaultValue = { StylesPickerFilterState() },
        externalState = filterState,
        onExternalStateChange = onFilterStateChange,
    )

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
            onInspectCreator = onInspectCreator,
            repositoryName = repositoryNameForStyle(style),
            attachedLoras = attachedLoras,
            catalogLoras = catalogLoras,
            attachedTis = attachedTis,
            catalogTis = catalogTis,
            onInspectLora = onInspectLora,
            onInspectTi = onInspectTi,
        )
    }

    HordeAdaptiveModalDialog(
        modifier = Modifier.testTag("styles_picker_dialog"),
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        twoColumnsRequested = effectiveFilter.effectiveColumns() >= 2,
        header = { metrics ->
            StylesBrowserHeader(
                title = "Select Style (${filtered.count { it.id != "none" }})",
                selectable = true,
                multiStyleEnabled = multiStyleEnabled,
                pagedMode = pagedMode,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                onToggleMultiStyle = onToggleMultiStyle,
                onTogglePagedMode = { pagedMode = !pagedMode },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
        },
        footer = {
            val actionLabel = if (multiStyleEnabled) "Confirm" else "Done"
            HordeTextButton(
                tooltip = actionLabel,
                onClick = onDismiss,
                modifier = Modifier.testTag("styles_picker_confirm_button"),
            ) {
                Text(actionLabel)
            }
        },
    ) { metrics ->
        val maxColumns = ModelStyleBrowserEngine.maxColumnsForWidth(metrics.availableWidth.value)
        val resolvedColumns = ModelStyleBrowserEngine.clampColumns(
            requested = effectiveFilter.effectiveColumns(),
            availableWidthDp = metrics.availableWidth.value,
        )
        StylesBrowserBody(
            filteredStyles = filtered,
            selectedStyleIds = selectedStyleIds,
            selectable = true,
            multiStyleEnabled = multiStyleEnabled,
            activeFilter = effectiveFilter,
            availableCategories = availableCategories,
            resolvedColumns = resolvedColumns,
            maxColumns = maxColumns,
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
            pagedMode = pagedMode,
            onInspectCreator = onInspectCreator,
            repositoryNameForStyle = repositoryNameForStyle,
            onApplyStyleSettings = onApplyStyleSettings,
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
    defaultPagedMode: Boolean = false,
    onInspectCreator: ((String) -> Unit)? = null,
    repositoryNameForStyle: (HordeStyle) -> String? = { null },
    onApplyStyleSettings: ((HordeStyle) -> Unit)? = null,
    onUseStyle: ((HordeStyle) -> Unit)? = null,
    onFilterGalleryStyle: ((HordeStyle) -> Unit)? = null,
    attachedLoras: List<AttachedLora> = emptyList(),
    catalogLoras: List<AttachedLora> = emptyList(),
    attachedTis: List<AttachedTi> = emptyList(),
    catalogTis: List<AttachedTi> = emptyList(),
    onInspectLora: ((AttachedLora) -> Unit)? = null,
    onInspectTi: ((AttachedTi) -> Unit)? = null,
) {
    var pagedMode by remember(defaultPagedMode) { mutableStateOf(defaultPagedMode) }
    val (activeFilter, updateFilter) = rememberSyncedFilterState(
        defaultValue = { StylesPickerFilterState() },
        externalState = filterState,
        onExternalStateChange = onFilterStateChange,
    )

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
            onInspectCreator = onInspectCreator,
            repositoryName = repositoryNameForStyle(style),
            attachedLoras = attachedLoras,
            catalogLoras = catalogLoras,
            attachedTis = attachedTis,
            catalogTis = catalogTis,
            onInspectLora = onInspectLora,
            onInspectTi = onInspectTi,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (selectable) "styles_browser_selectable" else "styles_fullscreen_browser"),
    ) {
        val availableWidth = if (maxWidth != Dp.Infinity) maxWidth else LocalConfiguration.current.screenWidthDp.dp
        val maxColumns = ModelStyleBrowserEngine.maxColumnsForWidth(availableWidth.value)
        val resolvedColumns = ModelStyleBrowserEngine.clampColumns(
            requested = effectiveFilter.effectiveColumns(),
            availableWidthDp = availableWidth.value,
        )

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
                pagedMode = pagedMode,
                hasActiveFilters = effectiveFilter.hasActiveFilters,
                onToggleMultiStyle = onToggleMultiStyle,
                onTogglePagedMode = { pagedMode = !pagedMode },
                onResetFilters = { updateFilter { it.resetFilters() } },
            )
            StylesBrowserBody(
                filteredStyles = filtered,
                selectedStyleIds = selectedStyleIds,
                selectable = selectable,
                multiStyleEnabled = multiStyleEnabled,
                activeFilter = effectiveFilter,
                availableCategories = availableCategories,
                resolvedColumns = resolvedColumns,
                maxColumns = maxColumns,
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
                pagedMode = pagedMode,
                onInspectCreator = onInspectCreator,
                repositoryNameForStyle = repositoryNameForStyle,
                onApplyStyleSettings = onApplyStyleSettings,
                onUseStyle = onUseStyle,
                onFilterGalleryStyle = onFilterGalleryStyle,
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
    pagedMode: Boolean,
    hasActiveFilters: Boolean,
    onToggleMultiStyle: (Boolean) -> Unit,
    onTogglePagedMode: () -> Unit,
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
            PagedScrollToggleChip(
                paged = pagedMode,
                pagedTooltip = "Switch to scrolling styles list",
                scrollTooltip = "Switch to paged styles list",
                onToggle = onTogglePagedMode,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("styles_paged_toggle"),
            )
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
    resolvedColumns: Int,
    maxColumns: Int,
    gridModifier: Modifier,
    onUpdateFilter: ((StylesPickerFilterState) -> StylesPickerFilterState) -> Unit,
    onSelect: (HordeStyle) -> Unit,
    onTapStyle: (HordeStyle) -> Unit,
    pagedMode: Boolean = false,
    pageSize: Int = BrowserPaginationEngine.DEFAULT_BROWSER_PAGE_SIZE,
    onInspectCreator: ((String) -> Unit)? = null,
    repositoryNameForStyle: (HordeStyle) -> String? = { null },
    onApplyStyleSettings: ((HordeStyle) -> Unit)? = null,
    onUseStyle: ((HordeStyle) -> Unit)? = null,
    onFilterGalleryStyle: ((HordeStyle) -> Unit)? = null,
) {
    val twoColumnsActive = resolvedColumns >= 2
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val hasCardActions = if (selectable) {
        onApplyStyleSettings != null
    } else {
        onUseStyle != null || onApplyStyleSettings != null || onFilterGalleryStyle != null
    }
    val compactCardHeight = when {
        hasCardActions && twoColumnsActive -> 232.dp * fontScale
        hasCardActions -> 192.dp * fontScale
        else -> 138.dp * fontScale
    }

    var enlargedStylePreview by remember { mutableStateOf<Pair<String, String>?>(null) }
    enlargedStylePreview?.let { (title, url) ->
        EnlargedPreviewDialog(
            title = title,
            previewUrl = url,
            onDismiss = { enlargedStylePreview = null },
        )
    }
    var currentPage by rememberSaveable(
        pagedMode,
        activeFilter.query,
        activeFilter.filterApi,
        activeFilter.filterRepo,
        activeFilter.selectedCategory,
    ) { mutableIntStateOf(1) }
    val pageRange = if (pagedMode) {
        BrowserPaginationEngine.paginateRange(
            totalItems = filteredStyles.size,
            page = currentPage,
            pageSize = pageSize,
        )
    } else {
        null
    }
    val displayedStyles = if (pageRange != null) {
        if (pageRange.totalItems == 0) emptyList() else filteredStyles.subList(pageRange.startIndex, pageRange.endIndex)
    } else {
        filteredStyles
    }
    val gridState = rememberLazyGridState()
    var lastQuery by remember { mutableStateOf(activeFilter.query) }
    var lastFilterApi by remember { mutableStateOf(activeFilter.filterApi) }
    var lastFilterRepo by remember { mutableStateOf(activeFilter.filterRepo) }
    var lastCategory by remember { mutableStateOf(activeFilter.selectedCategory) }
    var lastPagedMode by remember { mutableStateOf(pagedMode) }
    var lastPageNumber by remember { mutableIntStateOf(pageRange?.pageNumber ?: 1) }
    val activePageNumber = pageRange?.pageNumber ?: 1
    LaunchedEffect(
        activeFilter.query,
        activeFilter.filterApi,
        activeFilter.filterRepo,
        activeFilter.selectedCategory,
        pagedMode,
        activePageNumber,
    ) {
        if (lastQuery != activeFilter.query ||
            lastFilterApi != activeFilter.filterApi ||
            lastFilterRepo != activeFilter.filterRepo ||
            lastCategory != activeFilter.selectedCategory ||
            lastPagedMode != pagedMode ||
            lastPageNumber != activePageNumber
        ) {
            lastQuery = activeFilter.query
            lastFilterApi = activeFilter.filterApi
            lastFilterRepo = activeFilter.filterRepo
            lastCategory = activeFilter.selectedCategory
            lastPagedMode = pagedMode
            lastPageNumber = activePageNumber
            gridState.scrollToItem(0)
        }
    }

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
            PickerPresentationDropdown(
                selectedPresentation = activeFilter.effectivePresentation(),
                triggerTestTag = "styles_view_dropdown",
                onSelectPresentation = { mode -> onUpdateFilter { it.withPresentation(mode) } },
            )
            if (maxColumns > 1) {
                PickerColumnsDropdown(
                    selectedColumns = resolvedColumns,
                    maxColumns = maxColumns,
                    triggerTestTag = "styles_columns_dropdown",
                    onSelectColumns = { cols -> onUpdateFilter { it.withColumns(cols) } },
                )
            }
        },
    )

    val styleGridKeys = remember(displayedStyles) {
        val seen = HashMap<String, Int>(displayedStyles.size)
        displayedStyles.map { style ->
            val base = "${style.source}:${style.id}"
            val count = seen.getOrDefault(base, 0)
            seen[base] = count + 1
            if (count == 0) base else "$base#$count"
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(resolvedColumns),
        modifier = gridModifier
            .testTag("styles_picker_grid_${resolvedColumns}col"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(count = displayedStyles.size, key = { styleGridKeys[it] }) { idx ->
            val style = displayedStyles[idx]
            val active = selectable && style.id in selectedStyleIds
            val previews = style.previewImageUrls.ifEmpty {
                listOfNotNull(style.previewImageUrl)
            }
            val isLargePresentation = activeFilter.effectivePresentation() == BrowserPresentation.LARGE
            val previewUrl = previews.firstOrNull()
            val hasCompactPreview = !isLargePresentation && previewUrl != null && style.id != "none"
            val repositoryName = repositoryNameForStyle(style)
            val textOutline = !isLargePresentation && hasCompactPreview
            val subtitle = buildList {
                if (PseudoModels.isPseudoStyle(style)) {
                    add(style.source)
                } else {
                    repositoryName?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                }
                style.model?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                if (style.categories.isNotEmpty()) {
                    add(style.categories.take(2).joinToString(", "))
                }
            }.joinToString(" · ")
            val cardPadding = if (twoColumnsActive) 8.dp else 10.dp

            val cardInnerContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .let { base -> if (!isLargePresentation) base.fillMaxHeight() else base.fillMaxWidth() }
                        .padding(cardPadding),
                    verticalArrangement = if (!isLargePresentation) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                            color = if (textOutline) Color.White else HordeColors.TextPrimary,
                                            outlineColor = Color.Black,
                                            hasOutline = textOutline,
                                            maxLines = if (!isLargePresentation || twoColumnsActive) 2 else 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = "Inspect ${style.name}",
                                            tint = if (textOutline) Color.White.copy(alpha = 0.9f) else HordeColors.TealSoft,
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
                                        maxLines = if (!isLargePresentation || twoColumnsActive) 2 else 1,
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
                            if (subtitle.isNotBlank()) {
                                OutlinedText(
                                    text = subtitle,
                                    fontSize = 11.sp,
                                    color = if (textOutline) Color.White.copy(alpha = 0.9f) else HordeColors.TextMuted,
                                    outlineColor = Color.Black,
                                    hasOutline = textOutline,
                                    maxLines = if (!isLargePresentation || twoColumnsActive) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val creatorRaw = style.creator?.trim()?.takeIf { it.isNotEmpty() }
                            val creatorId = creatorRaw?.let { HordeManagementPolicy.parseUserIdLookupQuery(it) }
                            if (style.id != "none" && creatorRaw != null && creatorId != null && onInspectCreator != null) {
                                HordeTooltipBox(tooltip = "Inspect profile for $creatorRaw") {
                                    Text(
                                        text = "By $creatorRaw",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (textOutline) Color.White else HordeColors.TealSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .then(
                                                if (textOutline) {
                                                    Modifier.background(Color.Black.copy(alpha = 0.45f))
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .clickable(
                                                role = Role.Button,
                                                onClickLabel = "Inspect profile for $creatorRaw",
                                                onClick = { onInspectCreator(creatorRaw) },
                                            )
                                            .padding(horizontal = if (textOutline) 5.dp else 0.dp, vertical = 2.dp)
                                            .testTag("style_card_creator_${style.id}"),
                                    )
                                }
                            }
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
                    if (style.id != "none" && hasCardActions) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (!selectable && onUseStyle != null) {
                                BrowserCardActionButton(
                                    label = "Use",
                                    tooltip = "Use ${style.name} in Image Generation",
                                    testTag = "style_use_button_${style.id}",
                                    hasOutline = textOutline,
                                    highlight = true,
                                    onClick = { onUseStyle(style) },
                                )
                            }
                            if (onApplyStyleSettings != null) {
                                BrowserCardActionButton(
                                    label = "Apply settings",
                                    tooltip = "Copy style parameters without activating the style",
                                    testTag = "style_apply_settings_button_${style.id}",
                                    hasOutline = textOutline,
                                    highlight = selectable,
                                    onClick = { onApplyStyleSettings(style) },
                                )
                            }
                            if (!selectable && onFilterGalleryStyle != null) {
                                BrowserCardActionButton(
                                    label = "Filter gallery",
                                    tooltip = "Show Gallery images generated with ${style.name}",
                                    testTag = "style_filter_gallery_button_${style.id}",
                                    hasOutline = textOutline,
                                    onClick = { onFilterGalleryStyle(style) },
                                )
                            }
                        }
                    }
                }
            }

            if (isLargePresentation) {
                BrowserLargeCard(
                    selected = active,
                    cornerRadius = 10.dp,
                    previewUrl = if (style.id != "none") previewUrl else null,
                    previewContentDescription = style.name,
                    showEmptyPreviewPlaceholder = style.id != "none",
                    emptyPlaceholderText = if (PseudoModels.isPseudoStyle(style)) {
                        "Pseudo-model"
                    } else {
                        repositoryName.orEmpty()
                    },
                    cardTestTag = "style_card_${style.id}",
                    previewTestTag = "style_large_preview_${style.id}",
                    onClickLabel = when {
                        selectable && active && multiStyleEnabled && style.id != "none" -> "Deselect ${style.name}"
                        selectable -> "Select ${style.name}"
                        else -> "Inspect ${style.name} details"
                    },
                    onClick = {
                        if (selectable) {
                            onSelect(style)
                        } else if (style.id != "none") {
                            onTapStyle(style)
                        }
                    },
                    onClickPreview = {
                        if (previewUrl != null) {
                            enlargedStylePreview = style.name to previewUrl
                        }
                    },
                    content = cardInnerContent,
                )
            } else {
                PreviewOverlayCard(
                    selected = active,
                    cornerRadius = 10.dp,
                    minPreviewHeight = 80.dp,
                    previewUrl = if (hasCompactPreview) previewUrl else null,
                    previewContentDescription = style.name,
                    cardTestTag = "style_card_${style.id}",
                    previewBgTestTag = "style_card_preview_bg_${style.id}",
                    onClickLabel = when {
                        selectable && active && multiStyleEnabled && style.id != "none" -> "Deselect ${style.name}"
                        selectable -> "Select ${style.name}"
                        else -> "Inspect ${style.name} details"
                    },
                    onClick = {
                        if (selectable) {
                            onSelect(style)
                        } else if (style.id != "none") {
                            onTapStyle(style)
                        }
                    },
                    modifier = Modifier.height(compactCardHeight),
                    fillHeight = true,
                    content = cardInnerContent,
                )
            }
        }
    }
    if (pageRange != null && pageRange.totalItems > 0) {
        BrowserPaginationBar(
            pageNumber = pageRange.pageNumber,
            totalPages = pageRange.totalPages,
            startIndex = pageRange.startIndex,
            endIndex = pageRange.endIndex,
            totalItems = pageRange.totalItems,
            onFirstPage = { currentPage = 1 },
            onPreviousPage = { currentPage = (pageRange.pageNumber - 1).coerceAtLeast(1) },
            onNextPage = { currentPage = (pageRange.pageNumber + 1).coerceAtMost(pageRange.totalPages) },
            onLastPage = { currentPage = pageRange.totalPages },
            tagPrefix = "styles",
        )
    }
}

@Composable
fun StyleInfoDialog(
    style: HordeStyle,
    onDismiss: () -> Unit,
    onInspectCreator: ((String) -> Unit)? = null,
    repositoryName: String? = null,
    attachedLoras: List<AttachedLora> = emptyList(),
    catalogLoras: List<AttachedLora> = emptyList(),
    attachedTis: List<AttachedTi> = emptyList(),
    catalogTis: List<AttachedTi> = emptyList(),
    onInspectLora: ((AttachedLora) -> Unit)? = null,
    onInspectTi: ((AttachedTi) -> Unit)? = null,
) {
    val sourceLabel = when {
        PseudoModels.isPseudoStyle(style) -> "Pseudo-model"
        !repositoryName.isNullOrBlank() -> repositoryName
        else -> null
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
    val displayedPromptTemplate = style.rawPromptTemplate?.takeIf { it.isNotBlank() }
        ?: style.promptTemplate.takeIf { it.isNotBlank() }
    val resolvedLoras = remember(style.loras, attachedLoras, catalogLoras) {
        style.loras.mapIndexed { index, param ->
            StyleAssetResolver.resolveLoraTarget(
                param = param,
                index = index,
                attachedLoras = attachedLoras,
                catalogLoras = catalogLoras,
            )
        }
    }
    val resolvedTis = remember(style.tis, attachedTis, catalogTis) {
        style.tis.mapIndexed { index, param ->
            StyleAssetResolver.resolveTiTarget(
                param = param,
                index = index,
                attachedTis = attachedTis,
                catalogTis = catalogTis,
            )
        }
    }

    AssetInfoModalScaffold(
        title = style.name,
        subtitle = sourceLabel,
        subtitleColor = HordeColors.TextMuted,
        dialogTestTag = "style_info_dialog",
        closeTooltip = "Close style info",
        closeTestTag = "style_info_close_button",
        previewUrls = if (style.id != "none") previews else emptyList(),
        thumbnailWidth = 160.dp,
        thumbnailHeight = 130.dp,
        previewRowTestTag = "style_previews_horizontal_row",
        previewTagPrefix = "style_preview_thumbnail",
        onDismiss = onDismiss,
    ) {
        style.creator?.trim()?.takeIf { it.isNotEmpty() }?.let { creatorRaw ->
            val creatorId = HordeManagementPolicy.parseUserIdLookupQuery(creatorRaw)
            if (creatorId != null && onInspectCreator != null) {
                DetailRow(
                    label = "Creator",
                    value = creatorRaw,
                    valueColor = HordeColors.TealSoft,
                    onClick = { onInspectCreator(creatorRaw) },
                    tooltip = "Inspect profile for $creatorRaw",
                    onClickLabel = "Inspect profile for $creatorRaw",
                    valueTestTag = "style_creator_lookup_button",
                )
            } else {
                DetailRow(label = "Creator", value = creatorRaw)
            }
        }
        style.model?.takeIf { it.isNotBlank() }?.let {
            DetailRow(label = "Model", value = it)
        }
        if (style.categories.isNotEmpty()) {
            DetailRow(label = "Categories", value = style.categories.joinToString(", "))
        }
        if (displayedPromptTemplate != null) {
            DetailRow(label = "Prompt Template", value = displayedPromptTemplate, monospace = true)
        }
        if (parameterSummary.isNotEmpty() || resolvedLoras.isNotEmpty() || resolvedTis.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Style Parameters",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextMuted,
                )
                if (parameterSummary.isNotEmpty()) {
                    Text(
                        text = parameterSummary.joinToString(" · "),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextPrimary,
                    )
                }
                if (resolvedLoras.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "LoRAs",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = HordeColors.TextMuted,
                        )
                        resolvedLoras.forEachIndexed { index, entry ->
                            StyleAssetParameterRow(
                                title = entry.title,
                                metadata = entry.metadata,
                                testTag = "style_lora_item_$index",
                                onClick = if (entry.detailTarget != null && onInspectLora != null) {
                                    { onInspectLora(entry.detailTarget) }
                                } else {
                                    null
                                },
                                tooltip = "Inspect LoRA ${entry.title}",
                            )
                        }
                    }
                }
                if (resolvedTis.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "TIs",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = HordeColors.TextMuted,
                        )
                        resolvedTis.forEachIndexed { index, entry ->
                            StyleAssetParameterRow(
                                title = entry.title,
                                metadata = entry.metadata,
                                testTag = "style_ti_item_$index",
                                onClick = if (entry.detailTarget != null && onInspectTi != null) {
                                    { onInspectTi(entry.detailTarget) }
                                } else {
                                    null
                                },
                                tooltip = "Inspect embedding ${entry.title}",
                            )
                        }
                    }
                }
            }
        }
        if (style.lockedFields.isNotEmpty()) {
            DetailRow(
                label = "Locked Fields",
                value = style.lockedFields.joinToString(", ") { it.name },
            )
        }
    }
}

@Composable
private fun StyleAssetParameterRow(
    title: String,
    metadata: String,
    testTag: String,
    onClick: (() -> Unit)?,
    tooltip: String,
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (onClick != null) FontWeight.Medium else FontWeight.Normal,
                color = if (onClick != null) HordeColors.TealSoft else HordeColors.TextPrimary,
            )
            if (metadata.isNotBlank()) {
                Text(
                    text = metadata,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
            }
        }
    }
    if (onClick != null) {
        HordeTooltipBox(tooltip = tooltip) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = tooltip,
                        onClick = onClick,
                    )
                    .heightIn(min = 48.dp),
            ) {
                content()
            }
        }
    } else {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        ) {
            content()
        }
    }
}

data class CivitaiTabFilterState(
    val query: String = "",
    val allModels: Boolean = true,
    val groupIds: Set<String> = emptySet(),
    val nsfwFilter: TriStateNsfwFilter = TriStateNsfwFilter.BOTH,
    val twoColumns: Boolean = false,
    val showPreviewBackground: Boolean = true,
)

data class PreviewDetailTarget(
    val preview: CivitaiPreview,
    val modelId: Long,
    val modelVersionId: Long,
    val assetName: String,
    val versionLabel: String = "",
    val modelDescription: String = "",
    val versionDescription: String = "",
    val previews: List<CivitaiPreview> = emptyList(),
    val initialIndex: Int = 0,
) {
    val effectivePreviews: List<CivitaiPreview>
        get() = when {
            previews.isEmpty() -> listOf(preview)
            previews.none { CivitaiModelHelper.previewMatches(it, preview) } -> listOf(preview) + previews
            else -> previews
        }

    val safeInitialIndex: Int
        get() {
            val list = effectivePreviews
            if (initialIndex in list.indices && CivitaiModelHelper.previewMatches(list[initialIndex], preview)) {
                return initialIndex
            }
            val matched = list.indexOfFirst { CivitaiModelHelper.previewMatches(it, preview) }
            return if (matched >= 0) matched else initialIndex.coerceIn(0, list.lastIndex)
        }
}

@Composable
fun PromptInjectionTriad(
    apiActive: Boolean,
    promptSelected: Boolean,
    negSelected: Boolean,
    onToggleApi: () -> Unit,
    onSelectPrompt: () -> Unit,
    onSelectNeg: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 6.dp,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToggleChipButton(
            text = "API",
            selected = apiActive,
            onClick = onToggleApi,
        )
        ToggleChipButton(
            text = if (apiActive) "Prompt" else "+ Prompt",
            selected = promptSelected,
            onClick = onSelectPrompt,
        )
        ToggleChipButton(
            text = if (apiActive) "Neg" else "+ Neg",
            selected = negSelected,
            onClick = onSelectNeg,
        )
    }
}

@Composable
private fun CivitaiModelGroupDropdown(
    expanded: Boolean,
    label: String,
    allModels: Boolean,
    selectedGroupIds: Set<String>,
    groups: List<CivitaiBaseModelGroup>,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onToggleAllModels: (Boolean) -> Unit,
    onToggleGroup: (String) -> Unit,
) {
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(HordeColors.SubCardSurface)
                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                .clickable(onClick = onOpen)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("civitai_model_filter_button"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                color = HordeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Outlined.ArrowDropDown, null, tint = HordeColors.TextMuted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = allModels,
                            onCheckedChange = onToggleAllModels,
                        )
                        Text("All models (disable filter)")
                    }
                },
                onClick = { onToggleAllModels(!allModels) },
            )
            HorizontalDivider()
            groups.forEach { g ->
                val checked = g.id in selectedGroupIds
                DropdownMenuItem(
                    enabled = !allModels,
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checked && !allModels,
                                enabled = !allModels,
                                onCheckedChange = {
                                    if (!allModels) onToggleGroup(g.id)
                                },
                            )
                            Text(g.label, fontSize = 12.sp)
                        }
                    },
                    onClick = {
                        if (!allModels) onToggleGroup(g.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun CivitaiSearchResultCard(
    name: String,
    subtitle: String,
    selected: Boolean = false,
    highlightBorder: Boolean,
    isFavorite: Boolean,
    showPreviewBackground: Boolean = true,
    twoColumnsActive: Boolean = false,
    cardTestTag: String,
    previewBgTestTag: String,
    openButtonTestTag: String,
    thumbTagPrefix: String,
    thumbs: List<CivitaiPreview>,
    infoTestTag: String? = null,
    onSelect: () -> Unit,
    onOpenCivitaiUrl: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenPreview: (CivitaiPreview) -> Unit,
    previewNsfwDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL,
    revealedPreviewUrls: Set<String> = emptySet(),
    onRevealPreview: (CivitaiPreview) -> Unit = {},
    footerContent: (@Composable () -> Unit)? = null,
    extraMetadata: (@Composable (hasPreviewBg: Boolean) -> Unit)? = null,
) {
    val bgPreview = thumbs.firstOrNull()
    val bgPreviewUrl = if (showPreviewBackground) bgPreview?.displayThumbnailUrl else null
    val bgPreviewBlurred = bgPreview?.let {
        CivitaiPreviewDisplayPolicy.shouldBlur(it, previewNsfwDisplayMode, revealedPreviewUrls)
    } == true
    val hasPreviewBg = bgPreviewUrl != null
    val borderColor = when {
        selected -> HordeColors.TealPrimary
        highlightBorder -> HordeColors.AmberZone.copy(alpha = 0.5f)
        else -> HordeColors.BorderSubtle
    }
    val cardPadding = if (twoColumnsActive) 8.dp else 10.dp
    val thumbWidth = if (twoColumnsActive) 52.dp else 64.dp
    val thumbHeight = if (twoColumnsActive) 64.dp else 80.dp

    PreviewOverlayCard(
        selected = selected,
        cornerRadius = 10.dp,
        minPreviewHeight = 96.dp,
        previewUrl = bgPreviewUrl,
        previewContentDescription = name,
        cardTestTag = cardTestTag,
        previewBgTestTag = previewBgTestTag,
        onClickLabel = "Inspect $name details",
        onClick = onSelect,
        blurPreview = bgPreviewBlurred,
        previewBlurTag = if (bgPreviewBlurred) "${previewBgTestTag}_blur" else null,
        onRevealPreview = { bgPreview?.let(onRevealPreview) },
        borderColor = borderColor,
    ) {
        Column(
            modifier = Modifier.padding(
                start = cardPadding,
                top = 8.dp,
                bottom = 8.dp,
                end = 4.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (infoTestTag != null) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClickLabel = "Inspect $name details", onClick = onSelect)
                                    .testTag(infoTestTag)
                            } else {
                                Modifier
                            },
                        ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    OutlinedText(
                        text = name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (hasPreviewBg) Color.White else HordeColors.TextPrimary,
                        outlineColor = Color.Black,
                        hasOutline = hasPreviewBg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OutlinedText(
                        text = subtitle,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (hasPreviewBg) Color.White.copy(alpha = 0.9f) else HordeColors.TextMuted,
                        outlineColor = Color.Black,
                        hasOutline = hasPreviewBg,
                        maxLines = if (twoColumnsActive) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected) {
                        Surface(
                            color = if (hasPreviewBg) HordeColors.TealPrimary.copy(alpha = 0.88f) else HordeColors.TealContainer,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            Text(
                                text = "Attached",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasPreviewBg) Color(0xFF020617) else HordeColors.TealSoft,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    extraMetadata?.invoke(hasPreviewBg)
                }
                HordeIconButton(
                    tooltip = "Open $name on Civitai",
                    onClick = onOpenCivitaiUrl,
                    modifier = Modifier.testTag(openButtonTestTag),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Open $name on Civitai",
                        tint = if (hasPreviewBg) Color.White.copy(alpha = 0.92f) else HordeColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                HordeIconButton(
                    tooltip = if (isFavorite) "Remove favorite" else "Add to favorites",
                    onClick = onToggleFavorite,
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                        tint = when {
                            isFavorite -> HordeColors.TealPrimary
                            hasPreviewBg -> Color.White.copy(alpha = 0.8f)
                            else -> HordeColors.TextMuted
                        },
                    )
                }
            }

            if (thumbs.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    thumbs.forEachIndexed { idx, p ->
                        val blurred = CivitaiPreviewDisplayPolicy.shouldBlur(
                            preview = p,
                            mode = previewNsfwDisplayMode,
                            revealedPreviewUrls = revealedPreviewUrls,
                        )
                        CivitaiPreviewThumbnail(
                            preview = p,
                            contentDescription = "Preview for $name",
                            contentScale = ContentScale.Crop,
                            blurred = blurred,
                            blurTestTag = if (blurred) "${thumbTagPrefix}_${idx}_blur" else null,
                            modifier = Modifier
                                .size(width = thumbWidth, height = thumbHeight)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .testTag("${thumbTagPrefix}_$idx")
                                .clickable {
                                    if (blurred) onRevealPreview(p) else onOpenPreview(p)
                                },
                        )
                    }
                }
            }
            footerContent?.invoke()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoriteBrowserCard(
    favorite: AssetFavorite,
    previews: List<CivitaiPreview>,
    available: Boolean,
    selected: Boolean,
    twoColumnsActive: Boolean,
    showPreviewBackground: Boolean,
    canReorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    previewNsfwDisplayMode: GalleryNsfwDisplayMode,
    revealedPreviewUrls: Set<String>,
    onApply: () -> Unit,
    onViewDetails: () -> Unit,
    onDisplayChange: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onOpenCivitai: () -> Unit,
    onOpenPreview: (CivitaiPreview) -> Unit,
    onRevealPreview: (CivitaiPreview) -> Unit,
) {
    val subtitle = when (favorite) {
        is AssetFavorite.Lora -> "LoRA · M ${NumberFormatters.formatFixed(favorite.strengthModel, 2)} · C ${NumberFormatters.formatFixed(favorite.strengthClip, 2)}"
        is AssetFavorite.TextualInversion -> "Embedding · W ${NumberFormatters.formatFixed(favorite.strength, 2)}"
    } + " · ${favorite.baseModel.ifBlank { "Unknown base model" }}"
    val canViewDetails = favorite.modelId > 0L || favorite.modelVersionId > 0L
    CivitaiSearchResultCard(
        name = favorite.name,
        subtitle = subtitle,
        selected = selected,
        highlightBorder = !available,
        isFavorite = true,
        showPreviewBackground = showPreviewBackground,
        twoColumnsActive = twoColumnsActive,
        cardTestTag = "favorite_card_${favorite.id}",
        infoTestTag = "favorite_card_info_${favorite.id}",
        previewBgTestTag = "favorite_preview_bg_${favorite.id}",
        openButtonTestTag = "favorite_open_civitai_${favorite.id}",
        thumbTagPrefix = "favorite_preview_thumb_${favorite.id}",
        thumbs = previews.take(3),
        onSelect = { if (canViewDetails) onViewDetails() },
        onOpenCivitaiUrl = onOpenCivitai,
        onToggleFavorite = onRemove,
        onOpenPreview = onOpenPreview,
        previewNsfwDisplayMode = previewNsfwDisplayMode,
        revealedPreviewUrls = revealedPreviewUrls,
        onRevealPreview = onRevealPreview,
        footerContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PickerHeaderToggleCheckbox(
                    label = "Display",
                    checked = favorite.displayInStudio,
                    onCheckedChange = onDisplayChange,
                    modifier = Modifier.testTag("favorite_display_in_studio_${favorite.id}"),
                    horizontalPadding = 4.dp,
                    spacerWidth = 4.dp,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    HordeButton(
                        tooltip = if (available) "Apply favorite to current draft" else "Favorite unavailable",
                        onClick = onApply,
                        enabled = available,
                        colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("favorite_apply_${favorite.id}"),
                    ) {
                        Text(
                            text = if (available) "Apply" else "Unavailable",
                            color = HordeColors.OnPrimaryInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (canViewDetails) {
                        HordeIconButton(
                            tooltip = "View asset details",
                            onClick = onViewDetails,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("favorite_view_details_${favorite.id}"),
                        ) {
                            Icon(Icons.Outlined.Info, "View asset details", tint = HordeColors.TealSoft, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (canReorder) {
                        HordeIconButton(
                            tooltip = "Move favorite up",
                            onClick = { onMove(-1) },
                            enabled = canMoveUp,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(Icons.Outlined.ArrowUpward, "Move favorite up", modifier = Modifier.size(18.dp))
                        }
                        HordeIconButton(
                            tooltip = "Move favorite down",
                            onClick = { onMove(1) },
                            enabled = canMoveDown,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(Icons.Outlined.ArrowDownward, "Move favorite down", modifier = Modifier.size(18.dp))
                        }
                    }
                    HordeIconButton(
                        tooltip = "Edit favorite",
                        onClick = onEdit,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, "Edit favorite", tint = HordeColors.TealSoft, modifier = Modifier.size(18.dp))
                    }
                    HordeIconButton(
                        tooltip = "Remove favorite",
                        onClick = onRemove,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Delete, "Remove favorite", tint = HordeColors.RoseText, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
    )
}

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
    canLoadMoreLoras: Boolean = false,
    canLoadMoreTis: Boolean = false,
    loadingMoreLoras: Boolean = false,
    loadingMoreTis: Boolean = false,
    loraError: String? = null,
    tiError: String? = null,
    loraFilterState: CivitaiTabFilterState? = null,
    onLoraFilterStateChange: ((CivitaiTabFilterState) -> Unit)? = null,
    tiFilterState: CivitaiTabFilterState? = null,
    onTiFilterStateChange: ((CivitaiTabFilterState) -> Unit)? = null,
    favNsfwFilter: TriStateNsfwFilter? = null,
    onFavNsfwFilterChange: ((TriStateNsfwFilter) -> Unit)? = null,
    previewNsfwDisplayMode: GalleryNsfwDisplayMode? = null,
    onPreviewNsfwDisplayModeChange: ((GalleryNsfwDisplayMode) -> Unit)? = null,
    favoritePreviews: Map<String, List<CivitaiPreview>> = emptyMap(),
    revealedPreviewUrls: Set<String> = emptySet(),
    onRevealPreview: (CivitaiPreview) -> Unit = {},
    onToggleFavoriteDisplay: (AssetFavorite, Boolean) -> Unit = { _, _ -> },
    onHydrateFavorites: (List<AssetFavorite>) -> Unit = {},
    onSearchLoras: (String, Boolean, Set<String>, TriStateNsfwFilter) -> Unit,
    onSearchTis: (String, Boolean, Set<String>, TriStateNsfwFilter) -> Unit,
    onLoadMoreLoras: () -> Unit = {},
    onLoadMoreTis: () -> Unit = {},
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
    var internalPreviewNsfwDisplayMode by remember { mutableStateOf(previewNsfwDisplayMode ?: GalleryNsfwDisplayMode.BLUR) }
    var internalFavFilter by remember { mutableStateOf(CivitaiTabFilterState()) }
    var favQuery by remember { mutableStateOf("") }
    var favFilterType by remember { mutableStateOf<AssetFavoriteType?>(null) }
    var dropdownOpen by remember { mutableStateOf(false) }
    var dropdownSnapshotAllModels by remember { mutableStateOf<Boolean?>(null) }
    var dropdownSnapshotGroupIds by remember { mutableStateOf<Set<String>?>(null) }
    var initializedSearchTabs by remember(tab) { mutableStateOf(emptySet<String>()) }

    val activeLoraFilter = loraFilterState ?: internalLoraFilter
    val activeTiFilter = tiFilterState ?: internalTiFilter
    val activeFavNsfwFilter = favNsfwFilter ?: internalFavNsfwFilter
    val activePreviewNsfwDisplayMode = previewNsfwDisplayMode ?: internalPreviewNsfwDisplayMode
    val activeFavFilter = internalFavFilter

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

    fun updateActiveTabFilter(next: CivitaiTabFilterState) {
        when (activeTab) {
            "lora" -> updateLoraFilter(next)
            "ti" -> updateTiFilter(next)
            else -> internalFavFilter = next
        }
    }

    fun updatePreviewNsfwDisplayMode(next: GalleryNsfwDisplayMode) {
        internalPreviewNsfwDisplayMode = next
        onPreviewNsfwDisplayModeChange?.invoke(next)
    }

    val currentFilter = when (activeTab) {
        "lora" -> activeLoraFilter
        "ti" -> activeTiFilter
        else -> activeFavFilter
    }
    val groups = when (activeTab) {
        "lora" -> HordeConstants.CIVITAI_LORA_GROUPS
        "ti" -> HordeConstants.CIVITAI_TI_GROUPS
        else -> (HordeConstants.CIVITAI_LORA_GROUPS + HordeConstants.CIVITAI_TI_GROUPS).distinctBy { it.id }
    }

    fun triggerSearchForTab(
        targetTab: String = activeTab,
        filterOverride: CivitaiTabFilterState? = null,
    ) {
        when (targetTab) {
            "lora" -> {
                val f = filterOverride ?: activeLoraFilter
                initializedSearchTabs = initializedSearchTabs + "lora"
                onSearchLoras(f.query, f.allModels, f.groupIds, f.nsfwFilter)
            }
            "ti" -> {
                val f = filterOverride ?: activeTiFilter
                initializedSearchTabs = initializedSearchTabs + "ti"
                onSearchTis(f.query, f.allModels, f.groupIds, f.nsfwFilter)
            }
        }
    }

    LaunchedEffect(activeTab, favorites) {
        if (activeTab == "favorites") onHydrateFavorites(favorites)
    }

    LaunchedEffect(activeTab) {
        if ((activeTab == "lora" || activeTab == "ti") && activeTab !in initializedSearchTabs) {
            triggerSearchForTab(activeTab)
        }
    }

    val filteredFavorites = remember(
        favorites,
        favQuery,
        favFilterType,
        activeFavNsfwFilter,
        activeFavFilter.allModels,
        activeFavFilter.groupIds,
    ) {
        AssetFavoritePolicy.filterFavorites(
            favorites = favorites,
            typeFilter = favFilterType,
            nsfwFilter = activeFavNsfwFilter,
            query = favQuery,
            allBaseModels = activeFavFilter.allModels,
            baseModelGroupIds = activeFavFilter.groupIds,
            baseModelGroups = groups,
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

    HordeAdaptiveModalDialog(
        modifier = Modifier.testTag("civitai_search_dialog"),
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        twoColumnsRequested = currentFilter.twoColumns,
        header = { metrics ->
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
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PickerHeaderToggleCheckbox(
                            label = "Previews",
                            checked = currentFilter.showPreviewBackground,
                            onCheckedChange = { checked ->
                                val updated = currentFilter.copy(showPreviewBackground = checked)
                                updateActiveTabFilter(updated)
                            },
                            modifier = Modifier.testTag("civitai_preview_background_checkbox"),
                            horizontalPadding = 4.dp,
                            spacerWidth = 4.dp,
                        )
                        if (metrics.supportsTwoColumns) {
                            PickerHeaderToggleCheckbox(
                                label = "2 columns",
                                checked = currentFilter.twoColumns,
                                onCheckedChange = { checked ->
                                    val updated = currentFilter.copy(twoColumns = checked)
                                    updateActiveTabFilter(updated)
                                },
                                modifier = Modifier.testTag("civitai_two_columns_checkbox"),
                                horizontalPadding = 4.dp,
                                spacerWidth = 4.dp,
                            )
                        }
                    }
                }
            }
        },
        footer = {
            HordeTextButton(tooltip = "Close", onClick = onDismiss) { Text("Close") }
        },
    ) { metrics ->
        val twoColumnsActive = currentFilter.twoColumns && metrics.supportsTwoColumns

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
            }
        }
            // Multi-select base model filter dropdown with "All models" bypass checkbox
            CivitaiModelGroupDropdown(
                expanded = dropdownOpen,
                label = activeModelFilterLabel,
                allModels = currentFilter.allModels,
                selectedGroupIds = currentFilter.groupIds,
                groups = groups,
                onOpen = {
                    dropdownSnapshotAllModels = currentFilter.allModels
                    dropdownSnapshotGroupIds = currentFilter.groupIds
                    dropdownOpen = true
                },
                onDismiss = {
                    dropdownOpen = false
                    val changed = dropdownSnapshotAllModels != currentFilter.allModels ||
                        dropdownSnapshotGroupIds != currentFilter.groupIds
                    if (changed && activeTab != "favorites") {
                        triggerSearchForTab(activeTab, currentFilter)
                    }
                },
                onToggleAllModels = { checked ->
                    val updated = currentFilter.copy(
                        allModels = checked,
                        groupIds = if (checked) emptySet() else currentFilter.groupIds,
                    )
                    updateActiveTabFilter(updated)
                },
                onToggleGroup = { groupId ->
                    val nextGroups = if (groupId in currentFilter.groupIds) {
                        currentFilter.groupIds - groupId
                    } else {
                        currentFilter.groupIds + groupId
                    }
                    val updated = currentFilter.copy(groupIds = nextGroups)
                    updateActiveTabFilter(updated)
                },
            )

        // Asset NSFW eligibility and per-preview display policy remain separate state,
        // but share one naturally wrapping line so wide layouts do not stack two chip rows.
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("civitai_display_filter_group"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Display:",
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
                modifier = Modifier.padding(vertical = 17.dp),
            )
            TriStateNsfwFilter.entries.forEach { nsfwOpt ->
                ToggleChipButton(
                    text = nsfwOpt.label,
                    selected = if (activeTab == "favorites") activeFavNsfwFilter == nsfwOpt else currentFilter.nsfwFilter == nsfwOpt,
                    modifier = Modifier.testTag(
                        if (activeTab == "favorites") "civitai_fav_nsfw_filter_${nsfwOpt.storageKey}" else "civitai_nsfw_filter_${nsfwOpt.storageKey}",
                    ),
                    onClick = {
                        if (activeTab == "favorites") {
                            updateFavNsfwFilter(nsfwOpt)
                        } else {
                            val updated = currentFilter.copy(nsfwFilter = nsfwOpt)
                            updateActiveTabFilter(updated)
                            triggerSearchForTab(activeTab, updated)
                        }
                    },
                )
            }
            GalleryNsfwDisplayMode.entries.forEach { mode ->
                ToggleChipButton(
                    text = mode.label,
                    selected = activePreviewNsfwDisplayMode == mode,
                    modifier = Modifier.testTag("civitai_browser_preview_mode_${mode.storageKey}"),
                    onClick = { updatePreviewNsfwDisplayMode(mode) },
                )
            }
        }

        if (loading && activeTab != "favorites") {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val currentItemsCount = when (activeTab) {
                "lora" -> loras.size
                "ti" -> tis.size
                else -> filteredFavorites.size
            }
            val canLoadMore = when (activeTab) {
                "lora" -> canLoadMoreLoras
                "ti" -> canLoadMoreTis
                else -> false
            }
            val loadingMore = activeTab == "lora" && loadingMoreLoras || activeTab == "ti" && loadingMoreTis
            val activeError = if (activeTab == "lora") loraError else tiError
            val triggerLoadMore: () -> Unit = {
                if (activeTab == "lora") onLoadMoreLoras() else onLoadMoreTis()
            }

            val gridState = rememberLazyGridState()
            var autoLoadSuppressedAtCount by remember(activeTab) { mutableIntStateOf(-1) }
            var autoLoadTriggeredWhileWaiting by remember(activeTab) { mutableStateOf(false) }

            LaunchedEffect(currentItemsCount, loadingMore, activeError) {
                if (autoLoadSuppressedAtCount >= 0 && currentItemsCount > autoLoadSuppressedAtCount) {
                    autoLoadSuppressedAtCount = -1
                    autoLoadTriggeredWhileWaiting = false
                } else if (!loadingMore && autoLoadTriggeredWhileWaiting) {
                    autoLoadTriggeredWhileWaiting = false
                }
            }

            val currentFirstId = if (activeTab == "lora") loras.firstOrNull()?.modelId else tis.firstOrNull()?.modelId
            var lastTab by remember { mutableStateOf(activeTab) }
            var lastFirstId by remember { mutableStateOf(currentFirstId) }
            LaunchedEffect(activeTab, currentFirstId) {
                if (lastTab != activeTab || (currentFirstId != null && lastFirstId != currentFirstId)) {
                    lastTab = activeTab
                    lastFirstId = currentFirstId
                    autoLoadSuppressedAtCount = -1
                    gridState.scrollToItem(0)
                }
            }

            LaunchedEffect(
                gridState,
                activeTab,
                canLoadMore,
                loading,
                loadingMore,
                activeError,
                currentItemsCount,
                autoLoadSuppressedAtCount,
            ) {
                if (!canLoadMore || loading || loadingMore || activeError != null || currentItemsCount == 0) {
                    return@LaunchedEffect
                }
                snapshotFlow {
                    val info = gridState.layoutInfo
                    val total = info.totalItemsCount
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    val hasScrolled = gridState.canScrollBackward ||
                        gridState.firstVisibleItemIndex > 0 ||
                        gridState.firstVisibleItemScrollOffset > 0
                    hasScrolled && total > 0 && lastVisible >= (total - 3).coerceAtLeast(0)
                }
                    .distinctUntilChanged()
                    .filter { it }
                    .collect {
                        if (autoLoadSuppressedAtCount == currentItemsCount) return@collect
                        delay(150L)
                        val infoNow = gridState.layoutInfo
                        val totalNow = infoNow.totalItemsCount
                        val lastNow = infoNow.visibleItemsInfo.lastOrNull()?.index ?: -1
                        val stillNearBottom = (gridState.canScrollBackward ||
                            gridState.firstVisibleItemIndex > 0 ||
                            gridState.firstVisibleItemScrollOffset > 0) &&
                            totalNow > 0 && lastNow >= (totalNow - 3).coerceAtLeast(0)
                        if (stillNearBottom && canLoadMore && !loading && !loadingMore && activeError == null) {
                            autoLoadSuppressedAtCount = currentItemsCount
                            autoLoadTriggeredWhileWaiting = true
                            triggerLoadMore()
                        }
                    }
            }

            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(if (twoColumnsActive) 2 else 1),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag(if (twoColumnsActive) "civitai_results_grid_2col" else "civitai_results_grid_1col"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (currentItemsCount == 0) {
                    item(key = "civitai_empty_or_error", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (activeError != null) HordeColors.RoseText.copy(alpha = 0.6f) else HordeColors.BorderSubtle,
                                    RoundedCornerShape(10.dp),
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                        text = activeError ?: when (activeTab) {
                                        "lora" -> "No LoRAs found for this search."
                                        "ti" -> "No embeddings found for this search."
                                        else -> if (favorites.isEmpty()) {
                                            "No favorite LoRAs or embeddings yet. Tap the star icon on any asset to save it here."
                                        } else {
                                            "No favorites match the current filter."
                                        }
                                    },
                                    fontSize = 12.sp,
                                    color = if (activeError != null) HordeColors.RoseText else HordeColors.TextMuted,
                                )
                                if (activeError != null) {
                                    HordeOutlinedButton(
                                        tooltip = "Retry search",
                                        onClick = { triggerSearchForTab(activeTab) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("civitai_retry_search_button"),
                                    ) {
                                        Text("Retry", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                } else if (activeTab == "lora") {
                    gridItems(loras, key = { it.modelId }) { item ->
                        val isAttached = item.modelId in attachedLoraIds
                        val isFav = favorites.any {
                            it.type == AssetFavoriteType.LORA &&
                                it.modelId == item.modelId &&
                                it.modelVersionId == item.modelVersionId
                        }
                        val sizeRange = CivitaiModelHelper.formatMinMaxSizes(item.versions)
                        val hasOversized = item.versions.any { CivitaiModelHelper.isOversized(it.sizeKb) } ||
                            CivitaiModelHelper.isOversized(item.selectedVersion?.sizeKb)
                        val allPreviews = CivitaiPreviewDisplayPolicy.visiblePreviews(
                            item.previewsForSelectedVersion(),
                            activePreviewNsfwDisplayMode,
                        )
                        val thumbs = allPreviews.take(3)

                        CivitaiSearchResultCard(
                            name = item.name,
                            subtitle = "${item.baseModel} · #${item.modelId} · v${item.modelVersionId}",
                            selected = isAttached,
                            highlightBorder = hasOversized,
                            isFavorite = isFav,
                            showPreviewBackground = activeLoraFilter.showPreviewBackground,
                            twoColumnsActive = twoColumnsActive,
                            cardTestTag = "civitai_lora_card_${item.modelId}",
                            previewBgTestTag = "civitai_lora_preview_bg_${item.modelId}",
                            openButtonTestTag = "civitai_open_lora_${item.modelId}",
                            thumbTagPrefix = "civitai_preview_thumb_${item.modelId}",
                            thumbs = thumbs,
                            previewNsfwDisplayMode = activePreviewNsfwDisplayMode,
                            revealedPreviewUrls = revealedPreviewUrls,
                            onRevealPreview = onRevealPreview,
                            onSelect = { onSelectLora(item) },
                            onOpenCivitaiUrl = {
                                onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(item.modelId, item.modelVersionId))
                            },
                            onToggleFavorite = { onToggleFavoriteLora(item) },
                            onOpenPreview = { p ->
                                onOpenPreview(
                                    PreviewDetailTarget(
                                        preview = p,
                                        modelId = item.modelId,
                                        modelVersionId = item.modelVersionId,
                                        assetName = item.name,
                                        versionLabel = item.versionName,
                                        modelDescription = item.description,
                                        versionDescription = item.selectedVersion?.description.orEmpty(),
                                        previews = allPreviews,
                                        initialIndex = allPreviews.indexOfFirst {
                                            CivitaiModelHelper.previewMatches(it, p)
                                        }.coerceAtLeast(0),
                                    ),
                                )
                            },
                            extraMetadata = if (sizeRange != null || hasOversized) {
                                @Composable { hasPreviewBg ->
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (sizeRange != null) {
                                            OutlinedText(
                                                text = "Size: $sizeRange",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = when {
                                                    hasOversized -> HordeColors.AmberText
                                                    hasPreviewBg -> Color.White.copy(alpha = 0.9f)
                                                    else -> HordeColors.TextSecondary
                                                },
                                                outlineColor = Color.Black,
                                                hasOutline = hasPreviewBg,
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
                                                    .background(
                                                        if (hasPreviewBg) {
                                                            Color.Black.copy(alpha = 0.72f)
                                                        } else {
                                                            HordeColors.AmberZone.copy(alpha = 0.16f)
                                                        },
                                                    )
                                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                } else if (activeTab == "ti") {
                    gridItems(tis, key = { it.modelId }) { item ->
                        val isAttached = item.modelId in attachedTiIds
                        val isFav = favorites.any {
                            it.type == AssetFavoriteType.TEXTUAL_INVERSION &&
                                it.modelId == item.modelId &&
                                it.modelVersionId == item.modelVersionId
                        }
                        val allPreviews = CivitaiPreviewDisplayPolicy.visiblePreviews(
                            item.previewsForDisplay(),
                            activePreviewNsfwDisplayMode,
                        )
                        val thumbs = allPreviews.take(3)

                        CivitaiSearchResultCard(
                            name = item.name,
                            subtitle = "${item.baseModel} · #${item.modelId}",
                            selected = isAttached,
                            highlightBorder = false,
                            isFavorite = isFav,
                            showPreviewBackground = activeTiFilter.showPreviewBackground,
                            twoColumnsActive = twoColumnsActive,
                            cardTestTag = "civitai_ti_card_${item.modelId}",
                            previewBgTestTag = "civitai_ti_preview_bg_${item.modelId}",
                            openButtonTestTag = "civitai_open_ti_${item.modelId}",
                            thumbTagPrefix = "civitai_ti_preview_thumb_${item.modelId}",
                            thumbs = thumbs,
                            previewNsfwDisplayMode = activePreviewNsfwDisplayMode,
                            revealedPreviewUrls = revealedPreviewUrls,
                            onRevealPreview = onRevealPreview,
                            onSelect = { onSelectTi(item) },
                            onOpenCivitaiUrl = {
                                onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(item.modelId))
                            },
                            onToggleFavorite = { onToggleFavoriteTi(item) },
                            onOpenPreview = { p ->
                                onOpenPreview(
                                    PreviewDetailTarget(
                                        preview = p,
                                        modelId = item.modelId,
                                        modelVersionId = item.modelVersionId,
                                        assetName = item.name,
                                        versionLabel = item.versionLabel,
                                        modelDescription = item.description,
                                        versionDescription = item.selectedVersion?.description.orEmpty(),
                                        previews = allPreviews,
                                        initialIndex = allPreviews.indexOfFirst {
                                            CivitaiModelHelper.previewMatches(it, p)
                                        }.coerceAtLeast(0),
                                    ),
                                )
                            },
                            extraMetadata = if (item.versions.size > 1) {
                                @Composable { hasPreviewBg ->
                                    OutlinedText(
                                        text = "${item.versions.size} versions on Civitai · AI Horde uses model ID",
                                        fontSize = 10.sp,
                                        color = if (hasPreviewBg) Color.White.copy(alpha = 0.92f) else HordeColors.TealSoft,
                                        outlineColor = Color.Black,
                                        hasOutline = hasPreviewBg,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                } else {
                    val canReorder = favFilterType == null &&
                        favQuery.isBlank() &&
                        activeFavNsfwFilter == TriStateNsfwFilter.BOTH &&
                        (activeFavFilter.allModels || activeFavFilter.groupIds.isEmpty())
                    gridItems(filteredFavorites, key = { it.id }) { favorite ->
                        val previews = CivitaiPreviewDisplayPolicy.visiblePreviews(
                            favoritePreviews[favorite.id].orEmpty(),
                            activePreviewNsfwDisplayMode,
                        )
                        val selected = when (favorite) {
                            is AssetFavorite.Lora -> favorite.modelId in attachedLoraIds
                            is AssetFavorite.TextualInversion -> favorite.modelId in attachedTiIds
                        }
                        FavoriteBrowserCard(
                            favorite = favorite,
                            previews = previews,
                            available = AssetFavoritePolicy.isAvailableInCatalog(favorite, loras, tis),
                            selected = selected,
                            twoColumnsActive = twoColumnsActive,
                            showPreviewBackground = activeFavFilter.showPreviewBackground,
                            canReorder = canReorder && filteredFavorites.size > 1,
                            canMoveUp = filteredFavorites.indexOf(favorite) > 0,
                            canMoveDown = filteredFavorites.indexOf(favorite) < filteredFavorites.lastIndex,
                            previewNsfwDisplayMode = activePreviewNsfwDisplayMode,
                            revealedPreviewUrls = revealedPreviewUrls,
                            onApply = { onApplyFavorite(favorite) },
                            onViewDetails = { onViewFavoriteDetails(favorite) },
                            onDisplayChange = { onToggleFavoriteDisplay(favorite, it) },
                            onMove = { onMoveFavorite(favorite.id, it) },
                            onEdit = { onEditFavorite(favorite) },
                            onRemove = { onRemoveFavorite(favorite) },
                            onOpenCivitai = {
                                onOpenCivitaiUrl(
                                    favorite.sourceUrl.ifBlank {
                                        CivitaiModelHelper.modelUrl(favorite.modelId, favorite.modelVersionId)
                                    },
                                )
                            },
                            onOpenPreview = { preview ->
                                onOpenPreview(
                                    PreviewDetailTarget(
                                        preview = preview,
                                        modelId = favorite.modelId,
                                        modelVersionId = favorite.modelVersionId,
                                        assetName = favorite.name,
                                        versionLabel = favorite.versionLabel,
                                        previews = previews,
                                        initialIndex = previews.indexOfFirst {
                                            CivitaiModelHelper.previewMatches(it, preview)
                                        }.coerceAtLeast(0),
                                    ),
                                )
                            },
                            onRevealPreview = onRevealPreview,
                        )
                    }
                }

                if (currentItemsCount > 0 && (canLoadMore || loadingMore || activeError != null)) {
                    item(key = "civitai_pagination_footer", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (loadingMore) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("civitai_load_more_progress"),
                                    color = HordeColors.TealPrimary,
                                    trackColor = HordeColors.SubCardSurface,
                                )
                            }
                            if (activeError != null) {
                                Text(
                                    text = activeError,
                                    fontSize = 11.sp,
                                    color = HordeColors.RoseText,
                                    modifier = Modifier.testTag("civitai_load_more_error"),
                                )
                            }
                            if (canLoadMore) {
                                HordeOutlinedButton(
                                    tooltip = if (activeTab == "lora") "Load next page of LoRAs" else "Load next page of embeddings",
                                    onClick = {
                                        autoLoadSuppressedAtCount = -1
                                        triggerLoadMore()
                                    },
                                    enabled = !loading && !loadingMore,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("civitai_load_more_button"),
                                ) {
                                    Text(
                                        text = when {
                                            loadingMore -> "Loading more..."
                                            activeError != null || autoLoadSuppressedAtCount == currentItemsCount -> "Retry loading more"
                                            activeTab == "lora" -> "Load more LoRAs"
                                            else -> "Load more embeddings"
                                        },
                                        fontSize = 12.sp,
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
    var displayInStudio by remember(favorite) { mutableStateOf(favorite.displayInStudio) }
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
                            displayInStudio = displayInStudio,
                        )
                        is AssetFavorite.TextualInversion -> favorite.copy(
                            name = displayName.trim(),
                            strength = strengthModel,
                            triggerText = triggerText.trim(),
                            isNsfw = isNsfw,
                            displayInStudio = displayInStudio,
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

            PickerHeaderToggleCheckbox(
                label = "Display",
                checked = displayInStudio,
                onCheckedChange = { displayInStudio = it },
                modifier = Modifier.testTag("edit_favorite_display_in_studio"),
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

private sealed interface PendingOversizedLoraConfirmation {
    data class VersionSwitch(val version: CivitaiVersion) : PendingOversizedLoraConfirmation
    data object Submit : PendingOversizedLoraConfirmation
}

@Composable
private fun OversizedLoraConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text(title, color = HordeColors.AmberText) },
        text = {
            Text(
                text = message,
                fontSize = 13.sp,
                color = HordeColors.TextSecondary,
            )
        },
        dismissButton = {
            HordeTextButton(tooltip = "Cancel", onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            HordeButton(
                tooltip = "Select version anyway",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                modifier = Modifier.testTag("lora_oversized_confirm_button"),
                onClick = onConfirm,
            ) {
                Text("Select anyway", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun CivitaiStrengthSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    LogFloatSliderRow(
        label = label,
        value = value,
        sliderPosition = SliderMath.strengthToSlider(
            value = value,
            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
        ),
        onSliderChange = { pos ->
            onValueChange(
                SliderMath.sliderToStrength(
                    t = pos,
                    suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
                    suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
                ),
            )
        },
        onManualChange = onValueChange,
        decimals = 2,
        zone = SliderMath.strengthZone(
            value = value,
            suggestedMin = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MIN,
            suggestedMax = SliderMath.DEFAULT_SUGGESTED_STRENGTH_MAX,
        ),
        enabled = true,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CivitaiAssetDetailScaffold(
    assetName: String,
    isFavorite: Boolean,
    openCivitaiTestTag: String,
    confirmLabel: String,
    confirmTooltip: String,
    confirmTestTag: String,
    previews: List<CivitaiPreview>,
    previewDisplayMode: GalleryNsfwDisplayMode,
    onPreviewDisplayModeChange: (GalleryNsfwDisplayMode) -> Unit,
    revealedPreviewUrls: Set<String>,
    onRevealPreview: (CivitaiPreview) -> Unit,
    previewTagPrefix: String,
    emptyPreviewsMessage: String? = null,
    onOpenCivitaiUrl: () -> Unit,
    onToggleFavorite: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onOpenPreview: (CivitaiPreview) -> Unit,
    readOnly: Boolean = false,
    showOpenCivitaiButton: Boolean = true,
    closeTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = assetName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showOpenCivitaiButton) {
                    HordeIconButton(
                        tooltip = "Open $assetName on Civitai",
                        onClick = onOpenCivitaiUrl,
                        modifier = Modifier.testTag(openCivitaiTestTag),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open $assetName on Civitai",
                            tint = HordeColors.TextSecondary,
                        )
                    }
                }
                if (!readOnly) {
                    HordeIconButton(
                        tooltip = if (isFavorite) "Remove favorite" else "Add to favorites",
                        onClick = onToggleFavorite,
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                            tint = if (isFavorite) HordeColors.TealPrimary else HordeColors.TextMuted,
                        )
                    }
                }
                HordeIconButton(tooltip = "Close", onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
            }
        },
        footer = {
            if (readOnly) {
                HordeTextButton(
                    tooltip = "Close",
                    onClick = onDismiss,
                    modifier = if (closeTestTag != null) Modifier.testTag(closeTestTag) else Modifier,
                ) {
                    Text("Close", color = HordeColors.TealSoft)
                }
            } else {
                HordeOutlinedButton(tooltip = "Cancel", onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                HordeButton(
                    tooltip = confirmTooltip,
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                    modifier = Modifier.testTag(confirmTestTag),
                    onClick = onConfirm,
                ) {
                    Text(confirmLabel, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                }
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Previews (${previews.size})", fontSize = 12.sp, color = HordeColors.TextMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GalleryNsfwDisplayMode.entries.forEach { mode ->
                        ToggleChipButton(
                            text = mode.label,
                            selected = previewDisplayMode == mode,
                            modifier = Modifier.testTag("${previewTagPrefix}_mode_${mode.storageKey}"),
                            onClick = { onPreviewDisplayModeChange(mode) },
                        )
                    }
                }
            }

            if (previews.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    previews.forEachIndexed { idx, p ->
                        val blurred = CivitaiPreviewDisplayPolicy.shouldBlur(
                            preview = p,
                            mode = previewDisplayMode,
                            revealedPreviewUrls = revealedPreviewUrls,
                        )
                        CivitaiPreviewThumbnail(
                            preview = p,
                            contentDescription = "Preview for $assetName",
                            contentScale = ContentScale.Crop,
                            blurred = blurred,
                            blurTestTag = if (blurred) "${previewTagPrefix}_${idx}_blur" else null,
                            modifier = Modifier
                                .size(width = 120.dp, height = 150.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                .testTag("${previewTagPrefix}_$idx")
                                .clickable {
                                    if (blurred) onRevealPreview(p) else onOpenPreview(p)
                                },
                        )
                    }
                }
            } else if (emptyPreviewsMessage != null) {
                Text(
                    text = emptyPreviewsMessage,
                    fontSize = 11.sp,
                    color = HordeColors.TextMuted,
                )
            }

            content()
        }
    }
}

@Composable
fun LoraDetailDialog(
    lora: AttachedLora,
    selectedModels: List<String>,
    isFavorite: Boolean = false,
    confirmLabel: String = "Add LoRA",
    previewDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL,
    onPreviewDisplayModeChange: (GalleryNsfwDisplayMode) -> Unit = {},
    revealedPreviewUrls: Set<String> = emptySet(),
    onRevealPreview: (CivitaiPreview) -> Unit = {},
    onToggleFavorite: (AttachedLora) -> Unit = {},
    onAttachOrSave: (AttachedLora) -> Unit = {},
    onInsertPrompt: (List<String>) -> Unit = {},
    onInsertNegative: (List<String>) -> Unit = {},
    onOpenPreview: (PreviewDetailTarget) -> Unit = {},
    onOpenCivitaiUrl: (String) -> Unit = {},
    readOnly: Boolean = false,
    readOnlyStatusNote: String? = null,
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
    var versionMenuOpen by remember { mutableStateOf(false) }
    var acknowledgedOversizedVersionId by remember(lora.id, lora.modelId) { mutableStateOf<Long?>(null) }
    var pendingOversized by remember { mutableStateOf<PendingOversizedLoraConfirmation?>(null) }

    val selectedVersion = draft.selectedVersion
    val activeVersionSizeLabel = CivitaiModelHelper.formatFileSize(selectedVersion?.sizeKb)
    val activeIsOversized = CivitaiModelHelper.isOversized(selectedVersion?.sizeKb)
    val versionPreviews = draft.previewsForSelectedVersion()
    val visiblePreviews = CivitaiPreviewDisplayPolicy.visiblePreviews(versionPreviews, previewDisplayMode)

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

    CivitaiAssetDetailScaffold(
        assetName = draft.name,
        isFavorite = isFavorite,
        openCivitaiTestTag = "lora_detail_open_civitai",
        confirmLabel = confirmLabel,
        confirmTooltip = "Confirm LoRA settings",
        confirmTestTag = "lora_detail_confirm_button",
        previews = visiblePreviews,
        previewDisplayMode = previewDisplayMode,
        onPreviewDisplayModeChange = onPreviewDisplayModeChange,
        revealedPreviewUrls = revealedPreviewUrls,
        onRevealPreview = onRevealPreview,
        previewTagPrefix = "lora_detail_preview",
        emptyPreviewsMessage = "No previews available for this version.",
        onOpenCivitaiUrl = { onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(draft.modelId, draft.modelVersionId)) },
        onToggleFavorite = { onToggleFavorite(draft) },
        onConfirm = {
            if (activeIsOversized && acknowledgedOversizedVersionId != draft.modelVersionId) {
                pendingOversized = PendingOversizedLoraConfirmation.Submit
            } else {
                onAttachOrSave(draft)
            }
        },
        onDismiss = onDismiss,
        readOnly = readOnly,
        showOpenCivitaiButton = !readOnly || draft.modelId > 0L,
        closeTestTag = "lora_detail_close_button",
        onOpenPreview = { p ->
            onOpenPreview(
                PreviewDetailTarget(
                    preview = p,
                    modelId = draft.modelId,
                    modelVersionId = draft.modelVersionId,
                    assetName = draft.name,
                    versionLabel = draft.versionName,
                    modelDescription = draft.description,
                    versionDescription = selectedVersion?.description.orEmpty(),
                    previews = visiblePreviews,
                    initialIndex = visiblePreviews.indexOfFirst {
                        CivitaiModelHelper.previewMatches(it, p)
                    }.coerceAtLeast(0),
                ),
            )
        },
    ) {

            // Active version summary + size
            val sizeSuffix = activeVersionSizeLabel?.let { " · $it" } ?: ""
            val baseModelPart = draft.baseModel.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val versionSummary = if (draft.useModelId && draft.modelId > 0L) {
                "Model ID: ${draft.modelId}$baseModelPart$sizeSuffix"
            } else {
                "Version: ${draft.versionName}$baseModelPart · v${draft.modelVersionId}$sizeSuffix"
            }
            if (readOnly && !readOnlyStatusNote.isNullOrBlank()) {
                Text(
                    text = readOnlyStatusNote,
                    fontSize = 11.sp,
                    color = HordeColors.TextMuted,
                    modifier = Modifier.testTag("lora_detail_readonly_status"),
                )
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

            // Version selector: only shown when editable and multiple versions exist
            if (!readOnly && draft.versions.size > 1) {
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
                                        pendingOversized = PendingOversizedLoraConfirmation.VersionSwitch(v)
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

            if (readOnly) {
                DetailRow(
                    label = "Weights",
                    value = "Model ${NumberFormatters.formatTrimmed(draft.strengthModel, decimals = 2)} · Clip ${NumberFormatters.formatTrimmed(draft.strengthClip, decimals = 2)}",
                    monospace = true,
                )
                if (draft.trainedWords.isNotEmpty()) {
                    DetailRow(
                        label = "Trigger Words",
                        value = draft.trainedWords.joinToString(", "),
                    )
                }
            } else {
                CivitaiStrengthSliderRow(
                    label = "Model weight",
                    value = draft.strengthModel,
                    onValueChange = { v -> draft = draft.copy(strengthModel = v) },
                )

                CivitaiStrengthSliderRow(
                    label = "Clip weight",
                    value = draft.strengthClip,
                    onValueChange = { v -> draft = draft.copy(strengthClip = v) },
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

    if (!readOnly) when (val action = pendingOversized) {
        is PendingOversizedLoraConfirmation.VersionSwitch -> {
            val v = action.version
            val sizeText = CivitaiModelHelper.formatFileSize(v.sizeKb) ?: ">400 MB"
            OversizedLoraConfirmDialog(
                title = "LoRA version over 400 MB",
                message = "${v.name} (v${v.id}) is $sizeText. Official AI Horde workers may not download LoRAs larger than 400 MB. Select this version anyway?",
                onDismiss = { pendingOversized = null },
                onConfirm = {
                    acknowledgedOversizedVersionId = v.id
                    applyVersionSelection(v)
                    pendingOversized = null
                },
            )
        }
        PendingOversizedLoraConfirmation.Submit -> {
            val sizeText = activeVersionSizeLabel ?: ">400 MB"
            OversizedLoraConfirmDialog(
                title = "LoRA over 400 MB",
                message = "This LoRA version (${draft.versionName}) is $sizeText. Official AI Horde workers may not download LoRAs larger than 400 MB. Add it anyway?",
                onDismiss = { pendingOversized = null },
                onConfirm = {
                    acknowledgedOversizedVersionId = draft.modelVersionId
                    pendingOversized = null
                    onAttachOrSave(draft)
                },
            )
        }
        null -> Unit
    }
}

@Composable
fun TiDetailDialog(
    ti: AttachedTi,
    isFavorite: Boolean = false,
    confirmLabel: String = "Add Embedding",
    previewDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL,
    onPreviewDisplayModeChange: (GalleryNsfwDisplayMode) -> Unit = {},
    revealedPreviewUrls: Set<String> = emptySet(),
    onRevealPreview: (CivitaiPreview) -> Unit = {},
    onToggleFavorite: (AttachedTi) -> Unit = {},
    onAttachOrSave: (AttachedTi) -> Unit = {},
    onInsertPrompt: (String) -> Unit = {},
    onInsertNegative: (String) -> Unit = {},
    onOpenPreview: (PreviewDetailTarget) -> Unit = {},
    onOpenCivitaiUrl: (String) -> Unit = {},
    readOnly: Boolean = false,
    readOnlyStatusNote: String? = null,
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
    val previews = CivitaiPreviewDisplayPolicy.visiblePreviews(draft.previewsForDisplay(), previewDisplayMode)
    val cleanVersionDesc = remember(draft.selectedVersion?.description) {
        CivitaiModelHelper.formatDescription(draft.selectedVersion?.description)
    }
    val cleanModelDesc = remember(draft.description) {
        CivitaiModelHelper.formatDescription(draft.description)
    }
    val snippet = "(embedding:${draft.modelId}:${NumberFormatters.formatFixed(draft.strength, 2)})"
    val apiActive = draft.injectTi != TiInjectMode.NONE

    CivitaiAssetDetailScaffold(
        assetName = draft.name,
        isFavorite = isFavorite,
        openCivitaiTestTag = "ti_detail_open_civitai",
        confirmLabel = confirmLabel,
        confirmTooltip = "Confirm embedding settings",
        confirmTestTag = "ti_detail_confirm_button",
        previews = previews,
        previewDisplayMode = previewDisplayMode,
        onPreviewDisplayModeChange = onPreviewDisplayModeChange,
        revealedPreviewUrls = revealedPreviewUrls,
        onRevealPreview = onRevealPreview,
        previewTagPrefix = "ti_detail_preview",
        onOpenCivitaiUrl = { onOpenCivitaiUrl(CivitaiModelHelper.modelUrl(draft.modelId)) },
        onToggleFavorite = { onToggleFavorite(draft) },
        onConfirm = { onAttachOrSave(draft) },
        onDismiss = onDismiss,
        readOnly = readOnly,
        showOpenCivitaiButton = !readOnly || draft.modelId > 0L,
        closeTestTag = "ti_detail_close_button",
        onOpenPreview = { p ->
            onOpenPreview(
                PreviewDetailTarget(
                    preview = p,
                    modelId = draft.modelId,
                    modelVersionId = draft.modelVersionId,
                    assetName = draft.name,
                    versionLabel = draft.versionLabel,
                    modelDescription = draft.description,
                    versionDescription = draft.selectedVersion?.description.orEmpty(),
                    previews = previews,
                    initialIndex = previews.indexOfFirst {
                        CivitaiModelHelper.previewMatches(it, p)
                    }.coerceAtLeast(0),
                ),
            )
        },
    ) {

            val tiSummary = buildString {
                draft.baseModel.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                append("Model #${draft.modelId}")
            }
            Text(
                text = tiSummary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextSecondary,
            )
            if (readOnly && !readOnlyStatusNote.isNullOrBlank()) {
                Text(
                    text = readOnlyStatusNote,
                    fontSize = 11.sp,
                    color = HordeColors.TextMuted,
                    modifier = Modifier.testTag("ti_detail_readonly_status"),
                )
            }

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

            if (readOnly) {
                DetailRow(
                    label = "Weight",
                    value = NumberFormatters.formatTrimmed(draft.strength, decimals = 2),
                    monospace = true,
                )
                if (draft.injectTi != TiInjectMode.NONE) {
                    DetailRow(
                        label = "Injection",
                        value = draft.injectTi.apiValue,
                        monospace = true,
                    )
                }
            } else {
                CivitaiStrengthSliderRow(
                    label = "Weight",
                    value = draft.strength,
                    onValueChange = { v -> draft = draft.copy(strength = v) },
                )

                PromptInjectionTriad(
                    apiActive = apiActive,
                    promptSelected = apiActive && draft.injectTi == TiInjectMode.PROMPT,
                    negSelected = apiActive && draft.injectTi == TiInjectMode.NEGPROMPT,
                    onToggleApi = {
                        draft = if (draft.injectTi == TiInjectMode.NONE) {
                            draft.copy(
                                injectTi = if (draft.lastTarget == PromptTarget.PROMPT) TiInjectMode.PROMPT else TiInjectMode.NEGPROMPT,
                            )
                        } else {
                            draft.copy(injectTi = TiInjectMode.NONE)
                        }
                    },
                    onSelectPrompt = {
                        if (apiActive) {
                            draft = draft.copy(injectTi = TiInjectMode.PROMPT, lastTarget = PromptTarget.PROMPT)
                        } else {
                            onInsertPrompt(snippet)
                        }
                    },
                    onSelectNeg = {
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

@Composable
fun StyleAssetInspectionHost(
    inspectedLora: AttachedLora?,
    inspectedTi: AttachedTi?,
    onUpdateLora: (AttachedLora) -> Unit,
    onUpdateTi: (AttachedTi) -> Unit,
    onDismissLora: () -> Unit,
    onDismissTi: () -> Unit,
    selectedModels: List<String>,
    initialPreviewDisplayMode: GalleryNsfwDisplayMode,
    civitaiLinkPreference: CivitaiLinkOpenPreference,
    onSetCivitaiLinkPreference: (CivitaiLinkOpenPreference) -> Unit,
    onHydrateLora: suspend (AttachedLora) -> AttachedLora,
    onHydrateTi: suspend (AttachedTi) -> AttachedTi,
    onResolvePreviewMetadataResult: (suspend (CivitaiPreview, Long) -> CivitaiMetadataFetchResult)? = null,
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val currentLoraId by rememberUpdatedState(inspectedLora?.id)
    val currentTiId by rememberUpdatedState(inspectedTi?.id)
    var previewDisplayMode by remember(initialPreviewDisplayMode) { mutableStateOf(initialPreviewDisplayMode) }
    var revealedPreviewUrls by rememberSaveable { mutableStateOf(setOf<String>()) }
    var previewDetailTarget by remember { mutableStateOf<PreviewDetailTarget?>(null) }
    var pendingCivitaiLinkUrl by remember { mutableStateOf<String?>(null) }
    var activeCivitaiWebViewUrl by remember { mutableStateOf<String?>(null) }
    var loraStatusNote by remember(inspectedLora?.id) { mutableStateOf<String?>(null) }
    var tiStatusNote by remember(inspectedTi?.id) { mutableStateOf<String?>(null) }

    fun openCivitaiUrl(url: String) {
        when (civitaiLinkPreference) {
            CivitaiLinkOpenPreference.ASK -> pendingCivitaiLinkUrl = url
            CivitaiLinkOpenPreference.WEBVIEW -> activeCivitaiWebViewUrl = url
            CivitaiLinkOpenPreference.BROWSER -> {
                if (!GenerationUrlParser.forwardToBrowser(context, url)) {
                    onShowToast("No external browser available")
                }
            }
        }
    }

    inspectedLora?.let { target ->
        LaunchedEffect(target.id, target.modelId, target.modelVersionId) {
            val needsHydration = (target.versions.isEmpty() || target.description.isBlank() || target.previewsForSelectedVersion().isEmpty()) &&
                (target.modelVersionId > 0L || target.modelId > 0L)
            if (needsHydration) {
                val hydrated = runCatchingCancellable { onHydrateLora(target) }.getOrNull()
                if (currentLoraId == target.id) {
                    if (hydrated != null && hydrated != target) {
                        loraStatusNote = null
                        onUpdateLora(hydrated)
                    } else if (hydrated == null || (hydrated.versions.isEmpty() && hydrated.description.isBlank() && hydrated.previews.isEmpty())) {
                        loraStatusNote = "Civitai details unavailable"
                    }
                }
            }
        }
        LoraDetailDialog(
            lora = target,
            selectedModels = selectedModels,
            previewDisplayMode = previewDisplayMode,
            onPreviewDisplayModeChange = { previewDisplayMode = it },
            revealedPreviewUrls = revealedPreviewUrls,
            onRevealPreview = { preview -> revealedPreviewUrls = revealedPreviewUrls + preview.url },
            onOpenPreview = { previewDetailTarget = it },
            onOpenCivitaiUrl = ::openCivitaiUrl,
            readOnly = true,
            readOnlyStatusNote = loraStatusNote,
            onDismiss = onDismissLora,
        )
    }

    inspectedTi?.let { target ->
        LaunchedEffect(target.id, target.modelId, target.modelVersionId) {
            val needsHydration = (target.versions.isEmpty() || target.description.isBlank() || target.previews.isEmpty()) &&
                (target.modelId > 0L || target.modelVersionId > 0L)
            if (needsHydration) {
                val hydrated = runCatchingCancellable { onHydrateTi(target) }.getOrNull()
                if (currentTiId == target.id) {
                    if (hydrated != null && hydrated != target) {
                        tiStatusNote = null
                        onUpdateTi(hydrated)
                    } else if (hydrated == null || (hydrated.versions.isEmpty() && hydrated.description.isBlank() && hydrated.previews.isEmpty())) {
                        tiStatusNote = "Civitai details unavailable"
                    }
                }
            }
        }
        TiDetailDialog(
            ti = target,
            previewDisplayMode = previewDisplayMode,
            onPreviewDisplayModeChange = { previewDisplayMode = it },
            revealedPreviewUrls = revealedPreviewUrls,
            onRevealPreview = { preview -> revealedPreviewUrls = revealedPreviewUrls + preview.url },
            onOpenPreview = { previewDetailTarget = it },
            onOpenCivitaiUrl = ::openCivitaiUrl,
            readOnly = true,
            readOnlyStatusNote = tiStatusNote,
            onDismiss = onDismissTi,
        )
    }

    previewDetailTarget?.let { target ->
        CivitaiPreviewDetailDialog(
            target = target,
            onResolveMetadataResult = onResolvePreviewMetadataResult,
            onCopyText = onCopyText,
            onOpenCivitaiUrl = ::openCivitaiUrl,
            onDismiss = { previewDetailTarget = null },
        )
    }

    pendingCivitaiLinkUrl?.let { url ->
        CivitaiLinkChooserDialog(
            url = url,
            onChooseWebView = {
                onSetCivitaiLinkPreference(CivitaiLinkOpenPreference.WEBVIEW)
                pendingCivitaiLinkUrl = null
                activeCivitaiWebViewUrl = url
            },
            onChooseBrowser = {
                onSetCivitaiLinkPreference(CivitaiLinkOpenPreference.BROWSER)
                pendingCivitaiLinkUrl = null
                if (!GenerationUrlParser.forwardToBrowser(context, url)) {
                    onShowToast("No external browser available")
                }
            },
            onDismiss = { pendingCivitaiLinkUrl = null },
        )
    }

    activeCivitaiWebViewUrl?.let { url ->
        CivitaiWebViewDialog(
            url = url,
            onApplyParsedMetadata = { _, _ -> activeCivitaiWebViewUrl = null },
            onShowMessage = onShowToast,
            onDismiss = { activeCivitaiWebViewUrl = null },
        )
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
    val scope = rememberCoroutineScope()
    val previews = remember(target.previews, target.preview) { target.effectivePreviews }
    val previewListSignature = remember(previews) { previews.map { it.url } }
    val safeInitialIndex = remember(previewListSignature, target.initialIndex, target.preview.url) {
        target.safeInitialIndex
    }
    val pagerState = rememberPagerState(initialPage = safeInitialIndex) { previews.size.coerceAtLeast(1) }

    LaunchedEffect(previewListSignature, safeInitialIndex) {
        if (previews.isNotEmpty() && pagerState.currentPage != safeInitialIndex) {
            pagerState.scrollToPage(safeInitialIndex)
        }
    }

    val clampedPage = if (previews.isEmpty()) 0 else pagerState.currentPage.coerceIn(0, previews.lastIndex)
    val basePreview = previews.getOrElse(clampedPage) { target.preview }

    var isFullscreen by remember { mutableStateOf(false) }
    var fullscreenHudVisible by remember { mutableStateOf(true) }

    var resolvedByUrl by remember(previewListSignature) { mutableStateOf<Map<String, CivitaiPreview>>(emptyMap()) }
    var loadingUrls by remember(previewListSignature) { mutableStateOf<Set<String>>(emptySet()) }
    var errorByUrl by remember(previewListSignature) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var retryNonceByUrl by remember(previewListSignature) { mutableStateOf<Map<String, Int>>(emptyMap()) }

    val activeUrl = basePreview.url
    val cachedPreview = resolvedByUrl[activeUrl]
    val resolvedPreview = if (cachedPreview != null && (cachedPreview.metadata != null || cachedPreview.metaUnavailable)) {
        cachedPreview
    } else {
        basePreview
    }
    val isLoadingMeta = activeUrl in loadingUrls
    val metaError = errorByUrl[activeUrl]
    val activeRetryNonce = retryNonceByUrl[activeUrl] ?: 0

    var zoomScale by remember(activeUrl) { mutableFloatStateOf(1f) }
    var offsetX by remember(activeUrl) { mutableFloatStateOf(0f) }
    var offsetY by remember(activeUrl) { mutableFloatStateOf(0f) }
    var previewViewportSize by remember(activeUrl) { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(activeUrl, activeRetryNonce) {
        val current = resolvedPreview
        if (current.metadata == null && !current.metaUnavailable) {
            errorByUrl = errorByUrl - activeUrl
            loadingUrls = loadingUrls + activeUrl
            try {
                if (onResolveMetadataResult != null) {
                    when (val result = onResolveMetadataResult(current, target.modelVersionId)) {
                        is CivitaiMetadataFetchResult.Found -> {
                            resolvedByUrl = resolvedByUrl + (activeUrl to result.preview)
                        }
                        CivitaiMetadataFetchResult.NotAvailable -> {
                            resolvedByUrl = resolvedByUrl + (activeUrl to current.copy(metaUnavailable = true))
                        }
                        is CivitaiMetadataFetchResult.Error -> {
                            errorByUrl = errorByUrl + (activeUrl to result.message)
                        }
                    }
                } else {
                    val fetched = onResolveMetadata(current, target.modelVersionId)
                    resolvedByUrl = resolvedByUrl + (activeUrl to fetched)
                }
            } finally {
                loadingUrls = loadingUrls - activeUrl
            }
        }
    }

    val meta: CivitaiImageMetadata? = resolvedPreview.metadata
    val civitaiImageUrl = remember(resolvedPreview, target.modelId, target.modelVersionId) {
        CivitaiModelHelper.imagePageUrl(resolvedPreview, target.modelId, target.modelVersionId)
    }
    val dims = meta?.dimensionsLabel ?: if (resolvedPreview.width != null && resolvedPreview.height != null) {
        "${resolvedPreview.width} × ${resolvedPreview.height}"
    } else {
        null
    }

    fun exitFullscreenToModal() {
        isFullscreen = false
        fullscreenHudVisible = true
    }

    var videoSurfaceDimensions by remember(activeUrl) { mutableStateOf(IntSize.Zero) }

    fun zoomedMediaTranslation(desired: Offset, scale: Float = zoomScale): Offset {
        val mediaSize = if (basePreview.isVideo) videoSurfaceDimensions else previewViewportSize
        if (mediaSize == IntSize.Zero || previewViewportSize == IntSize.Zero) return Offset.Zero
        return boundedMediaZoomOffset(desired, scale, mediaSize, previewViewportSize)
    }

    fun resetZoom() {
        zoomScale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    fun setPreviewScale(nextScale: Float) {
        val boundedScale = nextScale.coerceIn(1f, 5f)
        zoomScale = boundedScale
        val offset = zoomedMediaTranslation(Offset(offsetX, offsetY), boundedScale)
        offsetX = offset.x
        offsetY = offset.y
    }

    fun applyPreviewZoomGesture(zoomChange: Float, panChange: Offset) {
        val nextScale = (zoomScale * zoomChange).coerceIn(1f, 5f)
        val offset = if (nextScale <= 1f) {
            Offset.Zero
        } else {
            zoomedMediaTranslation(Offset(offsetX + panChange.x, offsetY + panChange.y), nextScale)
        }
        zoomScale = nextScale
        offsetX = offset.x
        offsetY = offset.y
    }

    fun updatePreviewViewportSize(size: IntSize) {
        if (previewViewportSize == size) return
        previewViewportSize = size
        setPreviewScale(zoomScale)
    }

    @Composable
    fun PreviewTopBar(
        fullscreenMode: Boolean,
        modifier: Modifier = Modifier,
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .testTag("preview_detail_topbar"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.assetName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (fullscreenMode) Color.White else HordeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (target.versionLabel.isNotBlank()) {
                        Text(
                            text = target.versionLabel,
                            fontSize = 11.sp,
                            color = if (fullscreenMode) Color.White.copy(alpha = 0.78f) else HordeColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (previews.size > 1) {
                        Text(
                            text = "${clampedPage + 1} / ${previews.size}",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HordeColors.TealSoft,
                            modifier = Modifier.testTag("preview_detail_page_counter"),
                        )
                    }
                }
            }
            HordeIconButton(
                tooltip = if (fullscreenMode) "Exit fullscreen" else "View fullscreen",
                onClick = {
                    if (fullscreenMode) {
                        exitFullscreenToModal()
                    } else {
                        isFullscreen = true
                        fullscreenHudVisible = true
                    }
                },
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("preview_detail_fullscreen_toggle"),
            ) {
                Icon(
                    imageVector = if (fullscreenMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    contentDescription = if (fullscreenMode) "Exit fullscreen" else "Enter fullscreen",
                    tint = if (fullscreenMode) Color.White else HordeColors.TextPrimary,
                )
            }
            OutlinedButton(
                onClick = { onOpenCivitaiUrl(civitaiImageUrl) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("preview_detail_open_civitai"),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Open on Civitai",
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HordeIconButton(
                tooltip = if (fullscreenMode) "Return to preview details" else "Close preview",
                onClick = {
                    if (fullscreenMode) {
                        exitFullscreenToModal()
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("preview_detail_close_button"),
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = if (fullscreenMode) Color.White else HordeColors.TextPrimary,
                )
            }
        }
    }

    @Composable
    fun PreviewZoomControls(
        fullscreenMode: Boolean,
        modifier: Modifier = Modifier,
    ) {
        FlowRow(
            modifier = modifier
                .fillMaxWidth()
                .testTag("preview_zoom_controls"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { setPreviewScale(zoomScale - 0.5f) },
                    enabled = zoomScale > 1f,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_zoom_out"),
                ) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(16.dp))
                }
                OutlinedButton(
                    onClick = ::resetZoom,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_zoom_reset"),
                ) {
                    Text("${(zoomScale * 100).roundToInt()}%", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                OutlinedButton(
                    onClick = { setPreviewScale(zoomScale + 0.5f) },
                    enabled = zoomScale < 5f,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_zoom_in"),
                ) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = dims
                    ?: if (resolvedPreview.isVideo) "Video preview" else "100% — fit to viewport",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = if (fullscreenMode) Color.White.copy(alpha = 0.8f) else HordeColors.TextMuted,
                modifier = if (resolvedPreview.isVideo) Modifier.testTag("preview_video_label") else Modifier,
            )
        }
    }

    @Composable
    fun PreviewPagerViewport(
        fullscreenMode: Boolean,
        modifier: Modifier = Modifier,
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = zoomScale <= 1.05f,
            modifier = modifier
                .fillMaxSize()
                .testTag("preview_detail_pager"),
        ) { page ->
            val pagePreview = previews.getOrNull(page) ?: return@HorizontalPager
            val isCurrentPage = page == clampedPage
            if (pagePreview.isVideo) {
                if (isCurrentPage) {
                    CivitaiVideoPreviewPlayer(
                        videoUrl = pagePreview.url,
                        assetName = target.assetName,
                        civitaiImageUrl = CivitaiModelHelper.imagePageUrl(
                            pagePreview,
                            target.modelId,
                            target.modelVersionId,
                        ),
                        onOpenCivitaiUrl = onOpenCivitaiUrl,
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .onSizeChanged(::updatePreviewViewportSize)
                            .then(if (isCurrentPage) Modifier.testTag("preview_detail_zoom_viewport") else Modifier)
                            .previewZoomPanGesture(
                                itemUrl = pagePreview.url,
                                allowSingleFingerPan = false,
                                currentScale = { zoomScale },
                                onGesture = ::applyPreviewZoomGesture,
                            ),
                        fullscreenMode = fullscreenMode,
                        onControllerVisibilityChanged = if (fullscreenMode) {
                            { visible -> fullscreenHudVisible = visible }
                        } else {
                            null
                        },
                        zoomScale = zoomScale,
                        zoomOffset = Offset(offsetX, offsetY),
                        onVideoSurfaceSizeChanged = { surfaceSize ->
                            videoSurfaceDimensions = surfaceSize
                        },
                    )
                } else {
                    CivitaiPreviewThumbnail(
                        preview = pagePreview,
                        contentDescription = "Video preview of ${target.assetName}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged(::updatePreviewViewportSize)
                        .then(if (isCurrentPage) Modifier.testTag("preview_detail_zoom_viewport") else Modifier)
                        .previewZoomPanGesture(
                            itemUrl = pagePreview.url,
                            allowSingleFingerPan = true,
                            currentScale = { zoomScale },
                            onGesture = ::applyPreviewZoomGesture,
                        )
                        .pointerInput(pagePreview.url, fullscreenMode) {
                            detectTapGestures(
                                onTap = {
                                    if (fullscreenMode) {
                                        fullscreenHudVisible = !fullscreenHudVisible
                                    } else if (zoomScale <= 1.05f) {
                                        isFullscreen = true
                                        fullscreenHudVisible = true
                                    }
                                },
                                onDoubleTap = {
                                    if (zoomScale > 1.05f) {
                                        resetZoom()
                                    } else {
                                        setPreviewScale(2.5f)
                                    }
                                },
                            )
                        }
,
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = pagePreview.url,
                        contentDescription = "Preview of ${target.assetName}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = if (isCurrentPage) zoomScale else 1f,
                                scaleY = if (isCurrentPage) zoomScale else 1f,
                                translationX = if (isCurrentPage) offsetX else 0f,
                                translationY = if (isCurrentPage) offsetY else 0f,
                            ),
                    )
                }
            }
        }
    }

    @Composable
    fun PreviewMetadataCard() {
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
                            text = metaError,
                            fontSize = 12.sp,
                            color = HordeColors.RoseText,
                            modifier = Modifier.testTag("preview_meta_error"),
                        )
                        OutlinedButton(
                            onClick = {
                                retryNonceByUrl = retryNonceByUrl + (activeUrl to (activeRetryNonce + 1))
                            },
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
    }

    // Pin the dialog, not the media, so description/metadata length changes cannot shift controls.
    val config = LocalConfiguration.current
    val maxDialogHeight = config.screenHeightDp.dp * 0.92f - 32.dp
    val desiredDialogHeight = civitaiPreviewViewportHeight(
        maxPagerHeight = maxDialogHeight,
        screenWidthDp = config.screenWidthDp,
    ) + if (config.screenWidthDp > 620) 440.dp else 240.dp

    MediaViewerDialogShell(
        isFullscreen = isFullscreen,
        fullscreenHudVisible = fullscreenHudVisible,
        onDismiss = onDismiss,
        onExitFullscreen = ::exitFullscreenToModal,
        windowedMaxWidth = 900.dp,
        windowedMaxHeightFraction = 0.92f,
        windowedFixedHeight = minOf(desiredDialogHeight, maxDialogHeight),
        fullscreenContainerModifier = Modifier
            .testTag("preview_detail_fullscreen_container"),
        fullscreenTopBarModifier = Modifier.testTag("preview_detail_fullscreen_topbar"),
        fullscreenBottomBarModifier = Modifier.testTag("preview_detail_fullscreen_bottom_bar"),
        windowedSurfaceModifier = Modifier.testTag("civitai_preview_detail_dialog"),
        windowedContentModifier = Modifier.testTag("preview_detail_content_column"),
        fullscreenContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("civitai_preview_detail_dialog"),
            ) {
                PreviewPagerViewport(fullscreenMode = true)
            }
        },
        fullscreenTopBar = { barMod ->
            PreviewTopBar(fullscreenMode = true, modifier = barMod)
        },
        fullscreenChevrons = { safeSystemInsets ->
            MediaViewerPagerChevrons(
                itemCount = previews.size,
                currentPage = clampedPage,
                pagerState = pagerState,
                scope = scope,
                previousTooltip = "Previous preview",
                nextTooltip = "Next preview",
                prevWrapperModifier = Modifier
                    .windowInsetsPadding(safeSystemInsets.only(WindowInsetsSides.Start))
                    .padding(start = 8.dp),
                nextWrapperModifier = Modifier
                    .windowInsetsPadding(safeSystemInsets.only(WindowInsetsSides.End))
                    .padding(end = 8.dp),
                prevTestTag = "preview_detail_prev",
                nextTestTag = "preview_detail_next",
            )
        },
        fullscreenBottomBar = { barMod ->
            Column(
                modifier = barMod.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PreviewZoomControls(fullscreenMode = true)
                meta?.prompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                    Text(
                        text = prompt,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        windowedContent = { _, maxPagerHeight ->
            PreviewTopBar(fullscreenMode = false)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val previewHeight = civitaiPreviewViewportHeight(
                    maxPagerHeight = maxPagerHeight,
                    screenWidthDp = LocalConfiguration.current.screenWidthDp,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .testTag("preview_detail_media_viewport")
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070A0E))
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp)),
                ) {
                    PreviewPagerViewport(fullscreenMode = false)
                    MediaViewerPagerChevrons(
                        itemCount = previews.size,
                        currentPage = clampedPage,
                        pagerState = pagerState,
                        scope = scope,
                        previousTooltip = "Previous preview",
                        nextTooltip = "Next preview",
                        prevWrapperModifier = Modifier.padding(start = 6.dp),
                        nextWrapperModifier = Modifier.padding(end = 6.dp),
                        prevTestTag = "preview_detail_prev",
                        nextTestTag = "preview_detail_next",
                    )
                }

                PreviewZoomControls(fullscreenMode = false)

                PreviewMetadataCard()
            }
        },
    )
}

/**
 * Shared pinch/pan handling for stills and video. Video requires two fingers for transforms so
 * single-finger native controller taps and seek interactions are never consumed by Compose.
 */
private fun Modifier.previewZoomPanGesture(
    itemUrl: String,
    allowSingleFingerPan: Boolean,
    currentScale: () -> Float,
    onGesture: (zoomChange: Float, panChange: Offset) -> Unit,
): Modifier = pointerInput(itemUrl, allowSingleFingerPan) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val pointerCount = event.changes.count { it.pressed }
            if (pointerCount > 1 || (allowSingleFingerPan && currentScale() > 1.05f)) {
                onGesture(event.calculateZoom(), event.calculatePan().let { Offset(it.x, it.y) })
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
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

