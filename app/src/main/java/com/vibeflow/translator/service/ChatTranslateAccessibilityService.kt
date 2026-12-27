package com.vibeflow.translator.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.lang.ref.WeakReference

/**
 * Tracks the currently focused editable chat input node and reads/replaces text
 * inside it ONLY when triggered by a user tap on the floating bubble or a smart reply chip.
 */
class ChatTranslateAccessibilityService : AccessibilityService() {

    private var lastFocusedEditableNode: WeakReference<AccessibilityNodeInfo>? = null
    private var lastOriginalText: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = WeakReference(this)
        BubbleStateBridge.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
        ) {
            val source = event.source
            if (source != null && source.isEditable) {
                lastFocusedEditableNode = WeakReference(source)
            }
        }
    }

    override fun onInterrupt() {
        // Nothing ongoing to interrupt; we only act on explicit user taps.
    }

    override fun onDestroy() {
        super.onDestroy()
        lastFocusedEditableNode?.clear()
        lastFocusedEditableNode = null
        if (instance?.get() === this) {
            instance = null
        }
        BubbleStateBridge.setAccessibilityConnected(false)
    }

    fun readActiveInputText(): String? {
        val node = findEditableNode() ?: return null
        val text = node.text?.toString()?.trim()
        return text?.takeIf { it.isNotEmpty() }
    }

    fun rememberOriginalText(original: String) {
        lastOriginalText = original
    }

    fun getLastOriginalText(): String? = lastOriginalText

    fun replaceActiveInputText(newText: String, saveAsUndo: Boolean = false): Boolean {
        val node = findEditableNode() ?: return false
        if (saveAsUndo) {
            lastOriginalText = node.text?.toString()
        }

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText)
        }
        val setSuccess = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (setSuccess) return true

        // Fallback: copy new text to clipboard, select all, and paste.
        return try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText("VibeFlow", newText))

            val existingLen = node.text?.length ?: 0
            if (existingLen > 0) {
                val selectArgs = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, existingLen)
                }
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selectArgs)
            }
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } catch (_: Exception) {
            false
        }
    }

    fun undoLastReplacement(): Boolean {
        val original = lastOriginalText ?: return false
        val ok = replaceActiveInputText(original, saveAsUndo = false)
        if (ok) {
            lastOriginalText = null
        }
        return ok
    }

    private fun findEditableNode(): AccessibilityNodeInfo? {
        // 1. Check active window input focus first (most accurate).
        val root = rootInActiveWindow
        if (root != null) {
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null && focused.isEditable) {
                lastFocusedEditableNode = WeakReference(focused)
                return focused
            }
            // 2. Fallback: search the window hierarchy for an editable node.
            val dfsMatch = findEditableRecursive(root)
            if (dfsMatch != null) {
                lastFocusedEditableNode = WeakReference(dfsMatch)
                return dfsMatch
            }
        }

        // 3. Fallback: try last known focused editable node if still valid.
        val cached = lastFocusedEditableNode?.get()
        if (cached != null) {
            return try {
                cached.refresh()
                if (cached.isEditable) cached else null
            } catch (_: Exception) {
                null
            }
        }

        // 4. Last resort: inspect interactive windows (useful when an overlay is showing).
        for (window in windows) {
            val winRoot = window.root ?: continue
            val pkg = winRoot.packageName?.toString()
            if (pkg == packageName) continue
            val winFocused = winRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (winFocused != null && winFocused.isEditable) return winFocused
            val dfsMatch = findEditableRecursive(winRoot)
            if (dfsMatch != null) return dfsMatch
        }
        return null
    }

    private fun findEditableRecursive(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && (node.isFocused || node.isVisibleToUser)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditableRecursive(child)
            if (found != null) return found
        }
        return null
    }

    companion object {
        @Volatile
        private var instance: WeakReference<ChatTranslateAccessibilityService>? = null

        fun getInstance(): ChatTranslateAccessibilityService? = instance?.get()
    }
}
