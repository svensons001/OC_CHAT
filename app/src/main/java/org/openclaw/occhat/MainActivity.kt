package org.openclaw.occhat

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var requestId: String? = null
    private var launchIntent: Intent? = null
    private var awaitingAcknowledgement = false
    private val timeout = Runnable {
        cancelRequest()
        showStatus("Muse-Zugriff nicht bereit oder Zeitüberschreitung. Bitte in den Einstellungen aktivieren und erneut versuchen.")
    }

    private val museResults = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val id = requestId ?: return
            intent ?: return
            if (intent.getStringExtra(MuseAccessibilityService.EXTRA_REQUEST_ID) != id) return
            if (intent.getBooleanExtra(MuseAccessibilityService.EXTRA_ARMED, false)) {
                if (!awaitingAcknowledgement) return
                awaitingAcknowledgement = false
                handler.removeCallbacks(timeout)
                handler.postDelayed(timeout, 20_000)
                showStatus("Muse wird geöffnet; die Unterhaltung wird geprüft.")
                try {
                    startActivity(launchIntent ?: return)
                } catch (_: ActivityNotFoundException) {
                    cancelRequest()
                    showStatus("Muse-App konnte nicht geöffnet werden.")
                } catch (_: SecurityException) {
                    cancelRequest()
                    showStatus("Muse-App konnte nicht geöffnet werden.")
                }
                return
            }
            val answer = intent.getStringExtra(MuseAccessibilityService.EXTRA_TEXT)
            val error = intent.getStringExtra(MuseAccessibilityService.EXTRA_ERROR)
            clearRequest()
            showStatus(if (answer != null) "Muse-Antwort lokal gelesen." else error ?: "Muse-Ergebnis leer.")
            if (answer != null) findViewById<TextView>(R.id.museAnswer).text = answer
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_muse_bridge)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val root = findViewById<View>(R.id.museBridgeRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(view.paddingLeft, safe.top + 24, view.paddingRight, safe.bottom + 24)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        findViewById<MaterialButton>(R.id.enableMuseAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<MaterialButton>(R.id.openMuse).setOnClickListener {
            packageManager.getLaunchIntentForPackage(MuseReadRequest.MUSE_PACKAGE)?.let { startActivity(it) }
                ?: findViewById<TextView>(R.id.museBridgeStatus).setText("Muse-App ist nicht installiert.")
        }
        findViewById<MaterialButton>(R.id.confirmManualAnswer).setOnClickListener {
            val input = findViewById<EditText>(R.id.manualMuseAnswer)
            val status = findViewById<TextView>(R.id.manualAnswerStatus)
            val answer = ManualAnswer.confirm(input.text.toString())
            if (answer == null) {
                status.text = "Bitte zuerst einen Antworttext einfügen."
            } else {
                findViewById<TextView>(R.id.manualAnswerResult).text = answer
                input.text.clear()
                status.text = "Manuell übernommen; Herkunft und Unterhaltung sind nicht überprüft."
            }
        }
        findViewById<MaterialButton>(R.id.readMuseAnswer).setOnClickListener {
            val accessibility = getSystemService(AccessibilityManager::class.java)
            val enabled = accessibility.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.packageName == packageName &&
                    it.resolveInfo.serviceInfo.name == MuseAccessibilityService::class.java.name }
            if (!enabled) {
                showStatus("Muse-Zugriff ist nicht aktiviert. Bitte zuerst in den Einstellungen aktivieren.")
                return@setOnClickListener
            }
            launchIntent = packageManager.getLaunchIntentForPackage(MuseReadRequest.MUSE_PACKAGE)
            if (launchIntent == null) {
                showStatus("Muse-App ist nicht installiert oder kann nicht geöffnet werden.")
                return@setOnClickListener
            }
            requestId = UUID.randomUUID().toString()
            awaitingAcknowledgement = true
            findViewById<MaterialButton>(R.id.readMuseAnswer).isEnabled = false
            showStatus("Muse-Zugriff wird geprüft …")
            handler.postDelayed(timeout, 3_000)
            sendBroadcast(Intent(MuseAccessibilityService.ACTION_READ_LATEST).setPackage(packageName)
                .putExtra(MuseAccessibilityService.EXTRA_REQUEST_ID, requestId))
        }
        ContextCompat.registerReceiver(this, museResults, IntentFilter(MuseAccessibilityService.ACTION_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy() {
        cancelRequest()
        unregisterReceiver(museResults)
        super.onDestroy()
    }

    private fun showStatus(message: String) {
        findViewById<TextView>(R.id.museBridgeStatus).text = message
    }

    private fun cancelRequest() {
        requestId?.let {
            sendBroadcast(Intent(MuseAccessibilityService.ACTION_CANCEL).setPackage(packageName)
                .putExtra(MuseAccessibilityService.EXTRA_REQUEST_ID, it))
        }
        clearRequest()
    }

    private fun clearRequest() {
        handler.removeCallbacks(timeout)
        requestId = null
        launchIntent = null
        awaitingAcknowledgement = false
        findViewById<MaterialButton>(R.id.readMuseAnswer).isEnabled = true
    }
}
