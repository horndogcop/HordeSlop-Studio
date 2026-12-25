package net.hordeslop.studio.ui.screens

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import net.hordeslop.studio.domain.CensorshipRecoveryPolicy
import net.hordeslop.studio.domain.LiveGenerationParser
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import net.hordeslop.studio.ui.components.ConfirmDeleteDialog
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeCheckboxRow
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeToastBanner
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.PagedScrollToggleChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.ImageUriReadabilityChecker
import net.hordeslop.studio.data.local.OpenInAppResult
import net.hordeslop.studio.data.local.ShareMetadataAction
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.GalleryFilterState
import net.hordeslop.studio.domain.GalleryGridEntry
import net.hordeslop.studio.domain.GalleryDeleteImagePreference
import net.hordeslop.studio.domain.GalleryNsfwDisplayMode
import net.hordeslop.studio.domain.GalleryPageAnchor
import net.hordeslop.studio.domain.GalleryPaginationEngine
import net.hordeslop.studio.domain.GallerySearchFilter
import net.hordeslop.studio.domain.GalleryStatusCategory
import net.hordeslop.studio.domain.GalleryTimestampFormatter
import net.hordeslop.studio.domain.GalleryViewerCapabilities
import net.hordeslop.studio.domain.GalleryViewerEntryKind
import net.hordeslop.studio.domain.GalleryViewerHeaderFormatter
import net.hordeslop.studio.domain.GenerationLifecycleClassifier
import net.hordeslop.studio.domain.GenerationShareEncoder
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.ImageMetadataExtractor
import net.hordeslop.studio.domain.ImageMetadataParameterFormatter
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.ParameterShareEncodeResult
import net.hordeslop.studio.domain.ParsedImageMetadata
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.ShareMetadataPreference
import net.hordeslop.studio.domain.ShareParameterFormat
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.components.PasteGenerationUrlDialog
import net.hordeslop.studio.ui.components.launchActivityForDestination
import net.hordeslop.studio.ui.theme.HordeColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GalleryScreen(
    vm: MainViewModel,
    images: List<SavedImage>,
    settings: AppSettings,
    toastMessage: String?,
    pendingSearchQuery: String? = null,
    jobs: List<HordeJob> = emptyList(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sections by vm.collapsibleSections.collectAsStateWithLifecycle()
    val galleryFilter by vm.galleryFilter.collectAsStateWithLifecycle()

    val searchQuery = galleryFilter.searchQuery
    val favoritesOnly = galleryFilter.favoritesOnly
    val filterState = galleryFilter.filterState
    val nsfwDisplayMode = galleryFilter.nsfwDisplayModeOverride ?: settings.galleryNsfwDisplayMode
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var revealedNsfwIds by remember { mutableStateOf(emptySet<String>()) }
    val imageReadabilityKey = remember(images) { images.map { it.id to it.fileUri } }
    var unreadableImageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(imageReadabilityKey) {
        unreadableImageIds = ImageUriReadabilityChecker.findUnreadableImageIds(images, context)
    }

    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    var viewerItemsSnapshot by remember { mutableStateOf<List<GalleryViewerItem>?>(null) }
    var inspectedJobId by remember { mutableStateOf<String?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var fullscreenHudVisible by remember { mutableStateOf(false) }
    var columnsMenuExpanded by remember { mutableStateOf(false) }
    var pageAnchor by remember(searchQuery, favoritesOnly, filterState, nsfwDisplayMode, settings.galleryPagedMode) {
        mutableStateOf<GalleryPageAnchor?>(null)
    }

    var inspectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var inspectedMetadata by remember { mutableStateOf<ParsedImageMetadata?>(null) }
    var isExtractingMetadata by remember { mutableStateOf(false) }
    var showPasteUrlDialog by remember { mutableStateOf(false) }
    var sharePromptImage by remember { mutableStateOf<SavedImage?>(null) }
    var sharePromptHasMetadata by remember { mutableStateOf(false) }
    var parameterShareTarget by remember { mutableStateOf<GalleryViewerItem?>(null) }

    val inspectPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExtractingMetadata = true
                inspectedImageUri = uri
                val extracted = ImageMetadataExtractor.extractFromUri(context, uri)
                inspectedMetadata = vm.resolveMetadataLoraNames(extracted)
                isExtractingMetadata = false
            }
        }
    }

    val inspectDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExtractingMetadata = true
                inspectedImageUri = uri
                val extracted = ImageMetadataExtractor.extractFromUri(context, uri)
                inspectedMetadata = vm.resolveMetadataLoraNames(extracted)
                isExtractingMetadata = false
            }
        }
    }

    val favoritesEnabled = filterState.includesCompleteGenerations

    LaunchedEffect(pendingSearchQuery) {
        if (!pendingSearchQuery.isNullOrBlank()) {
            vm.updateGalleryFilter { it.ensureCompleteGenerationsVisible(pendingSearchQuery) }
            viewerStartIndex = null
            viewerItemsSnapshot = null
            inspectedJobId = null
            isFullscreen = false
            fullscreenHudVisible = false
            pageAnchor = null
            vm.clearPendingGallerySearchQuery()
        }
    }

    val filteredImages = remember(images, searchQuery, favoritesOnly, filterState, nsfwDisplayMode) {
        GalleryPaginationEngine.filterCompleted(
            images = images,
            searchQuery = searchQuery,
            favoritesOnly = favoritesOnly,
            filterState = filterState,
            nsfwDisplayMode = nsfwDisplayMode,
        )
    }

    val filteredJobs = remember(jobs, searchQuery, favoritesOnly, filterState) {
        GalleryPaginationEngine.filterJobs(
            jobs = jobs,
            searchQuery = searchQuery,
            favoritesOnly = favoritesOnly,
            filterState = filterState,
        )
    }

    val gridEntries = remember(filteredImages, filteredJobs) {
        val completed = filteredImages.map { GalleryGridEntry.Completed(it) }
        val jobItems = filteredJobs.map { GalleryGridEntry.JobItem(it) }
        GalleryPaginationEngine.sortEntries(completed + jobItems)
    }

    val viewerEntries = remember(gridEntries) {
        gridEntries.mapNotNull { entry ->
            when (entry) {
                is GalleryGridEntry.Completed -> GalleryViewerItem.ImageResult(entry.image)
                is GalleryGridEntry.JobItem ->
                    if (entry.job.status.isError) GalleryViewerItem.ErrorResult(entry.job) else null
            }
        }
    }

    val modalFilteredImages = remember(images, searchQuery, favoritesOnly, filterState) {
        GalleryPaginationEngine.filterCompleted(
            images = images,
            searchQuery = searchQuery,
            favoritesOnly = favoritesOnly,
            filterState = filterState,
            nsfwDisplayMode = GalleryNsfwDisplayMode.SHOW_ALL,
        )
    }

    val modalViewerEntries = remember(modalFilteredImages, filteredJobs) {
        val completed = modalFilteredImages.map { GalleryGridEntry.Completed(it) }
        val jobItems = filteredJobs.map { GalleryGridEntry.JobItem(it) }
        GalleryPaginationEngine.sortEntries(completed + jobItems).mapNotNull { entry ->
            when (entry) {
                is GalleryGridEntry.Completed -> GalleryViewerItem.ImageResult(entry.image)
                is GalleryGridEntry.JobItem ->
                    if (entry.job.status.isError) GalleryViewerItem.ErrorResult(entry.job) else null
            }
        }
    }

    LaunchedEffect(
        settings.galleryPagedMode,
        searchQuery,
        favoritesOnly,
        filterState,
        nsfwDisplayMode,
        gridEntries.isNotEmpty(),
    ) {
        if (settings.galleryPagedMode && pageAnchor == null && gridEntries.isNotEmpty()) {
            pageAnchor = GalleryPaginationEngine.anchorAt(gridEntries, 0)
        }
    }

    val columns = settings.galleryColumns.coerceIn(1, 6)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HordeToastBanner(
            message = toastMessage,
            onClear = vm::clearToast,
            borderColor = null,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { nextQuery -> vm.updateGalleryFilter { it.copy(searchQuery = nextQuery) } },
                singleLine = true,
                placeholder = { Text("Search prompt (### negative), model, or ID...", fontSize = 12.sp) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        HordeIconButton(
                            tooltip = "Clear search query",
                            onClick = { vm.updateGalleryFilter { it.copy(searchQuery = "") } },
                            modifier = Modifier.testTag("gallery_search_clear_button"),
                        ) {
                            Icon(Icons.Outlined.Clear, "Clear search", tint = HordeColors.TextSecondary)
                        }
                    }
                },
                modifier = Modifier
                    .testTag("gallery_search_input")
                    .weight(1f),
            )
            Box {
                val filterActive = !filterState.isDefault
                HordeIconButton(
                    tooltip = "Filter generations",
                    onClick = { filterMenuExpanded = true },
                    modifier = Modifier
                        .testTag("gallery_filter_button")
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (filterActive) HordeColors.TealContainer else HordeColors.CardSurface)
                        .border(
                            1.dp,
                            if (filterActive) HordeColors.TealSoft else HordeColors.BorderSubtle,
                            RoundedCornerShape(10.dp),
                        ),
                ) {
                    Icon(
                        Icons.Outlined.FilterList,
                        contentDescription = "Filter generations",
                        tint = if (filterActive) HordeColors.TealSoft else HordeColors.TextSecondary,
                    )
                }
                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { filterMenuExpanded = false },
                ) {
                    FilterCheckboxMenuItem(
                        label = "All images",
                        checked = filterState.isAllSelected,
                        onToggle = { vm.updateGalleryFilter { it.copy(filterState = it.filterState.toggleAll()) } },
                    )
                    FilterCheckboxMenuItem(
                        label = "All queued images",
                        checked = filterState.isAllQueuedSelected,
                        onToggle = { vm.updateGalleryFilter { it.copy(filterState = it.filterState.toggleAllQueued()) } },
                    )
                    HorizontalDivider(color = HordeColors.BorderSubtle)
                    FilterCheckboxMenuItem(
                        label = "Locally queued",
                        checked = GalleryStatusCategory.LOCALLY_QUEUED in filterState.selectedCategories,
                        onToggle = {
                            vm.updateGalleryFilter {
                                it.copy(filterState = it.filterState.toggleCategory(GalleryStatusCategory.LOCALLY_QUEUED))
                            }
                        },
                    )
                    FilterCheckboxMenuItem(
                        label = "Sent to server",
                        checked = GalleryStatusCategory.SENT_TO_SERVER in filterState.selectedCategories,
                        onToggle = {
                            vm.updateGalleryFilter {
                                it.copy(filterState = it.filterState.toggleCategory(GalleryStatusCategory.SENT_TO_SERVER))
                            }
                        },
                    )
                    FilterCheckboxMenuItem(
                        label = "Errors",
                        checked = GalleryStatusCategory.ERRORS in filterState.selectedCategories,
                        onToggle = {
                            vm.updateGalleryFilter {
                                it.copy(filterState = it.filterState.toggleCategory(GalleryStatusCategory.ERRORS))
                            }
                        },
                    )
                    FilterCheckboxMenuItem(
                        label = "Complete generations",
                        checked = GalleryStatusCategory.COMPLETE_GENERATIONS in filterState.selectedCategories,
                        onToggle = {
                            vm.updateGalleryFilter {
                                it.copy(filterState = it.filterState.toggleCategory(GalleryStatusCategory.COMPLETE_GENERATIONS))
                            }
                        },
                    )
                }
            }
            HordeIconButton(
                tooltip = if (favoritesOnly) "Show all generations" else "Show favorites only",
                enabled = favoritesEnabled,
                onClick = { vm.updateGalleryFilter { it.copy(favoritesOnly = !it.favoritesOnly) } },
                modifier = Modifier
                    .testTag("gallery_favorites_button")
                    .size(42.dp)
                    .alpha(if (favoritesEnabled) 1f else 0.38f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (favoritesEnabled && favoritesOnly) Color(0x26F43F5E) else HordeColors.CardSurface)
                    .border(
                        1.dp,
                        if (favoritesEnabled && favoritesOnly) HordeColors.RoseZone else HordeColors.BorderSubtle,
                        RoundedCornerShape(10.dp),
                    ),
            ) {
                Icon(
                    if (favoritesEnabled && favoritesOnly) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorites",
                    tint = if (favoritesEnabled && favoritesOnly) HordeColors.RoseZone else HordeColors.TextSecondary,
                )
            }
            HordeIconButton(
                tooltip = "Inspect image metadata",
                onClick = {
                    inspectPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier
                    .testTag("gallery_inspect_metadata_button")
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(HordeColors.CardSurface)
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
            ) {
                Icon(
                    Icons.Outlined.ImageSearch,
                    contentDescription = "Inspect image metadata",
                    tint = HordeColors.TealSoft,
                )
            }
            HordeIconButton(
                tooltip = "Parse generation link",
                onClick = { showPasteUrlDialog = true },
                modifier = Modifier
                    .testTag("gallery_inspect_url_button")
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(HordeColors.CardSurface)
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
            ) {
                Icon(
                    Icons.Outlined.Link,
                    contentDescription = "Parse generation link",
                    tint = HordeColors.TealSoft,
                )
            }
        }

        @Composable
        fun GalleryControlsCluster(modifier: Modifier = Modifier) {
            val missingInGrid = remember(gridEntries, unreadableImageIds) {
                gridEntries.count { it is GalleryGridEntry.Completed && it.image.id in unreadableImageIds }
            }
            val countLabel = buildString {
                append(if (filterState.isDefault) "${gridEntries.size} images" else "${gridEntries.size} items")
                if (missingInGrid > 0) {
                    append(" · $missingInGrid missing")
                }
            }
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NsfwModeToggleChip(
                    mode = nsfwDisplayMode,
                    onClick = {
                        val nextMode = nsfwDisplayMode.next()
                        vm.updateGalleryFilter { it.withNsfwDisplayMode(nextMode) }
                    },
                    modifier = Modifier.testTag(GalleryNsfwTags.GALLERY_TOGGLE),
                )
                PagedScrollToggleChip(
                    paged = settings.galleryPagedMode,
                    pagedTooltip = "Switch to scrolling gallery",
                    scrollTooltip = "Switch to paged gallery",
                    onToggle = { vm.setGalleryPagedMode(!settings.galleryPagedMode) },
                    modifier = Modifier.testTag("gallery_paged_toggle"),
                )
                Box {
                    Text(
                        text = "${columns} cols",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TealSoft,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(HordeColors.CardSurface)
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(6.dp))
                            .clickable { columnsMenuExpanded = true }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                    DropdownMenu(
                        expanded = columnsMenuExpanded,
                        onDismissRequest = { columnsMenuExpanded = false },
                    ) {
                        (1..6).forEach { count ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (count == 1) "1 per row" else "$count per row",
                                        fontWeight = if (count == columns) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (count == columns) HordeColors.TealSoft else HordeColors.TextPrimary,
                                    )
                                },
                                onClick = {
                                    vm.setGalleryColumns(count)
                                    columnsMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                Text(countLabel, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HordeColors.TextMuted)
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HordeTooltipBox(
                        tooltip = "Open image file to inspect metadata",
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectDocLauncher.launch(arrayOf("image/*")) },
                        ) {
                            Icon(Icons.Outlined.FolderOpen, null, tint = HordeColors.TealSoft, modifier = Modifier.size(14.dp))
                            Text(
                                settings.safFolderLabel,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    GalleryControlsCluster()
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HordeTooltipBox(
                        tooltip = "Open image file to inspect metadata",
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectDocLauncher.launch(arrayOf("image/*")) },
                        ) {
                            Icon(Icons.Outlined.FolderOpen, null, tint = HordeColors.TealSoft, modifier = Modifier.size(14.dp))
                            Text(
                                settings.safFolderLabel,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    GalleryControlsCluster(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    )
                }
            }
        }

        if (gridEntries.isEmpty()) {
            val hiddenByNsfw = nsfwDisplayMode == GalleryNsfwDisplayMode.HIDE && modalFilteredImages.isNotEmpty()
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (hiddenByNsfw) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .padding(16.dp)
                            .testTag(GalleryNsfwTags.GRID_HIDDEN_PLACEHOLDER),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = HordeColors.RoseText,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "NSFW images are hidden",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        Text(
                            text = "${modalFilteredImages.size} matching NSFW item(s) hidden by Gallery filter",
                            fontSize = 12.sp,
                            color = HordeColors.TextMuted,
                            textAlign = TextAlign.Center,
                        )
                        HordeOutlinedButton(
                            tooltip = "Switch Gallery NSFW mode to Blur NSFW",
                            modifier = Modifier.testTag(GalleryNsfwTags.GRID_HIDDEN_BLUR_BUTTON),
                            onClick = {
                                vm.updateGalleryFilter { it.withNsfwDisplayMode(GalleryNsfwDisplayMode.BLUR) }
                            },
                        ) {
                            Text("Blur NSFW instead")
                        }
                    }
                } else {
                    Text(
                        text = when {
                            filterState.selectedCategories.isEmpty() -> "No filter categories selected"
                            !filterState.isDefault || searchQuery.isNotBlank() || (favoritesEnabled && favoritesOnly) ->
                                "No matching items"
                            else -> "No saved WebP images yet"
                        },
                        fontSize = 13.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }
        } else if (!settings.galleryPagedMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(gridEntries, key = { _, entry -> entry.stableKey }) { _, entry ->
                    GalleryGridCard(
                        entry = entry,
                        settings = settings,
                        nsfwDisplayMode = nsfwDisplayMode,
                        isNsfwRevealed = entry is GalleryGridEntry.Completed && entry.image.id in revealedNsfwIds,
                        isMissing = entry is GalleryGridEntry.Completed && entry.image.id in unreadableImageIds,
                        onRevealNsfw = { img -> revealedNsfwIds = revealedNsfwIds + img.id },
                        onImageClick = { img ->
                            if (img.id in unreadableImageIds) {
                                vm.showToast("Image file is missing or unreadable")
                            } else {
                                val imgIdx = modalViewerEntries.indexOfFirst {
                                    it is GalleryViewerItem.ImageResult && it.image.id == img.id
                                }.coerceAtLeast(0)
                                viewerStartIndex = imgIdx
                                viewerItemsSnapshot = modalViewerEntries
                                isFullscreen = settings.skipGalleryModalToFullscreen
                                fullscreenHudVisible = false
                            }
                        },
                        onToggleFavorite = { img -> vm.toggleImageFavorite(img.id, img.isFavorite) },
                        onJobClick = { job ->
                            if (job.status.isError) {
                                val jobIdx = modalViewerEntries.indexOfFirst {
                                    it is GalleryViewerItem.ErrorResult && it.job.id == job.id
                                }.coerceAtLeast(0)
                                viewerStartIndex = jobIdx
                                viewerItemsSnapshot = modalViewerEntries
                                isFullscreen = settings.skipGalleryModalToFullscreen
                                fullscreenHudVisible = false
                            } else {
                                inspectedJobId = job.id
                            }
                        },
                    )
                }
            }
        } else {
            val density = LocalDensity.current
            val initialFooterHeightPx = with(density) { 52.dp.roundToPx() }
            var paginationBarHeightPx by remember { mutableIntStateOf(initialFooterHeightPx) }
            val paginationBarHeightDp = with(density) { paginationBarHeightPx.toDp().value }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val availableWidth = maxWidth
                val availableHeight = maxHeight

                val itemsPerPage = GalleryPaginationEngine.calculateItemsPerPage(
                    availableWidthDp = availableWidth.value,
                    availableHeightDp = availableHeight.value,
                    columns = columns,
                    paginationBarHeightDp = paginationBarHeightDp,
                )

                val pageResult = remember(gridEntries, itemsPerPage, pageAnchor) {
                    GalleryPaginationEngine.paginateAnchored(
                        entries = gridEntries,
                        pageSize = itemsPerPage,
                        anchor = pageAnchor,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                        userScrollEnabled = false,
                    ) {
                        itemsIndexed(pageResult.items, key = { _, entry -> entry.stableKey }) { _, entry ->
                            GalleryGridCard(
                                entry = entry,
                                settings = settings,
                                nsfwDisplayMode = nsfwDisplayMode,
                                isNsfwRevealed = entry is GalleryGridEntry.Completed && entry.image.id in revealedNsfwIds,
                                isMissing = entry is GalleryGridEntry.Completed && entry.image.id in unreadableImageIds,
                                onRevealNsfw = { img -> revealedNsfwIds = revealedNsfwIds + img.id },
                                onImageClick = { img ->
                                    if (img.id in unreadableImageIds) {
                                        vm.showToast("Image file is missing or unreadable")
                                    } else {
                                        val imgIdx = modalViewerEntries.indexOfFirst {
                                            it is GalleryViewerItem.ImageResult && it.image.id == img.id
                                        }.coerceAtLeast(0)
                                        viewerStartIndex = imgIdx
                                        viewerItemsSnapshot = modalViewerEntries
                                        isFullscreen = settings.skipGalleryModalToFullscreen
                                        fullscreenHudVisible = false
                                    }
                                },
                                onToggleFavorite = { img -> vm.toggleImageFavorite(img.id, img.isFavorite) },
                                onJobClick = { job ->
                                    if (job.status.isError) {
                                        val jobIdx = modalViewerEntries.indexOfFirst {
                                            it is GalleryViewerItem.ErrorResult && it.job.id == job.id
                                        }.coerceAtLeast(0)
                                        viewerStartIndex = jobIdx
                                        viewerItemsSnapshot = modalViewerEntries
                                        isFullscreen = settings.skipGalleryModalToFullscreen
                                        fullscreenHudVisible = false
                                    } else {
                                        inspectedJobId = job.id
                                    }
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                if (size.height > 0 && size.height != paginationBarHeightPx) {
                                    paginationBarHeightPx = size.height
                                }
                            }
                            .padding(top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HordeIconButton(
                                tooltip = "First page",
                                onClick = {
                                    pageAnchor = GalleryPaginationEngine.anchorAt(gridEntries, 0)
                                },
                                enabled = pageResult.hasPrevious,
                                modifier = Modifier
                                    .testTag("gallery_page_first")
                                    .size(36.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.FirstPage,
                                    contentDescription = "First Page",
                                    tint = if (pageResult.hasPrevious) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            HordeIconButton(
                                tooltip = "Previous page",
                                onClick = {
                                    val prevIndex = (pageResult.startIndex - itemsPerPage).coerceAtLeast(0)
                                    pageAnchor = GalleryPaginationEngine.anchorAt(gridEntries, prevIndex)
                                },
                                enabled = pageResult.hasPrevious,
                                modifier = Modifier
                                    .testTag("gallery_page_prev")
                                    .size(36.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.ChevronLeft,
                                    contentDescription = "Previous Page",
                                    tint = if (pageResult.hasPrevious) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.testTag("gallery_page_indicator"),
                        ) {
                            Text(
                                text = "Page ${pageResult.pageNumber} of ${pageResult.totalPages}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = HordeColors.TextPrimary,
                            )
                            if (pageResult.totalItems > 0) {
                                Text(
                                    text = "${pageResult.startIndex + 1}–${pageResult.endIndex} of ${pageResult.totalItems}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HordeColors.TextMuted,
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HordeIconButton(
                                tooltip = "Next page",
                                onClick = {
                                    val nextIndex = pageResult.endIndex.coerceIn(0, gridEntries.lastIndex)
                                    pageAnchor = GalleryPaginationEngine.anchorAt(gridEntries, nextIndex)
                                },
                                enabled = pageResult.hasNext,
                                modifier = Modifier
                                    .testTag("gallery_page_next")
                                    .size(36.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = "Next Page",
                                    tint = if (pageResult.hasNext) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            HordeIconButton(
                                tooltip = "Last page",
                                onClick = {
                                    val lastPageStartIndex = ((pageResult.totalPages - 1) * itemsPerPage).coerceIn(0, gridEntries.lastIndex)
                                    pageAnchor = GalleryPaginationEngine.anchorAt(gridEntries, lastPageStartIndex)
                                },
                                enabled = pageResult.hasNext,
                                modifier = Modifier
                                    .testTag("gallery_page_last")
                                    .size(36.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.LastPage,
                                    contentDescription = "Last Page",
                                    tint = if (pageResult.hasNext) HordeColors.TextPrimary else HordeColors.TextMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedJobId?.let { targetJobId ->
        val currentJob = jobs.firstOrNull { it.id == targetJobId }
        if (currentJob == null) {
            inspectedJobId = null
        } else {
            GalleryJobDetailDialog(
                job = currentJob,
                onDismiss = { inspectedJobId = null },
                onCancel = {
                    vm.cancelJob(currentJob.id)
                    inspectedJobId = null
                },
                onRemoveJob = {
                    vm.dismissJob(currentJob.id)
                    inspectedJobId = null
                },
                onCopyText = vm::copyText,
                onCopyCurl = vm::copyJsonRequestAsCurl,
                onViewCompleted = { reqId ->
                    inspectedJobId = null
                    vm.updateGalleryFilter { it.ensureCompleteGenerationsVisible(reqId) }
                },
                onSendToStudio = {
                    vm.applyJobParametersToStudio(currentJob)
                    inspectedJobId = null
                    launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
                },
            )
        }
    }

    val activeViewerItems = remember(viewerItemsSnapshot, images, jobs) {
        viewerItemsSnapshot?.let { snapshot ->
            val latestImagesById = images.associateBy { it.id }
            val latestJobsById = jobs.associateBy { it.id }
            snapshot.map { item ->
                when (item) {
                    is GalleryViewerItem.ImageResult ->
                        GalleryViewerItem.ImageResult(latestImagesById[item.image.id] ?: item.image)
                    is GalleryViewerItem.ErrorResult ->
                        GalleryViewerItem.ErrorResult(latestJobsById[item.job.id] ?: item.job)
                }
            }
        }
    }

    viewerStartIndex?.let { startIndex ->
        val currentViewerList = activeViewerItems ?: viewerEntries
        if (currentViewerList.isEmpty()) {
            LaunchedEffect(startIndex) {
                viewerStartIndex = null
                viewerItemsSnapshot = null
                isFullscreen = false
                fullscreenHudVisible = false
            }
        } else {
            val safeStart = startIndex.coerceIn(0, currentViewerList.lastIndex)
            GalleryViewerModal(
                items = currentViewerList,
                initialIndex = safeStart,
                initialNsfwDisplayMode = nsfwDisplayMode,
                revealedNsfwIds = revealedNsfwIds,
                unreadableImageIds = unreadableImageIds,
                onRevealNsfwImage = { img -> revealedNsfwIds = revealedNsfwIds + img.id },
                deleteImagePreference = settings.galleryDeleteImagePreference,
                onSetDeleteImagePreference = vm::setGalleryDeleteImagePreference,
                confirmDeleteError = settings.confirmDeleteGalleryError,
                onSetConfirmDeleteError = vm::setConfirmDeleteGalleryError,
                isFullscreen = isFullscreen,
                fullscreenHudVisible = fullscreenHudVisible,
                onEnterFullscreen = {
                    isFullscreen = true
                    fullscreenHudVisible = false
                },
                onExitFullscreen = {
                    isFullscreen = false
                    fullscreenHudVisible = false
                },
                onToggleHudVisibility = {
                    fullscreenHudVisible = !fullscreenHudVisible
                },
                onToggleFavorite = { img ->
                    vm.toggleImageFavorite(img.id, img.isFavorite)
                    viewerItemsSnapshot = viewerItemsSnapshot?.map { item ->
                        if (item is GalleryViewerItem.ImageResult && item.image.id == img.id) {
                            item.copy(image = item.image.copy(isFavorite = !img.isFavorite))
                        } else {
                            item
                        }
                    }
                },
                onSetNsfwOverride = { img, newOverride ->
                    vm.setSavedImageNsfwOverride(img.id, newOverride)
                    viewerItemsSnapshot = viewerItemsSnapshot?.map { item ->
                        if (item is GalleryViewerItem.ImageResult && item.image.id == img.id) {
                            item.copy(image = item.image.copy(nsfwOverride = newOverride))
                        } else {
                            item
                        }
                    }
                },
                onReroll = { vm.rerollImage(it) },
                onResubmitError = { job, keepSameSeed ->
                    vm.resubmitJob(job, keepSameSeed)
                },
                onUseSettings = { img ->
                    vm.applySavedImageParameters(img)
                    viewerStartIndex = null
                    viewerItemsSnapshot = null
                    isFullscreen = false
                    launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
                },
                onUseErrorSettings = { job ->
                    vm.applyJobParametersToStudio(job)
                    viewerStartIndex = null
                    viewerItemsSnapshot = null
                    isFullscreen = false
                    launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
                },
                onRerollToggledNsfw = { job, keepSameSeed ->
                    vm.resubmitJobWithNsfwToggled(job, keepSameSeed)
                },
                onUseErrorSettingsToggledNsfw = { job ->
                    vm.applyJobParametersToStudioWithNsfwToggled(job)
                    viewerStartIndex = null
                    viewerItemsSnapshot = null
                    isFullscreen = false
                    launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
                },
                onRerunClipSkip2 = { job ->
                    vm.rerunJobWithClipSkip2(job)
                },
                onSameRequest = { reqId ->
                    viewerStartIndex = null
                    viewerItemsSnapshot = null
                    isFullscreen = false
                    vm.updateGalleryFilter { it.ensureCompleteGenerationsVisible(reqId) }
                },
                onCopyImage = { img -> vm.copyImage(img.fileUri) },
                onCopyText = vm::copyText,
                onCopyCurl = vm::copyJsonRequestAsCurl,
                onShare = { img ->
                    scope.launch {
                        when (settings.shareMetadataPreference) {
                            ShareMetadataPreference.ALWAYS_INCLUDE -> {
                                val intent = vm.buildShareIntent(img, ShareMetadataAction.INCLUDE_METADATA)
                                if (intent != null) {
                                    runCatching { context.startActivity(Intent.createChooser(intent, "Share image")) }
                                        .onFailure { vm.reportShareFeedback("Unable to open image share sheet.") }
                                } else {
                                    vm.reportShareFeedback("Image file is missing or unavailable.")
                                }
                            }
                            ShareMetadataPreference.ALWAYS_STRIP -> {
                                val intent = vm.buildShareIntent(img, ShareMetadataAction.STRIP_METADATA)
                                if (intent != null) {
                                    runCatching { context.startActivity(Intent.createChooser(intent, "Share image")) }
                                        .onFailure { vm.reportShareFeedback("Unable to open image share sheet.") }
                                } else {
                                    vm.reportShareFeedback("Image file is missing or unavailable.")
                                }
                            }
                            ShareMetadataPreference.ASK -> {
                                sharePromptHasMetadata = vm.hasEmbeddedMetadata(img.fileUri)
                                sharePromptImage = img
                            }
                        }
                    }
                },
                onOpenIn = { img ->
                    scope.launch {
                        when (val res = vm.prepareOpenInExternalApp(img.fileUri)) {
                            is OpenInAppResult.Ready -> {
                                runCatching { context.startActivity(res.chooserIntent) }
                                    .onFailure {
                                        vm.reportShareFeedback("No compatible external app found to open this image.")
                                    }
                            }
                            is OpenInAppResult.Failure -> {
                                vm.reportShareFeedback(res.message)
                            }
                        }
                    }
                },
                onShareParameters = { img ->
                    parameterShareTarget = GalleryViewerItem.ImageResult(img)
                },
                onShareErrorParameters = { job ->
                    parameterShareTarget = GalleryViewerItem.ErrorResult(job)
                },
                toastMessage = toastMessage,
                onClearToast = vm::clearToast,
                onReportFeedback = vm::reportShareFeedback,
                onSetWallpaper = { img, flags ->
                    vm.setImageAsWallpaper(img.fileUri, flags)
                },
                onMoveToExternal = { img ->
                    vm.moveImageToExternalStorage(img)
                },
                onInspectMetadata = { img ->
                    scope.launch {
                        isExtractingMetadata = true
                        val u = Uri.parse(img.fileUri)
                        inspectedImageUri = u
                        val extracted = ImageMetadataExtractor.extractFromUri(context, u)
                        val merged = ImageMetadataExtractor.mergeSavedImageFallback(
                            extracted = extracted,
                            requestJson = img.requestJson,
                            styleId = img.styleId,
                            styleName = img.styleName,
                            rawPrompt = img.rawPrompt,
                            rawNegativePrompt = img.rawNegativePrompt,
                        )
                        inspectedMetadata = vm.resolveMetadataLoraNames(merged)
                        isExtractingMetadata = false
                    }
                },
                onDelete = { img, deleteFile ->
                    vm.deleteImage(img, deleteFile)
                    val remaining = (viewerItemsSnapshot ?: viewerEntries).filterNot {
                        it is GalleryViewerItem.ImageResult && it.image.id == img.id
                    }
                    viewerItemsSnapshot = remaining
                    if (remaining.isEmpty()) {
                        viewerStartIndex = null
                        viewerItemsSnapshot = null
                        isFullscreen = false
                        fullscreenHudVisible = false
                    }
                },
                onDeleteError = { job ->
                    vm.dismissJob(job.id)
                    val remaining = (viewerItemsSnapshot ?: viewerEntries).filterNot {
                        it is GalleryViewerItem.ErrorResult && it.job.id == job.id
                    }
                    viewerItemsSnapshot = remaining
                    if (remaining.isEmpty()) {
                        viewerStartIndex = null
                        viewerItemsSnapshot = null
                        isFullscreen = false
                        fullscreenHudVisible = false
                    }
                },
                onDismiss = {
                    viewerStartIndex = null
                    viewerItemsSnapshot = null
                    isFullscreen = false
                    fullscreenHudVisible = false
                },
            )
        }
    }

    if (inspectedMetadata != null || isExtractingMetadata) {
        ImageMetadataViewerModal(
            uri = inspectedImageUri,
            metadata = inspectedMetadata,
            isLoading = isExtractingMetadata,
            rawExpanded = sections.galleryRawMetadataExpanded,
            onToggleRawExpanded = {
                vm.updateCollapsibleSections {
                    it.copy(galleryRawMetadataExpanded = !it.galleryRawMetadataExpanded)
                }
            },
            parametersExpanded = sections.galleryParametersExpanded,
            onToggleParametersExpanded = {
                vm.updateCollapsibleSections {
                    it.copy(galleryParametersExpanded = !it.galleryParametersExpanded)
                }
            },
            onUseInStudio = { meta ->
                vm.applyParsedImageMetadata(meta)
                inspectedMetadata = null
                inspectedImageUri = null
                viewerStartIndex = null
                viewerItemsSnapshot = null
                isFullscreen = false
                launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
            },
            onImportToGallery = { uri, meta ->
                vm.importExternalImage(uri, meta)
                inspectedMetadata = null
                inspectedImageUri = null
            },
            onCopyText = vm::copyText,
            onDismiss = {
                inspectedMetadata = null
                inspectedImageUri = null
                isExtractingMetadata = false
            },
        )
    }

    if (showPasteUrlDialog) {
        PasteGenerationUrlDialog(
            onApplyMetadata = { meta ->
                vm.applyParsedImageMetadata(
                    meta,
                    toastOverride = "Applied settings from ${meta.generatorSource} link",
                )
                showPasteUrlDialog = false
                launchActivityForDestination(context, ActivityDestination.IMAGE_GEN)
            },
            onDismiss = { showPasteUrlDialog = false },
        )
    }

    sharePromptImage?.let { targetImage ->
        ShareMetadataDialog(
            hasEmbeddedMetadata = sharePromptHasMetadata,
            onChoose = { action, neverAskAgain ->
                sharePromptImage = null
                if (neverAskAgain) {
                    val persistedPref = when (action) {
                        ShareMetadataAction.STRIP_METADATA -> ShareMetadataPreference.ALWAYS_STRIP
                        ShareMetadataAction.INCLUDE_METADATA -> ShareMetadataPreference.ALWAYS_INCLUDE
                        ShareMetadataAction.AS_IS -> {
                            if (sharePromptHasMetadata) {
                                ShareMetadataPreference.ALWAYS_INCLUDE
                            } else {
                                ShareMetadataPreference.ALWAYS_STRIP
                            }
                        }
                    }
                    vm.setShareMetadataPreference(persistedPref)
                }
                scope.launch {
                    val intent = vm.buildShareIntent(targetImage, action)
                    if (intent != null) {
                        runCatching { context.startActivity(Intent.createChooser(intent, "Share image")) }
                            .onFailure { vm.reportShareFeedback("Unable to open image share sheet.") }
                    } else {
                        vm.reportShareFeedback("Image file is missing or unavailable.")
                    }
                }
            },
            onDismiss = { sharePromptImage = null },
        )
    }

    parameterShareTarget?.let { target ->
        ShareParametersFormatDialogContent(
            targetKey = target,
            encodeForFormat = { format ->
                when (target) {
                    is GalleryViewerItem.ImageResult -> vm.encodeParameterShareUrl(target.image, format)
                    is GalleryViewerItem.ErrorResult -> vm.encodeParameterShareUrl(target.job, format)
                }
            },
            onShareUrl = { url, format ->
                parameterShareTarget = null
                val intent = vm.buildShareParametersIntent(url)
                runCatching { context.startActivity(intent) }
                    .onSuccess { vm.reportShareFeedback("Sharing ${format.displayName} link") }
                    .onFailure { vm.reportShareFeedback("Unable to open share sheet.") }
            },
            onDismiss = { parameterShareTarget = null },
        )
    }
}

internal sealed interface GalleryViewerItem {
    val stableId: String

    data class ImageResult(val image: SavedImage) : GalleryViewerItem {
        override val stableId: String = "img:${image.id}"
    }

    data class ErrorResult(val job: HordeJob) : GalleryViewerItem {
        override val stableId: String = "job:${job.id}"
    }
}

internal object GalleryNsfwTags {
    const val GALLERY_TOGGLE = "gallery_nsfw_toggle"
    const val VIEWER_TOGGLE = "gallery_viewer_nsfw_toggle"
    const val GRID_HIDDEN_PLACEHOLDER = "gallery_grid_nsfw_hidden_placeholder"
    const val GRID_HIDDEN_BLUR_BUTTON = "gallery_grid_nsfw_blur_button"
    const val VIEWER_HIDDEN_PLACEHOLDER = "gallery_viewer_nsfw_hidden_placeholder"
    const val VIEWER_HIDDEN_BLUR_BUTTON = "gallery_viewer_nsfw_blur_button"
    fun gridOverlay(imageId: String): String = "gallery_grid_nsfw_overlay_$imageId"
    fun viewerOverlay(imageId: String): String = "gallery_viewer_nsfw_overlay_$imageId"
}

internal object GalleryErrorViewerTags {
    const val ERROR_PREVIEW_BOX = "gallery_viewer_error_preview"
    const val RESUBMIT_BUTTON = "gallery_viewer_resubmit_button"
    const val RESUBMIT_MENU = "gallery_viewer_resubmit_menu"
    const val RESUBMIT_NEW_SEED = "gallery_viewer_resubmit_new_seed"
    const val RESUBMIT_SAME_SEED = "gallery_viewer_resubmit_same_seed"
    const val USE_SETTINGS_BUTTON = "gallery_viewer_use_settings_button"
    const val FULLSCREEN_TOGGLE_BUTTON = "gallery_viewer_fullscreen_toggle_button"
    const val MORE_BUTTON = "gallery_viewer_more_button"
    const val MORE_MENU = "gallery_viewer_more_menu"
    const val OPTION_REQUEST_INFO = "gallery_viewer_more_request_info"
    const val OPTION_NSFW_OVERRIDE = "gallery_viewer_more_nsfw_override"
    const val OPTION_SERVER_RESPONSE = "gallery_viewer_more_server_response"
    const val OPTION_SHARE_PARAMETERS = "gallery_viewer_more_share_parameters"
    const val OPTION_COPY_REQUEST_JSON = "gallery_viewer_more_copy_json"
    const val OPTION_COPY_CURL = "gallery_viewer_more_copy_curl"
    const val DETAILS_PILL = "gallery_viewer_details_pill"
    const val DELETE_PILL = "gallery_viewer_delete_pill"
    const val DELETE_CONFIRM_BUTTON = "gallery_viewer_delete_confirm_button"
    const val DELETE_ALSO_FILE_CHECKBOX = "gallery_viewer_delete_also_file_checkbox"
    const val DELETE_NEVER_ASK_CHECKBOX = "gallery_viewer_delete_never_ask_checkbox"
    const val DELETE_ERROR_NEVER_ASK_CHECKBOX = "gallery_viewer_delete_error_never_ask_checkbox"
    const val RECOVERY_EXPLANATION_CARD = "gallery_viewer_recovery_explanation_card"
    const val RECOVERY_EXPLANATION_TEXT = "gallery_viewer_recovery_explanation_text"
    const val REROLL_TOGGLED_NSFW_SAME_SEED = "gallery_viewer_reroll_toggled_nsfw_same_seed"
    const val REROLL_TOGGLED_NSFW_NEW_SEED = "gallery_viewer_reroll_toggled_nsfw_new_seed"
    const val SEND_TO_STUDIO_TOGGLED_NSFW = "gallery_viewer_send_to_studio_toggled_nsfw"
    const val RERUN_CLIP_SKIP_2_BUTTON = "gallery_viewer_rerun_clip_skip_2_button"
    const val HEADER_ID_SEED = "gallery_viewer_header_id_seed"
    const val HEADER_MODEL_STYLE = "gallery_viewer_header_model_style"
}

internal object GalleryShareMenuTags {
    const val SHARE_BUTTON = "gallery_share_button"
    const val MENU = "gallery_share_menu"
    const val OPTION_SHARE_IMAGE = "gallery_share_option_image"
    const val OPTION_COPY_IMAGE = "gallery_share_option_copy"
    const val OPTION_OPEN_IN_APP = "gallery_share_option_open_in"
    const val OPTION_SHARE_PARAMETERS = "gallery_share_option_parameters"
    const val OPTION_COPY_REQUEST_JSON = "gallery_share_option_copy_json"
    const val OPTION_COPY_CURL = "gallery_share_option_copy_curl"
    const val VIEWER_FEEDBACK_BANNER = "gallery_viewer_feedback_banner"
}

internal object ShareParametersDialogTags {
    const val DIALOG = "share_parameters_dialog"
    const val FORMAT_HORNDOGCOP_GITHUB_IO = "share_parameters_format_horndogcop_github_io"
    const val FORMAT_ARTBOT_V2 = "share_parameters_format_artbot_v2"
    const val FORMAT_STABLE_UI = "share_parameters_format_stable_ui"
    const val FORMAT_AI_HORDE = "share_parameters_format_ai_horde"
    const val WARNINGS_BOX = "share_parameters_warnings_box"
    const val ERROR_TEXT = "share_parameters_error_text"
    const val SHARE_BUTTON = "share_parameters_confirm_button"
    const val CANCEL_BUTTON = "share_parameters_cancel_button"
}

internal object ShareMetadataDialogTags {
    const val DIALOG = "share_metadata_dialog"
    const val PRIMARY_BUTTON = "share_metadata_primary_button"
    const val SECONDARY_BUTTON = "share_metadata_secondary_button"
    const val NEVER_ASK_CHECKBOX = "share_metadata_never_ask_checkbox"
    const val CANCEL_BUTTON = "share_metadata_cancel_button"
}

@Composable
internal fun ShareParametersFormatDialog(
    image: SavedImage,
    encodeForFormat: (ShareParameterFormat) -> ParameterShareEncodeResult = { format ->
        GenerationShareEncoder.encode(image, format)
    },
    onShareUrl: (url: String, format: ShareParameterFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    ShareParametersFormatDialogContent(
        targetKey = image,
        encodeForFormat = encodeForFormat,
        onShareUrl = onShareUrl,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun ShareParametersFormatDialog(
    job: HordeJob,
    encodeForFormat: (ShareParameterFormat) -> ParameterShareEncodeResult = { format ->
        GenerationShareEncoder.encode(job, format)
    },
    onShareUrl: (url: String, format: ShareParameterFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    ShareParametersFormatDialogContent(
        targetKey = job,
        encodeForFormat = encodeForFormat,
        onShareUrl = onShareUrl,
        onDismiss = onDismiss,
    )
}

@Composable
private fun ShareParametersFormatDialogContent(
    targetKey: Any,
    encodeForFormat: (ShareParameterFormat) -> ParameterShareEncodeResult,
    onShareUrl: (url: String, format: ShareParameterFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedFormat by remember(targetKey) { mutableStateOf(ShareParameterFormat.HORNDOGCOP_GITHUB_IO) }
    val encodeResult = remember(targetKey, selectedFormat) { encodeForFormat(selectedFormat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        modifier = Modifier.testTag(ShareParametersDialogTags.DIALOG),
        title = {
            Text(
                text = "Share generation parameters",
                color = HordeColors.TextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Choose a generator link format:",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ShareParameterFormat.entries.forEach { format ->
                        val isSelected = selectedFormat == format
                        val rowTag = when (format) {
                            ShareParameterFormat.HORNDOGCOP_GITHUB_IO -> ShareParametersDialogTags.FORMAT_HORNDOGCOP_GITHUB_IO
                            ShareParameterFormat.ARTBOT_V2 -> ShareParametersDialogTags.FORMAT_ARTBOT_V2
                            ShareParameterFormat.STABLE_UI -> ShareParametersDialogTags.FORMAT_STABLE_UI
                            ShareParameterFormat.AI_HORDE -> ShareParametersDialogTags.FORMAT_AI_HORDE
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) HordeColors.TealContainer else HordeColors.SubCardSurface,
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) HordeColors.TealSoft else HordeColors.BorderSubtle,
                                    RoundedCornerShape(10.dp),
                                )
                                .selectable(
                                    selected = isSelected,
                                    onClick = { selectedFormat = format },
                                    role = Role.RadioButton,
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag(rowTag),
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = format.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.TextPrimary,
                                )
                                Text(
                                    text = format.subtitle,
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                )
                            }
                        }
                    }
                }

                when (encodeResult) {
                    is ParameterShareEncodeResult.Success -> {
                        if (encodeResult.warnings.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(HordeColors.AmberZone.copy(alpha = 0.14f))
                                    .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                                    .testTag(ShareParametersDialogTags.WARNINGS_BOX),
                            ) {
                                Text(
                                    text = "Format compatibility notes",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.AmberText,
                                )
                                encodeResult.warnings.forEach { warning ->
                                    Text(
                                        text = "• $warning",
                                        fontSize = 11.sp,
                                        color = HordeColors.AmberText,
                                    )
                                }
                            }
                        }
                    }
                    is ParameterShareEncodeResult.Failure -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(HordeColors.RoseZone.copy(alpha = 0.16f))
                                .border(1.dp, HordeColors.RoseZone.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = encodeResult.message,
                                fontSize = 12.sp,
                                color = HordeColors.RoseText,
                                modifier = Modifier.testTag(ShareParametersDialogTags.ERROR_TEXT),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = encodeResult is ParameterShareEncodeResult.Success,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = {
                    if (encodeResult is ParameterShareEncodeResult.Success) {
                        onShareUrl(encodeResult.url, selectedFormat)
                    }
                },
                modifier = Modifier.testTag(ShareParametersDialogTags.SHARE_BUTTON),
            ) {
                Text(
                    text = "Share link",
                    color = HordeColors.OnPrimaryInk,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(ShareParametersDialogTags.CANCEL_BUTTON),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
internal fun ShareMetadataDialog(
    hasEmbeddedMetadata: Boolean,
    onChoose: (action: ShareMetadataAction, neverAskAgain: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var neverAskAgain by remember { mutableStateOf(false) }

    val title = if (hasEmbeddedMetadata) {
        "Embedded metadata found"
    } else {
        "No embedded metadata"
    }
    val description = if (hasEmbeddedMetadata) {
        "This image contains embedded generation metadata. Strip it before sharing, or keep it attached?"
    } else {
        "This image does not have generation metadata embedded. Embed its generation details before sharing?"
    }
    val primaryLabel = if (hasEmbeddedMetadata) "Strip metadata" else "Embed metadata"
    val primaryAction = if (hasEmbeddedMetadata) {
        ShareMetadataAction.STRIP_METADATA
    } else {
        ShareMetadataAction.INCLUDE_METADATA
    }
    val secondaryLabel = if (hasEmbeddedMetadata) "Keep metadata" else "Share without metadata"
    val secondaryAction = if (hasEmbeddedMetadata) {
        ShareMetadataAction.INCLUDE_METADATA
    } else {
        ShareMetadataAction.STRIP_METADATA
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        modifier = Modifier.testTag(ShareMetadataDialogTags.DIALOG),
        title = {
            Text(
                text = title,
                color = HordeColors.TextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { neverAskAgain = !neverAskAgain }
                        .padding(vertical = 2.dp),
                ) {
                    Checkbox(
                        checked = neverAskAgain,
                        onCheckedChange = { neverAskAgain = it },
                        modifier = Modifier.testTag(ShareMetadataDialogTags.NEVER_ASK_CHECKBOX),
                    )
                    Text(
                        text = "Never ask again",
                        fontSize = 13.sp,
                        color = HordeColors.TextPrimary,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                        onClick = { onChoose(primaryAction, neverAskAgain) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(ShareMetadataDialogTags.PRIMARY_BUTTON),
                    ) {
                        Text(
                            text = primaryLabel,
                            color = HordeColors.OnPrimaryInk,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = { onChoose(secondaryAction, neverAskAgain) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(ShareMetadataDialogTags.SECONDARY_BUTTON),
                    ) {
                        Text(secondaryLabel)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(ShareMetadataDialogTags.CANCEL_BUTTON),
            ) {
                Text("Cancel")
            }
        },
    )
}

internal suspend fun saveJsonExportToUri(
    context: Context,
    uri: Uri,
    content: String,
): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
        val out = context.contentResolver.openOutputStream(uri)
            ?: error("Unable to open output stream")
        out.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        }
    }
}

@Composable
internal fun GalleryViewerModal(
    images: List<SavedImage>,
    initialIndex: Int,
    isFullscreen: Boolean,
    fullscreenHudVisible: Boolean,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onToggleHudVisibility: () -> Unit,
    onToggleFavorite: (SavedImage) -> Unit,
    onReroll: (SavedImage) -> Unit,
    onUseSettings: (SavedImage) -> Unit,
    onSameRequest: (String) -> Unit,
    onCopyImage: (SavedImage) -> Unit,
    onCopyText: (String, String) -> Unit,
    onCopyCurl: (String) -> Unit,
    onShare: (SavedImage) -> Unit,
    onOpenIn: (SavedImage) -> Unit,
    onShareParameters: (SavedImage) -> Unit = {},
    toastMessage: String? = null,
    onClearToast: () -> Unit = {},
    onSetWallpaper: (SavedImage, Int) -> Unit,
    onMoveToExternal: (SavedImage) -> Unit,
    onInspectMetadata: (SavedImage) -> Unit,
    onDelete: (SavedImage, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onReportFeedback: (String) -> Unit = {},
    initialNsfwDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.BLUR,
    revealedNsfwIds: Set<String> = emptySet(),
    unreadableImageIds: Set<String> = emptySet(),
    onRevealNsfwImage: (SavedImage) -> Unit = {},
    onSetNsfwOverride: (SavedImage, Boolean?) -> Unit = { _, _ -> },
    deleteImagePreference: GalleryDeleteImagePreference = GalleryDeleteImagePreference.ASK,
    onSetDeleteImagePreference: (GalleryDeleteImagePreference) -> Unit = {},
) {
    GalleryViewerModal(
        items = images.map { GalleryViewerItem.ImageResult(it) },
        initialIndex = initialIndex,
        isFullscreen = isFullscreen,
        fullscreenHudVisible = fullscreenHudVisible,
        onEnterFullscreen = onEnterFullscreen,
        onExitFullscreen = onExitFullscreen,
        onToggleHudVisibility = onToggleHudVisibility,
        onToggleFavorite = onToggleFavorite,
        onReroll = onReroll,
        onResubmitError = { _, _ -> },
        onUseSettings = onUseSettings,
        onUseErrorSettings = {},
        onSameRequest = onSameRequest,
        onCopyImage = onCopyImage,
        onCopyText = onCopyText,
        onCopyCurl = onCopyCurl,
        onShare = onShare,
        onOpenIn = onOpenIn,
        onShareParameters = onShareParameters,
        onShareErrorParameters = {},
        toastMessage = toastMessage,
        onClearToast = onClearToast,
        onSetWallpaper = onSetWallpaper,
        onMoveToExternal = onMoveToExternal,
        onInspectMetadata = onInspectMetadata,
        onDelete = onDelete,
        onDeleteError = {},
        onDismiss = onDismiss,
        onReportFeedback = onReportFeedback,
        initialNsfwDisplayMode = initialNsfwDisplayMode,
        revealedNsfwIds = revealedNsfwIds,
        unreadableImageIds = unreadableImageIds,
        onRevealNsfwImage = onRevealNsfwImage,
        onSetNsfwOverride = onSetNsfwOverride,
        deleteImagePreference = deleteImagePreference,
        onSetDeleteImagePreference = onSetDeleteImagePreference,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GalleryViewerModal(
    items: List<GalleryViewerItem>,
    initialIndex: Int,
    isFullscreen: Boolean,
    fullscreenHudVisible: Boolean,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onToggleHudVisibility: () -> Unit,
    onToggleFavorite: (SavedImage) -> Unit,
    onReroll: (SavedImage) -> Unit,
    onResubmitError: (HordeJob, Boolean) -> Unit = { _, _ -> },
    onUseSettings: (SavedImage) -> Unit,
    onUseErrorSettings: (HordeJob) -> Unit = {},
    onSameRequest: (String) -> Unit,
    onCopyImage: (SavedImage) -> Unit,
    onCopyText: (String, String) -> Unit,
    onCopyCurl: (String) -> Unit,
    onShare: (SavedImage) -> Unit,
    onOpenIn: (SavedImage) -> Unit,
    onShareParameters: (SavedImage) -> Unit = {},
    onShareErrorParameters: (HordeJob) -> Unit = {},
    onRerollToggledNsfw: (HordeJob, Boolean) -> Unit = { _, _ -> },
    onUseErrorSettingsToggledNsfw: (HordeJob) -> Unit = {},
    onRerunClipSkip2: (HordeJob) -> Unit = {},
    toastMessage: String? = null,
    onClearToast: () -> Unit = {},
    onSetWallpaper: (SavedImage, Int) -> Unit,
    onMoveToExternal: (SavedImage) -> Unit,
    onInspectMetadata: (SavedImage) -> Unit,
    onDelete: (SavedImage, Boolean) -> Unit,
    onDeleteError: (HordeJob) -> Unit = {},
    onDismiss: () -> Unit,
    onReportFeedback: (String) -> Unit = {},
    initialNsfwDisplayMode: GalleryNsfwDisplayMode = GalleryNsfwDisplayMode.BLUR,
    revealedNsfwIds: Set<String> = emptySet(),
    unreadableImageIds: Set<String> = emptySet(),
    onRevealNsfwImage: (SavedImage) -> Unit = {},
    onSetNsfwOverride: (SavedImage, Boolean?) -> Unit = { _, _ -> },
    deleteImagePreference: GalleryDeleteImagePreference = GalleryDeleteImagePreference.ASK,
    onSetDeleteImagePreference: (GalleryDeleteImagePreference) -> Unit = {},
    confirmDeleteError: Boolean = true,
    onSetConfirmDeleteError: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    var viewerNsfwMode by remember { mutableStateOf(initialNsfwDisplayMode) }
    var localRevealedNsfwIds by remember { mutableStateOf(emptySet<String>()) }
    val effectiveRevealedNsfwIds = revealedNsfwIds + localRevealedNsfwIds
    fun revealNsfwImage(img: SavedImage) {
        localRevealedNsfwIds = localRevealedNsfwIds + img.id
        onRevealNsfwImage(img)
    }

    val readableItems = remember(items, unreadableImageIds) {
        if (unreadableImageIds.isEmpty()) {
            items
        } else {
            items.filterNot { it is GalleryViewerItem.ImageResult && it.image.id in unreadableImageIds }
        }
    }
    val visibleItems = remember(readableItems, viewerNsfwMode) {
        if (viewerNsfwMode == GalleryNsfwDisplayMode.HIDE) {
            readableItems.filterNot { it is GalleryViewerItem.ImageResult && it.image.effectiveIsNsfw }
        } else {
            readableItems
        }
    }
    val allItemsMissing = items.isNotEmpty() && readableItems.isEmpty()

    val safeInitialIndex = remember(items, initialIndex, unreadableImageIds) {
        if (visibleItems.isEmpty()) {
            0
        } else {
            val requestedStableId = items.getOrNull(initialIndex)?.stableId
            val mappedIdx = requestedStableId?.let { id ->
                visibleItems.indexOfFirst { it.stableId == id }
            } ?: -1
            if (mappedIdx >= 0) mappedIdx else initialIndex.coerceIn(0, visibleItems.lastIndex)
        }
    }
    val pagerState = rememberPagerState(initialPage = safeInitialIndex) { visibleItems.size.coerceAtLeast(1) }

    LaunchedEffect(items.size) {
        if (items.isEmpty()) {
            onDismiss()
        }
    }

    LaunchedEffect(visibleItems.size, pagerState.currentPage) {
        if (visibleItems.isNotEmpty() && pagerState.currentPage >= visibleItems.size) {
            pagerState.scrollToPage(visibleItems.lastIndex)
        }
    }

    if (items.isEmpty()) {
        return
    }

    val clampedPage = if (visibleItems.isEmpty()) 0 else pagerState.currentPage.coerceIn(0, visibleItems.lastIndex)
    val activeItem = visibleItems.getOrNull(clampedPage)
    val activeImage = (activeItem as? GalleryViewerItem.ImageResult)?.image
    val activeErrorJob = (activeItem as? GalleryViewerItem.ErrorResult)?.job
    val activeCapabilities = remember(activeItem) {
        when (activeItem) {
            is GalleryViewerItem.ImageResult -> GalleryViewerCapabilities.forImage(activeItem.image)
            is GalleryViewerItem.ErrorResult -> GalleryViewerCapabilities.forJob(activeItem.job)
            null -> GalleryViewerCapabilities.empty()
        }
    }
    val effectiveFullscreen = isFullscreen && activeCapabilities.canToggleFullscreen

    var lastActiveStableId by remember { mutableStateOf(activeItem?.stableId) }
    LaunchedEffect(activeItem?.stableId) {
        activeItem?.stableId?.let { lastActiveStableId = it }
    }
    LaunchedEffect(viewerNsfwMode, visibleItems) {
        if (visibleItems.isNotEmpty()) {
            val targetIdx = lastActiveStableId?.let { id ->
                visibleItems.indexOfFirst { it.stableId == id }
            } ?: -1
            if (targetIdx >= 0 && targetIdx != pagerState.currentPage) {
                pagerState.scrollToPage(targetIdx)
            }
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showRerollMenu by remember(activeItem?.stableId) { mutableStateOf(false) }
    var showShareMenu by remember(activeItem?.stableId) { mutableStateOf(false) }
    var wallpaperTargetImage by remember { mutableStateOf<SavedImage?>(null) }
    var metadataSubMode by remember { mutableStateOf<String?>(null) } // "details" | "request" | "response"
    var deleteConfirmTarget by remember { mutableStateOf<SavedImage?>(null) }
    var deleteErrorConfirmTarget by remember { mutableStateOf<HordeJob?>(null) }
    var deleteFileChecked by remember { mutableStateOf(true) }
    var deleteNeverAskAgainChecked by remember { mutableStateOf(false) }
    var deleteErrorNeverAskAgainChecked by remember { mutableStateOf(false) }
    var jsonToSave by remember { mutableStateOf<String?>(null) }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val content = jsonToSave ?: return@rememberLauncherForActivityResult
        jsonToSave = null
        if (uri != null) {
            scope.launch {
                val result = saveJsonExportToUri(context, uri, content)
                result.fold(
                    onSuccess = { onReportFeedback("Saved JSON to file") },
                    onFailure = { err -> onReportFeedback("Export failed: ${err.message ?: "Unable to write file"}") },
                )
            }
        }
    }

    val activeRequestPayload = activeImage?.requestJson ?: activeErrorJob?.submittedPayloadJson.orEmpty()
    val activeRequestId = activeImage?.requestId ?: activeErrorJob?.requestId.orEmpty()

    fun triggerShareParameters() {
        when {
            activeImage != null -> onShareParameters(activeImage)
            activeErrorJob != null -> onShareErrorParameters(activeErrorJob)
        }
    }

    @Composable
    fun TopActionBar(
        fullscreenMode: Boolean,
        modifier: Modifier = Modifier,
    ) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            HordeIconButton(
                tooltip = if (fullscreenMode) "Close full screen" else "Close viewer",
                onClick = if (fullscreenMode) onExitFullscreen else onDismiss,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("gallery_viewer_close_button"),
            ) {
                Icon(
                    Icons.Outlined.Close,
                    if (fullscreenMode) "Close full screen" else "Close",
                    tint = Color.White,
                )
            }

            FlowRow(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NsfwModeToggleChip(
                    mode = viewerNsfwMode,
                    onDarkOverlay = true,
                    onClick = { viewerNsfwMode = viewerNsfwMode.next() },
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .testTag(GalleryNsfwTags.VIEWER_TOGGLE),
                )
                if (activeCapabilities.canToggleFavorite && activeImage != null) {
                    HordeIconButton(
                        tooltip = if (activeImage.isFavorite) "Remove from favorites" else "Add to favorites",
                        onClick = { onToggleFavorite(activeImage) },
                        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        Icon(
                            if (activeImage.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            "Favorite",
                            tint = if (activeImage.isFavorite) HordeColors.RoseZone else Color.White,
                        )
                    }
                }
                if (activeCapabilities.canDirectReroll && activeImage != null) {
                    HordeIconButton(
                        tooltip = "Reroll generation",
                        onClick = { onReroll(activeImage) },
                        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        Icon(Icons.Outlined.Refresh, "Reroll", tint = HordeColors.TealSoft)
                    }
                } else if (activeCapabilities.canResubmitWithSeedMenu && activeErrorJob != null) {
                    val effectiveSeed = activeErrorJob.seed.trim().ifBlank {
                        StyleContractEngine.extractSeedFromPayload(activeErrorJob.submittedPayloadJson)
                    }
                    Box {
                        HordeIconButton(
                            tooltip = "Resubmit generation",
                            onClick = { showRerollMenu = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag(GalleryErrorViewerTags.RESUBMIT_BUTTON),
                        ) {
                            Icon(Icons.Outlined.Refresh, "Resubmit generation", tint = HordeColors.TealSoft)
                        }
                        DropdownMenu(
                            expanded = showRerollMenu,
                            onDismissRequest = { showRerollMenu = false },
                            modifier = Modifier.testTag(GalleryErrorViewerTags.RESUBMIT_MENU),
                        ) {
                            DropdownMenuItem(
                                text = { Text("Resubmit (new seed)") },
                                onClick = {
                                    showRerollMenu = false
                                    onResubmitError(activeErrorJob, false)
                                },
                                modifier = Modifier.testTag(GalleryErrorViewerTags.RESUBMIT_NEW_SEED),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (effectiveSeed.isNotBlank()) {
                                            "Resubmit (same seed)"
                                        } else {
                                            "Same seed unavailable"
                                        },
                                    )
                                },
                                enabled = effectiveSeed.isNotBlank(),
                                onClick = {
                                    showRerollMenu = false
                                    onResubmitError(activeErrorJob, true)
                                },
                                modifier = Modifier.testTag(GalleryErrorViewerTags.RESUBMIT_SAME_SEED),
                            )
                        }
                    }
                }
                if (activeCapabilities.canApplySettingsToStudio) {
                    HordeIconButton(
                        tooltip = "Apply settings to Studio",
                        onClick = {
                            if (activeImage != null) {
                                onUseSettings(activeImage)
                            } else if (activeErrorJob != null) {
                                onUseErrorSettings(activeErrorJob)
                            }
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag(GalleryErrorViewerTags.USE_SETTINGS_BUTTON),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, "Use settings", tint = Color.White)
                    }
                }
                if (activeCapabilities.canToggleFullscreen) {
                    HordeIconButton(
                        tooltip = if (fullscreenMode) "Exit full screen" else "Enter full screen",
                        onClick = if (fullscreenMode) onExitFullscreen else onEnterFullscreen,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag(GalleryErrorViewerTags.FULLSCREEN_TOGGLE_BUTTON),
                    ) {
                        Icon(
                            if (fullscreenMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                            if (fullscreenMode) "Exit full screen" else "Full screen",
                            tint = Color.White,
                        )
                    }
                }
                if (activeCapabilities.canOpenMoreMenu) {
                    Box {
                        HordeIconButton(
                            tooltip = "More actions",
                            onClick = { showMoreMenu = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag(GalleryErrorViewerTags.MORE_BUTTON),
                        ) {
                            Icon(Icons.Outlined.MoreHoriz, "More", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.testTag(GalleryErrorViewerTags.MORE_MENU),
                        ) {
                            if (activeCapabilities.canViewRequestInfo) {
                                DropdownMenuItem(
                                    text = { Text("Request info") },
                                    onClick = {
                                        showMoreMenu = false
                                        metadataSubMode = "request"
                                    },
                                    modifier = Modifier.testTag(GalleryErrorViewerTags.OPTION_REQUEST_INFO),
                                )
                            }
                            if (activeCapabilities.supportsNsfwOverride && activeImage != null) {
                                val isEffectiveNsfw = activeImage.effectiveIsNsfw
                                DropdownMenuItem(
                                    text = { Text(if (isEffectiveNsfw) "Mark as SFW (override NSFW)" else "Mark as NSFW") },
                                    leadingIcon = {
                                        Icon(
                                            if (isEffectiveNsfw) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                            null,
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val newOverride = !isEffectiveNsfw
                                        onSetNsfwOverride(activeImage, newOverride)
                                    },
                                    modifier = Modifier.testTag(GalleryErrorViewerTags.OPTION_NSFW_OVERRIDE),
                                )
                            }
                            if (activeCapabilities.canViewServerResponse) {
                                DropdownMenuItem(
                                    text = { Text("Server response") },
                                    onClick = {
                                        showMoreMenu = false
                                        metadataSubMode = "response"
                                    },
                                    modifier = Modifier.testTag(GalleryErrorViewerTags.OPTION_SERVER_RESPONSE),
                                )
                            }
                            if (activeCapabilities.canShareParameters) {
                                DropdownMenuItem(
                                    text = { Text("Share generation parameters") },
                                    leadingIcon = { Icon(Icons.Outlined.Link, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        triggerShareParameters()
                                    },
                                    modifier = Modifier.testTag(GalleryErrorViewerTags.OPTION_SHARE_PARAMETERS),
                                )
                            }
                            if (activeCapabilities.canCopyRequestJson) {
                                DropdownMenuItem(
                                    text = { Text("Copy request JSON") },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onCopyText("request JSON", activeRequestPayload)
                                    },
                                    modifier = Modifier.testTag(GalleryErrorViewerTags.OPTION_COPY_REQUEST_JSON),
                                )
                            }
                            if (activeCapabilities.canCopyCurl) {
                                DropdownMenuItem(
                                    text = { Text("Copy as curl") },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onCopyCurl(activeRequestPayload)
                                    },
                                    modifier = Modifier.testTag(GalleryErrorViewerTags.OPTION_COPY_CURL),
                                )
                            }
                            if (activeCapabilities.canOpenInExternalApp && activeImage != null) {
                                DropdownMenuItem(
                                    text = { Text("Open in...") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenIn(activeImage)
                                    },
                                )
                            }
                            if (activeCapabilities.canSetWallpaper && activeImage != null) {
                                DropdownMenuItem(
                                    text = { Text("Set as wallpaper") },
                                    leadingIcon = { Icon(Icons.Outlined.Wallpaper, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                            wallpaperTargetImage = activeImage
                                        } else {
                                            onSetWallpaper(activeImage, WallpaperManager.FLAG_SYSTEM)
                                        }
                                    },
                                )
                            }
                            if (activeCapabilities.canInspectEmbeddedMetadata && activeImage != null) {
                                DropdownMenuItem(
                                    text = { Text("Inspect embedded metadata") },
                                    leadingIcon = { Icon(Icons.Outlined.ImageSearch, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onInspectMetadata(activeImage)
                                    },
                                )
                            }
                            if (activeCapabilities.canMoveToExternalStorage && activeImage != null) {
                                DropdownMenuItem(
                                    text = { Text("Move to external storage") },
                                    leadingIcon = { Icon(Icons.Outlined.FolderOpen, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onMoveToExternal(activeImage)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun BottomMetadataSection(modifier: Modifier = Modifier) {
        if (activeCapabilities.entryKind == GalleryViewerEntryKind.NONE) return
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ViewerMetadataHeader(
                activeImage = activeImage,
                activeErrorJob = activeErrorJob,
            )
            ViewerBottomActionBar(
                capabilities = activeCapabilities,
                requestId = activeRequestId,
                requestPayload = activeRequestPayload,
                showShareMenu = showShareMenu,
                onShowShareMenuChange = { showShareMenu = it },
                onSameRequest = onSameRequest,
                onShowDetails = { metadataSubMode = "details" },
                onInspectMetadata = { activeImage?.let(onInspectMetadata) },
                onCopyImage = { activeImage?.let(onCopyImage) },
                onShareImage = { activeImage?.let(onShare) },
                onOpenIn = { activeImage?.let(onOpenIn) },
                onShareParameters = ::triggerShareParameters,
                onCopyRequestJson = { onCopyText("request JSON", activeRequestPayload) },
                onCopyCurl = { onCopyCurl(activeRequestPayload) },
                onMoveToExternal = { activeImage?.let(onMoveToExternal) },
                onDelete = {
                    if (activeImage != null) {
                        if (deleteImagePreference.skipsConfirmation) {
                            onDelete(activeImage, deleteImagePreference.defaultDeleteFile)
                        } else {
                            deleteFileChecked = deleteImagePreference.defaultDeleteFile
                            deleteNeverAskAgainChecked = false
                            deleteConfirmTarget = activeImage
                        }
                    } else if (activeErrorJob != null) {
                        if (!confirmDeleteError) {
                            onDeleteError(activeErrorJob)
                        } else {
                            deleteErrorNeverAskAgainChecked = false
                            deleteErrorConfirmTarget = activeErrorJob
                        }
                    }
                },
            )
        }
    }

    Dialog(
        onDismissRequest = if (effectiveFullscreen) onExitFullscreen else onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow, view, effectiveFullscreen) {
            if (dialogWindow != null) {
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = dialogWindow.attributes
                    if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        dialogWindow.attributes = lp
                    }
                }
                val controller = WindowInsetsControllerCompat(dialogWindow, view)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (effectiveFullscreen) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
                onDispose {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            } else {
                onDispose {}
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (effectiveFullscreen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .testTag("gallery_viewer_fullscreen_container"),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        key = { page -> visibleItems.getOrNull(page)?.stableId ?: page },
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when (val item = visibleItems.getOrNull(page) ?: return@HorizontalPager) {
                            is GalleryViewerItem.ImageResult -> {
                                val img = item.image
                                val isBlurred = img.effectiveIsNsfw &&
                                    viewerNsfwMode == GalleryNsfwDisplayMode.BLUR &&
                                    img.id !in effectiveRevealedNsfwIds
                                val blurModifier = if (isBlurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Modifier.blur(28.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                                } else {
                                    Modifier
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable {
                                            if (isBlurred) {
                                                revealNsfwImage(img)
                                            } else {
                                                onToggleHudVisibility()
                                            }
                                        }
                                        .then(
                                            if (page == clampedPage) {
                                                Modifier.testTag("gallery_viewer_fullscreen_image_preview")
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GalleryManagedAsyncImage(
                                        model = Uri.parse(img.fileUri),
                                        contentDescription = if (isBlurred) "Blurred NSFW image" else img.prompt,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                        imageModifier = blurModifier,
                                        isMissing = img.id in unreadableImageIds,
                                        missingLabel = "File missing",
                                        missingDetail = "This image could not be read from storage.",
                                        compact = false,
                                        missingTestTag = GalleryMissingImageTags.viewerPlaceholder(img.id),
                                    )
                                    if (isBlurred) {
                                        NsfwBlurOverlay(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag(GalleryNsfwTags.viewerOverlay(img.id)),
                                        )
                                    }
                                }
                            }
                            is GalleryViewerItem.ErrorResult -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(onClick = onToggleHudVisibility)
                                        .testTag(GalleryErrorViewerTags.ERROR_PREVIEW_BOX),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ErrorResultPreviewContent(
                                        job = item.job,
                                        onRerollToggledNsfwSameSeed = { job -> onRerollToggledNsfw(job, true) },
                                        onRerollToggledNsfwNewSeed = { job -> onRerollToggledNsfw(job, false) },
                                        onSendToStudioToggledNsfw = onUseErrorSettingsToggledNsfw,
                                        onRerunClipSkip2 = onRerunClipSkip2,
                                    )
                                }
                            }
                        }
                    }

                    if (fullscreenHudVisible) {
                        TopActionBar(
                            fullscreenMode = true,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)))
                                .statusBarsPadding()
                                .displayCutoutPadding()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                        )

                        if (visibleItems.size > 1) {
                            HordeIconButton(
                                tooltip = "Previous image",
                                onClick = {
                                    scope.launch {
                                        val prev = if (clampedPage <= 0) visibleItems.lastIndex else clampedPage - 1
                                        pagerState.animateScrollToPage(prev)
                                    }
                                },
                                wrapperModifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                            ) {
                                Icon(Icons.Outlined.ChevronLeft, "Previous", tint = Color.White)
                            }
                            HordeIconButton(
                                tooltip = "Next image",
                                onClick = {
                                    scope.launch {
                                        val next = (clampedPage + 1) % visibleItems.size
                                        pagerState.animateScrollToPage(next)
                                    }
                                },
                                wrapperModifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 8.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                            ) {
                                Icon(Icons.Outlined.ChevronRight, "Next", tint = Color.White)
                            }
                        }

                        BottomMetadataSection(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                                .navigationBarsPadding()
                                .displayCutoutPadding()
                                .padding(12.dp),
                        )
                    }
                }
            } else {
                val maxModalHeight = (config.screenHeightDp * 0.88f).dp
                val maxPagerHeight = (config.screenHeightDp * 0.56f).coerceAtLeast(180f).dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .systemBarsPadding()
                        .clickable(onClick = onDismiss)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = HordeColors.CardSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 620.dp)
                            .heightIn(max = maxModalHeight)
                            .wrapContentHeight()
                            .border(1.dp, HordeColors.BorderStrong, RoundedCornerShape(20.dp))
                            .clickable(enabled = false) {}
                            .testTag("gallery_viewer_modal_surface"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TopActionBar(fullscreenMode = false)

                            if (visibleItems.isEmpty()) {
                                if (allItemsMissing) {
                                    MissingImagePlaceholder(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 200.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp))
                                            .testTag(GalleryMissingImageTags.VIEWER_EMPTY_PLACEHOLDER),
                                        label = "Image files unavailable",
                                        detail = "These files could not be opened on this device. Metadata is kept intact.",
                                        compact = false,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 180.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(HordeColors.SubCardSurface)
                                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(12.dp))
                                            .padding(16.dp)
                                            .testTag(GalleryNsfwTags.VIEWER_HIDDEN_PLACEHOLDER),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.VisibilityOff,
                                                contentDescription = null,
                                                tint = HordeColors.RoseText,
                                                modifier = Modifier.size(26.dp),
                                            )
                                            Text(
                                                text = "NSFW images are hidden",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HordeColors.TextPrimary,
                                            )
                                            HordeOutlinedButton(
                                                tooltip = "Switch viewer NSFW mode to Blur NSFW",
                                                modifier = Modifier.testTag(GalleryNsfwTags.VIEWER_HIDDEN_BLUR_BUTTON),
                                                onClick = { viewerNsfwMode = GalleryNsfwDisplayMode.BLUR },
                                            ) {
                                                Text("Blur NSFW instead")
                                            }
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .heightIn(min = 160.dp, max = maxPagerHeight)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (activeErrorJob != null) HordeColors.SubCardSurface else Color.Black),
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        key = { page -> visibleItems.getOrNull(page)?.stableId ?: page },
                                        modifier = Modifier.fillMaxSize(),
                                    ) { page ->
                                        when (val item = visibleItems.getOrNull(page) ?: return@HorizontalPager) {
                                            is GalleryViewerItem.ImageResult -> {
                                                val img = item.image
                                                val isBlurred = img.effectiveIsNsfw &&
                                                    viewerNsfwMode == GalleryNsfwDisplayMode.BLUR &&
                                                    img.id !in effectiveRevealedNsfwIds
                                                val blurModifier = if (isBlurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                    Modifier.blur(28.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                                                } else {
                                                    Modifier
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clickable {
                                                            if (isBlurred) {
                                                                revealNsfwImage(img)
                                                            } else {
                                                                onEnterFullscreen()
                                                            }
                                                        }
                                                        .then(
                                                            if (page == clampedPage) {
                                                                Modifier.testTag("gallery_viewer_modal_image_preview")
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    GalleryManagedAsyncImage(
                                                        model = Uri.parse(img.fileUri),
                                                        contentDescription = if (isBlurred) "Blurred NSFW image" else img.prompt,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize(),
                                                        imageModifier = blurModifier,
                                                        isMissing = img.id in unreadableImageIds,
                                                        missingLabel = "File missing",
                                                        missingDetail = "This image could not be read from storage.",
                                                        compact = false,
                                                        missingTestTag = GalleryMissingImageTags.viewerPlaceholder(img.id),
                                                    )
                                                    if (isBlurred) {
                                                        NsfwBlurOverlay(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .testTag(GalleryNsfwTags.viewerOverlay(img.id)),
                                                        )
                                                    }
                                                }
                                            }
                                            is GalleryViewerItem.ErrorResult -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clickable(onClick = onEnterFullscreen)
                                                        .border(
                                                            1.dp,
                                                            HordeColors.RoseZone.copy(alpha = 0.45f),
                                                            RoundedCornerShape(12.dp),
                                                        )
                                                        .testTag(GalleryErrorViewerTags.ERROR_PREVIEW_BOX),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    ErrorResultPreviewContent(
                                                        job = item.job,
                                                        onRerollToggledNsfwSameSeed = { job -> onRerollToggledNsfw(job, true) },
                                                        onRerollToggledNsfwNewSeed = { job -> onRerollToggledNsfw(job, false) },
                                                        onSendToStudioToggledNsfw = onUseErrorSettingsToggledNsfw,
                                                        onRerunClipSkip2 = onRerunClipSkip2,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (visibleItems.size > 1) {
                                        HordeIconButton(
                                            tooltip = "Previous image",
                                            onClick = {
                                                scope.launch {
                                                    val prev = if (clampedPage <= 0) visibleItems.lastIndex else clampedPage - 1
                                                    pagerState.animateScrollToPage(prev)
                                                }
                                            },
                                            wrapperModifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .padding(start = 6.dp),
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                        ) {
                                            Icon(Icons.Outlined.ChevronLeft, "Previous", tint = Color.White)
                                        }
                                        HordeIconButton(
                                            tooltip = "Next image",
                                            onClick = {
                                                scope.launch {
                                                    val next = (clampedPage + 1) % visibleItems.size
                                                    pagerState.animateScrollToPage(next)
                                                }
                                            },
                                            wrapperModifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .padding(end = 6.dp),
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                        ) {
                                            Icon(Icons.Outlined.ChevronRight, "Next", tint = Color.White)
                                        }
                                    }
                                }
                            }

                            BottomMetadataSection()
                        }
                    }
                }
            }

            HordeToastBanner(
                message = toastMessage,
                onClear = onClearToast,
                borderColor = HordeColors.TealSoft,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
                    .testTag(GalleryShareMenuTags.VIEWER_FEEDBACK_BANNER),
            )
        }
    }

    metadataSubMode?.let { mode ->
        val jsonContent = when {
            activeImage != null -> when (mode) {
                "request" -> activeImage.requestJson
                "response" -> activeImage.statusMetadataJson
                else -> buildString {
                    appendLine("Request ID: ${activeImage.requestId}")
                    appendLine("Generation ID: ${activeImage.generationId}")
                    appendLine("Model: ${activeImage.model}")
                    appendLine("Seed: ${activeImage.seed}")
                    appendLine("Size: ${activeImage.width}x${activeImage.height}")
                    appendLine("Steps: ${activeImage.steps} · CFG: ${activeImage.cfg} · Clip Skip: ${activeImage.clipSkip}")
                    appendLine("Sampler: ${activeImage.sampler} · Scheduler: ${activeImage.scheduler}")
                    appendLine("Generated: ${GalleryTimestampFormatter.formatFull(activeImage.createdAtMillis)}")
                    appendLine("Saved: ${activeImage.destinationLabel}")
                    appendLine()
                    appendLine("Prompt:")
                    appendLine(activeImage.prompt)
                    if (activeImage.negativePrompt.isNotBlank()) {
                        appendLine()
                        appendLine("Negative:")
                        appendLine(activeImage.negativePrompt)
                    }
                }
            }
            activeErrorJob != null -> when (mode) {
                "request" -> if (LiveGenerationParser.isEmptyPayloadJson(activeErrorJob.submittedPayloadJson)) {
                    "Request parameters unavailable\n\nThis request expired on the server before its full parameters could be fetched locally."
                } else {
                    activeErrorJob.submittedPayloadJson
                }
                "response" -> buildErrorServerResponseJson(activeErrorJob)
                else -> buildErrorDetailsText(activeErrorJob)
            }
            else -> ""
        }
        val hasRequestPayloadForErrorJob = activeErrorJob == null ||
            !LiveGenerationParser.isEmptyPayloadJson(activeErrorJob.submittedPayloadJson)
        val filePrefix = activeImage?.generationId?.take(8)
            ?: activeErrorJob?.requestId?.ifBlank { activeErrorJob.id }?.take(8)
            ?: "result"
        AlertDialog(
            onDismissRequest = { metadataSubMode = null },
            containerColor = HordeColors.CardSurface,
            title = {
                Text(
                    text = when (mode) {
                        "request" -> "Request Info"
                        "response" -> "Server Response"
                        else -> "Details"
                    },
                    color = HordeColors.TextPrimary,
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .background(HordeColors.SubCardSurface, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = jsonContent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextSecondary,
                        modifier = Modifier.testTag("gallery_viewer_metadata_text"),
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HordeOutlinedButton(tooltip = "Copy details", onClick = { onCopyText(mode, jsonContent) }) { Text("Copy") }
                    if (mode == "request" && hasRequestPayloadForErrorJob) {
                        HordeOutlinedButton(tooltip = "Copy as curl command", onClick = { onCopyCurl(jsonContent) }) { Text("curl") }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HordeOutlinedButton(
                        tooltip = "Save to file",
                        onClick = {
                            jsonToSave = jsonContent
                            saveJsonLauncher.launch("hordeslop_${filePrefix}_$mode.json")
                        },
                    ) {
                        Text("Save")
                    }
                    HordeTextButton(tooltip = "Close", onClick = { metadataSubMode = null }) { Text("Close") }
                }
            },
        )
    }

    deleteConfirmTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete image?",
            confirmTooltip = "Delete image",
            confirmButtonTestTag = GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON,
            showNeverAskAgain = true,
            neverAskAgainChecked = deleteNeverAskAgainChecked,
            onNeverAskAgainCheckedChange = { deleteNeverAskAgainChecked = it },
            neverAskAgainTestTag = GalleryErrorViewerTags.DELETE_NEVER_ASK_CHECKBOX,
            onConfirm = {
                val persistNeverAsk = deleteNeverAskAgainChecked
                val deleteFile = deleteFileChecked
                deleteConfirmTarget = null
                deleteNeverAskAgainChecked = false
                if (persistNeverAsk) {
                    onSetDeleteImagePreference(
                        GalleryDeleteImagePreference.fromChoice(alsoDeleteFile = deleteFile),
                    )
                }
                onDelete(target, deleteFile)
            },
            onDismiss = {
                deleteConfirmTarget = null
                deleteNeverAskAgainChecked = false
            },
        ) {
            HordeCheckboxRow(
                label = "Also delete file from ${target.destinationLabel}",
                checked = deleteFileChecked,
                onCheckedChange = { deleteFileChecked = it },
                testTag = GalleryErrorViewerTags.DELETE_ALSO_FILE_CHECKBOX,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    deleteErrorConfirmTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete failed result?",
            message = "Remove this failed generation from the gallery.",
            confirmTooltip = "Delete failed result",
            confirmButtonTestTag = GalleryErrorViewerTags.DELETE_CONFIRM_BUTTON,
            showNeverAskAgain = true,
            neverAskAgainChecked = deleteErrorNeverAskAgainChecked,
            onNeverAskAgainCheckedChange = { deleteErrorNeverAskAgainChecked = it },
            neverAskAgainTestTag = GalleryErrorViewerTags.DELETE_ERROR_NEVER_ASK_CHECKBOX,
            onConfirm = {
                val persistNeverAsk = deleteErrorNeverAskAgainChecked
                deleteErrorConfirmTarget = null
                deleteErrorNeverAskAgainChecked = false
                if (persistNeverAsk) {
                    onSetConfirmDeleteError(false)
                }
                onDeleteError(target)
            },
            onDismiss = {
                deleteErrorConfirmTarget = null
                deleteErrorNeverAskAgainChecked = false
            },
        )
    }

    wallpaperTargetImage?.let { target ->
        AlertDialog(
            onDismissRequest = { wallpaperTargetImage = null },
            containerColor = HordeColors.CardSurface,
            title = { Text("Set as wallpaper", color = HordeColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HordeOutlinedButton(
                        tooltip = "Set as home screen wallpaper",
                        onClick = {
                            wallpaperTargetImage = null
                            onSetWallpaper(target, WallpaperManager.FLAG_SYSTEM)
                        },
                        wrapperModifier = Modifier.fillMaxWidth(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Home screen")
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        HordeOutlinedButton(
                            tooltip = "Set as lock screen wallpaper",
                            onClick = {
                                wallpaperTargetImage = null
                                onSetWallpaper(target, WallpaperManager.FLAG_LOCK)
                            },
                            wrapperModifier = Modifier.fillMaxWidth(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Lock screen")
                        }
                        HordeButton(
                            tooltip = "Set as both home and lock screen wallpaper",
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                            onClick = {
                                wallpaperTargetImage = null
                                onSetWallpaper(target, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                            },
                            wrapperModifier = Modifier.fillMaxWidth(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Home & lock screens", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { HordeTextButton(tooltip = "Cancel", onClick = { wallpaperTargetImage = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun OverlayPill(
    label: String,
    tooltip: String = label,
    isDanger: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    HordeTooltipBox(tooltip = tooltip) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isDanger) HordeColors.RoseZone.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.16f))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(label, fontSize = 11.sp, color = if (isDanger) HordeColors.RoseText else Color.White)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewerMetadataHeader(
    activeImage: SavedImage?,
    activeErrorJob: HordeJob?,
) {
    val leftLabel = GalleryViewerHeaderFormatter.formatIdAndSeedLabel(activeImage, activeErrorJob)
    val modelLabel = GalleryViewerHeaderFormatter.formatModelLabel(activeImage, activeErrorJob)
    val styleLabel = GalleryViewerHeaderFormatter.formatStyleLabel(activeImage, activeErrorJob)
    val rightAnnotated = buildAnnotatedString {
        if (modelLabel.isNotEmpty()) {
            withStyle(SpanStyle(color = HordeColors.TealSoft)) {
                append(modelLabel)
            }
        }
        if (modelLabel.isNotEmpty() && styleLabel != null) {
            withStyle(SpanStyle(color = HordeColors.TextMuted)) {
                append(" · ")
            }
        }
        if (styleLabel != null) {
            withStyle(SpanStyle(color = HordeColors.AmberText)) {
                append(styleLabel)
            }
        }
    }
    val timestampLabel = when {
        activeImage != null -> "Generated: ${GalleryTimestampFormatter.formatShort(activeImage.createdAtMillis)}"
        activeErrorJob != null -> "Queued: ${GalleryTimestampFormatter.formatShort(activeErrorJob.createdAtMillis)}"
        else -> ""
    }
    val promptText = when {
        activeImage != null -> activeImage.prompt
        activeErrorJob != null -> {
            val keyId = activeErrorJob.requestId.ifBlank { activeErrorJob.id }
            if (LiveGenerationParser.isFallbackPrompt(activeErrorJob.prompt, keyId)) {
                "(No prompt)"
            } else {
                activeErrorJob.prompt
            }
        }
        else -> ""
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = leftLabel,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = HordeColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(end = 12.dp)
                .testTag(GalleryErrorViewerTags.HEADER_ID_SEED),
        )
        Text(
            text = rightAnnotated,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(GalleryErrorViewerTags.HEADER_MODEL_STYLE),
        )
    }
    Text(
        text = timestampLabel,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        color = HordeColors.TextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = promptText,
        fontSize = 12.sp,
        color = HordeColors.TextPrimary,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("gallery_viewer_prompt_text"),
    )
}

@Composable
private fun ViewerBottomActionBar(
    capabilities: GalleryViewerCapabilities,
    requestId: String,
    requestPayload: String,
    showShareMenu: Boolean,
    onShowShareMenuChange: (Boolean) -> Unit,
    onSameRequest: (String) -> Unit,
    onShowDetails: () -> Unit,
    onInspectMetadata: () -> Unit,
    onCopyImage: () -> Unit,
    onShareImage: () -> Unit,
    onOpenIn: () -> Unit,
    onShareParameters: () -> Unit,
    onCopyRequestJson: () -> Unit,
    onCopyCurl: () -> Unit,
    onMoveToExternal: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (capabilities.canFilterSameRequest) {
            OverlayPill("Same request") { onSameRequest(requestId) }
        }
        if (capabilities.canViewDetails) {
            OverlayPill(
                label = "Details",
                modifier = Modifier.testTag(GalleryErrorViewerTags.DETAILS_PILL),
            ) {
                onShowDetails()
            }
        }
        if (capabilities.canInspectEmbeddedMetadata) {
            OverlayPill("Metadata") { onInspectMetadata() }
        }
        if (capabilities.canCopyImage) {
            OverlayPill("Copy") { onCopyImage() }
        }
        if (capabilities.canOpenShareMenu) {
            Box {
                OverlayPill(
                    label = "Share",
                    modifier = Modifier
                        .testTag(GalleryShareMenuTags.SHARE_BUTTON)
                        .semantics { contentDescription = "Share options" },
                ) {
                    onShowShareMenuChange(true)
                }
                DropdownMenu(
                    expanded = showShareMenu,
                    onDismissRequest = { onShowShareMenuChange(false) },
                    modifier = Modifier.testTag(GalleryShareMenuTags.MENU),
                ) {
                    if (capabilities.canShareImage) {
                        DropdownMenuItem(
                            text = { Text("Share image") },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                onShowShareMenuChange(false)
                                onShareImage()
                            },
                            modifier = Modifier.testTag(GalleryShareMenuTags.OPTION_SHARE_IMAGE),
                        )
                    }
                    if (capabilities.canCopyImage) {
                        DropdownMenuItem(
                            text = { Text("Copy image to clipboard") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                onShowShareMenuChange(false)
                                onCopyImage()
                            },
                            modifier = Modifier.testTag(GalleryShareMenuTags.OPTION_COPY_IMAGE),
                        )
                    }
                    if (capabilities.canOpenInExternalApp) {
                        DropdownMenuItem(
                            text = { Text("Open in another app") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                onShowShareMenuChange(false)
                                onOpenIn()
                            },
                            modifier = Modifier.testTag(GalleryShareMenuTags.OPTION_OPEN_IN_APP),
                        )
                    }
                    if (capabilities.canShareParameters) {
                        DropdownMenuItem(
                            text = { Text("Share generation parameters") },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            onClick = {
                                onShowShareMenuChange(false)
                                onShareParameters()
                            },
                            modifier = Modifier.testTag(GalleryShareMenuTags.OPTION_SHARE_PARAMETERS),
                        )
                    }
                    if (!capabilities.canShareImage && capabilities.canCopyRequestJson && requestPayload.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("Copy request JSON") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                onShowShareMenuChange(false)
                                onCopyRequestJson()
                            },
                            modifier = Modifier.testTag(GalleryShareMenuTags.OPTION_COPY_REQUEST_JSON),
                        )
                    }
                    if (!capabilities.canShareImage && capabilities.canCopyCurl && requestPayload.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("Copy as curl") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                onShowShareMenuChange(false)
                                onCopyCurl()
                            },
                            modifier = Modifier.testTag(GalleryShareMenuTags.OPTION_COPY_CURL),
                        )
                    }
                }
            }
        }
        if (capabilities.canMoveToExternalStorage) {
            OverlayPill("Save to external") { onMoveToExternal() }
        }
        if (capabilities.canDelete) {
            OverlayPill(
                label = "Delete",
                isDanger = true,
                modifier = Modifier.testTag(GalleryErrorViewerTags.DELETE_PILL),
            ) {
                onDelete()
            }
        }
    }
}

@Composable
private fun FilterCheckboxMenuItem(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = null,
                )
                Text(
                    text = label,
                    fontSize = 13.sp,
                    color = HordeColors.TextPrimary,
                )
            }
        },
        onClick = onToggle,
    )
}

@Composable
private fun NsfwModeToggleChip(
    mode: GalleryNsfwDisplayMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDarkOverlay: Boolean = false,
) {
    val icon = when (mode) {
        GalleryNsfwDisplayMode.BLUR -> Icons.Outlined.BlurOn
        GalleryNsfwDisplayMode.HIDE -> Icons.Outlined.VisibilityOff
        GalleryNsfwDisplayMode.SHOW_ALL -> Icons.Outlined.Visibility
    }
    val tint = if (onDarkOverlay) Color.White.copy(alpha = 0.72f) else HordeColors.TextMuted
    val borderColor = if (onDarkOverlay) Color.White.copy(alpha = 0.18f) else HordeColors.BorderSubtle
    val bgColor = if (onDarkOverlay) Color.Black.copy(alpha = 0.55f) else HordeColors.CardSurface

    HordeTooltipBox(
        tooltip = "NSFW: ${mode.label} (tap to switch to ${mode.next().label})",
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(6.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .semantics { contentDescription = "NSFW filter: ${mode.label}" }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = mode.label,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = tint,
                maxLines = 1,
            )
        }
    }
}

internal object GalleryMissingImageTags {
    const val PLACEHOLDER = "gallery_missing_image_placeholder"
    const val VIEWER_EMPTY_PLACEHOLDER = "gallery_viewer_missing_all_placeholder"
    const val INSPECTOR_PLACEHOLDER = "gallery_metadata_missing_image_placeholder"

    fun gridPlaceholder(imageId: String): String = "gallery_grid_missing_$imageId"
    fun viewerPlaceholder(imageId: String): String = "gallery_viewer_missing_$imageId"
}

@Composable
internal fun MissingImagePlaceholder(
    modifier: Modifier = Modifier,
    label: String = "File missing",
    detail: String? = null,
    compact: Boolean = false,
) {
    val accessibleText = if (detail.isNullOrBlank()) {
        "$label. Image file is missing or unreadable."
    } else {
        "$label. $detail"
    }
    Box(
        modifier = modifier
            .background(HordeColors.SubCardSurface)
            .semantics { contentDescription = accessibleText }
            .padding(if (compact) 8.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.BrokenImage,
                contentDescription = null,
                tint = HordeColors.TextMuted,
                modifier = Modifier.size(if (compact) 24.dp else 32.dp),
            )
            Text(
                text = label,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact && !detail.isNullOrBlank()) {
                Text(
                    text = detail,
                    fontSize = 12.sp,
                    color = HordeColors.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun GalleryManagedAsyncImage(
    model: Uri,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    isMissing: Boolean = false,
    missingLabel: String = "File missing",
    missingDetail: String? = null,
    compact: Boolean = false,
    missingTestTag: String = GalleryMissingImageTags.PLACEHOLDER,
) {
    var loadFailed by remember(model) { mutableStateOf(false) }
    if (isMissing || loadFailed) {
        MissingImagePlaceholder(
            modifier = modifier.testTag(missingTestTag),
            label = missingLabel,
            detail = missingDetail,
            compact = compact,
        )
    } else {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = contentScale,
            onSuccess = { loadFailed = false },
            onError = { loadFailed = true },
            modifier = modifier.then(imageModifier),
        )
    }
}

@Composable
private fun NsfwBlurOverlay(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Color.Black.copy(alpha = 0.48f)
                } else {
                    Color(0xF20F172A)
                },
            )
            .semantics {
                contentDescription = "NSFW image hidden. Tap to reveal."
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.7f))
                .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = null,
                tint = HordeColors.AmberText,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "NSFW",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = HordeColors.AmberText,
            )
            Text(
                text = "Tap to reveal",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun GalleryGridCard(
    entry: GalleryGridEntry,
    settings: AppSettings,
    nsfwDisplayMode: GalleryNsfwDisplayMode,
    isNsfwRevealed: Boolean,
    isMissing: Boolean = false,
    onRevealNsfw: (SavedImage) -> Unit,
    onImageClick: (SavedImage) -> Unit,
    onToggleFavorite: (SavedImage) -> Unit,
    onJobClick: (HordeJob) -> Unit,
) {
    when (entry) {
        is GalleryGridEntry.Completed -> {
            val img = entry.image
            val isBlurred = img.effectiveIsNsfw &&
                nsfwDisplayMode == GalleryNsfwDisplayMode.BLUR &&
                !isNsfwRevealed
            val blurModifier = if (isBlurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(24.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(HordeColors.CardSurface)
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .clickable {
                        if (isBlurred) {
                            onRevealNsfw(img)
                        } else {
                            onImageClick(img)
                        }
                    }
                    .testTag("gallery_grid_card_${img.id}"),
            ) {
                GalleryManagedAsyncImage(
                    model = Uri.parse(img.fileUri),
                    contentDescription = if (isBlurred) "Blurred NSFW image" else img.model,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    imageModifier = blurModifier,
                    isMissing = isMissing,
                    missingLabel = "File missing",
                    compact = true,
                    missingTestTag = GalleryMissingImageTags.gridPlaceholder(img.id),
                )
                if (isBlurred && !isMissing) {
                    NsfwBlurOverlay(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(GalleryNsfwTags.gridOverlay(img.id)),
                    )
                }
                if (img.partialFromCancel) {
                    Text(
                        text = "Stopped early",
                        fontSize = 10.sp,
                        color = HordeColors.AmberText,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (!isBlurred && settings.showGalleryPromptOverlay && img.prompt.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
                                ),
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = img.prompt.trim(),
                                color = Color.White,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (img.createdAtMillis > 0L) {
                                Text(
                                    text = GalleryTimestampFormatter.formatShort(img.createdAtMillis),
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (!isBlurred) {
                    HordeIconButton(
                        tooltip = if (img.isFavorite) "Remove favorite" else "Favorite",
                        onClick = { onToggleFavorite(img) },
                        wrapperModifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f)),
                    ) {
                        Icon(
                            if (img.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (img.isFavorite) HordeColors.RoseZone else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        is GalleryGridEntry.JobItem -> {
            GalleryJobGridCard(
                job = entry.job,
                onClick = { onJobClick(entry.job) },
            )
        }
    }
}

@Composable
private fun GalleryJobGridCard(
    job: HordeJob,
    onClick: () -> Unit,
) {
    val lifecycle = GenerationLifecycleClassifier.classifyUi(job)
    val accentColor = when (lifecycle.status) {
        JobStatus.FAILED, JobStatus.EXPIRED -> HordeColors.RoseZone
        JobStatus.WAITING_IMPOSSIBLE, JobStatus.UNOBSERVABLE -> HordeColors.AmberZone
        JobStatus.PAUSED -> if (lifecycle.isLocal) HordeColors.AmberText else HordeColors.TextSecondary
        JobStatus.LOCAL_QUEUED -> HordeColors.AmberText
        else -> HordeColors.TealSoft
    }
    val statusBadge = lifecycle.badgeLabel
    val statusIcon = when (lifecycle.status) {
        JobStatus.FAILED, JobStatus.EXPIRED -> Icons.Outlined.ErrorOutline
        JobStatus.PAUSED -> Icons.Outlined.PauseCircleOutline
        JobStatus.WAITING_IMPOSSIBLE, JobStatus.LOCAL_QUEUED -> Icons.Outlined.Schedule
        JobStatus.UNOBSERVABLE -> Icons.Outlined.Refresh
        else -> Icons.Outlined.CloudQueue
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(HordeColors.CardSurface)
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("gallery_job_card_${job.id}"),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Icon(statusIcon, contentDescription = null, tint = accentColor, modifier = Modifier.size(12.dp))
                    Text(
                        text = statusBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "${job.finished}/${job.total}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val displayPrompt = if (LiveGenerationParser.isFallbackPrompt(job.prompt, job.requestId.ifBlank { job.id })) {
                    "(No prompt)"
                } else {
                    job.prompt
                }
                Text(
                    text = displayPrompt,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = HordeColors.TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val showNotice = !job.errorMessage.isNullOrBlank() && (
                    lifecycle.isError ||
                        lifecycle.status == JobStatus.WAITING_IMPOSSIBLE ||
                        lifecycle.status == JobStatus.UNOBSERVABLE
                    )
                if (showNotice) {
                    Text(
                        text = job.errorMessage.orEmpty(),
                        fontSize = 10.sp,
                        color = if (lifecycle.isError) HordeColors.RoseText else HordeColors.AmberText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (lifecycle.isRunnable) {
                    val progress = if (job.total > 0) job.finished.toFloat() / job.total else 0f
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = accentColor,
                        trackColor = HordeColors.SubCardSurface,
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = job.models.firstOrNull().orEmpty(),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TealSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = GalleryTimestampFormatter.formatShort(job.createdAtMillis),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorResultPreviewContent(
    job: HordeJob,
    onRerollToggledNsfwSameSeed: ((HordeJob) -> Unit)? = null,
    onRerollToggledNsfwNewSeed: ((HordeJob) -> Unit)? = null,
    onSendToStudioToggledNsfw: ((HordeJob) -> Unit)? = null,
    onRerunClipSkip2: ((HordeJob) -> Unit)? = null,
) {
    val lifecycle = GenerationLifecycleClassifier.classifyUi(job)
    val isCensoredOrBlocked = CensorshipRecoveryPolicy.isCensoredOrBlocked(job)
    val visibleWarnings = GenerationLifecycleClassifier.visibleWarnings(job).filter { w ->
        w.message.isNotBlank() && w.message != job.errorMessage
    }
    val effectiveSeed = job.seed.trim().ifBlank {
        StyleContractEngine.extractSeedFromPayload(job.submittedPayloadJson)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = HordeColors.RoseZone,
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = lifecycle.dialogTitle,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = HordeColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        if (isCensoredOrBlocked) {
            Spacer(Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = HordeColors.RoseZone.copy(alpha = 0.12f),
                ),
                border = BorderStroke(1.dp, HordeColors.RoseZone.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_CARD),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = CensorshipRecoveryPolicy.explanationText(job),
                        fontSize = 12.sp,
                        color = HordeColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(GalleryErrorViewerTags.RECOVERY_EXPLANATION_TEXT),
                    )
                }
            }
        } else {
            val errorText = job.errorMessage
            if (!errorText.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = errorText,
                    fontSize = 12.sp,
                    color = HordeColors.RoseText,
                    textAlign = TextAlign.Center,
                )
            }
        }
        visibleWarnings.forEach { w ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = "[${w.code.ifBlank { "Warning" }}] ${w.message}",
                fontSize = 11.sp,
                color = HordeColors.AmberText,
                textAlign = TextAlign.Center,
            )
        }
        val paramsObj = remember(job.submittedPayloadJson) {
            HordeJson.parseObjectOrNull(job.submittedPayloadJson)?.get("params") as? JsonObject
        }
        val pWidth = (paramsObj?.get("width") as? JsonPrimitive)?.intOrNull
        val pHeight = (paramsObj?.get("height") as? JsonPrimitive)?.intOrNull
        val pSteps = (paramsObj?.get("steps") as? JsonPrimitive)?.intOrNull
        val pCfg = (paramsObj?.get("cfg_scale") as? JsonPrimitive)?.floatOrNull
        val pSampler = (paramsObj?.get("sampler_name") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val localParamsSummary = buildList {
            if (pWidth != null && pHeight != null && pWidth > 0 && pHeight > 0) add("${pWidth}x${pHeight}")
            if (pSteps != null && pSteps > 0) add("$pSteps steps")
            if (pCfg != null && pCfg > 0f) add("CFG $pCfg")
            if (pSampler != null) add(pSampler)
        }.joinToString(" · ")
        if (localParamsSummary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = localParamsSummary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextMuted,
                textAlign = TextAlign.Center,
            )
        }
        if (effectiveSeed.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Seed: $effectiveSeed",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextMuted,
                textAlign = TextAlign.Center,
            )
        }
        if (isCensoredOrBlocked) {
            val hasSeed = effectiveSeed.isNotBlank()
            val isClipSkip2Eligible = CensorshipRecoveryPolicy.isEligibleForClipSkip2(job)
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onRerollToggledNsfwSameSeed != null) {
                    HordeOutlinedButton(
                        tooltip = if (hasSeed) {
                            "Reroll with original seed and NSFW inverted"
                        } else {
                            "No seed available for same-seed rerun"
                        },
                        onClick = { onRerollToggledNsfwSameSeed(job) },
                        enabled = hasSeed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_SAME_SEED),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reroll with NSFW toggled (same seed)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (onRerollToggledNsfwNewSeed != null) {
                    HordeOutlinedButton(
                        tooltip = "Reroll with new randomized seed and NSFW inverted",
                        onClick = { onRerollToggledNsfwNewSeed(job) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(GalleryErrorViewerTags.REROLL_TOGGLED_NSFW_NEW_SEED),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reroll with NSFW toggled (new seed)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (onSendToStudioToggledNsfw != null) {
                    HordeOutlinedButton(
                        tooltip = "Send parameters to Studio with NSFW inverted",
                        onClick = { onSendToStudioToggledNsfw(job) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(GalleryErrorViewerTags.SEND_TO_STUDIO_TOGGLED_NSFW),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send to Studio with NSFW toggled", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (isClipSkip2Eligible && onRerunClipSkip2 != null) {
                    HordeOutlinedButton(
                        tooltip = if (hasSeed) {
                            "Rerun with Clip Skip 2 (preserving seed)"
                        } else {
                            "Rerun with Clip Skip 2"
                        },
                        onClick = { onRerunClipSkip2(job) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(GalleryErrorViewerTags.RERUN_CLIP_SKIP_2_BUTTON),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rerun with Clip Skip 2", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun buildErrorDetailsText(job: HordeJob): String {
    val lifecycle = GenerationLifecycleClassifier.classifyUi(job)
    val effectiveSeed = job.seed.trim().ifBlank {
        StyleContractEngine.extractSeedFromPayload(job.submittedPayloadJson)
    }
    return buildString {
        appendLine("Status: ${lifecycle.detailStatusText}")
        appendLine("Request ID: ${job.requestId.ifBlank { "Pending local dispatch" }}")
        appendLine("Models: ${job.models.joinToString(", ").ifBlank { "(Unavailable)" }}")
        appendLine("Progress: ${job.finished}/${job.total} finished (${job.processing} processing)")
        val paramsObj = HordeJson.parseObjectOrNull(job.submittedPayloadJson)?.get("params") as? JsonObject
        val pWidth = (paramsObj?.get("width") as? JsonPrimitive)?.intOrNull
        val pHeight = (paramsObj?.get("height") as? JsonPrimitive)?.intOrNull
        val pSteps = (paramsObj?.get("steps") as? JsonPrimitive)?.intOrNull
        val pCfg = (paramsObj?.get("cfg_scale") as? JsonPrimitive)?.floatOrNull
        val pClipSkip = (paramsObj?.get("clip_skip") as? JsonPrimitive)?.intOrNull
        val pSampler = (paramsObj?.get("sampler_name") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val pScheduler = (paramsObj?.get("scheduler") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        if (pWidth != null && pHeight != null && pWidth > 0 && pHeight > 0) {
            appendLine("Size: ${pWidth}x${pHeight}")
        }
        if (pSteps != null || pCfg != null || pClipSkip != null) {
            appendLine("Steps: ${pSteps ?: "-"} · CFG: ${pCfg ?: "-"} · Clip Skip: ${pClipSkip ?: "-"}")
        }
        if (pSampler != null || pScheduler != null) {
            appendLine("Sampler: ${pSampler ?: "-"} · Scheduler: ${pScheduler ?: "-"}")
        }
        if (effectiveSeed.isNotBlank()) {
            appendLine("Seed: $effectiveSeed")
        }
        appendLine("Queued at: ${GalleryTimestampFormatter.formatFull(job.createdAtMillis)}")
        if (job.status == JobStatus.EXPIRED && job.waitTimeSeconds > 0) {
            appendLine("Last wait estimate: ~${job.waitTimeSeconds}s")
        }
        if (!job.errorMessage.isNullOrBlank()) {
            appendLine()
            appendLine(if (lifecycle.isError) "Error:" else "Notice:")
            appendLine(job.errorMessage)
        }
        val extraWarnings = GenerationLifecycleClassifier.visibleWarnings(job).filter { w ->
            w.message.isNotBlank() && w.message != job.errorMessage
        }
        if (extraWarnings.isNotEmpty()) {
            appendLine()
            appendLine("Warnings:")
            extraWarnings.forEach { w ->
                appendLine("- [${w.code.ifBlank { "Warning" }}] ${w.message}")
            }
        }
        appendLine()
        appendLine("Prompt:")
        val promptKeyId = job.requestId.ifBlank { job.id }
        if (LiveGenerationParser.isFallbackPrompt(job.prompt, promptKeyId)) {
            appendLine(
                if (job.status == JobStatus.EXPIRED) {
                    "Unavailable (server expired before parameters were fetched)"
                } else {
                    "Unavailable"
                },
            )
        } else {
            appendLine(job.prompt)
        }
        if (job.negativePrompt.isNotBlank()) {
            appendLine()
            appendLine("Negative:")
            appendLine(job.negativePrompt)
        }
    }
}

private fun buildErrorServerResponseJson(job: HordeJob): String {
    val visibleWarnings = GenerationLifecycleClassifier.visibleWarnings(job)
    val effectiveSeed = job.seed.trim().ifBlank {
        StyleContractEngine.extractSeedFromPayload(job.submittedPayloadJson)
    }
    val payload = buildJsonObject {
        put("request_id", job.requestId.ifBlank { job.id })
        put("status", job.status.name)
        put("finished", job.finished)
        put("total", job.total)
        put("processing", job.processing)
        if (effectiveSeed.isNotBlank()) {
            put("seed", effectiveSeed)
        }
        if (!job.errorMessage.isNullOrBlank()) {
            put("error_message", job.errorMessage)
        }
        if (visibleWarnings.isNotEmpty()) {
            put(
                "warnings",
                buildJsonArray {
                    visibleWarnings.forEach { w ->
                        add(
                            buildJsonObject {
                                put("code", w.code)
                                put("message", w.message)
                            },
                        )
                    }
                },
            )
        }
    }
    return HordeJson.pretty.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), payload)
}

@Composable
private fun GalleryJobDetailDialog(
    job: HordeJob,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
    onRemoveJob: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onCopyCurl: (String) -> Unit,
    onViewCompleted: (String) -> Unit,
    onSendToStudio: (() -> Unit)? = null,
) {
    val lifecycle = GenerationLifecycleClassifier.classifyUi(job)
    val isActive = lifecycle.isActive
    val detailsText = buildErrorDetailsText(job)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = {
            Text(
                text = lifecycle.dialogTitle,
                color = HordeColors.TextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HordeColors.SubCardSurface, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = detailsText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextSecondary,
                    )
                }
                val hasLocalRequestPayload = !LiveGenerationParser.isEmptyPayloadJson(job.submittedPayloadJson)
                val canLoadIntoStudio = LiveGenerationParser.hasAnyJobParameters(job)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    if (hasLocalRequestPayload) {
                        HordeOutlinedButton(tooltip = "Copy payload JSON", onClick = { onCopyText("request JSON", job.submittedPayloadJson) }) {
                            Text("Copy JSON", fontSize = 11.sp)
                        }
                        HordeOutlinedButton(tooltip = "Copy curl command", onClick = { onCopyCurl(job.submittedPayloadJson) }) {
                            Text("curl", fontSize = 11.sp)
                        }
                    }
                    if (onSendToStudio != null && canLoadIntoStudio) {
                        HordeOutlinedButton(tooltip = "Send settings to Studio", onClick = onSendToStudio) {
                            Text("Send to Studio", fontSize = 11.sp)
                        }
                    }
                    if (job.finished > 0 && job.requestId.isNotBlank()) {
                        HordeOutlinedButton(tooltip = "View saved images", onClick = { onViewCompleted(job.requestId) }) {
                            Text("View saved (${job.finished})", fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (isActive) {
                HordeButton(
                    tooltip = "Cancel job",
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.RoseZone),
                    onClick = onCancel,
                ) {
                    Text("Cancel job", color = Color.White)
                }
            } else {
                HordeOutlinedButton(tooltip = "Dismiss job", onClick = onRemoveJob) {
                    Text("Dismiss")
                }
            }
        },
        confirmButton = {
            HordeTextButton(tooltip = "Close", onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
fun ImageMetadataViewerModal(
    uri: Uri?,
    metadata: ParsedImageMetadata?,
    isLoading: Boolean,
    rawExpanded: Boolean = false,
    onToggleRawExpanded: (() -> Unit)? = null,
    parametersExpanded: Boolean = false,
    onToggleParametersExpanded: (() -> Unit)? = null,
    onUseInStudio: (ParsedImageMetadata) -> Unit,
    onImportToGallery: (Uri, ParsedImageMetadata) -> Unit,
    onCopyText: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var localRawExpanded by remember { mutableStateOf(rawExpanded) }
    val isRawExpanded = if (onToggleRawExpanded != null) rawExpanded else localRawExpanded
    var localParametersExpanded by remember { mutableStateOf(parametersExpanded) }
    val isParametersExpanded = if (onToggleParametersExpanded != null) parametersExpanded else localParametersExpanded

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.ImageSearch, null, tint = HordeColors.TealSoft)
                    Column {
                        Text("Image Metadata", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                        metadata?.let { m ->
                            Text("${m.format} · ${m.generatorSource}", fontSize = 11.sp, color = HordeColors.TealSoft)
                        }
                    }
                }
                HordeIconButton(tooltip = "Close", onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.Close, "Close", tint = HordeColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            if (isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = HordeColors.TealPrimary)
                    Text("Reading embedded metadata chunks...", fontSize = 12.sp, color = HordeColors.TextSecondary)
                }
            } else if (metadata != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (uri != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(HordeColors.SubCardSurface)
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            GalleryManagedAsyncImage(
                                model = uri,
                                contentDescription = metadata.prompt.ifBlank { "Inspected Image" },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                                isMissing = false,
                                missingLabel = "Preview unavailable",
                                compact = true,
                                missingTestTag = GalleryMissingImageTags.INSPECTOR_PLACEHOLDER,
                            )
                        }
                    }

                    if (metadata.hasMeaningfulMetadata) {
                        if (metadata.prompt.isNotBlank()) {
                            MetadataFieldBox(
                                label = "Prompt",
                                text = metadata.prompt,
                                onCopy = { onCopyText("Prompt", metadata.prompt) },
                            )
                        }

                        if (metadata.negativePrompt.isNotBlank()) {
                            MetadataFieldBox(
                                label = "Negative Prompt",
                                text = metadata.negativePrompt,
                                onCopy = { onCopyText("Negative Prompt", metadata.negativePrompt) },
                            )
                        }

                        val formattedParameters = remember(metadata) {
                            ImageMetadataParameterFormatter.formatParameters(metadata)
                        }
                        if (formattedParameters.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = HordeColors.SubCardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .testTag("gallery_metadata_parameters_toggle")
                                    .clickable {
                                        if (onToggleParametersExpanded != null) {
                                            onToggleParametersExpanded()
                                        } else {
                                            localParametersExpanded = !localParametersExpanded
                                        }
                                    },
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Parameters", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextSecondary)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = if (isParametersExpanded) "Collapse" else "Expand",
                                                fontSize = 11.sp,
                                                color = HordeColors.TealSoft,
                                            )
                                            Icon(
                                                imageVector = if (isParametersExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                                contentDescription = if (isParametersExpanded) "Collapse parameters" else "Expand parameters",
                                                tint = HordeColors.TealSoft,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    if (isParametersExpanded) {
                                        HorizontalDivider(color = HordeColors.BorderSubtle)
                                        formattedParameters.forEach { param ->
                                            if (param.entries.isNotEmpty()) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Text(param.label, fontSize = 11.sp, color = HordeColors.TextMuted)
                                                    param.entries.forEach { entry ->
                                                        Text(
                                                            text = "• $entry",
                                                            fontSize = 11.sp,
                                                            color = HordeColors.TealSoft,
                                                            modifier = Modifier.padding(start = 6.dp),
                                                        )
                                                    }
                                                }
                                            } else {
                                                ParamRow(param.label, param.value)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (metadata.rawMetadataText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = HordeColors.SubCardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .testTag("gallery_raw_metadata_toggle")
                                    .clickable {
                                        if (onToggleRawExpanded != null) {
                                            onToggleRawExpanded()
                                        } else {
                                            localRawExpanded = !localRawExpanded
                                        }
                                    },
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Raw Embedded Chunks", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = HordeColors.TextSecondary)
                                        Text(if (isRawExpanded) "Hide" else "Show", fontSize = 11.sp, color = HordeColors.TealSoft)
                                    }
                                    if (isRawExpanded) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF0D1117), RoundedCornerShape(6.dp))
                                                .padding(8.dp),
                                        ) {
                                            Text(
                                                metadata.rawMetadataText,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HordeColors.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = HordeColors.SubCardSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "No AI generation metadata detected in this file's embedded chunks.",
                                    fontSize = 12.sp,
                                    color = HordeColors.TextSecondary,
                                )
                                if (metadata.rawMetadataText.isNotBlank()) {
                                    Text(
                                        metadata.rawMetadataText,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = HordeColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (metadata != null) {
                    HordeOutlinedButton(
                        tooltip = "Copy metadata summary",
                        modifier = Modifier.testTag("gallery_metadata_copy_summary_button"),
                        onClick = {
                            val summary = ImageMetadataParameterFormatter.formatSummaryText(metadata)
                            onCopyText("Metadata Summary", summary)
                        },
                    ) {
                        Text("Copy", fontSize = 11.sp)
                    }
                }
                if (uri != null && metadata != null) {
                    HordeOutlinedButton(
                        tooltip = "Add to Gallery",
                        onClick = { onImportToGallery(uri, metadata) },
                    ) {
                        Text("Add to Gallery", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (metadata != null && metadata.hasMeaningfulMetadata) {
                HordeButton(
                    tooltip = "Use in Studio",
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                    onClick = { onUseInStudio(metadata) },
                ) {
                    Text("Use in Studio", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                }
            } else {
                HordeTextButton(tooltip = "Close", onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
private fun MetadataFieldBox(label: String, text: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HordeColors.SubCardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextSecondary)
                HordeTooltipBox(tooltip = "Copy $label") {
                    Text(
                        text = "Copy",
                        fontSize = 11.sp,
                        color = HordeColors.TealSoft,
                        modifier = Modifier.clickable { onCopy() },
                    )
                }
            }
            Text(
                text = text,
                fontSize = 12.sp,
                color = HordeColors.TextPrimary,
            )
        }
    }
}

@Composable
private fun ParamRow(name: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = name,
            fontSize = 11.sp,
            color = HordeColors.TextMuted,
            modifier = Modifier.weight(0.4f),
        )
        Text(
            text = value,
            fontSize = 11.sp,
            color = HordeColors.TextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.6f),
        )
    }
}
