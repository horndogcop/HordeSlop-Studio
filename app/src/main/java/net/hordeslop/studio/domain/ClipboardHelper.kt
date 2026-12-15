package net.hordeslop.studio.domain

import android.content.ClipboardManager
import android.content.Context

object ClipboardHelper {
    fun readPrimaryText(
        context: Context,
        trim: Boolean = false,
    ): String? {
        val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = runCatching { systemClipboard?.primaryClip }.getOrNull()
        if (clip == null || clip.itemCount <= 0) return null
        val raw = runCatching { clip.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull() ?: return null
        return if (trim) raw.trim().takeIf { it.isNotBlank() } else raw
    }

    fun readPrimaryText(
        composeClipboard: androidx.compose.ui.platform.ClipboardManager,
        context: Context,
        trim: Boolean = true,
    ): String? {
        val fromCompose = runCatching { composeClipboard.getText()?.text }.getOrNull()
        if (fromCompose != null) {
            val normalized = if (trim) fromCompose.trim().takeIf { it.isNotBlank() } else fromCompose
            if (normalized != null) return normalized
        }
        return readPrimaryText(context = context, trim = trim)
    }
}
