package org.openclaw.occhat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private val museResults = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val answer = intent?.getStringExtra(MuseAccessibilityService.EXTRA_TEXT)
            val error = intent?.getStringExtra(MuseAccessibilityService.EXTRA_ERROR)
            findViewById<TextView>(R.id.museBridgeStatus).text = if (answer != null) "Muse-Antwort lokal gelesen." else error ?: "Muse-Ergebnis leer."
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
        findViewById<com.google.android.material.button.MaterialButton>(R.id.enableMuseAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.openMuse).setOnClickListener {
            packageManager.getLaunchIntentForPackage("com.facebook.aura")?.let { startActivity(it) }
                ?: findViewById<TextView>(R.id.museBridgeStatus).setText("Muse-App ist nicht installiert.")
        }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.readMuseAnswer).setOnClickListener {
            findViewById<TextView>(R.id.museBridgeStatus).text = "Muse-Antwort wird nach deiner Aktion gelesen …"
            sendBroadcast(Intent(MuseAccessibilityService.ACTION_READ_LATEST).setPackage(packageName))
        }
        registerReceiver(museResults, IntentFilter(MuseAccessibilityService.ACTION_RESULT), Context.RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy() {
        unregisterReceiver(museResults)
        super.onDestroy()
    }
}
