package net.hordeslop.studio.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.data.storage.ImageRelinkOutcome
import net.hordeslop.studio.data.storage.ImageRelinkProgress
import net.hordeslop.studio.domain.ImageFileConventions
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.StatTile
import net.hordeslop.studio.ui.theme.HordeColors

object ResolveMissingImagesTestTags {
    const val MODAL = "resolve_images_modal"
    const val PICK_FOLDER_BUTTON = "resolve_images_pick_folder_button"
    const val CLEAR_FOLDER_BUTTON = "resolve_images_clear_folder_button"
    const val IMPORT_UNTRACKED_CHECKBOX_ROW = "resolve_images_import_untracked_row"
    const val IMPORT_UNTRACKED_CHECKBOX = "resolve_images_import_untracked_checkbox"
    const val PREFIX_INPUT = "resolve_images_prefix_input"
    const val PREFIX_NOTE = "resolve_images_prefix_note"
    const val PROGRESS_CARD = "resolve_images_progress_card"
    const val PROGRESS_BAR = "resolve_images_progress_bar"
    const val CANCEL_BUTTON = "resolve_images_cancel_button"
    const val SUMMARY_CARD = "resolve_images_summary_card"
    const val PERMISSION_PROMPT = "resolve_images_permission_prompt"
    const val GRANT_PERMISSION_BUTTON = "resolve_images_grant_permission_button"
    const val SCAN_BUTTON = "resolve_images_scan_button"
    const val CLOSE_BUTTON = "resolve_images_close_button"
}

data class ImageRelinkUiState(
    val isScanning: Boolean = false,
    val progress: ImageRelinkProgress = ImageRelinkProgress(),
    val lastOutcome: ImageRelinkOutcome? = null,
    val permissionPromptMessage: String? = null,
    val lastTriggerWasImport: Boolean = false,
)

internal fun buildImageRelinkPermissionMessage(
    outcome: ImageRelinkOutcome,
): String? {
    if (outcome !is ImageRelinkOutcome.NeedsDirectoryPermission) return null
    if (outcome.summary.stillMissingCount <= 0) return null
    val labels = outcome.missingTargets
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ") { it.destinationLabel }
        ?: return null
    return "Grant folder access in Storage Settings → Resolve missing images to scan $labels."
}

internal fun buildImageRelinkToastMessage(
    outcome: ImageRelinkOutcome,
    permissionMessage: String?,
    fromImport: Boolean,
    importSummaryPrefix: String? = null,
): String? {
    val summary = outcome.summary
    val relinkNote = when {
        permissionMessage != null && summary.stillMissingCount > 0 ->
            "Relinked ${summary.relinkedCount}, ${summary.stillMissingCount} still missing. $permissionMessage"
        fromImport && (summary.relinkedCount > 0 || summary.stillMissingCount > 0) ->
            "Post-import relink: ${summary.relinkedCount} relinked, ${summary.stillMissingCount} still missing"
        !fromImport ->
            "Scan complete: ${summary.relinkedCount} relinked, ${summary.importedCount} imported, ${summary.skippedCount} skipped, ${summary.stillMissingCount} missing"
        else -> null
    }
    return if (fromImport && !importSummaryPrefix.isNullOrBlank() && relinkNote != null) {
        "$importSummaryPrefix • $relinkNote"
    } else {
        relinkNote
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResolveMissingImagesModal(
    state: ImageRelinkUiState,
    selectedFolderUri: Uri?,
    selectedFolderLabel: String?,
    onPickFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onStartScan: (folderUri: Uri?, folderLabel: String?, filenamePrefix: String, importUntracked: Boolean) -> Unit,
    onCancelScan: () -> Unit,
    onDismiss: () -> Unit,
    onGrantFolderAccess: ((filenamePrefix: String, importUntracked: Boolean) -> Unit)? = null,
) {
    var filenamePrefix by rememberSaveable { mutableStateOf(ImageFileConventions.SAVED_IMAGE_FILE_PREFIX) }
    var importUntracked by rememberSaveable { mutableStateOf(false) }

    val outcome = state.lastOutcome
    val missingTargets = (outcome as? ImageRelinkOutcome.NeedsDirectoryPermission)?.missingTargets.orEmpty()

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag(ResolveMissingImagesTestTags.MODAL),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ImageSearch,
                    contentDescription = null,
                    tint = HordeColors.TealSoft,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Resolve missing images",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                HordeIconButton(
                    tooltip = "Close resolve missing images dialog",
                    onClick = onDismiss,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = HordeColors.TextMuted,
                    )
                }
            }
        },
        footer = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HordeTextButton(
                    tooltip = "Close resolve missing images dialog",
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(ResolveMissingImagesTestTags.CLOSE_BUTTON),
                ) {
                    Text("Close", color = HordeColors.TextSecondary)
                }
                if (state.isScanning) {
                    HordeOutlinedButton(
                        tooltip = "Cancel the running image scan",
                        onClick = onCancelScan,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(ResolveMissingImagesTestTags.CANCEL_BUTTON),
                    ) {
                        Text("Cancel", color = HordeColors.RoseText)
                    }
                } else {
                    HordeButton(
                        tooltip = "Scan selected folder and relink missing images using embedded metadata",
                        onClick = {
                            onStartScan(
                                selectedFolderUri,
                                selectedFolderLabel,
                                filenamePrefix,
                                importUntracked,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(ResolveMissingImagesTestTags.SCAN_BUTTON),
                    ) {
                        Text(
                            text = "Scan now",
                            color = HordeColors.OnPrimaryInk,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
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
            Text(
                text = "Scans a folder off the main thread for saved HordeSlop images and relinks missing database entries using embedded generation metadata. No broad storage permissions are requested.",
                fontSize = 12.sp,
                color = HordeColors.TextMuted,
            )

            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Scan folder",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    Text(
                        text = if (selectedFolderUri != null) {
                            selectedFolderLabel ?: "Selected folder"
                        } else {
                            "Default storage folders (configured destination + App Storage/images)"
                        },
                        fontSize = 12.sp,
                        color = HordeColors.TextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HordeOutlinedButton(
                            tooltip = "Choose a folder to scan via Android's document tree picker",
                            onClick = onPickFolder,
                            enabled = !state.isScanning,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(ResolveMissingImagesTestTags.PICK_FOLDER_BUTTON),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = HordeColors.TealSoft,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(if (selectedFolderUri != null) "Change folder" else "Choose folder")
                        }
                        if (selectedFolderUri != null) {
                            HordeTextButton(
                                tooltip = "Reset scan target back to default storage folders",
                                onClick = onClearFolder,
                                enabled = !state.isScanning,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(ResolveMissingImagesTestTags.CLEAR_FOLDER_BUTTON),
                            ) {
                                Text("Use default", color = HordeColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = filenamePrefix,
                onValueChange = { filenamePrefix = it },
                enabled = !state.isScanning,
                singleLine = true,
                label = { Text("Filename prefix filter") },
                supportingText = {
                    Text(
                        text = "Temporary share files (hordeslop_share_*) are always excluded.",
                        fontSize = 11.sp,
                        color = HordeColors.TextMuted,
                        modifier = Modifier.testTag(ResolveMissingImagesTestTags.PREFIX_NOTE),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ResolveMissingImagesTestTags.PREFIX_INPUT),
            )

            HordeTooltipBox(tooltip = "Also add matching images that do not have a database row yet") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(HordeColors.SubCardSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .clickable(enabled = !state.isScanning) { importUntracked = !importUntracked }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag(ResolveMissingImagesTestTags.IMPORT_UNTRACKED_CHECKBOX_ROW),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = importUntracked,
                        onCheckedChange = { if (!state.isScanning) importUntracked = it },
                        enabled = !state.isScanning,
                        modifier = Modifier.testTag(ResolveMissingImagesTestTags.IMPORT_UNTRACKED_CHECKBOX),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import images not in database",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = HordeColors.TextPrimary,
                        )
                        Text(
                            text = "Off by default. Preserves embedded creation timestamps when available.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )
                    }
                }
            }

            if (state.isScanning) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.TealPrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .testTag(ResolveMissingImagesTestTags.PROGRESS_CARD),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val progress = state.progress
                        Text(
                            text = if (progress.totalCandidates > 0) {
                                "Scanning ${progress.scannedCount} / ${progress.totalCandidates}..."
                            } else {
                                "Preparing scan..."
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        if (progress.totalCandidates > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    (progress.scannedCount.toFloat() / progress.totalCandidates.toFloat())
                                        .coerceIn(0f, 1f)
                                },
                                color = HordeColors.TealPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(ResolveMissingImagesTestTags.PROGRESS_BAR),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = HordeColors.TealPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(ResolveMissingImagesTestTags.PROGRESS_BAR),
                            )
                        }
                        Text(
                            text = "Relinked: ${progress.relinkedCount} • Imported: ${progress.importedCount} • Skipped: ${progress.skippedCount}",
                            fontSize = 11.sp,
                            color = HordeColors.TextSecondary,
                        )
                        progress.currentFileName?.takeIf { it.isNotBlank() }?.let { fileName ->
                            Text(
                                text = fileName,
                                fontSize = 11.sp,
                                color = HordeColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            val showPermissionPrompt = !state.isScanning && (
                !state.permissionPromptMessage.isNullOrBlank() ||
                    (missingTargets.isNotEmpty() && (outcome?.summary?.stillMissingCount ?: 0) > 0)
                )
            if (showPermissionPrompt) {
                Surface(
                    color = HordeColors.AmberZone.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .testTag(ResolveMissingImagesTestTags.PERMISSION_PROMPT),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = HordeColors.AmberText,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Folder access needed",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.AmberText,
                            )
                        }
                        val missingLabels = missingTargets.joinToString(", ") { it.destinationLabel }
                        Text(
                            text = state.permissionPromptMessage
                                ?: "Select the folder containing your images to finish scanning: $missingLabels",
                            fontSize = 12.sp,
                            color = HordeColors.TextSecondary,
                        )
                        HordeOutlinedButton(
                            tooltip = "Open folder picker to grant access via Storage Access Framework",
                            onClick = {
                                if (onGrantFolderAccess != null) {
                                    onGrantFolderAccess(filenamePrefix, importUntracked)
                                } else {
                                    onPickFolder()
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(ResolveMissingImagesTestTags.GRANT_PERMISSION_BUTTON),
                        ) {
                            Text("Grant folder access", color = HordeColors.AmberText)
                        }
                    }
                }
            }

            if (!state.isScanning && outcome != null) {
                val summary = outcome.summary
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .testTag(ResolveMissingImagesTestTags.SUMMARY_CARD),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (state.lastTriggerWasImport) "Last scan summary (after import)" else "Scan summary",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatTile("Relinked", "${summary.relinkedCount}", Modifier.weight(1f), valueColor = HordeColors.TealSoft)
                            StatTile("Imported", "${summary.importedCount}", Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatTile("Skipped", "${summary.skippedCount}", Modifier.weight(1f))
                            StatTile(
                                label = "Still missing",
                                value = "${summary.stillMissingCount}",
                                modifier = Modifier.weight(1f),
                                valueColor = if (summary.stillMissingCount > 0) HordeColors.AmberText else HordeColors.TextPrimary,
                            )
                        }
                        if (summary.errorCount > 0) {
                            Text(
                                text = "Errors: ${summary.errorCount} file(s) could not be parsed.",
                                fontSize = 11.sp,
                                color = HordeColors.RoseText,
                            )
                        }
                    }
                }
            }
        }
    }
}
