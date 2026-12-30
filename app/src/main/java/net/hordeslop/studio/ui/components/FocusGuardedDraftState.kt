package net.hordeslop.studio.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction

/**
 * Focus-guarded draft text holder that prevents upstream state updates from clobbering
 * in-progress user edits while focused, and commits once on IME Done or focus loss.
 */
@Stable
class FocusGuardedDraftState internal constructor(
    initialValue: String,
    private val normalizeBeforeCommit: ((String) -> String)?,
    private val onCommit: (String) -> Unit,
    private val onClearFocus: () -> Unit,
) {
    var text by mutableStateOf(initialValue)
    var hasFocus by mutableStateOf(false)
        private set

    fun syncExternal(value: String) {
        if (!hasFocus) {
            text = value
        }
    }

    fun onFocusChanged(isFocused: Boolean) {
        if (isFocused) {
            hasFocus = true
        } else if (hasFocus) {
            hasFocus = false
            dispatchCommit()
        }
    }

    fun commit(clearFocus: Boolean = false) {
        // Clear focus flag before calling clearFocus() so synchronous blur callbacks cannot double-commit.
        hasFocus = false
        if (clearFocus) {
            onClearFocus()
        }
        dispatchCommit()
    }

    private fun dispatchCommit() {
        val resolved = normalizeBeforeCommit?.invoke(text) ?: text
        if (resolved != text) {
            text = resolved
        }
        onCommit(resolved)
    }
}

@Composable
fun rememberFocusGuardedDraftState(
    externalValue: String,
    resetKey: Any? = Unit,
    normalizeBeforeCommit: ((String) -> String)? = null,
    onCommit: (String) -> Unit,
): FocusGuardedDraftState {
    val focusManager = LocalFocusManager.current
    val latestNormalize by rememberUpdatedState(normalizeBeforeCommit)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val state = remember(resetKey) {
        FocusGuardedDraftState(
            initialValue = externalValue,
            normalizeBeforeCommit = { raw -> latestNormalize?.invoke(raw) ?: raw },
            onCommit = { resolved -> latestOnCommit(resolved) },
            onClearFocus = { focusManager.clearFocus() },
        )
    }
    LaunchedEffect(externalValue, state) {
        state.syncExternal(externalValue)
    }
    return state
}

@Composable
fun BlurCommitTextField(
    state: FocusGuardedDraftState,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = state.text,
        onValueChange = { state.text = it },
        label = label,
        placeholder = placeholder,
        suffix = suffix,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
            onDone = { state.commit(clearFocus = true) },
        ),
        modifier = modifier.onFocusChanged { focusState ->
            state.onFocusChanged(focusState.isFocused)
        },
    )
}

/**
 * Shared focus-loss / IME-Done commit guard for externally owned text draft inputs
 * (e.g., compact BasicTextField rows that manage draft text outside this holder).
 */
@Stable
class FocusGuard internal constructor(
    private val onCommit: (() -> Unit)?,
    private val onFocusChanged: ((Boolean) -> Unit)?,
    private val onClearFocus: () -> Unit,
) {
    var hasFocus by mutableStateOf(false)
        private set

    fun onFocusChanged(isFocused: Boolean) {
        if (isFocused) {
            hasFocus = true
            onFocusChanged?.invoke(true)
        } else if (hasFocus) {
            hasFocus = false
            onFocusChanged?.invoke(false)
            onCommit?.invoke()
        }
    }

    fun commit(clearFocus: Boolean = false) {
        val wasFocused = hasFocus
        // Clear focus flag before clearFocus() so synchronous blur callbacks cannot double-commit.
        hasFocus = false
        if (clearFocus) {
            onClearFocus()
        }
        if (wasFocused) {
            onFocusChanged?.invoke(false)
        }
        onCommit?.invoke()
    }
}

@Composable
fun rememberFocusGuard(
    onCommit: (() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
): FocusGuard {
    val focusManager = LocalFocusManager.current
    val latestOnCommit by rememberUpdatedState(onCommit)
    val latestOnFocusChanged by rememberUpdatedState(onFocusChanged)
    return remember {
        FocusGuard(
            onCommit = { latestOnCommit?.invoke() },
            onFocusChanged = { focused -> latestOnFocusChanged?.invoke(focused) },
            onClearFocus = { focusManager.clearFocus() },
        )
    }
}
