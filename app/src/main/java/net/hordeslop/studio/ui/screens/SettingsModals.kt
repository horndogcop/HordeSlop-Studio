package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.R
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.RadioButton
import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppStorageVolumeOption
import net.hordeslop.studio.data.local.AppStorageVolumes
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import net.hordeslop.studio.data.remote.StylesRepositoryNames as RepositoryNames
import net.hordeslop.studio.domain.ActiveSharedKeyStatus
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.ui.components.PasswordApiKeyKeyboardOptions
import net.hordeslop.studio.ui.components.passwordAutofill
import androidx.compose.material3.minimumInteractiveComponentSize
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.domain.NavItemStyle
import net.hordeslop.studio.domain.ModelBaselineKind
import net.hordeslop.studio.domain.NavigationBarPolicy
import net.hordeslop.studio.domain.UserModelPreset
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.SecretFieldTrailingActions
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
internal fun AddEditStylesRepoDialog(
    isAdd: Boolean,
    draftRepoName: String,
    onDraftRepoNameChange: (String) -> Unit,
    draftRepoUrl: String,
    onDraftRepoUrlChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val suggestedName = if (draftRepoUrl.isNotBlank()) RepositoryNames.suggestName(draftRepoUrl) else ""
    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        header = {
            Text(
                if (isAdd) "Add Styles Repo" else "Edit Styles Repo",
                color = HordeColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        footer = {
            HordeOutlinedButton(tooltip = "Discard changes", onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Save styles repository URL",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = onSave,
            ) {
                Text("Save", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Enter a GitHub repository URL or raw styles.json URL.",
                fontSize = 12.sp,
                color = HordeColors.TextSecondary,
            )
            OutlinedTextField(
                value = draftRepoName,
                onValueChange = onDraftRepoNameChange,
                singleLine = true,
                label = { Text("Repository name (optional)") },
                placeholder = {
                    Text(
                        if (suggestedName.isNotEmpty()) {
                            "Leave blank for $suggestedName"
                        } else {
                            "Leave blank to derive a name"
                        },
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SettingsTestTags.STYLES_REPO_NAME_INPUT),
            )
            OutlinedTextField(
                value = draftRepoUrl,
                onValueChange = onDraftRepoUrlChange,
                singleLine = true,
                placeholder = { Text("https://github.com/...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SettingsTestTags.STYLES_REPO_URL_INPUT),
            )
        }
    }
}

@Composable
internal fun ExportDatabaseDialog(
    includeApiKeys: Boolean,
    onIncludeApiKeysChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirmExport: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        modifier = Modifier.testTag(SettingsTestTags.DB_EXPORT_DIALOG),
        title = { Text("Export Database Backup", color = HordeColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Create a JSON backup of prompt history, favorites, model defaults, gallery records, and portable settings. Automated cloud backups exclude your API keys by default.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .testTag(SettingsTestTags.DB_EXPORT_WARNING_BANNER),
                ) {
                    Text(
                        text = if (includeApiKeys) {
                            "WARNING: Your AI Horde and Civitai API keys will be written in plain text inside this JSON file. Store and share it carefully."
                        } else {
                            "Security notice: Exported backups are unencrypted JSON. API keys are excluded by default so credentials are not exposed if this file is shared or synced."
                        },
                        fontSize = 11.sp,
                        color = HordeColors.AmberText,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onIncludeApiKeysChange(!includeApiKeys) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = includeApiKeys,
                        onCheckedChange = onIncludeApiKeysChange,
                        modifier = Modifier.testTag(SettingsTestTags.DB_EXPORT_INCLUDE_API_KEYS_CHECKBOX),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Include API keys (AI Horde & Civitai)",
                            fontSize = 12.sp,
                            color = HordeColors.TextPrimary,
                        )
                        Text(
                            "Not recommended unless migrating credentials to a trusted device.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )
                    }
                }
            }
        },
        dismissButton = {
            HordeOutlinedButton(tooltip = "Cancel database export", onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            HordeButton(
                tooltip = "Choose destination file for database backup",
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (includeApiKeys) HordeColors.AmberZone else HordeColors.TealPrimary,
                ),
                onClick = onConfirmExport,
                modifier = Modifier.testTag(SettingsTestTags.DB_EXPORT_CONFIRM_BUTTON),
            ) {
                Text("Export", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
internal fun ImportDatabaseDialog(
    replaceExistingOnImport: Boolean,
    onReplaceExistingChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirmImport: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("Import Database", color = HordeColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Restore history, favorites, model defaults, gallery records, and settings from the selected backup. API keys on this device are kept unless the backup explicitly includes them.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReplaceExistingChange(!replaceExistingOnImport) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = replaceExistingOnImport,
                        onCheckedChange = onReplaceExistingChange,
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Replace existing data", fontSize = 12.sp, color = HordeColors.TextPrimary)
                        Text(
                            "Unchecked merges backup entries with existing records.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )
                    }
                }
            }
        },
        dismissButton = {
            HordeOutlinedButton(tooltip = "Cancel database import", onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            HordeButton(
                tooltip = "Restore database from selected backup",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = onConfirmImport,
            ) {
                Text("Import", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
internal fun LauncherIconPreview(
    choice: LauncherIconChoice,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    when (choice) {
        LauncherIconChoice.ROBOT_PLACEHOLDER -> {
            Icon(
                imageVector = Icons.Outlined.Android,
                contentDescription = null,
                tint = HordeColors.TealSoft,
                modifier = modifier.size(size),
            )
        }
        LauncherIconChoice.HORDE_HAIDRA -> {
            AsyncImage(
                model = R.drawable.ic_haidra_logo,
                contentDescription = "Haidra Logo",
                contentScale = ContentScale.Fit,
                modifier = modifier.size(size),
            )
        }
        else -> {
            val (bgRes, fgRes) = when (choice) {
                LauncherIconChoice.CRYSTAL_ORB -> R.drawable.ic_launcher_crystal_orb_bg to R.drawable.ic_launcher_crystal_orb
                LauncherIconChoice.SLIME_CUBE -> R.drawable.ic_launcher_slime_cube_bg to R.drawable.ic_launcher_slime_cube
                LauncherIconChoice.SLIME_PENCIL -> R.drawable.ic_launcher_slime_pencil_bg to R.drawable.ic_launcher_slime_pencil
                LauncherIconChoice.SKULL_BUCKET -> R.drawable.ic_launcher_skull_bucket_bg to R.drawable.ic_launcher_skull_bucket
                LauncherIconChoice.SLIME_MOUNTAIN -> R.drawable.ic_launcher_slime_mountain_bg to R.drawable.ic_launcher_slime_mountain
                LauncherIconChoice.SLIME_CAMERA -> R.drawable.ic_launcher_slime_camera_bg to R.drawable.ic_launcher_slime_camera
                LauncherIconChoice.RAINBOW_CLOUD -> R.drawable.ic_launcher_rainbow_cloud_bg to R.drawable.ic_launcher_rainbow_cloud
                LauncherIconChoice.SUNSET_GEAR -> R.drawable.ic_launcher_sunset_gear_bg to R.drawable.ic_launcher_sunset_gear
                LauncherIconChoice.PAINT_FRAME -> R.drawable.ic_launcher_paint_frame_bg to R.drawable.ic_launcher_paint_frame
                LauncherIconChoice.MAGIC_CAULDRON -> R.drawable.ic_launcher_magic_cauldron_bg to R.drawable.ic_launcher_magic_cauldron
                LauncherIconChoice.ROBOT_PLACEHOLDER,
                LauncherIconChoice.HORDE_HAIDRA -> return
            }
            val shape = RoundedCornerShape(size * 0.24f)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .border(0.5.dp, HordeColors.BorderSubtle, shape),
            ) {
                Image(
                    painter = painterResource(bgRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Image(
                    painter = painterResource(fgRes),
                    contentDescription = choice.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = 1.45f, scaleY = 1.45f),
                )
            }
        }
    }
}

@Composable
internal fun LauncherIconDialog(
    selectedChoice: LauncherIconChoice,
    onSelectChoice: (LauncherIconChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = LauncherIconChoice.entries.chunked(3)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("App Icon", color = HordeColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                ) {
                    Text(
                        "HordeSlop Studio is not affiliated with AI Horde or Haidra.",
                        fontSize = 12.sp,
                        color = HordeColors.AmberText,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                rows.forEach { rowChoices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowChoices.forEach { choice ->
                            val selected = selectedChoice == choice
                            HordeTooltipBox(
                                tooltip = "Use ${choice.displayName} launcher icon",
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    color = HordeColors.SubCardSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("launcher_icon_option_${choice.storageKey}")
                                        .border(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onSelectChoice(choice) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        LauncherIconPreview(choice = choice, size = 40.dp)
                                        Text(
                                            text = choice.displayName,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = HordeColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = choice.subtitle,
                                            fontSize = 10.sp,
                                            color = HordeColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            HordeTextButton(tooltip = "Close app icon picker", onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
internal fun OssLicensesDialog(
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("Open Source Licenses", color = HordeColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val aboutVersionTitle = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
                    "HordeSlop Studio v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODENAME})"
                } else {
                    "HordeSlop Studio v${BuildConfig.VERSION_NAME}"
                }
                Text(
                    "$aboutVersionTitle · Licensed under Apache-2.0 / Unlicense.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
                HordeConstants.OSS_CREDITS.forEach { lib ->
                    HordeTooltipBox(tooltip = "Open ${lib.name} license page") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(lib.url) }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(lib.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = HordeColors.TextPrimary)
                                Text(lib.license, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = HordeColors.TextMuted)
                            }
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = HordeColors.TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider(color = HordeColors.BorderSubtle)
                }
            }
        },
        confirmButton = {
            HordeTextButton(tooltip = "Close open source licenses", onClick = onDismiss) { Text("Close") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PrivacyLegalDialog(
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("Privacy & Legal", color = HordeColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Nothing is saved or collected by the developer; prompts, keys, and images stay on your device and the server you use.",
                        fontSize = 12.sp,
                        color = HordeColors.TextSecondary,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("AI Horde Privacy Policy", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                        Text(
                            "Last updated 18 Mar 2024. Explains personal data handling, API key authentication, temporary prompt/image transit through volunteer workers, and privacy rights.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )
                        HordeTooltipBox(tooltip = "Open AI Horde privacy policy in browser") {
                            Text(
                                "aihorde.net/privacy",
                                fontSize = 11.sp,
                                color = HordeColors.TealSoft,
                                modifier = Modifier.clickable { onOpenUrl("https://aihorde.net/privacy") },
                            )
                        }
                    }
                }

                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("AI Horde Terms and Conditions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                        Text(
                            "Last updated 07 Jan 2023. Sets rules for using AI Horde services, prohibited content restrictions, and volunteer network availability without warranty.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )
                        HordeTooltipBox(tooltip = "Open AI Horde terms and conditions in browser") {
                            Text(
                                "aihorde.net/terms",
                                fontSize = 11.sp,
                                color = HordeColors.TealSoft,
                                modifier = Modifier.clickable { onOpenUrl("https://aihorde.net/terms") },
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HordeOutlinedButton(
                        tooltip = "Open aihorde.net in browser",
                        onClick = { onOpenUrl("https://aihorde.net") },
                    ) { Text("aihorde.net", fontSize = 11.sp) }
                    HordeOutlinedButton(
                        tooltip = "Open haidra.net in browser",
                        onClick = { onOpenUrl("https://haidra.net") },
                    ) { Text("haidra.net", fontSize = 11.sp) }
                    HordeOutlinedButton(
                        tooltip = "Open HordeSlop Studio repository in browser",
                        onClick = { onOpenUrl(BuildConfig.REPO_URL) },
                    ) { Text("Source Code", fontSize = 11.sp) }
                }
            }
        },
        confirmButton = {
            HordeTextButton(tooltip = "Close privacy & legal info", onClick = onDismiss) { Text("Close") }
        },
    )
}


@Composable
internal fun SharedKeySettingsDialog(
    status: ActiveSharedKeyStatus,
    onSaveKey: (String, () -> Unit) -> Unit,
    onClearKey: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetAutoOverflow: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onEnableEmbeddedKey: () -> Unit = {},
    onInspectOwner: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    // Write-only field: never populated with or allowed to reveal an existing shared key.
    var draftKey by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        modifier = Modifier.testTag(SettingsTestTags.SHARED_KEY_DIALOG),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    tint = if (status.isActiveForGeneration) HordeColors.TealSoft else HordeColors.TextMuted,
                )
                Text(
                    text = "Shared Key",
                    color = HordeColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (status.hasUserSharedKey || status.isActiveForGeneration) {
                    HordeTooltipBox(tooltip = "Refresh shared key metadata") {
                        androidx.compose.material3.IconButton(
                            onClick = onRefresh,
                            enabled = !status.isValidating,
                            modifier = Modifier.size(SettingsLayoutSpec.MinTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh shared key metadata",
                                tint = HordeColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Use a shared key for image generations alongside your personal API key or anonymous access. Account, worker, and kudos actions always stay on your personal key. Entered keys are write-only and cannot be viewed again.",
                    fontSize = 12.sp,
                    color = HordeColors.TextMuted,
                )

                if (!status.isOfficialEndpoint) {
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.AmberText.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    ) {
                        Text(
                            text = "Shared key checks and routing only apply on the official AI Horde server (aihorde.net).",
                            fontSize = 12.sp,
                            color = HordeColors.AmberText,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                status.metadata?.let { meta ->
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = meta.displayName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TextPrimary,
                            )
                            val ownerRaw = meta.username.trim().takeIf { it.isNotEmpty() }
                            val ownerId = ownerRaw?.let { HordeManagementPolicy.parseUserIdLookupQuery(it) }
                            if (ownerRaw != null && ownerId != null && onInspectOwner != null) {
                                HordeTooltipBox(tooltip = "Inspect profile for $ownerRaw") {
                                    Text(
                                        text = "Owner: ${meta.displayOwner}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HordeColors.TealSoft,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(
                                                role = Role.Button,
                                                onClickLabel = "Inspect profile for $ownerRaw",
                                                onClick = { onInspectOwner(ownerRaw) },
                                            )
                                            .padding(vertical = 4.dp)
                                            .testTag("shared_key_dialog_owner_lookup_button"),
                                    )
                                }
                            } else {
                                Text(
                                    text = "Owner: ${meta.displayOwner}",
                                    fontSize = 12.sp,
                                    color = HordeColors.TextSecondary,
                                )
                            }
                            Text(
                                text = "Remaining kudos: ${meta.remainingKudosDisplay()}",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = HordeColors.TealSoft,
                            )
                            meta.limitationSummaryLines().forEach { line ->
                                Text(
                                    text = line,
                                    fontSize = 11.sp,
                                    color = HordeColors.TextMuted,
                                )
                            }
                            if (status.isEmbeddedActive) {
                                status.embeddedLimits?.summaryLines(status.embeddedUsesCount)?.forEach { line ->
                                    Text(
                                        text = line,
                                        fontSize = 11.sp,
                                        color = HordeColors.AmberText,
                                    )
                                }
                            }
                        }
                    }
                }

                if (status.isValidating) {
                    Text(
                        text = "Validating shared key…",
                        fontSize = 12.sp,
                        color = HordeColors.TealSoft,
                    )
                }

                status.lastValidationError?.let { err ->
                    Text(
                        text = err,
                        fontSize = 11.sp,
                        color = HordeColors.AmberText,
                    )
                }

                if (status.hasBundledEmbeddedKey &&
                    !status.hasUserSharedKey &&
                    !status.isEmbeddedActive &&
                    !status.embeddedRemoved &&
                    status.isOfficialEndpoint
                ) {
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.TealPrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Included Shared Key Available",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HordeColors.TealSoft,
                            )
                            Text(
                                text = "This build includes a limited-use shared key for trying image generations without spending your own kudos.",
                                fontSize = 11.sp,
                                color = HordeColors.TextSecondary,
                            )
                            HordeOutlinedButton(
                                tooltip = "Enable the limited-use shared key included with this build",
                                onClick = onEnableEmbeddedKey,
                                enabled = !status.isValidating,
                                modifier = Modifier.testTag(SettingsTestTags.SHARED_KEY_USE_EMBEDDED_BUTTON),
                            ) {
                                Text("Use Included Shared Key", fontSize = 12.sp)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = draftKey,
                    onValueChange = { draftKey = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .passwordAutofill(onFill = { draftKey = it })
                        .testTag(SettingsTestTags.SHARED_KEY_INPUT),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = PasswordApiKeyKeyboardOptions,
                    label = { Text(if (status.hasUserSharedKey) "Replace shared key (write-only)" else "Enter shared key") },
                    placeholder = { Text("Paste shared key ID…", fontSize = 12.sp) },
                    trailingIcon = {
                        SecretFieldTrailingActions(
                            secretVisible = false,
                            onPaste = { draftKey = it },
                            onToggleVisibility = null,
                            pasteTestTag = SettingsTestTags.SHARED_KEY_INPUT_PASTE_BUTTON,
                        )
                    },
                )

                HorizontalDivider(color = HordeColors.BorderSubtle)

                SettingsToggleRow(
                    title = "Use shared key for generation",
                    subtitle = "When disabled, generations use your personal or anonymous key.",
                    checked = status.enabled,
                    onCheckedChange = onSetEnabled,
                    rowTestTag = SettingsTestTags.SHARED_KEY_ENABLED_TOGGLE,
                )

                SettingsToggleRow(
                    title = "Auto-overflow to personal/anonymous",
                    subtitle = "Off by default. Holds requests that exceed shared key limits locally instead of spending personal kudos.",
                    checked = status.autoOverflow,
                    onCheckedChange = onSetAutoOverflow,
                    rowTestTag = SettingsTestTags.SHARED_KEY_AUTO_OVERFLOW_TOGGLE,
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status.hasUserSharedKey) {
                    HordeOutlinedButton(
                        tooltip = "Remove the stored shared key",
                        onClick = onClearKey,
                        modifier = Modifier.testTag(SettingsTestTags.SHARED_KEY_CLEAR_BUTTON),
                    ) {
                        Text("Clear", color = HordeColors.RoseText)
                    }
                }
                HordeButton(
                    tooltip = "Validate and save shared key",
                    onClick = {
                        val toSave = draftKey.trim()
                        if (toSave.isNotEmpty()) {
                            onSaveKey(toSave) { draftKey = "" }
                        }
                    },
                    enabled = draftKey.trim().isNotEmpty() && !status.isValidating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HordeColors.TealPrimary,
                        contentColor = HordeColors.BgCanvas,
                    ),
                    modifier = Modifier.testTag(SettingsTestTags.SHARED_KEY_SAVE_BUTTON),
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            HordeTextButton(tooltip = "Close dialog", onClick = onDismiss) {
                Text("Close", color = HordeColors.TextSecondary)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NavigationCustomizationDialog(
    selectedDestinations: List<ActivityDestination>,
    selectedItemStyle: NavItemStyle,
    onDestinationsChange: (List<ActivityDestination>) -> Unit,
    onItemStyleChange: (NavItemStyle) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val normalized = NavigationBarPolicy.normalizeDestinations(selectedDestinations)
    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        minVerticalMargin = 28.dp,
        modifier = Modifier.testTag(SettingsTestTags.NAV_CUSTOMIZE_DIALOG),
        header = {
            Text(
                text = "Customize Navigation",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
        },
        footer = {
            HordeTextButton(
                tooltip = "Restore default navigation items and style",
                onClick = onResetDefaults,
                modifier = Modifier.testTag(SettingsTestTags.NAV_CUSTOMIZE_RESET_BUTTON),
            ) {
                Text("Reset", color = HordeColors.TextSecondary)
            }
            HordeTextButton(
                tooltip = "Close navigation customization",
                onClick = onDismiss,
                modifier = Modifier.testTag(SettingsTestTags.NAV_CUSTOMIZE_DONE_BUTTON),
            ) {
                Text("Done", color = HordeColors.TealSoft)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Display style",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NavItemStyle.entries.forEach { style ->
                    ToggleChipButton(
                        text = style.label,
                        selected = selectedItemStyle == style,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(SettingsTestTags.navItemStyleChip(style)),
                        onClick = { onItemStyleChange(style) },
                    )
                }
            }
            HorizontalDivider(color = HordeColors.BorderSubtle)
            Text(
                text = "Visible destinations",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = HordeColors.TextPrimary,
            )
            Text(
                text = "Keep at least one of Home or Settings enabled so you can always access settings.",
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
            )
            NavigationBarPolicy.CUSTOMIZABLE_DESTINATIONS.forEach { dest ->
                val checked = dest in normalized
                val removable = NavigationBarPolicy.canRemove(normalized, dest)
                val toggleEnabled = !checked || removable
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = checked,
                            enabled = toggleEnabled,
                            role = Role.Checkbox,
                            onValueChange = {
                                onDestinationsChange(NavigationBarPolicy.toggle(normalized, dest))
                            },
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag(SettingsTestTags.navDestinationToggle(dest)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = checked,
                        enabled = toggleEnabled,
                        onCheckedChange = null,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dest.label,
                            fontSize = 13.sp,
                            color = if (toggleEnabled) HordeColors.TextPrimary else HordeColors.TextMuted,
                        )
                        if (!toggleEnabled) {
                            Text(
                                text = "Required: keep Home or Settings enabled",
                                fontSize = 10.sp,
                                color = HordeColors.AmberText,
                            )
                        } else if (dest !in NavigationBarPolicy.DEFAULT_DESTINATIONS) {
                            Text(
                                text = "Optional tool",
                                fontSize = 10.sp,
                                color = HordeColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
internal fun CategoryAndModelPresetsDialog(
    categoryPresets: Map<ModelBaselineKind, UserModelPreset>,
    modelPresets: Map<String, UserModelPreset>,
    onSaveCategoryPreset: (ModelBaselineKind) -> Unit,
    onResetCategoryPreset: (ModelBaselineKind) -> Unit,
    onDeleteModelPreset: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    fun formatPresetSummary(preset: UserModelPreset): String {
        val cfgText = preset.cfg?.let { " · CFG ${String.format(java.util.Locale.US, "%.1f", it)}" }.orEmpty()
        val sizeText = if (preset.width != null && preset.height != null) {
            " · ${preset.width}×${preset.height}"
        } else {
            ""
        }
        return "${preset.steps} steps$cfgText · ${preset.sampler}/${preset.scheduler} · clip ${preset.clipSkip}$sizeText"
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 620.dp,
        minVerticalMargin = 28.dp,
        modifier = Modifier.testTag(SettingsTestTags.MODEL_CATEGORY_PRESETS_DIALOG),
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Model & Category Presets",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
                Text(
                    "When Model selection is Chosen by App and Studio settings haven't been manually edited, exact model presets take priority, then category/baseline presets.",
                    fontSize = 11.sp,
                    color = HordeColors.TextSecondary,
                )
            }
        },
        footer = {
            HordeButton(
                tooltip = "Done managing presets",
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
            ) {
                Text("Done", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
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
                "Category / Baseline Presets",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextSecondary,
            )
            ModelBaselineKind.entries.forEach { kind ->
                val saved = categoryPresets[kind]
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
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
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    kind.displayLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.TextPrimary,
                                )
                                Text(
                                    saved?.let(::formatPresetSummary) ?: "No custom preset (uses model defaults)",
                                    fontSize = 11.sp,
                                    color = if (saved != null) HordeColors.TealSoft else HordeColors.TextMuted,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HordeOutlinedButton(
                                    tooltip = "Save current Studio settings as preset for ${kind.displayLabel}",
                                    onClick = { onSaveCategoryPreset(kind) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(SettingsTestTags.categoryPresetSaveButton(kind)),
                                ) {
                                    Text("Save current", fontSize = 11.sp)
                                }
                                if (saved != null) {
                                    HordeTextButton(
                                        tooltip = "Clear preset for ${kind.displayLabel}",
                                        onClick = { onResetCategoryPreset(kind) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag(SettingsTestTags.categoryPresetResetButton(kind)),
                                    ) {
                                        Text("Reset", fontSize = 11.sp, color = HordeColors.RoseText)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = HordeColors.BorderSubtle)
            Text(
                "Saved Per-Model Presets",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextSecondary,
            )
            if (modelPresets.isEmpty()) {
                Text(
                    "No per-model presets saved yet. Save presets from any model card in Image Generation -> Models.",
                    fontSize = 11.sp,
                    color = HordeColors.TextMuted,
                )
            } else {
                modelPresets.entries.sortedBy { it.key.lowercase() }.forEach { (modelName, preset) ->
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    modelName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.TextPrimary,
                                )
                                Text(
                                    formatPresetSummary(preset),
                                    fontSize = 11.sp,
                                    color = HordeColors.TealSoft,
                                )
                            }
                            HordeTextButton(
                                tooltip = "Remove saved preset for $modelName",
                                onClick = { onDeleteModelPreset(modelName) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(SettingsTestTags.modelPresetDeleteButton(modelName)),
                            ) {
                                Text("Remove", fontSize = 11.sp, color = HordeColors.RoseText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppStorageDialog(
    currentSettings: AppSettings,
    removableVolumes: List<AppStorageVolumeOption>,
    onConfirm: (volumePath: String?, volumeLabel: String?) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialVolumePath = remember(currentSettings.appStorageVolumePath, removableVolumes) {
        currentSettings.appStorageVolumePath?.takeIf { savedPath ->
            removableVolumes.any { it.volumePath == savedPath }
        }
    }
    var selectedVolumePath by remember(initialVolumePath) { mutableStateOf(initialVolumePath) }
    val selectedRemovableVolume = removableVolumes.firstOrNull { it.volumePath == selectedVolumePath }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        minVerticalMargin = 28.dp,
        modifier = Modifier.testTag(SettingsTestTags.APP_STORAGE_DIALOG),
        header = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                    modifier = Modifier.size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Use App Storage?",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    Text(
                        text = "Review app-storage risks, removable media options, and cloud SAF alternatives.",
                        fontSize = 11.sp,
                        color = HordeColors.TextSecondary,
                    )
                }
            }
        },
        footer = {
            HordeOutlinedButton(
                tooltip = "Cancel without changing storage location",
                onClick = onDismiss,
                shape = SettingsLayoutSpec.InputShape,
                wrapperModifier = Modifier.weight(1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                    .testTag(SettingsTestTags.APP_STORAGE_CANCEL_BUTTON),
            ) {
                Text(
                    text = "Cancel",
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = HordeColors.TextPrimary,
                )
            }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Confirm saving generated images to selected app storage",
                onClick = {
                    onConfirm(selectedRemovableVolume?.volumePath, selectedRemovableVolume?.label)
                },
                shape = SettingsLayoutSpec.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberText),
                wrapperModifier = Modifier.weight(1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                    .testTag(SettingsTestTags.APP_STORAGE_CONFIRM_BUTTON),
            ) {
                Text(
                    text = "Store Here Anyway",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = HordeColors.OnPrimaryInk,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(HordeColors.SubCardSurface)
                    .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag(SettingsTestTags.APP_STORAGE_WARNING_CARD),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Data loss & access warning",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.AmberText,
                )
                Text(
                    text = "Saving images in App Storage is discouraged: all images stored in App Storage (both internal app storage and external Android/data app folders) are permanently deleted if you uninstall HordeSlop Studio or clear app data.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
                Text(
                    text = "Private internal app storage cannot be browsed directly by other apps, file managers, or a PC, and uses primary internal device space.",
                    fontSize = 12.sp,
                    color = HordeColors.TextMuted,
                )
            }

            if (removableVolumes.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .testTag(SettingsTestTags.APP_STORAGE_VOLUME_SELECTOR),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Choose App Storage Location",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    AppStorageVolumeRadioRow(
                        title = AppStorageVolumes.PRIVATE_INTERNAL_LABEL,
                        subtitle = "App-private storage on primary internal memory (hidden from file managers and PC)",
                        selected = selectedVolumePath == null,
                        onClick = { selectedVolumePath = null },
                        testTag = SettingsTestTags.APP_STORAGE_VOLUME_INTERNAL,
                    )
                    removableVolumes.forEachIndexed { index, option ->
                        val isSelected = selectedVolumePath == option.volumePath
                        AppStorageVolumeRadioRow(
                            title = option.label,
                            subtitle = "Removable external app storage (Android/data)",
                            selected = isSelected,
                            onClick = { selectedVolumePath = option.volumePath },
                            testTag = SettingsTestTags.appStorageRemovableVolumeOption(index),
                        )
                    }
                }
            }

            if (selectedRemovableVolume != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(HordeColors.SubCardSurface)
                        .border(1.dp, HordeColors.TealSoft.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag(SettingsTestTags.APP_STORAGE_REMOVABLE_NOTICE),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = HordeColors.TealSoft,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Removable storage visibility & access",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TealSoft,
                        )
                    }
                    Text(
                        text = "If this SD card or USB drive is removed or disconnected, images stored there will not be accessible in the app's gallery until the storage is reconnected.",
                        fontSize = 12.sp,
                        color = HordeColors.TextSecondary,
                    )
                    Text(
                        text = "Unlike private internal app storage, files saved on removable SD card or USB storage remain accessible externally or remotely (for example, if the card or drive is read on another device).",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(HordeColors.SubCardSurface)
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag(SettingsTestTags.APP_STORAGE_FALLBACK_WARNING),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Silent fallback behavior",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
                Text(
                    text = "If external or removable storage disappears or becomes unavailable, new images silently fall back to private internal app storage so generations are not lost.",
                    fontSize = 12.sp,
                    color = HordeColors.TextMuted,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(HordeColors.SubCardSurface)
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag(SettingsTestTags.APP_STORAGE_CLOUD_TIP),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudQueue,
                        contentDescription = null,
                        tint = HordeColors.TealSoft,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Cloud Storage & rclone SAF",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TealSoft,
                    )
                }
                Text(
                    text = "To save directly to cloud storage instead, use \"Tap to choose a custom folder\" in Storage settings. Providers without native SAF support can still be mounted through an rclone SAF app such as Round Sync or RSAF:",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HordeOutlinedButton(
                        tooltip = "Open Round Sync (rclone SAF) on GitHub",
                        onClick = { onOpenUrl(AppStorageVolumes.ROUND_SYNC_URL) },
                        shape = SettingsLayoutSpec.InputShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = SettingsLayoutSpec.MinTouchTarget)
                            .testTag(SettingsTestTags.APP_STORAGE_ROUND_SYNC_LINK),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Round Sync", fontSize = 12.sp)
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    HordeOutlinedButton(
                        tooltip = "Open RSAF (rclone SAF) on GitHub",
                        onClick = { onOpenUrl(AppStorageVolumes.RSAF_URL) },
                        shape = SettingsLayoutSpec.InputShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = SettingsLayoutSpec.MinTouchTarget)
                            .testTag(SettingsTestTags.APP_STORAGE_RSAF_LINK),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("RSAF", fontSize = 12.sp)
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppStorageVolumeRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = SettingsLayoutSpec.MinTouchTarget)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) HordeColors.TealContainer else HordeColors.SubCardSurface)
            .border(
                1.dp,
                if (selected) HordeColors.TealSoft else HordeColors.BorderSubtle,
                RoundedCornerShape(10.dp),
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Spacer(Modifier.width(8.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
            )
        }
    }
}
