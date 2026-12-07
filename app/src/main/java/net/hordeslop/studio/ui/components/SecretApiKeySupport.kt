package net.hordeslop.studio.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import net.hordeslop.studio.ui.theme.HordeColors

internal val PasswordApiKeyKeyboardOptions = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Password,
    imeAction = ImeAction.Done,
)

internal fun readClipboardApiKeyText(
    composeClipboard: ClipboardManager,
    context: Context,
): String? {
    val fromCompose = composeClipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }
    if (fromCompose != null) return fromCompose
    val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    val clip = systemClipboard?.primaryClip
    if (clip != null && clip.itemCount > 0) {
        return clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotBlank() }
    }
    return null
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.passwordAutofill(
    onFill: (String) -> Unit,
): Modifier {
    val currentOnFill by rememberUpdatedState(onFill)
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    val autofillNode = remember {
        AutofillNode(
            autofillTypes = listOf(AutofillType.Password),
            onFill = { filled -> currentOnFill(filled.trim()) },
        )
    }

    DisposableEffect(autofillTree, autofillNode) {
        autofillTree += autofillNode
        onDispose {
            autofillTree.children.remove(autofillNode.id)
        }
    }

    return this
        .onGloballyPositioned { coordinates ->
            autofillNode.boundingBox = coordinates.boundsInWindow()
        }
        .onFocusChanged { focusState ->
            autofill?.let { manager ->
                if (focusState.isFocused) {
                    manager.requestAutofillForNode(autofillNode)
                } else {
                    manager.cancelAutofillForNode(autofillNode)
                }
            }
        }
        .semantics {
            password()
        }
}

@Composable
internal fun SecretFieldTrailingActions(
    secretVisible: Boolean,
    onPaste: (String) -> Unit,
    onToggleVisibility: (() -> Unit)?,
    visibilityToggleContentDescription: String? = null,
    pasteTestTag: String? = null,
    visibilityTestTag: String? = null,
) {
    val composeClipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val toggleDescription = visibilityToggleContentDescription
        ?: if (secretVisible) "Hide API Key" else "Show API Key"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        HordeIconButton(
            tooltip = "Paste from clipboard",
            onClick = {
                readClipboardApiKeyText(composeClipboard, context)?.let(onPaste)
            },
            modifier = Modifier
                .size(36.dp)
                .let { if (pasteTestTag != null) it.testTag(pasteTestTag) else it },
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentPaste,
                contentDescription = "Paste from clipboard",
                tint = HordeColors.TealSoft,
                modifier = Modifier.size(18.dp),
            )
        }
        if (onToggleVisibility != null) {
            HordeIconButton(
                tooltip = toggleDescription,
                onClick = onToggleVisibility,
                modifier = Modifier
                    .size(36.dp)
                    .let { if (visibilityTestTag != null) it.testTag(visibilityTestTag) else it },
            ) {
                Icon(
                    imageVector = if (secretVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = toggleDescription,
                    tint = HordeColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
