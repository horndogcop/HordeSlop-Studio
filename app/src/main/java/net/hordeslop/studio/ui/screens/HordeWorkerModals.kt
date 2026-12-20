package net.hordeslop.studio.ui.screens

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Locale
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.domain.HordeTeam
import net.hordeslop.studio.domain.HordeWorker
import net.hordeslop.studio.domain.PseudoModels
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.UserWorkersLookupResult
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerSortOption
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.components.CollapsibleSectionHeader
import net.hordeslop.studio.ui.components.ConfirmDeleteDialog
import net.hordeslop.studio.ui.components.DetailRow
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeToastBanner
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.PagedScrollToggleChip
import net.hordeslop.studio.ui.components.StatTile
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
private fun WorkersHeaderRow(
    titleText: String,
    compactTitle: Boolean,
    pagedMode: Boolean,
    showPagedToggle: Boolean,
    onTogglePagedMode: (Boolean) -> Unit,
    onOpenTeams: () -> Unit,
    onRefresh: () -> Unit,
    titleTestTag: String? = null,
    onOpenFullscreen: (() -> Unit)? = null,
) {
    val actionsContent: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPagedToggle) {
                PagedScrollToggleChip(
                    paged = pagedMode,
                    pagedTooltip = "Switch to scrolling workers list",
                    scrollTooltip = "Switch to paged workers list",
                    onToggle = { onTogglePagedMode(!pagedMode) },
                    modifier = Modifier.testTag("workers_paged_toggle"),
                )
            }
            HordeOutlinedButton(
                tooltip = "Manage AI Horde teams and worker assignments",
                onClick = onOpenTeams,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("workers_open_teams_button"),
            ) {
                Icon(Icons.Outlined.Groups, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(4.dp))
                Text("Teams", fontSize = 11.sp, maxLines = 1)
            }
            if (onOpenFullscreen != null) {
                HordeIconButton(
                    tooltip = "Open Workers in full screen",
                    onClick = onOpenFullscreen,
                    modifier = Modifier.testTag("workers_open_fullscreen_button"),
                ) {
                    Icon(
                        Icons.Outlined.Fullscreen,
                        "Full screen",
                        tint = HordeColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            HordeIconButton(
                tooltip = "Refresh workers list",
                onClick = onRefresh,
                modifier = Modifier.testTag("workers_refresh_button"),
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    "Refresh workers",
                    tint = HordeColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    val titleContent: @Composable (Modifier) -> Unit = { rowModifier ->
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Dns, null, tint = HordeColors.TealSoft)
            Text(
                text = titleText,
                fontSize = if (compactTitle) 16.sp else 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier,
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 390.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                titleContent(Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    actionsContent()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                titleContent(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                actionsContent()
            }
        }
    }
}

@Composable
private fun WorkersPaginationBar(
    pageNumber: Int,
    rangeStart: Int,
    pageItemCount: Int,
    totalCount: Int,
    hasPreviousPage: Boolean,
    hasNextPage: Boolean,
    loading: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
) {
    val rangeLabel = if (pageItemCount > 0) {
        val rangeEnd = rangeStart + pageItemCount - 1
        "$rangeStart–$rangeEnd/$totalCount"
    } else {
        "0/$totalCount"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("workers_pagination_bar"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HordeOutlinedButton(
            tooltip = "Previous workers page",
            onClick = onPreviousPage,
            enabled = hasPreviousPage && !loading,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("workers_page_prev"),
        ) {
            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous page", modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("Prev", fontSize = 12.sp)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.testTag("workers_page_indicator"),
        ) {
            Text(
                text = "Page $pageNumber",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
            )
            Text(
                text = rangeLabel,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TextMuted,
            )
        }

        HordeOutlinedButton(
            tooltip = "Next workers page",
            onClick = onNextPage,
            enabled = hasNextPage && !loading,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("workers_page_next"),
        ) {
            Text("Next", fontSize = 12.sp)
            Spacer(Modifier.size(4.dp))
            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next page", modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun WorkersManagementModal(
    studio: StudioUiState,
    vm: MainViewModel,
    onOpenFullscreen: (() -> Unit)? = null,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activeWorkers = when {
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS && studio.workersUserLookupResult != null ->
            studio.workersUserLookupResult.workers
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS ->
            studio.workersDirectoryList
        else ->
            studio.workersList
    }
    val myWorkerIds = remember(studio.workersList) {
        studio.workersList.map { it.id }.toSet()
    }
    val activeTotalCount = when {
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS && studio.workersUserLookupResult != null ->
            studio.workersUserLookupResult.workers.size
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS && studio.workersFilter == WorkerFilterChip.MAINTENANCE ->
            HordeManagementPolicy.filterWorkers(
                workers = studio.workersDirectoryList,
                statusChip = studio.workersFilter,
                typeFilter = studio.workersTypeFilter,
                searchQuery = studio.workersSearchQuery,
                modelFilter = studio.workersModelFilter,
                teamIdFilter = studio.workersTeamIdFilter,
                ownerIdFilter = studio.workersOwnerIdFilter,
            ).size
        studio.workersScope == WorkerDirectoryScope.ALL_WORKERS ->
            studio.workersTotalCount
        else ->
            activeWorkers.size
    }
    val availableModelNames = remember(studio.models) {
        studio.models
            .filterNot { PseudoModels.isPseudoModelName(it.name) }
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    WorkersManagementModalContent(
        workers = activeWorkers,
        teams = studio.teamsList,
        loading = studio.workersLoading,
        selectedFilter = studio.workersFilter,
        selectedInspectionWorker = studio.selectedInspectionWorker,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onSelectFilter = vm::setWorkersFilter,
        onRefresh = vm::refreshActiveWorkers,
        onOpenTeams = { vm.setTeamsModalVisible(true) },
        onBulkMaintenance = vm::bulkWorkerMaintenance,
        onToggleMaintenance = vm::toggleWorkerMaintenance,
        onInspectWorker = vm::setSelectedInspectionWorker,
        onRefreshWorkerDetail = vm::refreshWorkerDetail,
        onUpdateWorker = { worker, newName, maint, msg, teamId, info, onDone ->
            vm.updateWorkerSettings(worker, newName, maint, msg, teamId, info, onDone)
        },
        onDeleteWorker = vm::deleteWorker,
        onPostMessage = vm::postWorkerMessage,
        onDeleteMessage = vm::deleteWorkerMessage,
        onCopyText = vm::copyText,
        onDismiss = { vm.setWorkersModalVisible(false) },
        authMode = studio.userStats.authMode,
        selectedScope = studio.workersScope,
        selectedTypeFilter = studio.workersTypeFilter,
        searchQuery = studio.workersSearchQuery,
        selectedSortOption = studio.workersSort,
        modelFilter = studio.workersModelFilter,
        availableModelNames = availableModelNames,
        selectedTeamId = studio.workersTeamIdFilter,
        selectedTeamName = studio.workersTeamNameFilter,
        ownerIdFilter = studio.workersOwnerIdFilter,
        totalCount = activeTotalCount,
        hasMorePages = studio.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            !studio.workersNextCursor.isNullOrBlank() &&
            studio.workersUserLookupResult == null,
        loadingMore = studio.workersLoadingMore,
        userLookupResult = studio.workersUserLookupResult,
        onSelectScope = vm::setWorkersScope,
        onSelectTypeFilter = vm::setWorkersTypeFilter,
        onSearchQueryChange = vm::setWorkersSearchQuery,
        onSubmitSearch = vm::submitWorkersSearch,
        onLookupUserId = vm::lookupWorkersByUserId,
        onClearUserLookup = vm::clearWorkersUserLookup,
        onSelectSortOption = vm::setWorkersSort,
        onApplyModelFilter = vm::setWorkersModelFilter,
        onSelectTeamFilter = vm::setWorkersTeamFilter,
        onApplyOwnerIdFilter = vm::setWorkersOwnerIdFilter,
        onClearAllFilters = vm::clearWorkersDirectoryFilters,
        onLoadMore = vm::loadMoreAllWorkers,
        pagedMode = settings.workersPagedMode,
        pageNumber = studio.workersPager.pageNumber,
        pageRangeStart = studio.workersPager.pageRangeStart(),
        hasPreviousPage = studio.workersScope == WorkerDirectoryScope.ALL_WORKERS &&
            studio.workersUserLookupResult == null &&
            studio.workersPager.hasPrevious,
        onTogglePagedMode = vm::setWorkersPagedMode,
        onPreviousPage = vm::goToPreviousWorkersPage,
        onNextPage = vm::goToNextWorkersPage,
        canManageWorker = { worker ->
            HordeManagementPolicy.canManageWorker(worker, studio.userStats, myWorkerIds)
        },
        onOpenFullscreen = onOpenFullscreen,
    )
}

@Composable
fun WorkersManagementModalContent(
    workers: List<HordeWorker>,
    teams: List<HordeTeam>,
    loading: Boolean,
    selectedFilter: WorkerFilterChip,
    selectedInspectionWorker: HordeWorker?,
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onSelectFilter: (WorkerFilterChip) -> Unit,
    onRefresh: () -> Unit,
    onOpenTeams: () -> Unit,
    onBulkMaintenance: (Boolean) -> Unit,
    onToggleMaintenance: (HordeWorker, Boolean) -> Unit,
    onInspectWorker: (HordeWorker?) -> Unit,
    onRefreshWorkerDetail: (String) -> Unit,
    onUpdateWorker: (
        worker: HordeWorker,
        newName: String?,
        maintenance: Boolean?,
        maintenanceMsg: String?,
        teamId: String?,
        info: String?,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDeleteWorker: (HordeWorker) -> Unit,
    onPostMessage: (workerId: String, message: String, expiryHours: Int?) -> Unit,
    onDeleteMessage: (messageId: String, workerId: String) -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onDismiss: () -> Unit,
    authMode: AuthMode = AuthMode.USER_KEY,
    selectedScope: WorkerDirectoryScope = WorkerDirectoryScope.MY_WORKERS,
    selectedTypeFilter: WorkerTypeFilter = WorkerTypeFilter.ALL,
    searchQuery: String = "",
    selectedSortOption: WorkerSortOption = WorkerSortOption.UPTIME,
    modelFilter: String = "",
    availableModelNames: List<String> = emptyList(),
    selectedTeamId: String? = null,
    selectedTeamName: String? = null,
    ownerIdFilter: Long? = null,
    totalCount: Int? = null,
    hasMorePages: Boolean = false,
    loadingMore: Boolean = false,
    userLookupResult: UserWorkersLookupResult? = null,
    onSelectScope: (WorkerDirectoryScope) -> Unit = {},
    onSelectTypeFilter: (WorkerTypeFilter) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSubmitSearch: () -> Unit = {},
    onLookupUserId: (Long) -> Unit = {},
    onClearUserLookup: () -> Unit = {},
    onSelectSortOption: (WorkerSortOption) -> Unit = {},
    onApplyModelFilter: (String) -> Unit = {},
    onSelectTeamFilter: (teamId: String?, teamName: String?) -> Unit = { _, _ -> },
    onApplyOwnerIdFilter: (Long?) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    pagedMode: Boolean = false,
    pageNumber: Int = 1,
    pageRangeStart: Int = 1,
    hasPreviousPage: Boolean = false,
    onTogglePagedMode: (Boolean) -> Unit = {},
    onPreviousPage: () -> Unit = {},
    onNextPage: () -> Unit = {},
    canManageWorker: (HordeWorker) -> Boolean = { true },
    onOpenFullscreen: (() -> Unit)? = null,
) {
    val displayTotalCount = totalCount ?: workers.size

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("workers_management_modal"),
        header = {
            WorkersHeaderRow(
                titleText = "Workers ($displayTotalCount)",
                compactTitle = true,
                pagedMode = pagedMode,
                showPagedToggle = userLookupResult == null,
                onTogglePagedMode = onTogglePagedMode,
                onOpenTeams = onOpenTeams,
                onOpenFullscreen = onOpenFullscreen,
                onRefresh = onRefresh,
            )
        },
        footer = {
            HordeTextButton(
                tooltip = "Close workers manager",
                onClick = onDismiss,
                modifier = Modifier.testTag("workers_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        WorkersBrowserContent(
            workers = workers,
            teams = teams,
            loading = loading,
            selectedFilter = selectedFilter,
            selectedInspectionWorker = selectedInspectionWorker,
            toastMessage = toastMessage,
            onDismissToast = onDismissToast,
            onSelectFilter = onSelectFilter,
            onRefresh = onRefresh,
            onOpenTeams = onOpenTeams,
            onBulkMaintenance = onBulkMaintenance,
            onToggleMaintenance = onToggleMaintenance,
            onInspectWorker = onInspectWorker,
            onRefreshWorkerDetail = onRefreshWorkerDetail,
            onUpdateWorker = onUpdateWorker,
            onDeleteWorker = onDeleteWorker,
            onPostMessage = onPostMessage,
            onDeleteMessage = onDeleteMessage,
            onCopyText = onCopyText,
            authMode = authMode,
            selectedScope = selectedScope,
            selectedTypeFilter = selectedTypeFilter,
            searchQuery = searchQuery,
            selectedSortOption = selectedSortOption,
            modelFilter = modelFilter,
            availableModelNames = availableModelNames,
            selectedTeamId = selectedTeamId,
            selectedTeamName = selectedTeamName,
            ownerIdFilter = ownerIdFilter,
            totalCount = totalCount,
            hasMorePages = hasMorePages,
            loadingMore = loadingMore,
            userLookupResult = userLookupResult,
            onSelectScope = onSelectScope,
            onSelectTypeFilter = onSelectTypeFilter,
            onSearchQueryChange = onSearchQueryChange,
            onSubmitSearch = onSubmitSearch,
            onLookupUserId = onLookupUserId,
            onClearUserLookup = onClearUserLookup,
            onSelectSortOption = onSelectSortOption,
            onApplyModelFilter = onApplyModelFilter,
            onSelectTeamFilter = onSelectTeamFilter,
            onApplyOwnerIdFilter = onApplyOwnerIdFilter,
            onClearAllFilters = onClearAllFilters,
            onLoadMore = onLoadMore,
            pagedMode = pagedMode,
            pageNumber = pageNumber,
            pageRangeStart = pageRangeStart,
            hasPreviousPage = hasPreviousPage,
            onTogglePagedMode = onTogglePagedMode,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            canManageWorker = canManageWorker,
            showHeader = false,
            fillListHeight = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkersBrowserContent(
    workers: List<HordeWorker>,
    teams: List<HordeTeam>,
    loading: Boolean,
    selectedFilter: WorkerFilterChip,
    selectedInspectionWorker: HordeWorker?,
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onSelectFilter: (WorkerFilterChip) -> Unit,
    onRefresh: () -> Unit,
    onOpenTeams: () -> Unit,
    onBulkMaintenance: (Boolean) -> Unit,
    onToggleMaintenance: (HordeWorker, Boolean) -> Unit,
    onInspectWorker: (HordeWorker?) -> Unit,
    onRefreshWorkerDetail: (String) -> Unit,
    onUpdateWorker: (
        worker: HordeWorker,
        newName: String?,
        maintenance: Boolean?,
        maintenanceMsg: String?,
        teamId: String?,
        info: String?,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDeleteWorker: (HordeWorker) -> Unit,
    onPostMessage: (workerId: String, message: String, expiryHours: Int?) -> Unit,
    onDeleteMessage: (messageId: String, workerId: String) -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    authMode: AuthMode = AuthMode.USER_KEY,
    selectedScope: WorkerDirectoryScope = WorkerDirectoryScope.ALL_WORKERS,
    selectedTypeFilter: WorkerTypeFilter = WorkerTypeFilter.ALL,
    searchQuery: String = "",
    selectedSortOption: WorkerSortOption = WorkerSortOption.UPTIME,
    modelFilter: String = "",
    availableModelNames: List<String> = emptyList(),
    selectedTeamId: String? = null,
    selectedTeamName: String? = null,
    ownerIdFilter: Long? = null,
    totalCount: Int? = null,
    hasMorePages: Boolean = false,
    loadingMore: Boolean = false,
    userLookupResult: UserWorkersLookupResult? = null,
    onSelectScope: (WorkerDirectoryScope) -> Unit = {},
    onSelectTypeFilter: (WorkerTypeFilter) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSubmitSearch: () -> Unit = {},
    onLookupUserId: (Long) -> Unit = {},
    onClearUserLookup: () -> Unit = {},
    onSelectSortOption: (WorkerSortOption) -> Unit = {},
    onApplyModelFilter: (String) -> Unit = {},
    onSelectTeamFilter: (teamId: String?, teamName: String?) -> Unit = { _, _ -> },
    onApplyOwnerIdFilter: (Long?) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    pagedMode: Boolean = false,
    pageNumber: Int = 1,
    pageRangeStart: Int = 1,
    hasPreviousPage: Boolean = false,
    onTogglePagedMode: (Boolean) -> Unit = {},
    onPreviousPage: () -> Unit = {},
    onNextPage: () -> Unit = {},
    canManageWorker: (HordeWorker) -> Boolean = { true },
    showHeader: Boolean = true,
    fillListHeight: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var editingWorker by remember { mutableStateOf<HordeWorker?>(null) }
    var deletingWorker by remember { mutableStateOf<HordeWorker?>(null) }
    var filtersCollapsed by remember { mutableStateOf(true) }
    var modelDraft by remember(modelFilter) { mutableStateOf(modelFilter) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var teamDropdownExpanded by remember { mutableStateOf(false) }
    var ownerDraft by remember(ownerIdFilter) { mutableStateOf(ownerIdFilter?.toString().orEmpty()) }
    var ownerValidationError by remember(ownerIdFilter) { mutableStateOf<String?>(null) }

    val ignoreSearchFilter = selectedScope == WorkerDirectoryScope.ALL_WORKERS && userLookupResult != null
    val isServerDirectory = selectedScope == WorkerDirectoryScope.ALL_WORKERS && userLookupResult == null
    val parsedUserId = remember(searchQuery) {
        HordeManagementPolicy.parseUserIdLookupQuery(searchQuery)
    }
    val filteredWorkers = remember(
        workers,
        selectedFilter,
        selectedTypeFilter,
        searchQuery,
        ignoreSearchFilter,
        modelFilter,
        selectedTeamId,
        ownerIdFilter,
        selectedSortOption,
    ) {
        HordeManagementPolicy.filterWorkers(
            workers = workers,
            statusChip = selectedFilter,
            typeFilter = selectedTypeFilter,
            searchQuery = searchQuery,
            ignoreSearchFilter = ignoreSearchFilter,
            modelFilter = modelFilter,
            teamIdFilter = selectedTeamId,
            ownerIdFilter = ownerIdFilter,
            sortOption = selectedSortOption,
        )
    }
    val groupedWorkers = remember(filteredWorkers) {
        filteredWorkers.groupBy { it.type.ifBlank { "other" }.lowercase() }
    }
    val displayTotalCount = totalCount ?: workers.size

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showHeader) {
            WorkersHeaderRow(
                titleText = "Workers ($displayTotalCount)",
                titleTestTag = "workers_browser_title",
                compactTitle = false,
                pagedMode = pagedMode,
                showPagedToggle = userLookupResult == null,
                onTogglePagedMode = onTogglePagedMode,
                onOpenTeams = onOpenTeams,
                onRefresh = onRefresh,
            )
        }

        HordeToastBanner(
            message = toastMessage,
            onClear = onDismissToast,
            autoDismissMillis = null,
            showDismissButton = true,
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WorkerDirectoryScope.entries.forEach { scope ->
                val scopeTag = if (scope == WorkerDirectoryScope.ALL_WORKERS) "worker_scope_all" else "worker_scope_my"
                FilterChip(
                    selected = selectedScope == scope,
                    onClick = { onSelectScope(scope) },
                    label = {
                        Text(
                            text = if (scope == WorkerDirectoryScope.MY_WORKERS && authMode != AuthMode.USER_KEY) {
                                "${scope.label} (Key)"
                            } else {
                                scope.label
                            },
                            fontSize = 11.sp,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HordeColors.TealContainer,
                        selectedLabelColor = HordeColors.TealSoft,
                        labelColor = HordeColors.TextSecondary,
                    ),
                    modifier = Modifier.testTag(scopeTag),
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = "Search workers", tint = HordeColors.TextMuted)
            },
            trailingIcon = if (searchQuery.isNotEmpty() || userLookupResult != null) {
                {
                    HordeTooltipBox(tooltip = "Clear worker search") {
                        HordeIconButton(
                            tooltip = "Clear worker search",
                            onClick = {
                                onSearchQueryChange("")
                                if (userLookupResult != null) onClearUserLookup()
                            },
                            modifier = Modifier.testTag("worker_search_clear_button"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = HordeColors.TextSecondary)
                        }
                    }
                }
            } else {
                null
            },
            placeholder = {
                Text("Search name, model, owner, or user ID (name#123)...", fontSize = 12.sp)
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("worker_search_input"),
        )

        if (parsedUserId != null && (userLookupResult == null || userLookupResult.userId != parsedUserId)) {
            HordeOutlinedButton(
                tooltip = "Fetch public workers owned by user #$parsedUserId",
                onClick = {
                    focusManager.clearFocus()
                    onLookupUserId(parsedUserId)
                },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("worker_lookup_user_id_button"),
            ) {
                Icon(Icons.Outlined.Person, null, modifier = Modifier.size(15.dp), tint = HordeColors.TealSoft)
                Spacer(Modifier.size(6.dp))
                Text("Look up User #$parsedUserId workers", fontSize = 12.sp, color = HordeColors.TealSoft)
            }
        }

        userLookupResult?.let { lookup ->
            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (lookup.notFound) HordeColors.RoseZone.copy(alpha = 0.55f) else HordeColors.TealPrimary.copy(alpha = 0.55f),
                        RoundedCornerShape(10.dp),
                    )
                    .testTag("worker_user_lookup_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (lookup.notFound) {
                                "User #${lookup.userId} not found"
                            } else {
                                "User: ${lookup.username ?: "#${lookup.userId}"} (#${lookup.userId}) · ${lookup.totalWorkerCount} worker(s)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (lookup.notFound) HordeColors.RoseText else HordeColors.TealSoft,
                        )
                        if (lookup.workersPrivate) {
                            Text(
                                text = "This user's workers are private / hidden by the owner.",
                                fontSize = 11.sp,
                                color = HordeColors.AmberText,
                            )
                        }
                    }
                    HordeIconButton(
                        tooltip = "Clear user lookup",
                        onClick = onClearUserLookup,
                        modifier = Modifier.size(28.dp).testTag("worker_user_lookup_clear_button"),
                    ) {
                        Icon(Icons.Outlined.Close, "Clear lookup", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WorkerTypeFilter.entries.forEach { typeChip ->
                FilterChip(
                    selected = selectedTypeFilter == typeChip,
                    onClick = { onSelectTypeFilter(typeChip) },
                    label = { Text(typeChip.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HordeColors.TealContainer,
                        selectedLabelColor = HordeColors.TealSoft,
                        labelColor = HordeColors.TextSecondary,
                    ),
                    modifier = Modifier.testTag("worker_type_${typeChip.name.lowercase()}"),
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WorkerFilterChip.entries.forEach { chip ->
                FilterChip(
                    selected = selectedFilter == chip,
                    onClick = { onSelectFilter(chip) },
                    label = { Text(chip.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HordeColors.TealContainer,
                        selectedLabelColor = HordeColors.TealSoft,
                        labelColor = HordeColors.TextSecondary,
                    ),
                    modifier = Modifier.testTag("worker_filter_${chip.name.lowercase()}"),
                )
            }
        }

        val hasAdvancedFilters = modelFilter.isNotBlank() ||
            !selectedTeamId.isNullOrBlank() ||
            ownerIdFilter != null ||
            selectedSortOption != WorkerSortOption.UPTIME
        if (hasAdvancedFilters) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("worker_active_api_filters_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (selectedSortOption != WorkerSortOption.UPTIME) {
                    FilterChip(
                        selected = true,
                        onClick = { onSelectSortOption(WorkerSortOption.UPTIME) },
                        label = { Text("Sort: ${selectedSortOption.label} ×", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HordeColors.TealContainer,
                            selectedLabelColor = HordeColors.TealSoft,
                        ),
                        modifier = Modifier.testTag("worker_active_sort_chip"),
                    )
                }
                if (modelFilter.isNotBlank()) {
                    FilterChip(
                        selected = true,
                        onClick = { onApplyModelFilter("") },
                        label = { Text("Model: $modelFilter ×", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HordeColors.TealContainer,
                            selectedLabelColor = HordeColors.TealSoft,
                        ),
                        modifier = Modifier.testTag("worker_active_model_chip"),
                    )
                }
                if (!selectedTeamId.isNullOrBlank()) {
                    FilterChip(
                        selected = true,
                        onClick = { onSelectTeamFilter(null, null) },
                        label = { Text("Team: ${selectedTeamName ?: selectedTeamId} ×", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HordeColors.TealContainer,
                            selectedLabelColor = HordeColors.TealSoft,
                        ),
                        modifier = Modifier.testTag("worker_active_team_chip"),
                    )
                }
                if (ownerIdFilter != null) {
                    FilterChip(
                        selected = true,
                        onClick = { onApplyOwnerIdFilter(null) },
                        label = { Text("Owner: #$ownerIdFilter ×", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HordeColors.TealContainer,
                            selectedLabelColor = HordeColors.TealSoft,
                        ),
                        modifier = Modifier.testTag("worker_active_owner_chip"),
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onClearAllFilters,
                    label = { Text("Reset Filters", fontSize = 11.sp) },
                    modifier = Modifier.testTag("worker_clear_filters_button"),
                )
            }
        }

        CollapsibleSectionHeader(
            title = "Sort, Model & Team Filters",
            collapsed = filtersCollapsed,
            onToggle = { filtersCollapsed = !filtersCollapsed },
            headerTestTag = "worker_api_filters_header",
            fontSize = 12.sp,
        )

        if (!filtersCollapsed) {
            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                    .testTag("worker_api_filters_panel"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Sort by",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextSecondary,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WorkerSortOption.entries.forEach { option ->
                            FilterChip(
                                selected = selectedSortOption == option,
                                onClick = { onSelectSortOption(option) },
                                label = { Text(option.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HordeColors.TealContainer,
                                    selectedLabelColor = HordeColors.TealSoft,
                                    labelColor = HordeColors.TextSecondary,
                                ),
                                modifier = Modifier.testTag("worker_sort_${option.apiValue}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = modelDraft,
                                onValueChange = { modelDraft = it },
                                singleLine = true,
                                label = { Text("Exact Model Filter", fontSize = 11.sp) },
                                placeholder = { Text("e.g. Juggernaut XL", fontSize = 11.sp) },
                                trailingIcon = if (availableModelNames.isNotEmpty() || modelDraft.isNotEmpty()) {
                                    {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (modelDraft.isNotEmpty()) {
                                                HordeIconButton(
                                                    tooltip = "Clear model filter",
                                                    onClick = {
                                                        modelDraft = ""
                                                        onApplyModelFilter("")
                                                    },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("worker_model_filter_clear_button"),
                                                ) {
                                                    Icon(Icons.Outlined.Close, "Clear model filter", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            if (availableModelNames.isNotEmpty()) {
                                                HordeIconButton(
                                                    tooltip = "Pick a known model",
                                                    onClick = { modelDropdownExpanded = true },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("worker_model_picker_button"),
                                                ) {
                                                    Icon(Icons.Outlined.ArrowDropDown, "Pick model", tint = HordeColors.TextSecondary)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        onApplyModelFilter(modelDraft.trim())
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("worker_model_filter_input"),
                            )
                            val suggestedModels = remember(availableModelNames, modelDraft) {
                                val needle = modelDraft.trim()
                                val matches = if (needle.isEmpty()) {
                                    availableModelNames
                                } else {
                                    availableModelNames.filter { it.contains(needle, ignoreCase = true) }
                                }
                                matches.take(30)
                            }
                            DropdownMenu(
                                expanded = modelDropdownExpanded,
                                onDismissRequest = { modelDropdownExpanded = false },
                            ) {
                                suggestedModels.forEach { candidateModel ->
                                    DropdownMenuItem(
                                        text = { Text(candidateModel, fontSize = 12.sp) },
                                        onClick = {
                                            modelDropdownExpanded = false
                                            modelDraft = candidateModel
                                            onApplyModelFilter(candidateModel)
                                        },
                                    )
                                }
                            }
                        }
                        HordeOutlinedButton(
                            tooltip = "Filter workers serving this model",
                            onClick = {
                                focusManager.clearFocus()
                                onApplyModelFilter(modelDraft.trim())
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("worker_model_filter_apply_button"),
                        ) {
                            Text("Apply", fontSize = 11.sp)
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        HordeOutlinedButton(
                            tooltip = "Filter workers by AI Horde team",
                            onClick = { teamDropdownExpanded = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("worker_team_filter_button"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Team: ${selectedTeamName ?: selectedTeamId ?: "All Teams"}",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Outlined.ArrowDropDown, "Select team")
                            }
                        }
                        DropdownMenu(
                            expanded = teamDropdownExpanded,
                            onDismissRequest = { teamDropdownExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Teams", fontSize = 12.sp) },
                                onClick = {
                                    teamDropdownExpanded = false
                                    onSelectTeamFilter(null, null)
                                },
                                modifier = Modifier.testTag("worker_team_option_all"),
                            )
                            teams.forEach { team ->
                                DropdownMenuItem(
                                    text = { Text("${team.name} (${team.workerCount})", fontSize = 12.sp) },
                                    onClick = {
                                        teamDropdownExpanded = false
                                        onSelectTeamFilter(team.id, team.name)
                                    },
                                    modifier = Modifier.testTag("worker_team_option_${team.id}"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = ownerDraft,
                            onValueChange = {
                                ownerDraft = it
                                ownerValidationError = null
                            },
                            singleLine = true,
                            label = { Text("Owner User ID", fontSize = 11.sp) },
                            placeholder = { Text("e.g. 42 or alice#42", fontSize = 11.sp) },
                            isError = ownerValidationError != null,
                            trailingIcon = if (ownerDraft.isNotEmpty() || ownerIdFilter != null) {
                                {
                                    HordeIconButton(
                                        tooltip = "Clear owner filter",
                                        onClick = {
                                            ownerDraft = ""
                                            ownerValidationError = null
                                            onApplyOwnerIdFilter(null)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("worker_owner_filter_clear_button"),
                                    ) {
                                        Icon(Icons.Outlined.Close, "Clear owner filter", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Search,
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    val trimmed = ownerDraft.trim()
                                    if (trimmed.isEmpty()) {
                                        ownerValidationError = null
                                        onApplyOwnerIdFilter(null)
                                    } else {
                                        val parsed = HordeManagementPolicy.parseUserIdLookupQuery(trimmed)
                                        if (parsed != null) {
                                            ownerValidationError = null
                                            onApplyOwnerIdFilter(parsed)
                                        } else {
                                            ownerValidationError = "Enter a valid positive user ID"
                                        }
                                    }
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("worker_owner_filter_input"),
                        )
                        HordeOutlinedButton(
                            tooltip = "Filter directory by owner ID",
                            onClick = {
                                focusManager.clearFocus()
                                val trimmed = ownerDraft.trim()
                                if (trimmed.isEmpty()) {
                                    ownerValidationError = null
                                    onApplyOwnerIdFilter(null)
                                } else {
                                    val parsed = HordeManagementPolicy.parseUserIdLookupQuery(trimmed)
                                    if (parsed != null) {
                                        ownerValidationError = null
                                        onApplyOwnerIdFilter(parsed)
                                    } else {
                                        ownerValidationError = "Enter a valid positive user ID"
                                    }
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("worker_owner_filter_apply_button"),
                        ) {
                            Text("Apply", fontSize = 11.sp)
                        }
                    }
                    ownerValidationError?.let { err ->
                        Text(
                            text = err,
                            fontSize = 11.sp,
                            color = HordeColors.RoseText,
                            modifier = Modifier.testTag("worker_owner_filter_error"),
                        )
                    }
                }
            }
        }

        if (selectedScope == WorkerDirectoryScope.MY_WORKERS &&
            authMode == AuthMode.USER_KEY &&
            workers.any(canManageWorker)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HordeOutlinedButton(
                    tooltip = "Put all your workers into maintenance mode",
                    onClick = { onBulkMaintenance(true) },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("workers_bulk_pause_button"),
                ) {
                    Text("Maintenance All", fontSize = 11.sp)
                }
                HordeOutlinedButton(
                    tooltip = "Take all your workers out of maintenance mode",
                    onClick = { onBulkMaintenance(false) },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("workers_bulk_resume_button"),
                ) {
                    Text("Resume All", fontSize = 11.sp)
                }
            }
        }

        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = HordeColors.TealPrimary,
                trackColor = HordeColors.SubCardSurface,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = fillListHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!loading && filteredWorkers.isEmpty()) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Text(
                        text = when {
                            userLookupResult?.notFound == true ->
                                "No AI Horde account matches user #${userLookupResult.userId}."
                            userLookupResult?.workersPrivate == true ->
                                "This user does not expose their workers publicly."
                            selectedScope == WorkerDirectoryScope.ALL_WORKERS && workers.isEmpty() ->
                                "No workers returned from the AI Horde directory."
                            workers.isEmpty() ->
                                "No workers found for your personal API key."
                            else ->
                                "No workers match the active filters."
                        },
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                val showPagedRange = isServerDirectory && pagedMode && userLookupResult == null
                val countRatioText = if (showPagedRange) {
                    val rangeEnd = pageRangeStart + filteredWorkers.size - 1
                    "$pageRangeStart–$rangeEnd/$displayTotalCount"
                } else {
                    "${filteredWorkers.size}/$displayTotalCount"
                }
                val showCountOnSingleGroupHeader = isServerDirectory &&
                    selectedTypeFilter != WorkerTypeFilter.ALL &&
                    groupedWorkers.size == 1
                if (!showCountOnSingleGroupHeader) {
                    Text(
                        text = "Showing $countRatioText",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextSecondary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .testTag("workers_list_count_summary"),
                    )
                }
                groupedWorkers.forEach { (typeKey, groupWorkers) ->
                    val typeLabel = typeKey.replaceFirstChar { it.uppercase() }
                    val groupHeaderText = if (showCountOnSingleGroupHeader) {
                        "$typeLabel Workers ($countRatioText)"
                    } else {
                        "$typeLabel Workers (${groupWorkers.size})"
                    }
                    Text(
                        text = groupHeaderText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TealSoft,
                        modifier = if (showCountOnSingleGroupHeader) {
                            Modifier
                                .padding(top = 4.dp)
                                .testTag("workers_list_count_summary")
                        } else {
                            Modifier.padding(top = 4.dp)
                        },
                    )
                    groupWorkers.forEach { worker ->
                        val manageable = canManageWorker(worker)
                        WorkerListCard(
                            worker = worker,
                            canManage = manageable,
                            onInspect = { onInspectWorker(worker) },
                            onEdit = { editingWorker = worker },
                            onToggleMaintenance = { next -> onToggleMaintenance(worker, next) },
                        )
                    }
                }
            }

            if (selectedScope == WorkerDirectoryScope.ALL_WORKERS && userLookupResult == null) {
                if (pagedMode) {
                    if (hasPreviousPage || hasMorePages || filteredWorkers.isNotEmpty()) {
                        WorkersPaginationBar(
                            pageNumber = pageNumber,
                            rangeStart = pageRangeStart,
                            pageItemCount = filteredWorkers.size,
                            totalCount = displayTotalCount,
                            hasPreviousPage = hasPreviousPage,
                            hasNextPage = hasMorePages,
                            loading = loading || loadingMore,
                            onPreviousPage = onPreviousPage,
                            onNextPage = onNextPage,
                        )
                    }
                } else if (hasMorePages) {
                    HordeOutlinedButton(
                        tooltip = "Load next page of AI Horde workers",
                        onClick = onLoadMore,
                        enabled = !loading && !loadingMore,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("workers_load_more_button"),
                    ) {
                        Text(
                            text = if (loadingMore) "Loading more workers..." else "Load more workers",
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }

    selectedInspectionWorker?.let { inspected ->
        WorkerInspectionSubView(
            worker = inspected,
            toastMessage = toastMessage,
            onDismissToast = onDismissToast,
            onBack = { onInspectWorker(null) },
            onRefresh = { onRefreshWorkerDetail(inspected.id) },
            onEdit = { editingWorker = inspected },
            onToggleMaintenance = { next -> onToggleMaintenance(inspected, next) },
            onDelete = { deletingWorker = inspected },
            onPostMessage = { msg, expiryHours -> onPostMessage(inspected.id, msg, expiryHours) },
            onDeleteMessage = { msgId -> onDeleteMessage(msgId, inspected.id) },
            onCopyText = onCopyText,
            canManage = canManageWorker(inspected),
        )
    }

    editingWorker?.let { worker ->
        WorkerEditDialog(
            worker = worker,
            teams = teams,
            onDismiss = { editingWorker = null },
            onSave = { newName, maint, msg, teamId, info ->
                onUpdateWorker(worker, newName, maint, msg, teamId, info) {
                    editingWorker = null
                }
            },
            onRequestDelete = {
                editingWorker = null
                deletingWorker = worker
            },
        )
    }

    deletingWorker?.let { worker ->
        ConfirmDeleteDialog(
            title = "Delete Worker?",
            message = "Delete worker '${worker.name}' (${worker.id})? Make sure the worker is offline and remove it cleanly from AI Horde.",
            confirmTooltip = "Confirm deleting this worker",
            dismissTooltip = "Cancel worker deletion",
            dialogTestTag = "worker_delete_confirm_dialog",
            confirmButtonTestTag = "worker_delete_confirm_button",
            onConfirm = {
                onDeleteWorker(worker)
                deletingWorker = null
            },
            onDismiss = { deletingWorker = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkerListCard(
    worker: HordeWorker,
    canManage: Boolean = true,
    onInspect: () -> Unit,
    onEdit: () -> Unit,
    onToggleMaintenance: (Boolean) -> Unit,
) {
    val statusBorder = when {
        worker.maintenanceMode -> HordeColors.AmberZone.copy(alpha = 0.65f)
        worker.online -> HordeColors.TealPrimary.copy(alpha = 0.55f)
        else -> HordeColors.BorderSubtle
    }

    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, statusBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onInspect)
            .testTag("worker_card_${worker.id}"),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = worker.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(if (worker.online) "Online" else "Offline")
                            if (worker.maintenanceMode) append(" · Maintenance")
                            if (worker.paused) append(" · Paused")
                            worker.owner?.takeIf { it.isNotBlank() }?.let { append(" · Owner: $it") }
                            worker.teamName?.takeIf { it.isNotBlank() }?.let { append(" · Team: $it") }
                        },
                        fontSize = 11.sp,
                        color = when {
                            worker.maintenanceMode -> HordeColors.AmberText
                            worker.online -> HordeColors.TealSoft
                            else -> HordeColors.TextMuted
                        },
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canManage) {
                        HordeTooltipBox(tooltip = "Toggle maintenance mode for ${worker.name}") {
                            Switch(
                                checked = worker.maintenanceMode,
                                onCheckedChange = onToggleMaintenance,
                                modifier = Modifier.testTag("worker_maintenance_switch_${worker.id}"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF020617),
                                    checkedTrackColor = HordeColors.AmberZone,
                                ),
                            )
                        }
                        HordeIconButton(
                            tooltip = "Edit worker settings (name, maintenance message, team, info)",
                            onClick = onEdit,
                            modifier = Modifier.size(32.dp).testTag("worker_edit_button_${worker.id}"),
                        ) {
                            Icon(Icons.Outlined.Edit, "Edit worker", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Icon(Icons.Outlined.ChevronRight, "Inspect worker", tint = HordeColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Models: ${worker.models.size}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
                Text(
                    text = "Threads: ${worker.threads}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
                if (worker.performance.isNotBlank()) {
                    Text(
                        text = "Perf: ${worker.performance}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TealSoft,
                    )
                }
                Text(
                    text = "Kudos: ${String.format(Locale.getDefault(), "%,.0f", worker.kudosRewards)}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextMuted,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkerInspectionSubView(
    worker: HordeWorker,
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onToggleMaintenance: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onPostMessage: (message: String, expiryHours: Int?) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    systemBarInsetsOverride: WindowInsets? = null,
    canManage: Boolean = true,
) {
    var newMessageText by remember(worker.id) { mutableStateOf("") }
    var messageExpiryInput by remember(worker.id) { mutableStateOf("12") }

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow, view) {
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
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
            onDispose {}
        }

        val safeSystemInsets = systemBarInsetsOverride
            ?: WindowInsets.systemBars.union(WindowInsets.displayCutout)

        BackHandler(onBack = onBack)
        Surface(
            color = HordeColors.BgCanvas,
            modifier = Modifier
                .fillMaxSize()
                .testTag("worker_inspection_subview"),
        ) {
            Scaffold(
                containerColor = HordeColors.BgCanvas,
                contentWindowInsets = safeSystemInsets,
                topBar = {
                    Surface(
                        color = HordeColors.BarSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("worker_inspection_topbar"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(
                                    safeSystemInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HordeIconButton(
                                    tooltip = "Back to workers list",
                                    onClick = onBack,
                                    modifier = Modifier.testTag("worker_inspection_back_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = HordeColors.TextPrimary)
                                }
                                Column {
                                    Text(
                                        text = worker.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HordeColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${worker.type} · ${if (worker.online) "Online" else "Offline"}${if (worker.maintenanceMode) " · Maintenance" else ""}",
                                        fontSize = 11.sp,
                                        color = if (worker.maintenanceMode) HordeColors.AmberText else HordeColors.TealSoft,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                HordeIconButton(
                                    tooltip = "Refresh worker metadata and messages",
                                    onClick = onRefresh,
                                ) {
                                    Icon(Icons.Outlined.Refresh, "Refresh", tint = HordeColors.TextSecondary)
                                }
                                if (canManage) {
                                    HordeIconButton(
                                        tooltip = "Edit worker settings",
                                        onClick = onEdit,
                                        modifier = Modifier.testTag("worker_inspection_edit_button"),
                                    ) {
                                        Icon(Icons.Outlined.Edit, "Edit", tint = HordeColors.TextSecondary)
                                    }
                                    HordeIconButton(
                                        tooltip = if (worker.maintenanceMode) "Resume worker from maintenance" else "Put worker in maintenance",
                                        onClick = { onToggleMaintenance(!worker.maintenanceMode) },
                                        modifier = Modifier.testTag("worker_inspection_maintenance_button"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Build,
                                            "Toggle maintenance",
                                            tint = if (worker.maintenanceMode) HordeColors.AmberText else HordeColors.TextSecondary,
                                        )
                                    }
                                    HordeIconButton(
                                        tooltip = "Delete this worker",
                                        onClick = onDelete,
                                        modifier = Modifier.testTag("worker_inspection_delete_button"),
                                    ) {
                                        Icon(Icons.Outlined.Delete, "Delete", tint = HordeColors.RoseText)
                                    }
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                        .testTag("worker_inspection_scroll_column")
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HordeToastBanner(
                        message = toastMessage,
                        onClear = onDismissToast,
                        autoDismissMillis = null,
                        showDismissButton = true,
                    )

                    // 1. Metadata & Identity
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Worker Metadata", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                            HordeOutlinedButton(
                                tooltip = "Copy worker UUID to clipboard",
                                onClick = { onCopyText("worker ID", worker.id) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Copy ID", fontSize = 11.sp)
                            }
                        }

                        DetailRow("Worker ID", worker.id, monospace = true)
                        DetailRow("Owner", worker.owner ?: "Unknown")
                        DetailRow("Bridge Agent", worker.bridgeAgent.ifBlank { "Unknown" }, monospace = true)
                        DetailRow(
                            "Team",
                            if (worker.teamId != null) "${worker.teamName ?: "Team"} (${worker.teamId})" else "None",
                            monospace = worker.teamId != null,
                        )
                        DetailRow("Info", worker.info?.ifBlank { "None" } ?: "None")

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "Online" to worker.online,
                                "Maintenance" to worker.maintenanceMode,
                                "Paused" to worker.paused,
                                "NSFW" to worker.nsfw,
                                "Trusted" to worker.trusted,
                            ).forEach { (label, value) ->
                                Surface(
                                    color = if (value) HordeColors.TealContainer else HordeColors.SubCardSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.border(
                                        1.dp,
                                        if (value) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                                        RoundedCornerShape(6.dp),
                                    ),
                                ) {
                                    Text(
                                        text = "$label: ${if (value) "Yes" else "No"}",
                                        fontSize = 11.sp,
                                        color = if (value) HordeColors.TealSoft else HordeColors.TextMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Performance", worker.performance.ifBlank { "-" }, Modifier.weight(1f))
                            StatTile("Threads", "${worker.threads}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Uptime", HordeManagementPolicy.formatDurationSeconds(worker.uptimeSeconds), Modifier.weight(1f))
                            StatTile("Fulfilled", "${worker.requestsFulfilled}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Kudos Rewards", String.format(Locale.getDefault(), "%,.0f", worker.kudosRewards), Modifier.weight(1f), valueColor = HordeColors.TealSoft)
                            StatTile("Generated Kudos", String.format(Locale.getDefault(), "%,.0f", worker.kudosGenerated), Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Uptime Kudos", "${worker.kudosUptime}", Modifier.weight(1f))
                            StatTile("Uncompleted / Bad", "${worker.uncompletedJobs} / ${worker.nonconformantReplies}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Max Pixels", worker.maxPixels?.toString() ?: "-", Modifier.weight(1f))
                            StatTile("MPsteps Gen", worker.megapixelstepsGenerated?.let { String.format(Locale.getDefault(), "%,.1f", it) } ?: "-", Modifier.weight(1f))
                        }
                        if (worker.maxLength != null || worker.maxContextLength != null || worker.tokensGenerated != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile("Max Len / Context", "${worker.maxLength ?: "-"} / ${worker.maxContextLength ?: "-"}", Modifier.weight(1f))
                                StatTile("Tokens Gen", worker.tokensGenerated?.let { String.format(Locale.getDefault(), "%,.0f", it) } ?: "-", Modifier.weight(1f))
                            }
                        }

                        val capabilities = listOfNotNull(
                            worker.img2img?.let { "img2img=$it" },
                            worker.painting?.let { "painting=$it" },
                            worker.postProcessing?.let { "post_processing=$it" },
                            worker.lora?.let { "lora=$it" },
                            worker.controlnet?.let { "controlnet=$it" },
                            worker.extendedControlnet?.let { "ext_controlnet=$it" },
                            worker.sdxlControlnet?.let { "sdxl_controlnet=$it" },
                            worker.acceptsChatJobs?.let { "chat_jobs=$it" },
                            worker.acceptsPromptJobs?.let { "prompt_jobs=$it" },
                        )
                        if (capabilities.isNotEmpty()) {
                            DetailRow("Capabilities", capabilities.joinToString(" · "), monospace = true)
                        }
                        if (worker.forms.isNotEmpty()) {
                            DetailRow("Interrogation Forms", worker.forms.joinToString(", "), monospace = true)
                        }
                        if (worker.annotationTypes.isNotEmpty()) {
                            DetailRow("Annotation Types", worker.annotationTypes.joinToString(", "), monospace = true)
                        }
                        worker.chatConfig?.let { chat ->
                            DetailRow(
                                label = "Chat Config",
                                value = "Model: ${chat.modelId} · Context: ${chat.maxContextLength ?: "-"} · MaxLen: ${chat.maxLength ?: "-"} · Temp: ${chat.toolsMaxTemperature ?: "-"} · Features: ${chat.features.joinToString(", ").ifBlank { "none" }} · Transports: ${chat.imageTransports.joinToString(", ").ifBlank { "none" }}",
                                monospace = true,
                            )
                        }
                    }

                    // 2. Loaded Models (read-only stats)
                    StudioCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Memory, null, tint = HordeColors.TealSoft)
                            Text(
                                text = "Loaded Models (${worker.models.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                            )
                        }
                        if (worker.models.isEmpty()) {
                            Text("No loaded models reported for this worker.", fontSize = 12.sp, color = HordeColors.TextMuted)
                        } else {
                            worker.models.forEach { modelName ->
                                Surface(
                                    color = HordeColors.SubCardSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                                        .testTag("worker_loaded_model_$modelName"),
                                ) {
                                    Text(
                                        text = modelName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    // 3. Worker Messages
                    StudioCard(modifier = Modifier.testTag("worker_messages_card")) {
                        Text(
                            text = "Worker Messages (${worker.messages.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        if (!canManage) {
                            Text(
                                text = "Read-only: only the worker owner or a moderator can manage, edit, or send messages to this worker.",
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                modifier = Modifier.testTag("worker_read_only_notice"),
                            )
                        } else {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val useInlineComposer = maxWidth >= 520.dp
                                val submitMessage = {
                                    val hrs = messageExpiryInput.trim().toIntOrNull()?.coerceIn(1, 720) ?: 12
                                    onPostMessage(newMessageText, hrs)
                                    newMessageText = ""
                                }
                            if (useInlineComposer) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = newMessageText,
                                        onValueChange = { newMessageText = it },
                                        label = { Text("Send message to worker") },
                                        placeholder = { Text("Command or note for bridge") },
                                        minLines = 1,
                                        maxLines = 4,
                                        modifier = Modifier.weight(1f).testTag("worker_message_input"),
                                    )
                                    OutlinedTextField(
                                        value = messageExpiryInput,
                                        onValueChange = { next ->
                                            if (next.all { it.isDigit() }) messageExpiryInput = next
                                        },
                                        label = { Text("Hrs") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.width(80.dp).testTag("worker_message_expiry_input"),
                                    )
                                    HordeIconButton(
                                        tooltip = "Post message to this worker (expiry 1–720h)",
                                        onClick = submitMessage,
                                        enabled = newMessageText.isNotBlank(),
                                        modifier = Modifier.testTag("worker_message_send_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Send, "Send worker message", tint = HordeColors.TealSoft)
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = newMessageText,
                                        onValueChange = { newMessageText = it },
                                        label = { Text("Send message to worker") },
                                        placeholder = { Text("Command or note for bridge") },
                                        minLines = 1,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth().testTag("worker_message_input"),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedTextField(
                                            value = messageExpiryInput,
                                            onValueChange = { next ->
                                                if (next.all { it.isDigit() }) messageExpiryInput = next
                                            },
                                            label = { Text("Expiry (hrs)") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.widthIn(min = 96.dp, max = 140.dp).testTag("worker_message_expiry_input"),
                                        )
                                        Spacer(Modifier.weight(1f))
                                        HordeButton(
                                            tooltip = "Post message to this worker (expiry 1–720h)",
                                            onClick = submitMessage,
                                            enabled = newMessageText.isNotBlank(),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = HordeColors.TealPrimary,
                                                contentColor = Color(0xFF020617),
                                            ),
                                            modifier = Modifier.testTag("worker_message_send_button"),
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.Send,
                                                "Send worker message",
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.size(6.dp))
                                            Text("Send", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                        }

                        if (worker.messages.isEmpty()) {
                            Text("No active messages for this worker.", fontSize = 12.sp, color = HordeColors.TextMuted)
                        } else {
                            worker.messages.forEachIndexed { index, msg ->
                                Surface(
                                    color = HordeColors.SubCardSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(8.dp))
                                        .testTag("worker_message_item_$index"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = msg.message,
                                                fontSize = 12.sp,
                                                color = HordeColors.TextPrimary,
                                                softWrap = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            val expiryLabel = when {
                                                msg.expiryHours != null && !msg.expiry.isNullOrBlank() && msg.expiry.trim().toIntOrNull() == null ->
                                                    "Expiry: ${msg.expiryHours}h (${msg.expiry})"
                                                !msg.expiry.isNullOrBlank() && msg.expiry.trim().toIntOrNull() == null ->
                                                    "Expires: ${msg.expiry}"
                                                msg.expiryHours != null ->
                                                    "Expiry: ${msg.expiryHours}h"
                                                else ->
                                                    "Expiry: Active"
                                            }
                                            Text(
                                                text = "Origin: ${msg.origin ?: "Unknown"} · $expiryLabel",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = HordeColors.TextMuted,
                                                softWrap = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        if (canManage && msg.id.isNotBlank()) {
                                            HordeIconButton(
                                                tooltip = "Delete worker message",
                                                onClick = { onDeleteMessage(msg.id) },
                                                modifier = Modifier.size(32.dp).testTag("worker_message_delete_${msg.id}"),
                                            ) {
                                                Icon(Icons.Outlined.Delete, "Delete message", tint = HordeColors.RoseText, modifier = Modifier.size(16.dp))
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
internal fun WorkerEditDialog(
    worker: HordeWorker,
    teams: List<HordeTeam>,
    onDismiss: () -> Unit,
    onSave: (
        newName: String?,
        maintenance: Boolean?,
        maintenanceMsg: String?,
        teamId: String?,
        info: String?,
    ) -> Unit,
    onRequestDelete: () -> Unit,
) {
    var nameInput by remember(worker) { mutableStateOf(worker.name) }
    var maintenanceInput by remember(worker) { mutableStateOf(worker.maintenanceMode) }
    var maintenanceMsgInput by remember(worker) { mutableStateOf("") }
    var teamIdInput by remember(worker) { mutableStateOf(worker.teamId ?: "") }
    var infoInput by remember(worker) { mutableStateOf(worker.info ?: "") }
    var teamMenuExpanded by remember { mutableStateOf(false) }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("worker_edit_dialog"),
        header = {
            Column {
                Text("Edit Worker", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                Text(worker.id, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HordeColors.TextMuted)
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Permanently delete this worker",
                onClick = onRequestDelete,
                modifier = Modifier.testTag("worker_edit_delete_button"),
            ) {
                Text("Delete", color = HordeColors.RoseText)
            }
            Spacer(Modifier.weight(1f))
            HordeTextButton(
                tooltip = "Discard worker setting changes",
                onClick = onDismiss,
            ) {
                Text("Cancel", color = HordeColors.TextMuted)
            }
            Spacer(Modifier.size(8.dp))
            HordeButton(
                tooltip = "Save changes to worker on AI Horde",
                onClick = {
                    val cleanName = if (!worker.online && nameInput.trim() != worker.name) nameInput.trim() else null
                    val cleanTeam = if (teamIdInput.trim() != (worker.teamId ?: "")) teamIdInput.trim() else null
                    val cleanInfo = if (infoInput != (worker.info ?: "")) infoInput else null
                    onSave(
                        cleanName,
                        maintenanceInput,
                        maintenanceMsgInput.trim().takeIf { it.isNotEmpty() },
                        cleanTeam,
                        cleanInfo,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                modifier = Modifier.testTag("worker_edit_save_button"),
            ) {
                Text("Save", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            val useTableLayout = maxWidth >= 520.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ResponsiveSettingRow(label = "Worker Name", useTableLayout = useTableLayout) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { if (!worker.online) nameInput = it },
                            enabled = !worker.online,
                            singleLine = true,
                            label = { Text("Name (5–100 chars)") },
                            modifier = Modifier.fillMaxWidth().testTag("worker_edit_name_input"),
                        )
                        Text(
                            text = if (worker.online) {
                                "Online workers cannot be renamed. Please stop the worker first (maintenance mode alone is not enough)."
                            } else {
                                "If you rename this offline worker, remember to update your worker configuration before restarting."
                            },
                            fontSize = 11.sp,
                            color = if (worker.online) HordeColors.RoseText else HordeColors.AmberText,
                        )
                    }
                }

                ResponsiveSettingRow(label = "Maintenance", useTableLayout = useTableLayout) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Pause jobs via maintenance mode", fontSize = 12.sp, color = HordeColors.TextSecondary)
                            Switch(
                                checked = maintenanceInput,
                                onCheckedChange = { maintenanceInput = it },
                                modifier = Modifier.testTag("worker_edit_maintenance_switch"),
                            )
                        }
                        OutlinedTextField(
                            value = maintenanceMsgInput,
                            onValueChange = { maintenanceMsgInput = it },
                            label = { Text("Maintenance Message (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("worker_edit_maintenance_msg_input"),
                        )
                    }
                }

                ResponsiveSettingRow(label = "Team Assignment", useTableLayout = useTableLayout) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box {
                            HordeOutlinedButton(
                                tooltip = "Choose an AI Horde team or clear assignment",
                                onClick = { teamMenuExpanded = true },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val currentTeamLabel = teams.firstOrNull { it.id == teamIdInput }?.name
                                    ?: if (teamIdInput.isBlank()) "No Team (Solo)" else teamIdInput
                                Text(
                                    text = currentTeamLabel,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Outlined.ArrowDropDown, null)
                            }
                            DropdownMenu(
                                expanded = teamMenuExpanded,
                                onDismissRequest = { teamMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("No Team (Leave current team)") },
                                    onClick = {
                                        teamIdInput = ""
                                        teamMenuExpanded = false
                                    },
                                )
                                teams.forEach { team ->
                                    DropdownMenuItem(
                                        text = { Text("${team.name} (${team.workerCount} workers)") },
                                        onClick = {
                                            teamIdInput = team.id
                                            teamMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = teamIdInput,
                            onValueChange = { teamIdInput = it },
                            label = { Text("Team UUID (empty to leave team)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("worker_edit_team_input"),
                        )
                    }
                }

                ResponsiveSettingRow(label = "Worker Info", useTableLayout = useTableLayout) {
                    OutlinedTextField(
                        value = infoInput,
                        onValueChange = { infoInput = it },
                        label = { Text("Public description / hardware notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("worker_edit_info_input"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResponsiveSettingRow(
    label: String,
    useTableLayout: Boolean,
    editor: @Composable () -> Unit,
) {
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
    ) {
        if (useTableLayout) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextSecondary,
                    modifier = Modifier.width(136.dp).padding(top = 8.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    editor()
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextSecondary)
                editor()
            }
        }
    }
}

@Composable
fun TeamsManagementModal(
    studio: StudioUiState,
    vm: MainViewModel,
) {
    TeamsManagementModalContent(
        teams = studio.teamsList,
        selectedTeam = studio.selectedTeamDetail,
        loading = studio.teamsLoading,
        userStats = studio.userStats,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onRefresh = vm::fetchTeams,
        onSelectTeam = vm::selectTeamDetail,
        onCreateTeam = vm::createTeam,
        onUpdateTeam = vm::updateTeam,
        onDeleteTeam = vm::deleteTeam,
        onViewTeamWorkers = { team ->
            val isOnWorkersScreen = vm.singleActivityDestination.value == ActivityDestination.WORKERS
            vm.setTeamsModalVisible(false)
            vm.prepareWorkersBrowser(
                scope = WorkerDirectoryScope.ALL_WORKERS,
                teamIdFilter = team.id,
                teamNameFilter = team.name,
                openModal = if (isOnWorkersScreen) false else true,
            )
        },
        onCopyText = vm::copyText,
        onDismiss = { vm.setTeamsModalVisible(false) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamsManagementModalContent(
    teams: List<HordeTeam>,
    selectedTeam: HordeTeam?,
    loading: Boolean,
    userStats: UserStatsSummary = UserStatsSummary(authMode = AuthMode.ANONYMOUS),
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onRefresh: () -> Unit,
    onSelectTeam: (HordeTeam?) -> Unit,
    onCreateTeam: (name: String, info: String?, onSuccess: () -> Unit) -> Unit,
    onUpdateTeam: (teamId: String, name: String?, info: String?, onSuccess: () -> Unit) -> Unit,
    onDeleteTeam: (HordeTeam) -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onDismiss: () -> Unit,
    onViewTeamWorkers: ((HordeTeam) -> Unit)? = null,
) {
    var showCreateTeamDialog by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<HordeTeam?>(null) }
    var deletingTeam by remember { mutableStateOf<HordeTeam?>(null) }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("teams_management_modal"),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Groups, null, tint = HordeColors.TealSoft)
                    Text(
                        text = if (selectedTeam != null) selectedTeam.name else "Teams (${teams.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (selectedTeam != null) {
                        HordeOutlinedButton(
                            tooltip = "Back to all teams",
                            onClick = { onSelectTeam(null) },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("All Teams", fontSize = 11.sp)
                        }
                    } else if (userStats.authMode == AuthMode.USER_KEY) {
                        HordeButton(
                            tooltip = "Create a new AI Horde team",
                            onClick = { showCreateTeamDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("teams_create_button"),
                        ) {
                            Icon(Icons.Outlined.Add, null, tint = Color(0xFF020617), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("New Team", fontSize = 11.sp, color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HordeIconButton(
                        tooltip = "Refresh teams",
                        onClick = onRefresh,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, "Refresh teams", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close teams manager",
                onClick = onDismiss,
                modifier = Modifier.testTag("teams_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        HordeToastBanner(
            message = toastMessage,
            onClear = onDismissToast,
            autoDismissMillis = null,
            showDismissButton = true,
        )

        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = HordeColors.TealPrimary,
                trackColor = HordeColors.SubCardSurface,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selectedTeam != null) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailRow("Team ID", selectedTeam.id, monospace = true)
                        DetailRow("Creator", selectedTeam.creator ?: "Unknown")
                        DetailRow("Info", selectedTeam.info ?: "No description")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Workers", "${selectedTeam.workerCount}", Modifier.weight(1f))
                            StatTile("Fulfilled", "${selectedTeam.requestsFulfilled}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Kudos", String.format(Locale.getDefault(), "%,.0f", selectedTeam.kudos), Modifier.weight(1f), valueColor = HordeColors.TealSoft)
                            StatTile("Uptime", HordeManagementPolicy.formatDurationSeconds(selectedTeam.uptimeSeconds), Modifier.weight(1f))
                        }

                        val canManageTeam = HordeManagementPolicy.isTeamOwnedByUser(selectedTeam, userStats)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HordeOutlinedButton(
                                tooltip = "Copy team UUID for worker assignment",
                                onClick = { onCopyText("team ID", selectedTeam.id) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Copy ID", fontSize = 11.sp)
                            }
                            if (onViewTeamWorkers != null) {
                                HordeOutlinedButton(
                                    tooltip = "Browse all AI Horde workers in this team",
                                    onClick = { onViewTeamWorkers(selectedTeam) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("team_view_workers_button"),
                                ) {
                                    Text("View Workers", fontSize = 11.sp)
                                }
                            }
                            if (canManageTeam) {
                                HordeOutlinedButton(
                                    tooltip = "Edit team name or info",
                                    onClick = { editingTeam = selectedTeam },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("team_edit_button"),
                                ) {
                                    Text("Edit", fontSize = 11.sp)
                                }
                                HordeTextButton(
                                    tooltip = "Delete this team",
                                    onClick = { deletingTeam = selectedTeam },
                                    modifier = Modifier.testTag("team_delete_button"),
                                ) {
                                    Text("Delete Team", fontSize = 11.sp, color = HordeColors.RoseText)
                                }
                            }
                        }
                        if (!canManageTeam) {
                            Text(
                                text = "Read-only: only the team creator (${selectedTeam.creator ?: "unknown"}) can edit or delete this team.",
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                modifier = Modifier.testTag("team_read_only_notice"),
                            )
                        }

                        if (selectedTeam.workers.isNotEmpty()) {
                            HorizontalDivider(color = HordeColors.BorderSubtle)
                            Text("Team Workers (${selectedTeam.workers.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                            selectedTeam.workers.forEach { w ->
                                Text(
                                    text = "• ${w.name} (${w.type}, ${if (w.online) "Online" else "Offline"})",
                                    fontSize = 11.sp,
                                    color = if (w.online) HordeColors.TealSoft else HordeColors.TextMuted,
                                )
                            }
                        }
                        if (selectedTeam.models.isNotEmpty()) {
                            HorizontalDivider(color = HordeColors.BorderSubtle)
                            Text("Active Models (${selectedTeam.models.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                            Text(
                                text = selectedTeam.models.joinToString(", ") { "${it.name} (${it.count})" },
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                            )
                        }
                    }
                }
            } else {
                val orderedTeams = remember(teams, userStats) {
                    HordeManagementPolicy.sortTeamsWithOwnedFirst(teams, userStats)
                }
                val ownedCount = remember(orderedTeams, userStats) {
                    orderedTeams.count { HordeManagementPolicy.isTeamOwnedByUser(it, userStats) }
                }
                val ownedTeams = remember(orderedTeams, ownedCount) { orderedTeams.take(ownedCount) }
                val otherTeams = remember(orderedTeams, ownedCount) { orderedTeams.drop(ownedCount) }

                if (ownedTeams.isNotEmpty()) {
                    Text(
                        text = "Your Teams",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TealSoft,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .testTag("teams_owned_section_header"),
                    )
                    ownedTeams.forEach { team ->
                        TeamListCard(
                            team = team,
                            isOwned = true,
                            onClick = { onSelectTeam(team) },
                        )
                    }
                    if (otherTeams.isNotEmpty()) {
                        Text(
                            text = "Other Teams",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextSecondary,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .testTag("teams_other_section_header"),
                        )
                    }
                }
                otherTeams.forEach { team ->
                    TeamListCard(
                        team = team,
                        isOwned = false,
                        onClick = { onSelectTeam(team) },
                    )
                }
                if (!loading && orderedTeams.isEmpty()) {
                    Text("No teams returned by AI Horde.", fontSize = 12.sp, color = HordeColors.TextMuted)
                }
            }
        }
    }

    if (showCreateTeamDialog) {
        TeamFormDialog(
            existingTeam = null,
            onDismiss = { showCreateTeamDialog = false },
            onSave = { name, info ->
                onCreateTeam(name, info) { showCreateTeamDialog = false }
            },
        )
    }

    editingTeam?.let { team ->
        TeamFormDialog(
            existingTeam = team,
            onDismiss = { editingTeam = null },
            onSave = { name, info ->
                onUpdateTeam(team.id, name, info) { editingTeam = null }
            },
        )
    }

    deletingTeam?.let { team ->
        ConfirmDeleteDialog(
            title = "Delete Team?",
            message = "Delete team '${team.name}' (${team.id})? Only the creator can delete a team.",
            confirmTooltip = "Confirm deleting this team",
            dismissTooltip = "Cancel team deletion",
            onConfirm = {
                onDeleteTeam(team)
                deletingTeam = null
            },
            onDismiss = { deletingTeam = null },
        )
    }
}

@Composable
private fun TeamListCard(
    team: HordeTeam,
    isOwned: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (isOwned) HordeColors.TealPrimary.copy(alpha = 0.5f) else HordeColors.BorderSubtle
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("team_card_${team.id}"),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(team.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                Text(
                    text = "${team.workerCount} workers · ${String.format(Locale.getDefault(), "%,.0f", team.kudos)} kudos · ${team.requestsFulfilled} reqs" +
                        if (isOwned) " · Owned" else "",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TealSoft,
                )
            }
            Icon(Icons.Outlined.ChevronRight, "Inspect team", tint = HordeColors.TextMuted)
        }
    }
}

@Composable
internal fun TeamFormDialog(
    existingTeam: HordeTeam?,
    onDismiss: () -> Unit,
    onSave: (name: String, info: String?) -> Unit,
) {
    var nameInput by remember(existingTeam) { mutableStateOf(existingTeam?.name ?: "") }
    var infoInput by remember(existingTeam) { mutableStateOf(existingTeam?.info ?: "") }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 520.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("team_form_dialog"),
        header = {
            Text(
                text = if (existingTeam == null) "Create Team" else "Edit Team",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
        },
        footer = {
            HordeTextButton(tooltip = "Cancel team changes", onClick = onDismiss) {
                Text("Cancel", color = HordeColors.TextMuted)
            }
            Spacer(Modifier.size(8.dp))
            HordeButton(
                tooltip = if (existingTeam == null) "Create new team on AI Horde" else "Save team updates",
                onClick = { onSave(nameInput, infoInput) },
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                modifier = Modifier.testTag("team_form_save_button"),
            ) {
                Text(if (existingTeam == null) "Create" else "Save", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            label = { Text("Team Name (3–100 chars)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("team_name_input"),
        )
        OutlinedTextField(
            value = infoInput,
            onValueChange = { infoInput = it },
            label = { Text("Team Info (optional, 3–1000 chars)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("team_info_input"),
        )
    }
}
