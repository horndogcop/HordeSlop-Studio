package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import net.hordeslop.studio.BuildConfig
import net.hordeslop.studio.R
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.LauncherIconChoice
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
internal fun AddEditStylesRepoDialog(
    isAdd: Boolean,
    draftRepoUrl: String,
    onDraftRepoUrlChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text(if (isAdd) "Add Styles Repo" else "Edit Styles Repo", color = HordeColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter a GitHub repository URL or raw styles.json URL.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                )
                OutlinedTextField(
                    value = draftRepoUrl,
                    onValueChange = onDraftRepoUrlChange,
                    singleLine = true,
                    placeholder = { Text("https://github.com/...") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            HordeOutlinedButton(tooltip = "Discard changes", onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            HordeButton(
                tooltip = "Save styles repository URL",
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                onClick = onSave,
            ) {
                Text("Save", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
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
                    "Restore history, favorites, model defaults, and gallery records from the selected backup.",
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
                Text("Import", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
internal fun LauncherIconDialog(
    selectedChoice: LauncherIconChoice,
    onSelectChoice: (LauncherIconChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HordeColors.CardSurface,
        title = { Text("App Icon", color = HordeColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HordeTooltipBox(
                        tooltip = "Use the default Robot launcher icon",
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (selectedChoice == LauncherIconChoice.ROBOT_PLACEHOLDER) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectChoice(LauncherIconChoice.ROBOT_PLACEHOLDER) },
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Android, null, tint = HordeColors.TealSoft, modifier = Modifier.size(32.dp))
                                Text("Robot", fontSize = 12.sp, color = HordeColors.TextPrimary)
                                Text("Default", fontSize = 10.sp, color = HordeColors.TextMuted)
                            }
                        }
                    }

                    HordeTooltipBox(
                        tooltip = "Use the Haidra logo launcher icon",
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (selectedChoice == LauncherIconChoice.HORDE_HAIDRA) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectChoice(LauncherIconChoice.HORDE_HAIDRA) },
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AsyncImage(
                                    model = R.drawable.ic_haidra_logo,
                                    contentDescription = "Haidra Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text("Haidra", fontSize = 12.sp, color = HordeColors.TextPrimary)
                                Text("Logo", fontSize = 10.sp, color = HordeColors.TextMuted)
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
                Text(
                    "HordeSlop Studio v${BuildConfig.VERSION_NAME} · Licensed under Apache-2.0 / Unlicense.",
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
