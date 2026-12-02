package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.util.Locale
import net.hordeslop.studio.domain.AspectRatioPreset
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.AttachedLora
import net.hordeslop.studio.domain.AttachedTi
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.HordeStyle
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.PseudoModel
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.SizeMathEngine
import net.hordeslop.studio.domain.SliderMath
import net.hordeslop.studio.ui.theme.HordeColors

/**
 * Dynamic-height modal wrapper: shrinks tightly to content height and only scrolls
 * inside [content] if the screen cannot fit everything.
 */
@Composable
private fun HordeModalDialog(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.90f).dp
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = HordeColors.CardSurface,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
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
            TextButton(onClick = onDismiss) { Text("Close") }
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
                            IconButton(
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
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    OutlinedButton(
                        onClick = { draftPrompt = initialPrompt },
                        enabled = draftPrompt != initialPrompt,
                    ) {
                        Text("Revert")
                    }
                    Button(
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
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(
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
                IconButton(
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
) {
    var query by remember { mutableStateOf("") }
    val filteredPseudoModels = remember(query) {
        PseudoModel.entries.filter { pseudo ->
            query.isBlank() ||
                pseudo.displayName.contains(query, ignoreCase = true) ||
                pseudo.subtitle.contains(query, ignoreCase = true) ||
                PseudoModels.STYLE_CATEGORY.contains(query, ignoreCase = true)
        }
    }
    val filtered = models.filter {
        query.isBlank() || it.name.contains(query, ignoreCase = true) || it.baseline.contains(query, ignoreCase = true)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleMultiModel(!multiModelEnabled) },
                    ) {
                        Checkbox(checked = multiModelEnabled, onCheckedChange = onToggleMultiModel)
                        Text("Multimodel", fontSize = 12.sp, color = HordeColors.TextSecondary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onTogglePreviews(!showModelPreviews) },
                    ) {
                        Checkbox(checked = showModelPreviews, onCheckedChange = onTogglePreviews)
                        Text("Previews", fontSize = 12.sp, color = HordeColors.TextSecondary)
                    }
                }
            }
        },
        footer = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search models...") },
            modifier = Modifier.fillMaxWidth(),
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

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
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
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    pseudo.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.TextPrimary,
                                )
                                Text(
                                    text = "Pseudo-model",
                                    fontSize = 10.sp,
                                    color = HordeColors.TealSoft,
                                )
                            }
                            Text(
                                text = groupInfo,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                            )
                        }
                        RadioButton(selected = selected, onClick = { onToggleModel(pseudo.displayName) })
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
                        .border(
                            1.dp,
                            if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { onToggleModel(model.name) },
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(model.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                                Text(
                                    "${model.baseline} · ${model.workers} workers · ${model.etaSeconds}s ETA",
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                )
                            }
                            if (multiModelEnabled) {
                                Checkbox(checked = selected, onCheckedChange = { onToggleModel(model.name) })
                            } else {
                                RadioButton(selected = selected, onClick = { onToggleModel(model.name) })
                            }
                        }
                        if (showModelPreviews && model.previewImageUrls.isNotEmpty()) {
                            AsyncImage(
                                model = model.previewImageUrls.first(),
                                contentDescription = model.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Use defaults",
                                fontSize = 11.sp,
                                color = HordeColors.TealSoft,
                                modifier = Modifier.clickable { onApplyModel(model) },
                            )
                            Text(
                                text = "Save ($currentSteps / $currentSampler)",
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                                modifier = Modifier.clickable { onSaveDefaults(model.name) },
                            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylesPickerDialog(
    styles: List<HordeStyle>,
    selectedStyleIds: List<String>,
    multiStyleEnabled: Boolean,
    onToggleMultiStyle: (Boolean) -> Unit,
    onSelect: (HordeStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showApiStyles by remember { mutableStateOf(true) }
    var showRepoStyles by remember { mutableStateOf(true) }
    var showPseudoStyles by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf("All") }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    val availableCategories = remember(styles) {
        styles.flatMap { it.categories }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    val filtered = remember(styles, query, showApiStyles, showRepoStyles, showPseudoStyles, selectedCategory) {
        styles.filter { st ->
            if (st.id == "none") {
                return@filter query.isBlank() || st.name.contains(query, ignoreCase = true)
            }
            val isPseudo = PseudoModels.isPseudoStyle(st)
            val matchesSource = when {
                isPseudo -> showPseudoStyles
                st.inApi || st.inRepo -> (showApiStyles && st.inApi) || (showRepoStyles && st.inRepo)
                else -> true
            }
            if (!matchesSource) return@filter false

            val matchesCategory = selectedCategory == "All" ||
                st.categories.any { it.equals(selectedCategory, ignoreCase = true) }
            if (!matchesCategory) return@filter false

            if (query.isBlank()) return@filter true
            st.name.contains(query, ignoreCase = true) ||
                (st.model?.contains(query, ignoreCase = true) == true) ||
                st.categories.any { it.contains(query, ignoreCase = true) }
        }
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Select Style (${(filtered.count { it.id != "none" })})",
                    color = HordeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleMultiStyle(!multiStyleEnabled) },
                    ) {
                        Checkbox(checked = multiStyleEnabled, onCheckedChange = onToggleMultiStyle)
                        Text("Multistyle", fontSize = 12.sp, color = HordeColors.TextSecondary)
                    }
                }
            }
        },
        footer = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search styles...") },
            modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { showApiStyles = !showApiStyles },
            ) {
                Checkbox(checked = showApiStyles, onCheckedChange = { showApiStyles = it })
                Text("Styles API", fontSize = 11.sp, color = HordeColors.TextSecondary)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { showRepoStyles = !showRepoStyles },
            ) {
                Checkbox(checked = showRepoStyles, onCheckedChange = { showRepoStyles = it })
                Text("Styles repo", fontSize = 11.sp, color = HordeColors.TextSecondary)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { showPseudoStyles = !showPseudoStyles },
            ) {
                Checkbox(checked = showPseudoStyles, onCheckedChange = { showPseudoStyles = it })
                Text("Pseudo-models", fontSize = 11.sp, color = HordeColors.TextSecondary)
            }

            if (availableCategories.isNotEmpty()) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(HordeColors.SubCardSurface)
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                            .clickable { categoryMenuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (selectedCategory == "All") "Category: All" else selectedCategory,
                            fontSize = 11.sp,
                            color = if (selectedCategory == "All") HordeColors.TextSecondary else HordeColors.TealSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp),
                        )
                        Icon(Icons.Outlined.ArrowDropDown, null, tint = HordeColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                        modifier = Modifier.heightIn(max = 320.dp),
                    ) {
                        DropdownMenuItem(
                            text = { Text("All", fontSize = 12.sp) },
                            onClick = {
                                selectedCategory = "All"
                                categoryMenuOpen = false
                            },
                        )
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat, fontSize = 12.sp) },
                                onClick = {
                                    selectedCategory = cat
                                    categoryMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(filtered, key = { "${it.source}:${it.id}" }) { style ->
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
                        .border(1.dp, if (active) HordeColors.TealPrimary else HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable { onSelect(style) },
                ) {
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

@Composable
fun CivitaiSearchDialog(
    tab: String,
    loras: List<AttachedLora>,
    tis: List<AttachedTi>,
    favorites: List<AssetFavorite> = emptyList(),
    attachedLoraIds: Set<Long> = emptySet(),
    attachedTiIds: Set<Long> = emptySet(),
    loading: Boolean,
    onSearchLoras: (String, Boolean, Set<String>) -> Unit,
    onSearchTis: (String, Boolean, Set<String>) -> Unit,
    onSelectLora: (AttachedLora) -> Unit,
    onSelectTi: (AttachedTi) -> Unit,
    onToggleFavoriteLora: (AttachedLora) -> Unit = {},
    onToggleFavoriteTi: (AttachedTi) -> Unit = {},
    onApplyFavorite: (AssetFavorite) -> Unit = {},
    onEditFavorite: (AssetFavorite) -> Unit = {},
    onRemoveFavorite: (AssetFavorite) -> Unit = {},
    onMoveFavorite: (String, Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    var activeTab by remember(tab) { mutableStateOf(tab) }
    var query by remember { mutableStateOf("") }
    var favFilterType by remember { mutableStateOf<AssetFavoriteType?>(null) }
    var allModels by remember { mutableStateOf(true) }
    var selectedGroupIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dropdownOpen by remember { mutableStateOf(false) }

    val groups = if (activeTab == "lora") HordeConstants.CIVITAI_LORA_GROUPS else HordeConstants.CIVITAI_TI_GROUPS

    LaunchedEffect(activeTab) {
        if (activeTab == "lora") onSearchLoras(query, allModels, selectedGroupIds)
        else if (activeTab == "ti") onSearchTis(query, allModels, selectedGroupIds)
    }

    val filteredFavorites = remember(favorites, query, favFilterType) {
        val q = query.trim()
        favorites.filter { fav ->
            val typeOk = favFilterType == null || fav.type == favFilterType
            val queryOk = q.isEmpty() ||
                fav.name.contains(q, ignoreCase = true) ||
                fav.assetName.contains(q, ignoreCase = true) ||
                fav.modelId.toString().contains(q) ||
                (fav is AssetFavorite.TextualInversion && fav.triggerText.contains(q, ignoreCase = true))
            typeOk && queryOk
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
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text(if (activeTab == "favorites") "Filter favorites..." else "Name or ID...")
                },
                modifier = Modifier.weight(1f),
            )
            if (activeTab != "favorites") {
                Button(
                    onClick = {
                        if (activeTab == "lora") onSearchLoras(query, allModels, selectedGroupIds)
                        else onSearchTis(query, allModels, selectedGroupIds)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                ) {
                    Text("Go", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (activeTab == "favorites") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (allModels) "All models" else "${selectedGroupIds.size} model filter(s)",
                        fontSize = 12.sp,
                        color = HordeColors.TextSecondary,
                    )
                    Icon(Icons.Outlined.ArrowDropDown, null, tint = HordeColors.TextMuted)
                }
                DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = allModels,
                                    onCheckedChange = { checked ->
                                        allModels = checked
                                        if (checked) selectedGroupIds = emptySet()
                                    },
                                )
                                Text("All models (disable filter)")
                            }
                        },
                        onClick = {
                            val next = !allModels
                            allModels = next
                            if (next) selectedGroupIds = emptySet()
                        },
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
                                            if (!allModels) {
                                                selectedGroupIds = if (checked) selectedGroupIds - g.id else selectedGroupIds + g.id
                                            }
                                        },
                                    )
                                    Text(g.label, fontSize = 12.sp)
                                }
                            },
                            onClick = {
                                if (!allModels) {
                                    selectedGroupIds = if (checked) selectedGroupIds - g.id else selectedGroupIds + g.id
                                }
                            },
                        )
                    }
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
                            val canReorder = favFilterType == null && query.isBlank()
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
                                                    IconButton(
                                                        onClick = { onMoveFavorite(fav.id, -1) },
                                                        enabled = idx > 0,
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.ArrowUpward, "Move favorite up", modifier = Modifier.size(16.dp))
                                                    }
                                                    IconButton(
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
                                            Button(
                                                onClick = { onApplyFavorite(fav) },
                                                enabled = available,
                                                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = if (available) "Apply favorite" else "Unavailable",
                                                    color = Color(0xFF020617),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                            IconButton(onClick = { onEditFavorite(fav) }) {
                                                Icon(Icons.Outlined.Edit, "Edit favorite", tint = HordeColors.TealSoft)
                                            }
                                            IconButton(onClick = { onRemoveFavorite(fav) }) {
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
                            Surface(
                                color = HordeColors.SubCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { onSelectLora(item) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = HordeColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${item.baseModel} · #${item.modelId} · v${item.modelVersionId}",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = HordeColors.TextMuted,
                                        )
                                    }
                                    IconButton(onClick = { onToggleFavoriteLora(item) }) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                            contentDescription = if (isFav) "Remove favorite" else "Add to favorites",
                                            tint = if (isFav) HordeColors.TealPrimary else HordeColors.TextMuted,
                                        )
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
                            Surface(
                                color = HordeColors.SubCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { onSelectTi(item) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = HordeColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${item.baseModel} · #${item.modelId}",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = HordeColors.TextMuted,
                                        )
                                    }
                                    IconButton(onClick = { onToggleFavoriteTi(item) }) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                            contentDescription = if (isFav) "Remove favorite" else "Add to favorites",
                                            tint = if (isFav) HordeColors.TealPrimary else HordeColors.TextMuted,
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
fun EditAssetFavoriteDialog(
    favorite: AssetFavorite,
    isAvailable: Boolean = favorite.isAvailable,
    onSave: (AssetFavorite) -> Unit,
    onRemove: (AssetFavorite) -> Unit,
    onDismiss: () -> Unit,
) {
    var displayName by remember(favorite) { mutableStateOf(favorite.name) }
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
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
            }
        },
        footer = {
            TextButton(onClick = { onRemove(favorite) }) {
                Text("Remove favorite", color = HordeColors.RoseText)
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = {
                    val updated = when (favorite) {
                        is AssetFavorite.Lora -> favorite.copy(
                            name = displayName.trim(),
                            strengthModel = strengthModel,
                            strengthClip = strengthClip,
                        )
                        is AssetFavorite.TextualInversion -> favorite.copy(
                            name = displayName.trim(),
                            strength = strengthModel,
                            triggerText = triggerText.trim(),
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
    onToggleFavorite: (AttachedLora) -> Unit = {},
    onAttachOrSave: (AttachedLora) -> Unit,
    onInsertPrompt: (List<String>) -> Unit,
    onInsertNegative: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(lora) { mutableStateOf(lora) }
    var includeMaturePreviews by remember { mutableStateOf(false) }
    var versionMenuOpen by remember { mutableStateOf(false) }

    val visiblePreviews = draft.previews.filter { includeMaturePreviews || !it.isMature }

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
                IconButton(onClick = { onToggleFavorite(draft) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                        tint = if (isFavorite) HordeColors.TealPrimary else HordeColors.TextMuted,
                    )
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
            }
        },
        footer = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = { onAttachOrSave(draft) },
            ) {
                Text("Add LoRA", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
                Text("Previews", fontSize = 12.sp, color = HordeColors.TextMuted)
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
                    visiblePreviews.forEach { p ->
                        AsyncImage(
                            model = p.url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 120.dp, height = 150.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }
                }
            }

            // Version selector
            if (draft.versions.isNotEmpty()) {
                Box {
                    OutlinedButton(onClick = { versionMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Version: ${draft.versionName} (${draft.baseModel})", fontSize = 12.sp)
                    }
                    DropdownMenu(expanded = versionMenuOpen, onDismissRequest = { versionMenuOpen = false }) {
                        draft.versions.forEach { v ->
                            DropdownMenuItem(
                                text = { Text("${v.name} · v${v.id}", fontSize = 12.sp) },
                                onClick = {
                                    draft = draft.copy(
                                        modelVersionId = v.id,
                                        versionName = v.name,
                                        baseModel = v.baseModel,
                                        trainedWords = v.trainedWords.ifEmpty { draft.trainedWords },
                                    )
                                    versionMenuOpen = false
                                },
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
}
