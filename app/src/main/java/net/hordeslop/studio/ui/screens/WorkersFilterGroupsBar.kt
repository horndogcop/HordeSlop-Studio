package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.domain.WorkerFilterChip
import net.hordeslop.studio.domain.WorkerTypeFilter
import net.hordeslop.studio.ui.theme.HordeColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkersFilterGroupsBar(
    authMode: AuthMode,
    selectedScope: WorkerDirectoryScope,
    selectedTypeFilter: WorkerTypeFilter,
    selectedFilter: WorkerFilterChip,
    onSelectScope: (WorkerDirectoryScope) -> Unit,
    onSelectTypeFilter: (WorkerTypeFilter) -> Unit,
    onSelectFilter: (WorkerFilterChip) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("worker_filters_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        WorkerFilterGroup(testTag = "worker_scope_group") {
            WorkerDirectoryScope.entries.forEach { scope ->
                val scopeTag = if (scope == WorkerDirectoryScope.ALL_WORKERS) {
                    "worker_scope_all"
                } else {
                    "worker_scope_my"
                }
                val label = if (scope == WorkerDirectoryScope.MY_WORKERS && authMode != AuthMode.USER_KEY) {
                    "${scope.label} (Key)"
                } else {
                    scope.label
                }
                WorkerFilterChipItem(
                    selected = selectedScope == scope,
                    label = label,
                    testTag = scopeTag,
                    onClick = { onSelectScope(scope) },
                )
            }
        }

        WorkerFilterGroup(testTag = "worker_type_group") {
            WorkerTypeFilter.entries.forEach { typeChip ->
                WorkerFilterChipItem(
                    selected = selectedTypeFilter == typeChip,
                    label = typeChip.label,
                    testTag = "worker_type_${typeChip.name.lowercase()}",
                    onClick = { onSelectTypeFilter(typeChip) },
                )
            }
        }

        WorkerFilterGroup(testTag = "worker_status_group") {
            WorkerFilterChip.entries.forEach { chip ->
                WorkerFilterChipItem(
                    selected = selectedFilter == chip,
                    label = chip.label,
                    testTag = "worker_filter_${chip.name.lowercase()}",
                    onClick = { onSelectFilter(chip) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkerFilterGroup(
    testTag: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
            .testTag(testTag),
    ) {
        FlowRow(
            // FilterChip's 48.dp touch target already includes 8.dp vertical padding around the 32.dp pill.
            modifier = Modifier.padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun WorkerFilterChipItem(
    selected: Boolean,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = HordeColors.TealContainer,
            selectedLabelColor = HordeColors.TealSoft,
            labelColor = HordeColors.TextSecondary,
        ),
        modifier = Modifier.testTag(testTag),
    )
}
