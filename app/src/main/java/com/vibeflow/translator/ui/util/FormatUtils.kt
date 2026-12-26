package com.vibeflow.translator.ui.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils

object FormatUtils {

    fun copyToClipboard(context: Context, text: String, label: String = "VibeFlow") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun formatRelativeTime(timestampMs: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestampMs
        return if (diff < DateUtils.MINUTE_IN_MILLIS) {
            "Just now"
        } else {
            DateUtils.getRelativeTimeSpanString(
                timestampMs,
                now,
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            ).toString()
        }
    }

    fun maskApiKey(key: String): String {
        val trimmed = key.trim()
        if (trimmed.length <= 8) return "•".repeat(trimmed.length)
        return "${trimmed.take(4)}${"•".repeat(8)}${trimmed.takeLast(4)}"
    }
}
