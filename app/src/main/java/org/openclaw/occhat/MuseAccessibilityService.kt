package org.openclaw.occhat

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat

/** Handles one user-initiated Muse request at a time. */
class MuseAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_READ_LATEST = "org.openclaw.occhat.MUSE_READ_LATEST"
        const val ACTION_CANCEL = "org.openclaw.occhat.MUSE_CANCEL"
        const val ACTION_RESULT = "org.openclaw.occhat.MUSE_RESULT"
        const val EXTRA_REQUEST_ID = "request_id"
        const val EXTRA_ARMED = "armed"
        const val EXTRA_TEXT = "text"
        const val EXTRA_ERROR = "error"
        private const val REQUEST_TIMEOUT_MS = 15_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pending: MuseReadRequest? = null
    private var receiverRegistered = false
    private val timeout = Runnable { finishRequest(error = "Zeitüberschreitung. Bitte erneut versuchen.") }
    private val checkWindow = object : Runnable {
        override fun run() {
            val request = pending ?: return
            if (request.observeWindow(null, packageName, SystemClock.elapsedRealtime()) == MuseReadRequest.Transition.TIMEOUT) {
                finishRequest(error = "Zeitüberschreitung. Bitte erneut versuchen.")
                return
            }
            val root = rootInActiveWindow
            val activePackage = root?.packageName?.toString()
            root?.recycle()
            when (request.observeWindow(activePackage, packageName, SystemClock.elapsedRealtime())) {
                MuseReadRequest.Transition.WAIT -> handler.postDelayed(this, 200)
                MuseReadRequest.Transition.CHECK_WINDOW -> Unit
                MuseReadRequest.Transition.CANCEL -> finishRequest(error = "Anfrage abgebrochen: Fenster oder Muse-Inhalt geändert.")
                MuseReadRequest.Transition.TIMEOUT -> finishRequest(error = "Zeitüberschreitung. Bitte erneut versuchen.")
                MuseReadRequest.Transition.UNVERIFIABLE -> finishRequest(error = "Muse-Antwort nicht gelesen: Die Unterhaltung kann nicht sicher zugeordnet werden.")
            }
        }
    }

    private val requestReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val id = intent?.getStringExtra(EXTRA_REQUEST_ID) ?: return
            when (intent.action) {
                ACTION_READ_LATEST -> {
                    if (pending != null) {
                        sendResult(id, error = "Eine Anfrage läuft bereits.")
                        return
                    }
                    pending = MuseReadRequest(id, SystemClock.elapsedRealtime() + REQUEST_TIMEOUT_MS)
                    monitorWindowTransitions(true)
                    handler.postDelayed(timeout, REQUEST_TIMEOUT_MS)
                    sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_REQUEST_ID, id).putExtra(EXTRA_ARMED, true))
                }
                ACTION_CANCEL -> if (pending?.id == id) finishRequest()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!receiverRegistered) {
            val filter = IntentFilter(ACTION_READ_LATEST).apply { addAction(ACTION_CANCEL) }
            ContextCompat.registerReceiver(this, requestReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val request = pending ?: return
        event ?: return
        val now = SystemClock.elapsedRealtime()
        val transition = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> request.transition(event.packageName?.toString(), packageName, now)
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ->
                request.contentChanged(event.packageName?.toString(), now)
            else -> return
        }
        when (transition) {
            MuseReadRequest.Transition.WAIT -> Unit
            MuseReadRequest.Transition.CHECK_WINDOW -> {
                handler.removeCallbacks(checkWindow)
                handler.post(checkWindow)
            }
            MuseReadRequest.Transition.CANCEL -> finishRequest(error = "Anfrage abgebrochen: Fenster oder Muse-Inhalt geändert.")
            MuseReadRequest.Transition.TIMEOUT -> finishRequest(error = "Zeitüberschreitung. Bitte erneut versuchen.")
            MuseReadRequest.Transition.UNVERIFIABLE -> finishRequest(error = "Muse-Antwort nicht gelesen: Die Unterhaltung kann nicht sicher zugeordnet werden.")
        }
    }

    override fun onInterrupt() {
        finishRequest(error = "Muse-Zugriff unterbrochen. Bitte erneut versuchen.")
    }

    override fun onDestroy() {
        finishRequest(error = "Muse-Zugriff nicht verbunden. Bitte in den Einstellungen aktivieren.")
        if (receiverRegistered) unregisterReceiver(requestReceiver)
        super.onDestroy()
    }

    private fun monitorWindowTransitions(pending: Boolean) {
        serviceInfo = serviceInfo.apply {
            packageNames = if (pending) null else arrayOf(MuseReadRequest.MUSE_PACKAGE)
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
        }
    }

    private fun finishRequest(text: String? = null, error: String? = null) {
        val id = pending?.id ?: return
        pending = null
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(checkWindow)
        monitorWindowTransitions(false)
        if (text != null || error != null) sendResult(id, text, error)
    }

    private fun sendResult(id: String, text: String? = null, error: String? = null) {
        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName)
            .putExtra(EXTRA_REQUEST_ID, id).putExtra(EXTRA_TEXT, text).putExtra(EXTRA_ERROR, error))
    }
}
