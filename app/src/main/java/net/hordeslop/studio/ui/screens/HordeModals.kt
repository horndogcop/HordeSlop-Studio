package net.hordeslop.studio.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import net.hordeslop.studio.domain.AuthMode
import net.hordeslop.studio.domain.GalleryTimestampFormatter
import net.hordeslop.studio.domain.HordeFormatters
import net.hordeslop.studio.domain.HordeManagementPolicy
import net.hordeslop.studio.domain.HordeSharedKey
import net.hordeslop.studio.domain.UserAmountRecord
import net.hordeslop.studio.domain.UserModerationPatch
import net.hordeslop.studio.domain.UserStatsSummary
import net.hordeslop.studio.domain.UserThingRecord
import net.hordeslop.studio.domain.WorkerDirectoryScope
import net.hordeslop.studio.ui.MainViewModel
import net.hordeslop.studio.ui.StudioUiState
import net.hordeslop.studio.ui.components.BlurCommitTextField
import net.hordeslop.studio.ui.components.ConfirmDeleteDialog
import net.hordeslop.studio.ui.components.FocusGuardedDraftState
import net.hordeslop.studio.ui.components.rememberFocusGuardedDraftState
import net.hordeslop.studio.ui.components.DetailRow
import net.hordeslop.studio.ui.components.HordeButton
import net.hordeslop.studio.ui.components.HordeIconButton
import net.hordeslop.studio.ui.components.HordeModalDialog
import net.hordeslop.studio.ui.components.ManagementLoadingBar
import net.hordeslop.studio.ui.components.ManagementModalHeaderRow
import net.hordeslop.studio.ui.components.ModeratorModeActiveBanner
import net.hordeslop.studio.ui.components.ModeratorModeToggleButton
import net.hordeslop.studio.ui.components.StatusFlagPillRow
import net.hordeslop.studio.ui.components.HordeOutlinedButton
import net.hordeslop.studio.ui.components.HordeSwitch
import net.hordeslop.studio.ui.components.HordeTextButton
import net.hordeslop.studio.ui.components.HordeToastBanner
import net.hordeslop.studio.ui.components.HordeTooltipBox
import net.hordeslop.studio.ui.components.StatTile
import net.hordeslop.studio.ui.theme.HordeColors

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
        initialRecipient = studio.kudosTransferInitialRecipient,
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
    initialRecipient: String? = null,
) {
    var recipientInput by remember(initialRecipient) { mutableStateOf(initialRecipient.orEmpty()) }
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
                    text = "${HordeFormatters.formatWhole(currentKudos)} avail",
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
                    color = HordeColors.OnPrimaryInk,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        HordeToastBanner(
            message = toastMessage,
            onClear = onDismissToast,
            autoDismissMillis = null,
            showDismissButton = true,
        )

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
                    "Send ${HordeFormatters.formatWhole(amount)} kudos to user ID $recipientId? This exceeds 1,000 kudos or 5% of your balance and cannot be undone.",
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
                    Text("Confirm Send", color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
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
    onOpenStyles: (creatorQuery: String?) -> Unit = {},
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
        onOpenStyles = { creatorQuery ->
            vm.setProfileModalVisible(false)
            onOpenStyles(creatorQuery)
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
    onOpenStyles: (creatorQuery: String?) -> Unit = {},
    onDismiss: () -> Unit,
    isOwnProfile: Boolean = stats.isOwnProfile,
    canTransferKudos: Boolean = false,
    onTransferKudos: ((String) -> Unit)? = null,
    onRequirePersonalKeyForKudos: (() -> Unit)? = null,
) {
    val baseUsername = HordeManagementPolicy.extractEditableUsername(stats.username, stats.userId)
    val usernameDraft = rememberFocusGuardedDraftState(
        externalValue = baseUsername,
        resetKey = stats.userId,
        normalizeBeforeCommit = { raw -> HordeManagementPolicy.extractEditableUsername(raw, stats.userId) },
    ) { cleanDraft ->
        if (cleanDraft != baseUsername) {
            onUpdateFields(cleanDraft, null, null)
        }
    }
    val contactDraft = rememberFocusGuardedDraftState(
        externalValue = stats.contact ?: "",
        resetKey = stats.userId,
    ) { draft ->
        if (draft.trim() != (stats.contact ?: "")) {
            onUpdateFields(null, draft, null)
        }
    }

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("user_profile_modal"),
        header = {
            ManagementModalHeaderRow(
                icon = Icons.Outlined.Person,
                title = "Profile & Settings",
            ) {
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
        HordeToastBanner(
            message = toastMessage,
            onClear = onDismissToast,
            autoDismissMillis = null,
            showDismissButton = true,
        )

        ManagementLoadingBar(visible = saving)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UserProfileBodyContent(
                stats = stats,
                usernameDraft = usernameDraft,
                contactDraft = contactDraft,
                onUpdateFields = onUpdateFields,
                onOpenWorkers = onOpenWorkers,
                onOpenSharedKeys = onOpenSharedKeys,
                onOpenStyles = onOpenStyles,
                isOwnProfile = isOwnProfile,
                canTransferKudos = canTransferKudos,
                onTransferKudos = onTransferKudos,
                onRequirePersonalKeyForKudos = onRequirePersonalKeyForKudos,
                canModerateProfile = canModerateProfile,
                moderationSaving = moderationSaving,
                viewerUserId = viewerUserId,
                onModerateUser = onModerateUser,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserModerationSection(
    stats: UserStatsSummary,
    saving: Boolean,
    viewerUserId: Long,
    onModerateUser: (userId: Long, patch: UserModerationPatch, onComplete: (Boolean) -> Unit) -> Unit,
) {
    val targetHandle = HordeManagementPolicy.formatUserHandle(stats.username, stats.userId)
    val baseUsername = HordeManagementPolicy.extractEditableUsername(stats.username, stats.userId)
    val baseContact = stats.contact ?: ""
    val baseConcurrency = stats.concurrency.toString()
    val baseProxiedConcurrency = stats.proxiedConcurrency?.toString() ?: ""
    val baseUsageMultiplier = stats.usageMultiplier?.toString() ?: ""
    val baseWorkerInvited = stats.workerInvited.toString()
    val baseMonthlyKudos = stats.monthlyKudosAmount.toString()
    val baseAdminComment = stats.adminComment ?: ""
    val baseTrusted = stats.trusted
    val baseModerator = stats.moderator
    val baseCustomizer = stats.customizer
    val baseVpn = stats.vpn ?: false
    val baseService = stats.service
    val baseEducation = stats.education
    val baseSpecial = stats.special ?: false
    val baseFlagged = stats.flagged ?: false
    val basePublicWorkers = stats.publicWorkers

    var usernameInput by remember(stats.userId) { mutableStateOf(baseUsername) }
    var contactInput by remember(stats.userId) { mutableStateOf(baseContact) }
    var publicWorkers by remember(stats.userId) { mutableStateOf(basePublicWorkers) }
    var concurrencyInput by remember(stats.userId) { mutableStateOf(baseConcurrency) }
    var proxiedConcurrencyInput by remember(stats.userId) { mutableStateOf(baseProxiedConcurrency) }
    var usageMultiplierInput by remember(stats.userId) { mutableStateOf(baseUsageMultiplier) }
    var workerInvitedInput by remember(stats.userId) { mutableStateOf(baseWorkerInvited) }
    var monthlyKudosInput by remember(stats.userId) { mutableStateOf(baseMonthlyKudos) }
    var kudosDeltaInput by remember(stats.userId) { mutableStateOf("") }
    var adminCommentInput by remember(stats.userId) { mutableStateOf(baseAdminComment) }

    var trusted by remember(stats.userId) { mutableStateOf(baseTrusted) }
    var moderator by remember(stats.userId) { mutableStateOf(baseModerator) }
    var customizer by remember(stats.userId) { mutableStateOf(baseCustomizer) }
    var vpn by remember(stats.userId) { mutableStateOf(baseVpn) }
    var service by remember(stats.userId) { mutableStateOf(baseService) }
    var education by remember(stats.userId) { mutableStateOf(baseEducation) }
    var special by remember(stats.userId) { mutableStateOf(baseSpecial) }
    var flagged by remember(stats.userId) { mutableStateOf(baseFlagged) }
    var filteredChoice by remember(stats.userId) { mutableStateOf<Boolean?>(null) }

    var validationError by remember(stats.userId) { mutableStateOf<String?>(null) }
    var pendingConfirm by remember(stats.userId) { mutableStateOf<Pair<UserModerationPatch, List<String>>?>(null) }

    fun resetDraftsToStats() {
        usernameInput = baseUsername
        contactInput = baseContact
        publicWorkers = basePublicWorkers
        concurrencyInput = baseConcurrency
        proxiedConcurrencyInput = baseProxiedConcurrency
        usageMultiplierInput = baseUsageMultiplier
        workerInvitedInput = baseWorkerInvited
        monthlyKudosInput = baseMonthlyKudos
        kudosDeltaInput = ""
        adminCommentInput = baseAdminComment
        trusted = baseTrusted
        moderator = baseModerator
        customizer = baseCustomizer
        vpn = baseVpn
        service = baseService
        education = baseEducation
        special = baseSpecial
        flagged = baseFlagged
        filteredChoice = null
        validationError = null
    }

    LaunchedEffect(
        stats.userId,
        baseUsername,
        baseContact,
        basePublicWorkers,
        baseConcurrency,
        baseProxiedConcurrency,
        baseUsageMultiplier,
        baseWorkerInvited,
        baseMonthlyKudos,
        baseAdminComment,
        baseTrusted,
        baseModerator,
        baseCustomizer,
        baseVpn,
        baseService,
        baseEducation,
        baseSpecial,
        baseFlagged,
    ) {
        resetDraftsToStats()
    }

    fun submitPatchWithConfirmation(patch: UserModerationPatch) {
        val err = HordeManagementPolicy.validateUserModerationPatch(patch)
        if (err != null) {
            validationError = err
            return
        }
        validationError = null
        val reasons = HordeManagementPolicy.highImpactModerationReasons(
            patch = patch,
            targetProfile = stats,
            viewerUserId = viewerUserId,
        )
        if (reasons.isNotEmpty()) {
            pendingConfirm = patch to reasons
        } else {
            onModerateUser(stats.userId, patch) { ok ->
                if (ok) kudosDeltaInput = ""
            }
        }
    }

    fun buildDraftPatch(): UserModerationPatch? {
        val cleanUsername = HordeManagementPolicy.extractEditableUsername(usernameInput, stats.userId).trim()
        val usernameChange = cleanUsername.takeIf { it != baseUsername }
        val trimmedContact = contactInput.trim()
        val contactChange = trimmedContact.takeIf { it != baseContact }
        val trimmedAdminComment = adminCommentInput.trim()
        val adminCommentChange = trimmedAdminComment.takeIf { it != baseAdminComment }

        val trimmedConc = concurrencyInput.trim()
        val concChange = if (trimmedConc != baseConcurrency) {
            trimmedConc.toIntOrNull() ?: run {
                validationError = "Concurrency must be a whole number between 0 and 500"
                return null
            }
        } else {
            null
        }

        val trimmedProxiedConc = proxiedConcurrencyInput.trim()
        val proxiedConcChange = if (trimmedProxiedConc != baseProxiedConcurrency) {
            trimmedProxiedConc.toIntOrNull() ?: run {
                validationError = "Proxied concurrency must be a whole number between 0 and 500"
                return null
            }
        } else {
            null
        }

        val trimmedMult = usageMultiplierInput.trim()
        val multChange = if (trimmedMult != baseUsageMultiplier) {
            trimmedMult.toDoubleOrNull() ?: run {
                validationError = "Usage multiplier must be a decimal between 0.1 and 10.0"
                return null
            }
        } else {
            null
        }

        val trimmedInvited = workerInvitedInput.trim()
        val invitedChange = if (trimmedInvited != baseWorkerInvited) {
            trimmedInvited.toIntOrNull() ?: run {
                validationError = "Workers invited must be a non-negative whole number"
                return null
            }
        } else {
            null
        }

        val trimmedMonthly = monthlyKudosInput.trim()
        val monthlyChange = if (trimmedMonthly != baseMonthlyKudos) {
            trimmedMonthly.toIntOrNull() ?: run {
                validationError = "Monthly kudos must be a non-negative whole number"
                return null
            }
        } else {
            null
        }

        val trimmedDelta = kudosDeltaInput.trim()
        val kudosDeltaChange = if (trimmedDelta.isNotEmpty()) {
            trimmedDelta.toDoubleOrNull() ?: run {
                validationError = "Kudos adjustment must be a valid non-zero number"
                return null
            }
        } else {
            null
        }

        return UserModerationPatch(
            username = usernameChange,
            contact = contactChange,
            publicWorkers = publicWorkers.takeIf { it != basePublicWorkers },
            kudosDelta = kudosDeltaChange,
            concurrency = concChange,
            proxiedConcurrency = proxiedConcChange,
            usageMultiplier = multChange,
            workerInvited = invitedChange,
            monthlyKudos = monthlyChange,
            trusted = trusted.takeIf { it != baseTrusted },
            moderator = moderator.takeIf { it != baseModerator },
            customizer = customizer.takeIf { it != baseCustomizer },
            vpn = vpn.takeIf { it != baseVpn },
            service = service.takeIf { it != baseService },
            education = education.takeIf { it != baseEducation },
            special = special.takeIf { it != baseSpecial },
            flagged = flagged.takeIf { it != baseFlagged },
            filtered = filteredChoice,
            adminComment = adminCommentChange,
        )
    }

    Surface(
        color = HordeColors.SubCardSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .testTag("user_moderation_section"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Moderator Actions",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.AmberText,
                )
            }
            Text(
                text = "Target: $targetHandle — edits submit only when you tap Apply.",
                fontSize = 11.sp,
                color = HordeColors.TextMuted,
            )

            validationError?.let { msg ->
                Surface(
                    color = HordeColors.RoseZone.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.RoseZone.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .testTag("mod_user_validation_error"),
                ) {
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = HordeColors.RoseText,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }

            OutlinedTextField(
                value = usernameInput,
                onValueChange = {
                    usernameInput = it
                    validationError = null
                },
                singleLine = true,
                enabled = !saving,
                label = { Text("Username (3–100 chars)") },
                suffix = { Text("#${stats.userId}", color = HordeColors.TextMuted) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mod_user_username_input"),
            )

            OutlinedTextField(
                value = contactInput,
                onValueChange = {
                    contactInput = it
                    validationError = null
                },
                singleLine = true,
                enabled = !saving,
                label = { Text("Contact (5–500 chars)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mod_user_contact_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = kudosDeltaInput,
                    onValueChange = {
                        kudosDeltaInput = it
                        validationError = null
                    },
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Kudos Delta (+/-)") },
                    placeholder = { Text("e.g. 500 or -250") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mod_user_kudos_delta_input"),
                )
                OutlinedTextField(
                    value = monthlyKudosInput,
                    onValueChange = {
                        monthlyKudosInput = it
                        validationError = null
                    },
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Monthly Kudos") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mod_user_monthly_kudos_input"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = concurrencyInput,
                    onValueChange = {
                        concurrencyInput = it
                        validationError = null
                    },
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Concurrency (0–500)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mod_user_concurrency_input"),
                )
                OutlinedTextField(
                    value = proxiedConcurrencyInput,
                    onValueChange = {
                        proxiedConcurrencyInput = it
                        validationError = null
                    },
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Proxied Conc. (0–500)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mod_user_proxied_concurrency_input"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = usageMultiplierInput,
                    onValueChange = {
                        usageMultiplierInput = it
                        validationError = null
                    },
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Usage Mult. (0.1–10.0)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mod_user_usage_multiplier_input"),
                )
                OutlinedTextField(
                    value = workerInvitedInput,
                    onValueChange = {
                        workerInvitedInput = it
                        validationError = null
                    },
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Workers Invited") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mod_user_worker_invited_input"),
                )
            }

            OutlinedTextField(
                value = adminCommentInput,
                onValueChange = {
                    adminCommentInput = it
                    validationError = null
                },
                enabled = !saving,
                minLines = 2,
                maxLines = 4,
                label = { Text("Admin Comment (5–500 chars)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mod_user_admin_comment_input"),
            )

            Text(
                text = "Trust, Roles & Account Flags",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )

            ModFlagSwitchRow("Trusted", "Exempt user & workers from suspicion", trusted, !saving, "mod_user_flag_trusted_switch") {
                trusted = it
                validationError = null
            }
            ModFlagSwitchRow("Moderator", "Grant or revoke AI Horde moderator privileges", moderator, !saving, "mod_user_flag_moderator_switch") {
                moderator = it
                validationError = null
            }
            ModFlagSwitchRow("Public Workers", "Expose worker IDs publicly on profile", publicWorkers, !saving, "mod_user_flag_public_workers_switch") {
                publicWorkers = it
                validationError = null
            }
            ModFlagSwitchRow("Customizer", "Serve custom models not in Model Reference", customizer, !saving, "mod_user_flag_customizer_switch") {
                customizer = it
                validationError = null
            }
            ModFlagSwitchRow("VPN", "Allow onboarding workers behind a VPN", vpn, !saving, "mod_user_flag_vpn_switch") {
                vpn = it
                validationError = null
            }
            ModFlagSwitchRow("Service Account", "Mark account as a proxy service account", service, !saving, "mod_user_flag_service_switch") {
                service = it
                validationError = null
            }
            ModFlagSwitchRow("Education", "Apply education account restrictions", education, !saving, "mod_user_flag_education_switch") {
                education = it
                validationError = null
            }
            ModFlagSwitchRow("Special", "Allow special request payloads", special, !saving, "mod_user_flag_special_switch") {
                special = it
                validationError = null
            }
            ModFlagSwitchRow(
                label = "Flagged",
                subtitle = "Blocks kudos transfers & puts all workers into permanent maintenance",
                checked = flagged,
                enabled = !saving,
                tag = "mod_user_flag_flagged_switch",
                labelColor = if (flagged) HordeColors.RoseText else HordeColors.TextPrimary,
            ) {
                flagged = it
                validationError = null
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Replacement Filter Override (filtered)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = HordeColors.TextPrimary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        Triple(null, "Unchanged", "mod_user_filtered_unchanged_chip"),
                        Triple(true, "Force ON", "mod_user_filtered_on_chip"),
                        Triple(false, "Force OFF", "mod_user_filtered_off_chip"),
                    ).forEach { (choice, label, chipTag) ->
                        FilterChip(
                            selected = filteredChoice == choice,
                            onClick = {
                                if (!saving) {
                                    filteredChoice = choice
                                    validationError = null
                                }
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HordeColors.AmberZone.copy(alpha = 0.22f),
                                selectedLabelColor = HordeColors.AmberText,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(chipTag),
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HordeButton(
                    tooltip = "Submit modified moderation fields for $targetHandle",
                    onClick = {
                        val patch = buildDraftPatch() ?: return@HordeButton
                        submitPatchWithConfirmation(patch)
                    },
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mod_user_apply_changes_button"),
                ) {
                    Text(
                        text = if (saving) "Applying..." else "Apply Moderation Changes",
                        color = HordeColors.OnPrimaryInk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }

                HordeTextButton(
                    tooltip = "Discard unapplied moderation edits",
                    onClick = { resetDraftsToStats() },
                    enabled = !saving,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mod_user_reset_draft_button"),
                ) {
                    Text("Reset Draft", color = HordeColors.TextSecondary, fontSize = 12.sp)
                }
            }

            Text(
                text = "Safety & Service Quick Actions",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HordeColors.TextPrimary,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HordeOutlinedButton(
                    tooltip = "Reset accumulated suspicion back to 0 for $targetHandle",
                    onClick = { submitPatchWithConfirmation(UserModerationPatch(resetSuspicion = true)) },
                    enabled = !saving,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mod_user_reset_suspicion_button"),
                ) {
                    Text("Reset Suspicion", fontSize = 12.sp)
                }

                HordeOutlinedButton(
                    tooltip = "Generate or rotate service account proxy passkey for $targetHandle",
                    onClick = { submitPatchWithConfirmation(UserModerationPatch(generateProxyPasskey = true)) },
                    enabled = !saving,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mod_user_rotate_proxy_passkey_button"),
                ) {
                    Icon(Icons.Outlined.Key, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Rotate Proxy Passkey", fontSize = 12.sp)
                }
            }
        }
    }

    pendingConfirm?.let { (patch, reasons) ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            containerColor = HordeColors.CardSurface,
            modifier = Modifier.testTag("mod_user_confirm_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                )
            },
            title = {
                Text(
                    text = "Confirm Moderation Action",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HordeColors.TextPrimary,
                )
            },
            text = {
                Text(
                    text = "Apply the following changes to $targetHandle?

" +
                        reasons.joinToString("
") { "• $it" },
                    fontSize = 13.sp,
                    color = HordeColors.TextSecondary,
                )
            },
            confirmButton = {
                HordeButton(
                    tooltip = "Confirm moderation update for $targetHandle",
                    onClick = {
                        pendingConfirm = null
                        onModerateUser(stats.userId, patch) { ok ->
                            if (ok) kudosDeltaInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HordeColors.AmberZone),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mod_user_confirm_button"),
                ) {
                    Text(
                        text = "Confirm",
                        color = HordeColors.OnPrimaryInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                HordeTextButton(
                    tooltip = "Cancel moderation action",
                    onClick = { pendingConfirm = null },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mod_user_cancel_confirm_button"),
                ) {
                    Text("Cancel", color = HordeColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ModFlagSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    labelColor: androidx.compose.ui.graphics.Color = HordeColors.TextPrimary,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = labelColor)
            Text(subtitle, fontSize = 11.sp, color = HordeColors.TextMuted)
        }
        HordeSwitch(
            checked = checked,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            modifier = Modifier.testTag(tag),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserProfileBodyContent(
    stats: UserStatsSummary,
    usernameDraft: FocusGuardedDraftState,
    contactDraft: FocusGuardedDraftState,
    onUpdateFields: (username: String?, contact: String?, publicWorkers: Boolean?) -> Unit,
    onOpenWorkers: () -> Unit,
    onOpenSharedKeys: () -> Unit,
    onOpenStyles: (creatorQuery: String?) -> Unit,
    isOwnProfile: Boolean,
    canTransferKudos: Boolean,
    onTransferKudos: ((String) -> Unit)?,
    onRequirePersonalKeyForKudos: (() -> Unit)? = null,
    canModerateProfile: Boolean = false,
    moderationSaving: Boolean = false,
    viewerUserId: Long = 0L,
    onModerateUser: ((userId: Long, patch: UserModerationPatch, onComplete: (Boolean) -> Unit) -> Unit)? = null,
) {
            if (isOwnProfile && stats.authMode == AuthMode.USER_KEY && stats.userId > 0L) {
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

                        BlurCommitTextField(
                            state = usernameDraft,
                            label = { Text("Username (3–100 chars)") },
                            suffix = {
                                Text(
                                    text = "#${stats.userId}",
                                    color = HordeColors.TextMuted,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_username_input"),
                        )

                        BlurCommitTextField(
                            state = contactDraft,
                            label = { Text("Contact (optional, 5–500 chars)") },
                            placeholder = { Text("Email, Discord, or Matrix handle") },
                            modifier = Modifier
                                .fillMaxWidth()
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
                                HordeSwitch(
                                    checked = stats.publicWorkers,
                                    onCheckedChange = { checked ->
                                        onUpdateFields(null, null, checked)
                                    },
                                    modifier = Modifier.testTag("profile_public_workers_switch"),
                                )
                            }
                        }
                    }
                }
            } else if (canModerateProfile && onModerateUser != null && stats.userId > 0L) {
                // Render UserModerationSection instead of own-profile locked message when moderating third-party profile
            } else if (isOwnProfile) {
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

            val inspectedHandle = if (!isOwnProfile && stats.userId > 0L) {
                HordeManagementPolicy.formatUserHandle(stats.username, stats.userId)
            } else {
                null
            }
            val directKudosTransferEnabled = inspectedHandle != null && canTransferKudos && onTransferKudos != null
            val transferKudosAction: (() -> Unit)? = when {
                directKudosTransferEnabled -> ({ onTransferKudos!!(inspectedHandle!!) })
                inspectedHandle != null && onRequirePersonalKeyForKudos != null -> onRequirePersonalKeyForKudos
                else -> null
            }
            val transferKudosTooltip = if (directKudosTransferEnabled) {
                "Transfer kudos to $inspectedHandle"
            } else {
                "Add a personal AI Horde API key in Settings to transfer kudos"
            }

            if (inspectedHandle != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = inspectedHandle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HordeColors.TextPrimary,
                        modifier = Modifier.weight(1f).testTag("inspected_user_header"),
                    )
                    if (transferKudosAction != null) {
                        HordeOutlinedButton(
                            tooltip = transferKudosTooltip,
                            onClick = transferKudosAction,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_transfer_kudos_button"),
                        ) {
                            Icon(Icons.Outlined.Toll, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Transfer Kudos", fontSize = 12.sp)
                        }
                    }
                }
            }

            if (stats.authMode == AuthMode.USER_KEY || !isOwnProfile) {
                Surface(
                    color = HordeColors.SubCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Account Overview", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)

                        val presence = stats.fieldPresence
                        val presentFlags = buildList {
                            if (presence.trusted) add("Trusted" to stats.trusted)
                            if (presence.moderator) add("Moderator" to stats.moderator)
                            if (presence.service) add("Service" to stats.service)
                            if (presence.education) add("Education" to stats.education)
                            if (presence.customizer) add("Customizer" to stats.customizer)
                            if (presence.pseudonymous) add("Pseudonymous" to stats.pseudonymous)
                            if (presence.deleted) add("Deleted" to stats.deleted)
                            stats.flagged?.let { add("Flagged" to it) }
                            stats.vpn?.let { add("VPN" to it) }
                            stats.special?.let { add("Special" to it) }
                            stats.suspicious?.let { add("Suspicious ($it)" to (it > 0)) }
                        }
                        if (presentFlags.isNotEmpty()) {
                            StatusFlagPillRow(
                                flags = presentFlags,
                                inactiveContainerColor = HordeColors.CardSurface,
                            )
                        }

                        val statTiles = buildList<@Composable (Modifier) -> Unit> {
                            add { mod -> StatTile("User ID", "#${stats.userId}", mod) }
                            if (presence.kudos) {
                                add { mod ->
                                    if (transferKudosAction != null) {
                                        StatTile(
                                            label = "Kudos",
                                            value = HordeFormatters.formatWhole(stats.kudos),
                                            modifier = mod,
                                            valueColor = HordeColors.TealSoft,
                                            onClick = transferKudosAction,
                                            tooltip = if (directKudosTransferEnabled) {
                                                "Tap to transfer kudos to $inspectedHandle"
                                            } else {
                                                "Add a personal AI Horde API key in Settings to transfer kudos"
                                            },
                                            surfaceModifier = Modifier.testTag("profile_kudos_tile"),
                                            trailingValueText = "Transfer",
                                            showChevron = false,
                                        )
                                    } else {
                                        StatTile(
                                            label = "Kudos",
                                            value = HordeFormatters.formatWhole(stats.kudos),
                                            modifier = mod,
                                            valueColor = HordeColors.TealSoft,
                                            surfaceModifier = Modifier.testTag("profile_kudos_tile"),
                                        )
                                    }
                                }
                            }
                            if (presence.concurrency) {
                                add { mod -> StatTile("Concurrency", "${stats.concurrency}", mod) }
                            }
                            if (presence.workerInvited) {
                                add { mod -> StatTile("Workers Invited", "${stats.workerInvited}", mod) }
                            }
                            if (presence.activeGenerations) {
                                add { mod -> StatTile("Active Gens", "${stats.activeGenerationsCount}", mod) }
                            }
                            if (presence.accountAge) {
                                add { mod -> StatTile("Account Age", HordeManagementPolicy.formatDurationSeconds(stats.accountAgeSeconds.toLong()), mod) }
                            }
                            if (presence.workerCount) {
                                val workersClickable = isOwnProfile || (stats.workerCount > 0 && stats.workersVisible != false)
                                add { mod ->
                                    StatTile(
                                        label = "Workers",
                                        value = "${stats.workerCount}",
                                        modifier = mod,
                                        onClick = if (workersClickable) onOpenWorkers else null,
                                        tooltip = when {
                                            isOwnProfile -> "Manage your AI Horde workers, maintenance, and messages"
                                            workersClickable -> "View workers owned by this user"
                                            stats.workerCount == 0 -> "This user has no workers"
                                            else -> "Workers are hidden for this user"
                                        },
                                        surfaceModifier = Modifier.testTag("profile_workers_tile"),
                                    )
                                }
                            }
                            if (presence.monthlyKudos) {
                                add { mod -> StatTile("Monthly Kudos", "${stats.monthlyKudosAmount}", mod) }
                            }
                            stats.evaluatingKudos?.let { ev ->
                                add { mod -> StatTile("Evaluating Kudos", HordeFormatters.formatWhole(ev), mod) }
                            }
                            stats.usageMultiplier?.let { mult ->
                                add { mod -> StatTile("Usage Multiplier", HordeFormatters.formatDecimal1(mult), mod) }
                            }
                            stats.proxiedConcurrency?.let { pc ->
                                add { mod -> StatTile("Proxied Conc.", "$pc", mod) }
                            }
                        }
                        statTiles.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { tile -> tile(Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        if (!isOwnProfile) {
                            stats.contact?.takeIf { it.isNotBlank() }?.let { contact ->
                                DetailRow("Contact", contact)
                            }
                        }
                        stats.monthlyKudosLastReceived?.let { lastMonthly ->
                            DetailRow("Monthly Kudos Last Received", lastMonthly, monospace = true)
                        }
                        stats.adminComment?.takeIf { it.isNotBlank() }?.let { comment ->
                            DetailRow("Admin Comment", comment)
                        }
                        stats.proxyPasskey?.takeIf { it.isNotBlank() }?.let { passkey ->
                            DetailRow("Proxy Passkey", passkey, monospace = true)
                        }
                        if (isOwnProfile && presence.sharedKeys) {
                            ClickableProfileListRow(
                                label = "Shared Keys (${stats.sharedKeyIds.size})",
                                value = if (stats.sharedKeyIds.isEmpty()) "None" else stats.sharedKeyIds.joinToString("\n"),
                                tooltip = "Manage your AI Horde shared API keys",
                                testTagValue = "profile_shared_keys_trigger",
                                monospace = true,
                                onClick = onOpenSharedKeys,
                            )
                        } else if (!isOwnProfile && presence.sharedKeys) {
                            DetailRow(
                                label = "Shared Keys (${stats.sharedKeyIds.size})",
                                value = if (stats.sharedKeyIds.isEmpty()) "None" else stats.sharedKeyIds.joinToString("\n"),
                                monospace = true,
                            )
                        }
                        if (presence.styles) {
                            ClickableProfileListRow(
                                label = "Styles (${stats.userStyles.size})",
                                value = if (stats.userStyles.isEmpty()) "None" else stats.userStyles.joinToString(", ") { "${it.name} (${it.type})" },
                                tooltip = "Browse AI Horde styles & templates",
                                testTagValue = "profile_styles_trigger",
                                onClick = {
                                    val creatorQuery = stats.userId.takeIf { it > 0L }?.let { "#$it" }
                                    onOpenStyles(creatorQuery)
                                },
                            )
                        }
                    }
                }

                if (canModerateProfile && onModerateUser != null && stats.userId > 0L) {
                    UserModerationSection(
                        stats = stats,
                        saving = moderationSaving,
                        viewerUserId = viewerUserId,
                        onModerateUser = onModerateUser,
                    )
                }

                stats.kudosDetails?.let { kd ->
                    val kudosTiles = buildList<Pair<String, Double>> {
                        kd.accumulated?.let { add("Accumulated" to it) }
                        kd.gifted?.let { add("Gifted" to it) }
                        kd.received?.let { add("Received" to it) }
                        kd.donated?.let { add("Donated" to it) }
                        kd.recurring?.let { add("Recurring" to it) }
                        kd.awarded?.let { add("Awarded" to it) }
                        kd.styled?.let { add("Styled" to it) }
                        kd.admin?.let { add("Admin" to it) }
                    }
                    if (kudosTiles.isNotEmpty()) {
                        Surface(
                            color = HordeColors.SubCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Kudos Breakdown", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                                kudosTiles.chunked(2).forEach { pair ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { (label, value) ->
                                            StatTile(label, HordeFormatters.formatWhole(value), Modifier.weight(1f))
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                val hasUsageRow = stats.fieldPresence.usage && (stats.fieldPresence.usageRequests || stats.fieldPresence.usageMegapixelsteps)
                val hasContribRow = stats.fieldPresence.contributions && (stats.fieldPresence.contributionsFulfillments || stats.fieldPresence.contributionsMegapixelsteps)
                val recordRows = stats.records?.let { r ->
                    buildList<Pair<String, String>> {
                        fun formatThing(thing: UserThingRecord): String? = listOfNotNull(
                            thing.requests?.let { "Reqs: $it" },
                            thing.megapixelsteps?.let { "MPsteps: ${HordeFormatters.formatDecimal1(it)}" },
                            thing.tokens?.let { "Tokens: $it" },
                        ).takeIf { it.isNotEmpty() }?.joinToString(" · ")
                        fun formatAmount(amount: UserAmountRecord): String? = listOfNotNull(
                            amount.image?.let { "Image: $it" },
                            amount.text?.let { "Text: $it" },
                            amount.interrogation?.let { "Interrogation: $it" },
                        ).takeIf { it.isNotEmpty() }?.joinToString(" · ")
                        r.usage?.let(::formatThing)?.let { add("Records Usage" to it) }
                        r.contribution?.let(::formatThing)?.let { add("Records Contribution" to it) }
                        r.fulfillment?.let(::formatAmount)?.let { add("Fulfillments" to it) }
                        r.request?.let(::formatAmount)?.let { add("Requests" to it) }
                        r.style?.let(::formatAmount)?.let { add("Styled Usage" to it) }
                    }
                }.orEmpty()
                if (hasUsageRow || hasContribRow || recordRows.isNotEmpty()) {
                    Surface(
                        color = HordeColors.SubCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HordeColors.BorderSubtle, RoundedCornerShape(10.dp)),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Usage, Contributions & Records", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HordeColors.TextPrimary)
                            if (hasUsageRow) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (stats.fieldPresence.usageRequests) {
                                        StatTile("Usage Reqs", "${stats.usageRequests}", Modifier.weight(1f))
                                    }
                                    if (stats.fieldPresence.usageMegapixelsteps) {
                                        StatTile("Usage MPsteps", HordeFormatters.formatDecimal1(stats.usageMegapixelsteps), Modifier.weight(1f))
                                    }
                                }
                            }
                            if (hasContribRow) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (stats.fieldPresence.contributionsFulfillments) {
                                        StatTile("Worker Fulfillments", "${stats.contributionsFulfillments}", Modifier.weight(1f))
                                    }
                                    if (stats.fieldPresence.contributionsMegapixelsteps) {
                                        StatTile("Worker MPsteps", HordeFormatters.formatDecimal1(stats.contributionsMegapixelsteps), Modifier.weight(1f))
                                    }
                                }
                            }
                            recordRows.forEach { (label, value) ->
                                DetailRow(label = label, value = value, monospace = true)
                            }
                        }
                    }
                }
            }
}

@Composable
fun UserLookupModal(
    studio: StudioUiState,
    vm: MainViewModel,
    onOpenAppSettings: () -> Unit,
    onOpenStyles: (creatorQuery: String?) -> Unit = {},
    openWorkersModal: Boolean = true,
) {
    UserLookupModalContent(
        query = studio.inspectedUserLookupQuery,
        loading = studio.inspectedUserLookupLoading,
        error = studio.inspectedUserLookupError,
        profile = studio.inspectedUserProfile,
        viewerStats = studio.userStats,
        moderationSaving = studio.inspectedUserModSaving,
        toastMessage = studio.toastMessage,
        onDismissToast = vm::clearToast,
        onQueryChange = vm::setInspectedUserLookupQuery,
        onSubmitLookup = vm::lookupUserProfileByQuery,
        onClear = vm::clearInspectedUserProfile,
        onTransferKudos = { recipient ->
            vm.setUserLookupModalVisible(false)
            vm.openKudosTransferFor(recipient)
        },
        onRequirePersonalKeyForKudos = {
            vm.showToast("Add a personal AI Horde API key in Settings to transfer kudos")
        },
        onOpenWorkers = { profile -> vm.openWorkersForUser(profile.userId, openModal = openWorkersModal) },
        onOpenStyles = { creatorQuery ->
            vm.setUserLookupModalVisible(false)
            onOpenStyles(creatorQuery)
        },
        onOpenSharedKeys = {
            vm.setUserLookupModalVisible(false)
            vm.setSharedKeysModalVisible(true)
        },
        onOpenAppSettings = {
            vm.setUserLookupModalVisible(false)
            onOpenAppSettings()
        },
        onUpdateOwnFields = vm::updateUserProfileFields,
        onModerateUser = vm::moderateInspectedUser,
        onDismiss = { vm.setUserLookupModalVisible(false) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserLookupModalContent(
    query: String,
    loading: Boolean,
    error: String?,
    profile: UserStatsSummary?,
    viewerStats: UserStatsSummary,
    moderationSaving: Boolean = false,
    toastMessage: String? = null,
    onDismissToast: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onSubmitLookup: (String) -> Unit,
    onClear: () -> Unit,
    onTransferKudos: (String) -> Unit,
    onRequirePersonalKeyForKudos: (() -> Unit)? = null,
    onOpenWorkers: (UserStatsSummary) -> Unit,
    onOpenStyles: (String?) -> Unit,
    onOpenSharedKeys: () -> Unit = {},
    onOpenAppSettings: () -> Unit,
    onUpdateOwnFields: (username: String?, contact: String?, publicWorkers: Boolean?) -> Unit = { _, _, _ -> },
    onModerateUser: ((userId: Long, patch: UserModerationPatch, onComplete: (Boolean) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var moderatorModeEnabled by remember { mutableStateOf(false) }
    val isModerator = HordeManagementPolicy.isModeratorCapable(viewerStats)
    val canModerateProfile = HordeManagementPolicy.canModerateUser(
        viewerStats = viewerStats,
        targetProfile = profile,
        moderatorModeActive = moderatorModeEnabled,
    )

    HordeModalDialog(
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        minVerticalMargin = 32.dp,
        modifier = Modifier.testTag("user_lookup_modal"),
        header = {
            val headerActions: @Composable () -> Unit = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    ModeratorModeToggleButton(
                        isModerator = isModerator,
                        active = moderatorModeEnabled,
                        onActiveChange = { moderatorModeEnabled = it },
                        screenLabel = "User Lookup",
                        scopeDescription = "looked-up user accounts you do not own",
                        testTagPrefix = "user_lookup_mod_mode",
                    )
                    if (profile != null) {
                        HordeIconButton(
                            tooltip = "Refresh looked-up user profile",
                            onClick = {
                                onSubmitLookup(profile.userId.toString())
                            },
                            enabled = !loading && !moderationSaving,
                            modifier = Modifier.testTag("user_lookup_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh user profile",
                                tint = HordeColors.TealSoft,
                            )
                        }
                    }
                }
            }
            if (!isModerator) {
                ManagementModalHeaderRow(
                    icon = Icons.Outlined.Person,
                    title = "User Lookup",
                ) {
                    headerActions()
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth < 420.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = HordeColors.TealSoft)
                                Text(
                                    text = "User Lookup",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HordeColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                headerActions()
                            }
                        }
                    } else {
                        ManagementModalHeaderRow(
                            icon = Icons.Outlined.Person,
                            title = "User Lookup",
                        ) {
                            headerActions()
                        }
                    }
                }
            }
        },
        footer = {
            HordeTextButton(
                tooltip = "Close user lookup",
                onClick = onDismiss,
                modifier = Modifier.testTag("user_lookup_close_button"),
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

        ModeratorModeActiveBanner(
            visible = isModerator && moderatorModeEnabled,
            screenLabel = "User Lookup",
            onDeactivate = { moderatorModeEnabled = false },
            testTag = "user_lookup_mod_mode_active_banner",
        )

        UserLookupPanel(
            query = query,
            loading = loading,
            error = error,
            profile = profile,
            viewerAuthMode = viewerStats.authMode,
            onQueryChange = onQueryChange,
            onSubmitLookup = onSubmitLookup,
            onClear = onClear,
            onTransferKudos = onTransferKudos,
            onRequirePersonalKeyForKudos = onRequirePersonalKeyForKudos,
            onOpenWorkers = onOpenWorkers,
            onOpenStyles = onOpenStyles,
            onOpenSharedKeys = onOpenSharedKeys,
            onOpenAppSettings = onOpenAppSettings,
            onUpdateOwnFields = onUpdateOwnFields,
            canModerateProfile = canModerateProfile,
            moderationSaving = moderationSaving,
            viewerUserId = viewerStats.userId,
            onModerateUser = onModerateUser,
        )
    }
}

@Composable
fun UserLookupPanel(
    query: String,
    loading: Boolean,
    error: String?,
    profile: UserStatsSummary?,
    viewerAuthMode: AuthMode,
    onQueryChange: (String) -> Unit,
    onSubmitLookup: (String) -> Unit,
    onClear: () -> Unit,
    onTransferKudos: (String) -> Unit,
    onRequirePersonalKeyForKudos: (() -> Unit)? = null,
    onOpenWorkers: (UserStatsSummary) -> Unit,
    onOpenStyles: (String?) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenSharedKeys: () -> Unit = onOpenAppSettings,
    onUpdateOwnFields: (username: String?, contact: String?, publicWorkers: Boolean?) -> Unit = { _, _, _ -> },
    canModerateProfile: Boolean = false,
    moderationSaving: Boolean = false,
    viewerUserId: Long = 0L,
    onModerateUser: ((userId: Long, patch: UserModerationPatch, onComplete: (Boolean) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                label = { Text("User ID or username#id") },
                placeholder = { Text("e.g. 547884 or alice#547884") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (!loading && query.isNotBlank()) onSubmitLookup(query)
                    },
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("user_lookup_input"),
            )
            HordeButton(
                tooltip = "Look up AI Horde user profile",
                onClick = { onSubmitLookup(query) },
                enabled = !loading && query.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("user_lookup_submit_button"),
            ) {
                Text("Lookup", fontSize = 12.sp)
            }
            if (profile != null) {
                HordeIconButton(
                    tooltip = "Refresh profile #${profile.userId}",
                    onClick = { onSubmitLookup(profile.userId.toString()) },
                    enabled = !loading,
                    modifier = Modifier.testTag("user_lookup_panel_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh looked-up profile",
                        tint = HordeColors.TealSoft,
                    )
                }
            }
            if (query.isNotBlank() || profile != null) {
                HordeTextButton(
                    tooltip = "Clear lookup",
                    onClick = onClear,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_lookup_clear_button"),
                ) {
                    Text("Clear", fontSize = 12.sp)
                }
            }
        }
        ManagementLoadingBar(visible = loading || moderationSaving)
        error?.takeIf { it.isNotBlank() }?.let { msg ->
            Surface(
                color = HordeColors.AmberZone.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HordeColors.AmberZone.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .testTag("user_lookup_error_banner"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(msg, fontSize = 12.sp, color = HordeColors.AmberText, modifier = Modifier.weight(1f))
                    HordeTextButton(
                        tooltip = "Retry user lookup",
                        onClick = { onSubmitLookup(query) },
                        modifier = Modifier.testTag("user_lookup_retry_button"),
                    ) {
                        Text("Retry", fontSize = 12.sp, color = HordeColors.AmberText)
                    }
                }
            }
        }
        if (profile != null) {
            val baseUsername = HordeManagementPolicy.extractEditableUsername(profile.username, profile.userId)
            val usernameDraft = rememberFocusGuardedDraftState(
                externalValue = baseUsername,
                resetKey = profile.userId,
                normalizeBeforeCommit = { raw -> HordeManagementPolicy.extractEditableUsername(raw, profile.userId) },
            ) { cleanDraft ->
                if (profile.isOwnProfile && cleanDraft != baseUsername) {
                    onUpdateOwnFields(cleanDraft, null, null)
                }
            }
            val contactDraft = rememberFocusGuardedDraftState(
                externalValue = profile.contact ?: "",
                resetKey = profile.userId,
            ) { draft ->
                if (profile.isOwnProfile && draft.trim() != (profile.contact ?: "")) {
                    onUpdateOwnFields(null, draft, null)
                }
            }
            UserProfileBodyContent(
                stats = profile,
                usernameDraft = usernameDraft,
                contactDraft = contactDraft,
                onUpdateFields = onUpdateOwnFields,
                onOpenWorkers = { onOpenWorkers(profile) },
                onOpenSharedKeys = onOpenSharedKeys,
                onOpenStyles = onOpenStyles,
                isOwnProfile = profile.isOwnProfile,
                canTransferKudos = viewerAuthMode == AuthMode.USER_KEY && !profile.isOwnProfile && profile.userId > 0L,
                onTransferKudos = onTransferKudos,
                onRequirePersonalKeyForKudos = onRequirePersonalKeyForKudos,
                canModerateProfile = canModerateProfile,
                moderationSaving = moderationSaving,
                viewerUserId = viewerUserId,
                onModerateUser = onModerateUser,
            )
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
            ManagementModalHeaderRow(
                icon = Icons.Outlined.Key,
                title = "Shared Keys (${keys.size})",
            ) {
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
                        Icon(Icons.Outlined.Add, null, tint = HordeColors.OnPrimaryInk, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Create Key", fontSize = 12.sp, color = HordeColors.OnPrimaryInk, fontWeight = FontWeight.SemiBold)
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
        HordeToastBanner(
            message = toastMessage,
            onClear = onDismissToast,
            autoDismissMillis = null,
            showDismissButton = true,
        )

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

        ManagementLoadingBar(visible = loading)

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
        ConfirmDeleteDialog(
            title = "Delete Shared Key?",
            message = "Delete '${key.name}' (${key.id})? Any external app or client using this shared key will lose access immediately.",
            confirmTooltip = "Permanently delete this shared key",
            dismissTooltip = "Keep shared key",
            dialogTestTag = "shared_key_delete_confirm_dialog",
            confirmButtonTestTag = "shared_key_delete_confirm_button",
            onConfirm = {
                onDeleteKey(key)
                deletingKey = null
            },
            onDismiss = { deletingKey = null },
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
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DetailRow(
                    label = "Kudos",
                    value = if (sharedKey.kudos < 0) "Unlimited" else "${sharedKey.kudos}",
                    valueColor = HordeColors.TealSoft,
                    monospace = true,
                )
                DetailRow(
                    label = "Used",
                    value = "${sharedKey.utilized}",
                    valueColor = HordeColors.TextMuted,
                    monospace = true,
                )
                DetailRow(
                    label = "Max px",
                    value = if (sharedKey.maxImagePixels < 0) "∞" else "${sharedKey.maxImagePixels}",
                    valueColor = HordeColors.TextSecondary,
                    monospace = true,
                )
                DetailRow(
                    label = "Steps",
                    value = if (sharedKey.maxImageSteps < 0) "∞" else "${sharedKey.maxImageSteps}",
                    valueColor = HordeColors.TextSecondary,
                    monospace = true,
                )
                DetailRow(
                    label = "Tokens",
                    value = if (sharedKey.maxTextTokens < 0) "∞" else "${sharedKey.maxTextTokens}",
                    valueColor = HordeColors.TextSecondary,
                    monospace = true,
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
                    color = HordeColors.OnPrimaryInk,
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

// CI trigger fix comment
