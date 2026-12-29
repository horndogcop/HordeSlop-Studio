package net.hordeslop.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
internal fun ResetSettingsActionRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = HordeColors.BorderSubtle)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Reset App Settings",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
            Text(
                text = "Restore layout, gallery, sampling, repo, filter, and notification preferences to defaults. API keys, saved images, prompt history, and favorites stay untouched.",
                fontSize = 12.sp,
                color = HordeColors.TextMuted,
            )
        }
        HordeOutlinedButton(
            tooltip = "Reset app settings to default values",
            onClick = onClick,
            shape = SettingsLayoutSpec.InputShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                .testTag(SettingsTestTags.SETTINGS_RESET_DEFAULTS_BUTTON),
        ) {
            Icon(
                imageVector = Icons.Outlined.RestartAlt,
                contentDescription = null,
                tint = HordeColors.AmberText,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Reset to Defaults", fontSize = 12.sp, color = HordeColors.AmberText)
        }
    }
}

@Composable
internal fun ResetSettingsConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirmReset: (includeLauncherIcon: Boolean, includeStorage: Boolean) -> Unit,
) {
    var includeLauncherIcon by remember { mutableStateOf(false) }
    var includeStorage by remember { mutableStateOf(false) }

    HordeModalDialog(
        onDismiss = onDismiss,
        modifier = Modifier.testTag(SettingsTestTags.SETTINGS_RESET_DIALOG),
        header = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Reset Settings to Defaults?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
            }
        },
        footer = {
            HordeOutlinedButton(
                tooltip = "Cancel resetting settings",
                onClick = onDismiss,
                shape = SettingsLayoutSpec.InputShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                    .testTag(SettingsTestTags.SETTINGS_RESET_CANCEL_BUTTON),
            ) {
                Text("Cancel", fontSize = 12.sp, color = HordeColors.TextPrimary)
            }
            Spacer(Modifier.width(8.dp))
            HordeButton(
                tooltip = "Confirm resetting selected app settings to defaults",
                onClick = { onConfirmReset(includeLauncherIcon, includeStorage) },
                shape = SettingsLayoutSpec.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberText),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
                    .testTag(SettingsTestTags.SETTINGS_RESET_CONFIRM_BUTTON),
            ) {
                Text(
                    text = "Reset Settings",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.OnPrimaryInk,
                )
            }
        },
    ) {
        Text(
            text = "This resets navigation, interface, gallery display, rate limit, model preset, styles repository, metadata preference, filter, collapsed section, news notification, and shared-key auto-overflow settings back to defaults.",
            fontSize = 13.sp,
            color = HordeColors.TextSecondary,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(HordeColors.SubCardSurface)
                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Always preserved",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TealSoft,
            )
            Text(
                text = "• AI Horde, Civitai, and user shared API keys\n• Embedded shared-key history and usage tracking\n• Onboarding, notice, and notification permission flags\n• Saved images, prompt history, favorites, and active jobs",
                fontSize = 12.sp,
                color = HordeColors.TextMuted,
            )
        }
        ResetOptionCheckboxRow(
            checked = includeLauncherIcon,
            onCheckedChange = { includeLauncherIcon = it },
            label = "Also reset launcher icon to default",
            testTag = SettingsTestTags.SETTINGS_RESET_LAUNCHER_ICON_CHECKBOX,
        )
        ResetOptionCheckboxRow(
            checked = includeStorage,
            onCheckedChange = { includeStorage = it },
            label = "Also reset storage folder back to Downloads",
            testTag = SettingsTestTags.SETTINGS_RESET_STORAGE_CHECKBOX,
        )
    }
}

@Composable
private fun ResetOptionCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SettingsLayoutSpec.MinTouchTarget)
            .clip(RoundedCornerShape(8.dp))
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 4.dp)
            .testTag(testTag),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = HordeColors.TealSoft,
                uncheckedColor = HordeColors.TextMuted,
            ),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = HordeColors.TextPrimary,
        )
    }
}
