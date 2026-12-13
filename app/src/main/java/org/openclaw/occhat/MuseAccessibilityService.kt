package org.openclaw.occhat

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Reads only Muse's latest-answer container, and only after an in-app user action. */
class MuseAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_READ_LATEST = "org.openclaw.occhat.MUSE_READ_LATEST"
        const val ACTION_RESULT = "org.openclaw.occhat.MUSE_RESULT"
        const val EXTRA_TEXT = "text"
        const val EXTRA_ERROR = "error"
        private const val MUSE_PACKAGE = "com.facebook.aura"
        private const val MAX_ANSWER_CHARS = 8_000
    }

    private val requestReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_READ_LATEST) readLatestAnswer()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_READ_LATEST)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(requestReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(requestReceiver, filter)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Observe only package transitions; do not retain or forward event text.
        if (event?.packageName?.toString() != MUSE_PACKAGE) return
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        runCatching { unregisterReceiver(requestReceiver) }
        super.onDestroy()
    }

    private fun readLatestAnswer() {
        val root = rootInActiveWindow
        if (root == null || root.packageName?.toString() != MUSE_PACKAGE) {
            publishError("Muse muss im Vordergrund geöffnet sein.")
            root?.recycle()
            return
        }
        try {
            val answer = findLatestAnswer(root, 0)
            val text = answer?.let(::visibleText)
            answer?.recycle()
            if (text.isNullOrBlank()) publishError("Keine lesbare aktuelle Muse-Antwort gefunden.")
            else sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_TEXT, text.take(MAX_ANSWER_CHARS)))
        } finally {
            root.recycle()
        }
    }

    private fun findLatestAnswer(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > 20) return null
        if (node.viewIdResourceName?.substringAfterLast('/') == "hatch-message-assistant-latest")
            return AccessibilityNodeInfo.obtain(node)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findLatestAnswer(child, depth + 1)
            child.recycle()
            if (found != null) return found
        }
        return null
    }

    private fun visibleText(node: AccessibilityNodeInfo): String {
        val out = StringBuilder()
        fun visit(current: AccessibilityNodeInfo, depth: Int) {
            if (depth > 12 || out.length >= MAX_ANSWER_CHARS) return
            current.text?.toString()?.takeIf(String::isNotBlank)?.let { value ->
                if (out.isNotEmpty()) out.append('\n')
                out.append(value.take(MAX_ANSWER_CHARS - out.length))
            }
            for (i in 0 until current.childCount) {
                val child = current.getChild(i) ?: continue
                visit(child, depth + 1)
                child.recycle()
            }
        }
        visit(node, 0)
        return out.toString().trim()
    }

    private fun publishError(message: String) {
        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_ERROR, message))
    }
}
