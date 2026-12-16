package net.hordeslop.studio.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Locale
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.GalleryTimestampFormatter
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.domain.HordeSharedKey
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.components.DetailRow
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.StatTile
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
internal fun ModalInlineToastBanner(
    toastMessage: String?,
    onDismiss: () -> Unit,
) {
    if (toastMessage.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(HordeColors.TealContainer)
            .border(1.dp, HordeColors.TealPrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = toastMessage,
            fontSize = 12.sp,
            color = HordeColors.TealSoft,
            modifier = Modifier.weight(1f),
        )
        HordeIconButton(
            tooltip = "Dismiss notification",
            onClick = onDismiss,
            modifier = Modifier.size(26.dp),
        ) {
            Icon(Icons.Outlined.Close, "Dismiss", tint = HordeColors.TealSoft, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
fun KudosTransferModal(
    studio: StudioUiState,
    vm: MainViewModel,
) {
    KudosTransferModalContent(
        currentKudos = studio.userStats.kudos,
        busy = studio.kudosTransferBusy,
        confirmData = studio.kudosTransferConfirmData,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onDismiss = { vm.setKudosModalVisible(false) },
        onClearConfirm = vm::clearKudosTransferConfirm,
        onTransfer = { recipient, amount, forceConfirm ->
            vm.transferKudos(recipient, amount, forceConfirm)
        },
    )
}

@Composable
fun KudosTransferModalContent(
    currentKudos: Double,
    busy: Boolean,
    confirmData: Pair<String, Long>?,
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onDismiss: () -> Unit,
    onClearConfirm: () -> Unit,
    onTransfer: (recipient: String, amount: Long, forceConfirm: Boolean) -> Unit,
) {
    var recipientInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }

    val parsedAmount = amountInput.trim().toLongOrNull() ?: 0L
    val parsedRecipient = HordeManagementPolicy.parseKudosRecipient(recipientInput)
    val canSubmit = !busy && parsedRecipient.isNotBlank() && parsedAmount > 0L

    HordeModalDialog(
        onDismiss = { if (!busy) onDismiss() },
        maxWidth = 520.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("kudos_transfer_modal"),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Toll, null, tint = HordeColors.TealSoft)
                    Text(
                        text = "Transfer Kudos",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                }
                Text(
                    text = "${String.format(Locale.getDefault(), "%,.0f", currentKudos)} avail",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TealSoft,
                )
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close kudos transfer dialog",
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.testTag("kudos_cancel_button"),
            ) {
                Text("Cancel", color = HordeColors.TextMuted)
            }
            Spacer(Modifier.size(8.dp))
            HordeButton(
                tooltip = "Send kudos to the specified user ID",
                onClick = { onTransfer(recipientInput, parsedAmount, false) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("kudos_submit_button"),
            ) {
                Text(
                    text = if (busy) "Transferring..." else "Transfer",
                    color = Color(0xFF020617),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        ModalInlineToastBanner(toastMessage = toastMessage, onDismiss = onDismissToast)

        Text(
            text = "Enter either username#userid (everything up to # is stripped automatically) or just the numeric user ID.",
            fontSize = 12.sp,
            color = HordeColors.TextMuted,
        )

        OutlinedTextField(
            value = recipientInput,
            onValueChange = { recipientInput = it },
            label = { Text("Recipient (username#id or id)") },
            placeholder = { Text("Example: artist#12345 or 12345") },
            singleLine = true,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kudos_recipient_input"),
        )

        if (recipientInput.contains('#')) {
            Text(
                text = "Resolved recipient ID: ${parsedRecipient.ifBlank { "(incomplete)" }}",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = HordeColors.TealSoft,
            )
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = { next ->
                if (next.all { it.isDigit() }) amountInput = next
            },
            label = { Text("Amount (Kudos)") },
            placeholder = { Text("Enter positive integer amount") },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kudos_amount_input"),
        )

        if (HordeManagementPolicy.shouldConfirmLargeKudosTransfer(parsedAmount, currentKudos)) {
            Text(
                text = "Large transfer (> 1,000 kudos or > 5% of balance): you will be asked to confirm.",
                fontSize = 11.sp,
                color = HordeColors.AmberText,
            )
        }
    }

    confirmData?.let { (recipientId, amount) ->
        AlertDialog(
            onDismissRequest = onClearConfirm,
            containerColor = HordeColors.CardSurface,
            modifier = Modifier.testTag("kudos_confirm_large_dialog"),
            icon = { Icon(Icons.Outlined.Warning, null, tint = HordeColors.AmberText) },
            title = {
                Text(
                    "Confirm Large Transfer",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
            },
            text = {
                Text(
                    "Send ${String.format(Locale.getDefault(), "%,d", amount)} kudos to user ID $recipientId? This exceeds 1,000 kudos or 5% of your balance and cannot be undone.",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
            },
            confirmButton = {
                HordeButton(
                    tooltip = "Confirm and send this large kudos transfer",
                    onClick = { onTransfer(recipientId, amount, true) },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                    modifier = Modifier.testTag("kudos_confirm_large_button"),
                ) {
                    Text("Confirm Send", color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                HordeTextButton(
                    tooltip = "Cancel large transfer",
                    onClick = onClearConfirm,
                    modifier = Modifier.testTag("kudos_cancel_large_button"),
                ) {
                    Text("Cancel", color = HordeColors.TextMuted)
                }
            },
        )
    }
}

@Composable
fun UserProfileModal(
    studio: StudioUiState,
    vm: MainViewModel,
    onOpenAppSettings: () -> Unit,
    onOpenStyles: () -> Unit = {},
) {
    UserProfileModalContent(
        stats = studio.userStats,
        saving = studio.profileSaving,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onRefresh = vm::refreshUserStats,
        onUpdateFields = vm::updateUserProfileFields,
        onOpenAppSettings = {
            vm.setProfileModalVisible(false)
            onOpenAppSettings()
        },
        onOpenWorkers = {
            if (studio.userStats.authMode == AuthMode.USER_KEY) {
                vm.setWorkersModalVisible(true, scope = WorkerDirectoryScope.MY_WORKERS)
            } else {
                vm.showToast("Add a personal API key in Settings to manage workers")
            }
        },
        onOpenSharedKeys = {
            if (studio.userStats.authMode == AuthMode.USER_KEY) {
                vm.setSharedKeysModalVisible(true)
            } else {
                vm.showToast("Add a personal API key in Settings to manage shared keys")
            }
        },
        onOpenStyles = {
            vm.setProfileModalVisible(false)
            onOpenStyles()
        },
        onDismiss = { vm.setProfileModalVisible(false) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileModalContent(
    stats: UserStatsSummary,
    saving: Boolean,
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onRefresh: () -> Unit,
    onUpdateFields: (username: String?, contact: String?, publicWorkers: Boolean?) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenWorkers: () -> Unit = {},
    onOpenSharedKeys: () -> Unit = {},
    onOpenStyles: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var usernameDraft by remember(stats.username, stats.userId) { mutableStateOf(stats.username ?: "") }
    var contactDraft by remember(stats.contact, stats.userId) { mutableStateOf(stats.contact ?: "") }
    var usernameHadFocus by remember { mutableStateOf(false) }
    var contactHadFocus by remember { mutableStateOf(false) }

    LaunchedEffect(stats.username) {
        if (!usernameHadFocus) usernameDraft = stats.username ?: ""
    }
    LaunchedEffect(stats.contact) {
        if (!contactHadFocus) contactDraft = stats.contact ?: ""
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("user_profile_modal"),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Person, null, tint = HordeColors.TealSoft)
                    Text(
                        text = "Profile & Settings",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    HordeIconButton(
                        tooltip = "Refresh profile details",
                        onClick = onRefresh,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, "Refresh profile", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    HordeOutlinedButton(
                        tooltip = "Open HordeSlop Studio app settings",
                        onClick = onOpenAppSettings,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("profile_open_settings_button"),
                    ) {
                        Icon(Icons.Outlined.Settings, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("App Settings", fontSize = 11.sp)
                    }
                }
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close profile modal",
                onClick = onDismiss,
                modifier = Modifier.testTag("profile_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        ModalInlineToastBanner(toastMessage = toastMessage, onDismiss = onDismissToast)

        if (saving) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Admin-only fields (evaluating_kudos, flagged, vpn, special, suspicious,
            // admin_comment, proxy_passkey) are intentionally omitted here for future admin tools.
            if (stats.authMode == AuthMode.USER_KEY && stats.userId > 0L) {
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
                            "Editable Account Settings",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        Text(
                            "Username and contact auto-save when focus leaves the field.",
                            fontSize = 11.sp,
                            color = HordeColors.TextMuted,
                        )

                        OutlinedTextField(
                            value = usernameDraft,
                            onValueChange = { usernameDraft = it },
                            label = { Text("Username (3–100 chars)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (usernameDraft.trim() != (stats.username ?: "")) {
                                        onUpdateFields(usernameDraft, null, null)
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        usernameHadFocus = true
                                    } else if (usernameHadFocus) {
                                        usernameHadFocus = false
                                        if (usernameDraft.trim() != (stats.username ?: "")) {
                                            onUpdateFields(usernameDraft, null, null)
                                        }
                                    }
                                }
                                .testTag("profile_username_input"),
                        )

                        OutlinedTextField(
                            value = contactDraft,
                            onValueChange = { contactDraft = it },
                            label = { Text("Contact (optional, 5–500 chars)") },
                            placeholder = { Text("Email, Discord, or Matrix handle") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (contactDraft.trim() != (stats.contact ?: "")) {
                                        onUpdateFields(null, contactDraft, null)
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        contactHadFocus = true
                                    } else if (contactHadFocus) {
                                        contactHadFocus = false
                                        if (contactDraft.trim() != (stats.contact ?: "")) {
                                            onUpdateFields(null, contactDraft, null)
                                        }
                                    }
                                }
                                .testTag("profile_contact_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Public Workers", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = HordeColors.TextPrimary)
                                Text("Display your workers publicly on your profile", fontSize = 11.sp, color = HordeColors.TextMuted)
                            }
                            HordeTooltipBox(tooltip = "Toggle whether your workers appear publicly on AI Horde") {
                                Switch(
                                    checked = stats.publicWorkers,
                                    onCheckedChange = { checked ->
                                        onUpdateFields(null, null, checked)
                                    },
                                    modifier = Modifier.testTag("profile_public_workers_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF020617),
                                        checkedTrackColor = HordeColors.TealPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (stats.authMode == AuthMode.SHARED_KEY) "Shared Key Mode" else "Anonymous Mode",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TextPrimary,
                        )
                        Text(
                            text = "Add a personal AI Horde API key in App Settings to edit profile fields, workers, shared keys, and teams.",
                            fontSize = 12.sp,
                            color = HordeColors.TextMuted,
                        )
                    }
                }
            }

            if (stats.authMode == AuthMode.USER_KEY) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Account Overview", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "Trusted" to stats.trusted,
                                "Moderator" to stats.moderator,
                                "Service" to stats.service,
                                "Education" to stats.education,
                                "Customizer" to stats.customizer,
                                "Pseudonymous" to stats.pseudonymous,
                                "Deleted" to stats.deleted,
                            ).forEach { (label, active) ->
                                Surface(
                                    color = if (active) HordeColors.TealContainer else HordeColors.CardSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.border(
                                        1.dp,
                                        if (active) HordeColors.TealPrimary else HordeColors.BorderSubtle,
                                        RoundedCornerShape(6.dp),
                                    ),
                                ) {
                                    Text(
                                        text = if (active) "$label: Yes" else "$label: No",
                                        fontSize = 11.sp,
                                        color = if (active) HordeColors.TealSoft else HordeColors.TextMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("User ID", "#${stats.userId}", Modifier.weight(1f))
                            StatTile("Kudos", String.format(Locale.getDefault(), "%,.0f", stats.kudos), Modifier.weight(1f), valueColor = HordeColors.TealSoft)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Concurrency", "${stats.concurrency}", Modifier.weight(1f))
                            StatTile("Workers Invited", "${stats.workerInvited}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Active Gens", "${stats.activeGenerationsCount}", Modifier.weight(1f))
                            StatTile("Account Age", HordeManagementPolicy.formatDurationSeconds(stats.accountAgeSeconds.toLong()), Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(
                                label = "Workers",
                                value = "${stats.workerCount}",
                                modifier = Modifier.weight(1f),
                                onClick = onOpenWorkers,
                                tooltip = "Manage your AI Horde workers, maintenance, and messages",
                                surfaceModifier = Modifier.testTag("profile_workers_tile"),
                            )
                            StatTile("Monthly Kudos", "${stats.monthlyKudosAmount}", Modifier.weight(1f))
                        }
                        stats.monthlyKudosLastReceived?.let { lastMonthly ->
                            DetailRow("Monthly Kudos Last Received", lastMonthly, monospace = true)
                        }
                        ClickableProfileListRow(
                            label = "Shared Keys (${stats.sharedKeyIds.size})",
                            value = if (stats.sharedKeyIds.isEmpty()) "None" else stats.sharedKeyIds.joinToString("\n"),
                            tooltip = "Manage your AI Horde shared API keys",
                            testTagValue = "profile_shared_keys_trigger",
                            monospace = true,
                            onClick = onOpenSharedKeys,
                        )
                        ClickableProfileListRow(
                            label = "Styles (${stats.userStyles.size})",
                            value = if (stats.userStyles.isEmpty()) "None" else stats.userStyles.joinToString(", ") { "${it.name} (${it.type})" },
                            tooltip = "Browse AI Horde styles & templates",
                            testTagValue = "profile_styles_trigger",
                            onClick = onOpenStyles,
                        )
                    }
                }

                stats.kudosDetails?.let { kd ->
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Kudos Breakdown", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile("Accumulated", String.format(Locale.getDefault(), "%,.0f", kd.accumulated), Modifier.weight(1f))
                                StatTile("Gifted", String.format(Locale.getDefault(), "%,.0f", kd.gifted), Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile("Received", String.format(Locale.getDefault(), "%,.0f", kd.received), Modifier.weight(1f))
                                StatTile("Donated", String.format(Locale.getDefault(), "%,.0f", kd.donated), Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile("Recurring", String.format(Locale.getDefault(), "%,.0f", kd.recurring), Modifier.weight(1f))
                                StatTile("Awarded", String.format(Locale.getDefault(), "%,.0f", kd.awarded), Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile("Styled", String.format(Locale.getDefault(), "%,.0f", kd.styled), Modifier.weight(1f))
                                StatTile("Admin", String.format(Locale.getDefault(), "%,.0f", kd.admin), Modifier.weight(1f))
                            }
                        }
                    }
                }

                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Usage, Contributions & Records", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Usage Reqs", "${stats.usageRequests}", Modifier.weight(1f))
                            StatTile("Usage MPsteps", String.format(Locale.getDefault(), "%,.1f", stats.usageMegapixelsteps), Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Worker Fulfillments", "${stats.contributionsFulfillments}", Modifier.weight(1f))
                            StatTile("Worker MPsteps", String.format(Locale.getDefault(), "%,.1f", stats.contributionsMegapixelsteps), Modifier.weight(1f))
                        }
                        stats.records?.let { r ->
                            DetailRow(
                                label = "Records Usage",
                                value = "Reqs: ${r.usage.requests} · MPsteps: ${String.format(Locale.getDefault(), "%,.1f", r.usage.megapixelsteps)} · Tokens: ${r.usage.tokens}",
                                monospace = true,
                            )
                            DetailRow(
                                label = "Records Contribution",
                                value = "Reqs: ${r.contribution.requests} · MPsteps: ${String.format(Locale.getDefault(), "%,.1f", r.contribution.megapixelsteps)} · Tokens: ${r.contribution.tokens}",
                                monospace = true,
                            )
                            DetailRow(
                                label = "Fulfillments",
                                value = "Image: ${r.fulfillment.image} · Text: ${r.fulfillment.text} · Interrogation: ${r.fulfillment.interrogation}",
                                monospace = true,
                            )
                            DetailRow(
                                label = "Requests",
                                value = "Image: ${r.request.image} · Text: ${r.request.text} · Interrogation: ${r.request.interrogation}",
                                monospace = true,
                            )
                            DetailRow(
                                label = "Styled Usage",
                                value = "Image: ${r.style.image} · Text: ${r.style.text} · Interrogation: ${r.style.interrogation}",
                                monospace = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClickableProfileListRow(
    label: String,
    value: String,
    tooltip: String,
    testTagValue: String,
    monospace: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    HordeTooltipBox(tooltip = tooltip) {
        Surface(
            color = HordeColors.CardSurface,
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, HordeColors.BorderSubtle, shape)
                .clickable(onClick = onClick)
                .testTag(testTagValue),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailRow(
                    label = label,
                    value = value,
                    monospace = monospace,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = label,
                    tint = HordeColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun SharedKeysModal(
    studio: StudioUiState,
    vm: MainViewModel,
) {
    SharedKeysModalContent(
        keys = studio.sharedKeysList,
        loading = studio.sharedKeysLoading,
        createdBanner = studio.createdSharedKeyBanner,
        showCreateDialog = studio.showCreateSharedKeyDialog,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onRefresh = vm::fetchSharedKeys,
        onCopyKey = { keyId -> vm.copyText("shared key ID", keyId) },
        onDismissBanner = vm::clearCreatedSharedKeyBanner,
        onSetCreateDialogVisible = vm::setCreateSharedKeyDialogVisible,
        onCreateKey = vm::createSharedKey,
        onUpdateKey = vm::updateSharedKey,
        onDeleteKey = vm::deleteSharedKey,
        onDismiss = { vm.setSharedKeysModalVisible(false) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedKeysModalContent(
    keys: List<HordeSharedKey>,
    loading: Boolean,
    createdBanner: HordeSharedKey?,
    showCreateDialog: Boolean,
    toastMessage: String?,
    onDismissToast: () -> Unit,
    onRefresh: () -> Unit,
    onCopyKey: (String) -> Unit,
    onDismissBanner: () -> Unit,
    onSetCreateDialogVisible: (Boolean) -> Unit,
    onCreateKey: (
        name: String,
        kudos: Long?,
        expiryDays: Int?,
        maxImagePixels: Long?,
        maxImageSteps: Int?,
        maxTextTokens: Int?,
    ) -> Unit,
    onUpdateKey: (
        id: String,
        name: String?,
        kudos: Long?,
        expiryDays: Int?,
        maxImagePixels: Long?,
        maxImageSteps: Int?,
        maxTextTokens: Int?,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDeleteKey: (HordeSharedKey) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingKey by remember { mutableStateOf<HordeSharedKey?>(null) }
    var deletingKey by remember { mutableStateOf<HordeSharedKey?>(null) }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("shared_keys_modal"),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Key, null, tint = HordeColors.TealSoft)
                    Text(
                        text = "Shared Keys (${keys.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HordeIconButton(
                        tooltip = "Refresh shared keys",
                        onClick = onRefresh,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, "Refresh", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    HordeButton(
                        tooltip = "Create a new shared key",
                        onClick = { onSetCreateDialogVisible(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("shared_keys_create_button"),
                    ) {
                        Icon(Icons.Outlined.Add, null, tint = Color(0xFF020617), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Create Key", fontSize = 12.sp, color = Color(0xFF020617), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close shared keys manager",
                onClick = onDismiss,
                modifier = Modifier.testTag("shared_keys_close_button"),
            ) {
                Text("Close", color = HordeColors.TealSoft)
            }
        },
    ) {
        ModalInlineToastBanner(toastMessage = toastMessage, onDismiss = onDismissToast)

        // Success banner only on newly created shared key
        createdBanner?.let { banner ->
            Surface(
                color = HordeColors.TealContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HordeColors.TealPrimary, RoundedCornerShape(10.dp))
                    .testTag("shared_key_created_banner"),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Shared key created: ${banner.name}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HordeColors.TealSoft,
                            modifier = Modifier.weight(1f),
                        )
                        HordeIconButton(
                            tooltip = "Dismiss created banner",
                            onClick = onDismissBanner,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(Icons.Outlined.Close, "Dismiss banner", tint = HordeColors.TealSoft, modifier = Modifier.size(15.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = banner.id,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HordeColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        HordeOutlinedButton(
                            tooltip = "Copy newly created shared key ID",
                            onClick = { onCopyKey(banner.id) },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("shared_key_banner_copy_button"),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Copy", fontSize = 11.sp)
                        }
                    }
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
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!loading && keys.isEmpty()) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Text(
                        text = "No shared keys configured yet. Tap Create Key to issue one with custom limits.",
                        fontSize = 12.sp,
                        color = HordeColors.TextMuted,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                keys.forEach { key ->
                    SharedKeyCard(
                        sharedKey = key,
                        onCopy = { onCopyKey(key.id) },
                        onEdit = { editingKey = key },
                        onDelete = { deletingKey = key },
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        SharedKeyFormDialog(
            existingKey = null,
            onDismiss = { onSetCreateDialogVisible(false) },
            onSave = { name, kudos, expiryDays, pixels, steps, tokens ->
                onCreateKey(name, kudos, expiryDays, pixels, steps, tokens)
            },
        )
    }

    editingKey?.let { key ->
        SharedKeyFormDialog(
            existingKey = key,
            onDismiss = { editingKey = null },
            onSave = { name, kudos, expiryDays, pixels, steps, tokens ->
                onUpdateKey(key.id, name, kudos, expiryDays, pixels, steps, tokens) {
                    editingKey = null
                }
            },
        )
    }

    deletingKey?.let { key ->
        AlertDialog(
            onDismissRequest = { deletingKey = null },
            containerColor = HordeColors.CardSurface,
            modifier = Modifier.testTag("shared_key_delete_confirm_dialog"),
            icon = { Icon(Icons.Outlined.Warning, null, tint = HordeColors.RoseText) },
            title = {
                Text("Delete Shared Key?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
            },
            text = {
                Text(
                    "Delete '${key.name}' (${key.id})? Any external app or client using this shared key will lose access immediately.",
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
            },
            confirmButton = {
                HordeButton(
                    tooltip = "Permanently delete this shared key",
                    onClick = {
                        onDeleteKey(key)
                        deletingKey = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.RoseZone),
                    modifier = Modifier.testTag("shared_key_delete_confirm_button"),
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                HordeTextButton(
                    tooltip = "Keep shared key",
                    onClick = { deletingKey = null },
                ) {
                    Text("Cancel", color = HordeColors.TextMuted)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SharedKeyCard(
    sharedKey: HordeSharedKey,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val expiryStatus = remember(sharedKey.expiry) {
        HordeManagementPolicy.evaluateSharedKeyExpiry(sharedKey.expiry)
    }
    val borderColor = when {
        expiryStatus.isExpired -> HordeColors.RoseZone.copy(alpha = 0.7f)
        expiryStatus.isExpiringSoon -> HordeColors.AmberZone.copy(alpha = 0.7f)
        else -> HordeColors.BorderSubtle
    }

    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .testTag("shared_key_card_${sharedKey.id}"),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sharedKey.name.ifBlank { "Unnamed Key" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                    )
                    Text(
                        text = sharedKey.id,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    HordeIconButton(
                        tooltip = "Copy shared key ID to clipboard",
                        onClick = onCopy,
                        modifier = Modifier.size(32.dp).testTag("shared_key_copy_${sharedKey.id}"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, "Copy key ID", tint = HordeColors.TealSoft, modifier = Modifier.size(16.dp))
                    }
                    HordeIconButton(
                        tooltip = "Edit shared key limits and expiration",
                        onClick = onEdit,
                        modifier = Modifier.size(32.dp).testTag("shared_key_edit_${sharedKey.id}"),
                    ) {
                        Icon(Icons.Outlined.Edit, "Edit key", tint = HordeColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    HordeIconButton(
                        tooltip = "Delete shared key",
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp).testTag("shared_key_delete_${sharedKey.id}"),
                    ) {
                        Icon(Icons.Outlined.Delete, "Delete key", tint = HordeColors.RoseText, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Surface(
                color = when {
                    expiryStatus.isExpired -> HordeColors.RoseZone.copy(alpha = 0.16f)
                    expiryStatus.isExpiringSoon -> HordeColors.AmberZone.copy(alpha = 0.16f)
                    else -> HordeColors.CardSurface
                },
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = expiryStatus.displayLabel,
                    fontSize = 11.sp,
                    fontWeight = if (expiryStatus.isExpired || expiryStatus.isExpiringSoon) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        expiryStatus.isExpired -> HordeColors.RoseText
                        expiryStatus.isExpiringSoon -> HordeColors.AmberText
                        else -> HordeColors.TextSecondary
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Kudos: ${if (sharedKey.kudos < 0) "Unlimited" else sharedKey.kudos}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TealSoft,
                )
                Text(
                    text = "Used: ${sharedKey.utilized}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextMuted,
                )
                Text(
                    text = "Max px: ${if (sharedKey.maxImagePixels < 0) "∞" else sharedKey.maxImagePixels}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
                Text(
                    text = "Steps: ${if (sharedKey.maxImageSteps < 0) "∞" else sharedKey.maxImageSteps}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
                Text(
                    text = "Tokens: ${if (sharedKey.maxTextTokens < 0) "∞" else sharedKey.maxTextTokens}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HordeColors.TextSecondary,
                )
            }

            sharedKey.activeUsage?.let { usage ->
                if (usage.imageRequests > 0 || usage.textRequests > 0) {
                    Text(
                        text = "Active: img=${usage.imageRequests} (q:${usage.imageQueued}, p:${usage.imageProcessing}) · txt=${usage.textRequests}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = HordeColors.TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SharedKeyFormDialog(
    existingKey: HordeSharedKey?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        kudos: Long?,
        expiryDays: Int?,
        maxImagePixels: Long?,
        maxImageSteps: Int?,
        maxTextTokens: Int?,
    ) -> Unit,
) {
    val context = LocalContext.current
    var nameInput by remember(existingKey) { mutableStateOf(existingKey?.name ?: "") }
    var kudosInput by remember(existingKey) { mutableStateOf((existingKey?.kudos ?: 5000L).toString()) }
    var maxPixelsInput by remember(existingKey) { mutableStateOf((existingKey?.maxImagePixels ?: -1L).toString()) }
    var maxStepsInput by remember(existingKey) { mutableStateOf((existingKey?.maxImageSteps ?: -1).toString()) }
    var maxTokensInput by remember(existingKey) { mutableStateOf((existingKey?.maxTextTokens ?: -1).toString()) }
    var pickedExpiryMillis by remember(existingKey) {
        mutableStateOf(HordeManagementPolicy.parseIsoDateTimeMillis(existingKey?.expiry))
    }
    var expiryTouched by remember(existingKey) { mutableStateOf(false) }

    val computedExpiryDays = remember(pickedExpiryMillis) {
        HordeManagementPolicy.computeExpiryDaysFromEpochMillis(pickedExpiryMillis)
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("shared_key_form_dialog"),
        header = {
            Text(
                text = if (existingKey == null) "Create Shared Key" else "Edit Shared Key",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )
        },
        footer = {
            HordeTextButton(
                tooltip = "Cancel shared key changes",
                onClick = onDismiss,
            ) {
                Text("Cancel", color = HordeColors.TextMuted)
            }
            Spacer(Modifier.size(8.dp))
            HordeButton(
                tooltip = if (existingKey == null) "Create shared key on AI Horde" else "Save shared key updates",
                onClick = {
                    val resolvedExpiryDays: Int? = when {
                        existingKey == null -> computedExpiryDays
                        !expiryTouched -> null
                        pickedExpiryMillis == null -> -1
                        else -> computedExpiryDays
                    }
                    onSave(
                        nameInput,
                        kudosInput.trim().toLongOrNull(),
                        resolvedExpiryDays,
                        maxPixelsInput.trim().toLongOrNull(),
                        maxStepsInput.trim().toIntOrNull(),
                        maxTokensInput.trim().toIntOrNull(),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HordeColors.TealPrimary),
                modifier = Modifier.testTag("shared_key_form_save_button"),
            ) {
                Text(
                    text = if (existingKey == null) "Create" else "Save",
                    color = Color(0xFF020617),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Key Name (3–255 chars)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shared_key_name_input"),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = kudosInput,
                    onValueChange = { kudosInput = it },
                    label = { Text("Kudos (-1 = ∞)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("shared_key_kudos_input"),
                )
                OutlinedTextField(
                    value = maxPixelsInput,
                    onValueChange = { maxPixelsInput = it },
                    label = { Text("Max Pixels (-1 = ∞)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("shared_key_pixels_input"),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = maxStepsInput,
                    onValueChange = { maxStepsInput = it },
                    label = { Text("Max Steps (-1 = ∞)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("shared_key_steps_input"),
                )
                OutlinedTextField(
                    value = maxTokensInput,
                    onValueChange = { maxTokensInput = it },
                    label = { Text("Max Tokens (-1 = ∞)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("shared_key_tokens_input"),
                )
            }

            Surface(
                color = HordeColors.SubCardSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Expiration (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                    Text(
                        text = when {
                            existingKey != null && !expiryTouched && existingKey.expiry != null ->
                                "Current: ${HordeManagementPolicy.evaluateSharedKeyExpiry(existingKey.expiry).displayLabel} (unchanged)"
                            pickedExpiryMillis != null && computedExpiryDays != null ->
                                "${GalleryTimestampFormatter.formatShort(pickedExpiryMillis!!)} → sent as $computedExpiryDays day(s)"
                            existingKey != null && expiryTouched && pickedExpiryMillis == null ->
                                "Expiration cleared (expiry=-1)"
                            else ->
                                "No expiration (expiry field omitted from request)"
                        },
                        fontSize = 11.sp,
                        color = if (computedExpiryDays != null || (existingKey != null && expiryTouched)) HordeColors.TealSoft else HordeColors.TextMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        HordeOutlinedButton(
                            tooltip = "Pick expiration date and time (rounded up to whole days for AI Horde)",
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    timeInMillis = pickedExpiryMillis ?: (System.currentTimeMillis() + 7L * 86_400_000L)
                                }
                                DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        val pickedCal = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, year)
                                            set(Calendar.MONTH, month)
                                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                            set(Calendar.HOUR_OF_DAY, cal.get(Calendar.HOUR_OF_DAY))
                                            set(Calendar.MINUTE, cal.get(Calendar.MINUTE))
                                            set(Calendar.SECOND, 0)
                                        }
                                        TimePickerDialog(
                                            context,
                                            { _, hourOfDay, minute ->
                                                pickedCal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                                pickedCal.set(Calendar.MINUTE, minute)
                                                pickedExpiryMillis = pickedCal.timeInMillis
                                                expiryTouched = true
                                            },
                                            cal.get(Calendar.HOUR_OF_DAY),
                                            cal.get(Calendar.MINUTE),
                                            true,
                                        ).show()
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH),
                                ).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("shared_key_pick_expiry_button"),
                        ) {
                            Icon(Icons.Outlined.CalendarToday, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Pick Date & Time", fontSize = 11.sp)
                        }
                        if (pickedExpiryMillis != null) {
                            HordeTextButton(
                                tooltip = "Clear expiration so the shared key never expires",
                                onClick = {
                                    pickedExpiryMillis = null
                                    expiryTouched = true
                                },
                                modifier = Modifier.testTag("shared_key_clear_expiry_button"),
                            ) {
                                Text("Clear", fontSize = 11.sp, color = HordeColors.AmberText)
                            }
                        }
                    }
                }
            }
        }
    }
}
