package org.openclaw.occhat

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var identity: IdentityStore
    private lateinit var peers: PeerStore
    private lateinit var messages: MessageStore
    private var activeWindowSeconds = 0
    private var chatSession = false
    private var sessionHost = ""
    private var sessionPort = ChatService.PORT
    private val executor = Executors.newSingleThreadExecutor()
    private val events = object : BroadcastReceiver() { override fun onReceive(context: Context?, intent: Intent?) { intent?.getStringExtra(ChatService.EXTRA_EVENT)?.let { append(it) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); setContentView(R.layout.activity_connect)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val root = findViewById<View>(R.id.connectRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            view.setPadding(0, safe.top, 0, safe.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        identity = IdentityStore(this); peers = PeerStore(this); messages = MessageStore(this)
        startService(Intent(this, ChatService::class.java))
        requestNotificationPermissionIfNeeded()
        setupConnectionScreen()
        registerReceiver(events, IntentFilter(ChatService.ACTION_EVENT), Context.RECEIVER_NOT_EXPORTED)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
    }

    private fun setupConnectionScreen() {
        val duration = findViewById<Spinner>(R.id.connectDuration)
        val customLayout = findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.customDurationLayout)
        duration.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                customLayout.visibility = if (position == 4) View.VISIBLE else View.GONE
            }
        }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.startConnection).setOnClickListener { connectPeerForWindow() }
    }

    private fun connectPeerForWindow() {
        val host = findViewById<EditText>(R.id.connectPeerHost).text.toString().trim()
        val port = findViewById<EditText>(R.id.connectPeerPort).text.toString().toIntOrNull() ?: ChatService.PORT
        val durationSpinner = findViewById<Spinner>(R.id.connectDuration)
        val selected = durationSpinner.selectedItemPosition
        val seconds = if (selected == 4) findViewById<EditText>(R.id.customDuration).text.toString().toIntOrNull() else listOf(10, 15, 30, 60)[selected]
        val status = findViewById<TextView>(R.id.connectStatus)
        if (host.isBlank()) { status.text = "Bitte eine Peer-Adresse eintragen."; return }
        if (seconds == null || seconds <= 0) { status.text = "Bitte eine gültige Dauer in Sekunden eintragen."; return }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.startConnection).isEnabled = false
        status.text = "Handshake wird geprüft …"
        executor.execute {
            runCatching {
                ChatService.startSession(this, host, port, seconds)
            }.onSuccess {
                runOnUiThread {
                    openChat(host, port, seconds)
                }
            }.onFailure { error ->
                runOnUiThread {
                    status.text = "Verbindung fehlgeschlagen: ${error.message ?: "unbekannter Fehler"}"
                    findViewById<com.google.android.material.button.MaterialButton>(R.id.startConnection).isEnabled = true
                }
            }
        }
    }

    private fun openChat(host: String, port: Int, seconds: Int) {
        activeWindowSeconds = seconds
        chatSession = true
        sessionHost = host
        sessionPort = port
        setContentView(R.layout.activity_main)
        applyInsets(R.id.root)
        ChatService.setChatActive(this, host, port)
        findViewById<TextView>(R.id.identity).text = "Identität ${identity.id} · Port ${ChatService.PORT}\nAES-256-GCM · RSA-3072 · signierter Handshake · Replay-Schutz"
        findViewById<TextView>(R.id.status).text = "E2E-verschlüsselt · $host:$port · Verbindung $seconds s"
        findViewById<TextView>(R.id.peerHost).text = host
        findViewById<EditText>(R.id.peerPort).setText(port.toString())
        messages.all().takeLast(50).forEach { append("${if (it.direction == "out") "Du" else it.peerId}: ${it.text}") }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.connect).setOnClickListener { reconnectPeerWindow() }
        findViewById<com.google.android.material.button.MaterialButton>(R.id.send).setOnClickListener { sendMessage() }
    }

    private fun applyInsets(rootId: Int) {
        val root = findViewById<View>(rootId)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(0, safe.top, 0, safe.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun connectPeer() {
        val host = findViewById<android.widget.EditText>(R.id.peerHost).text.toString().trim()
        val port = findViewById<android.widget.EditText>(R.id.peerPort).text.toString().toIntOrNull() ?: ChatService.PORT
        if (host.isBlank()) return
        executor.execute {
            runCatching { ChatService.connect(this, host, port) }
                .onSuccess { runOnUiThread { append("Peer dauerhaft verbunden: $host:$port") } }
                .onFailure { error -> runOnUiThread { append("Peer-Verbindung fehlgeschlagen: ${error.message}") } }
        }
    }

    private fun reconnectPeerWindow() {
        val host = findViewById<EditText>(R.id.peerHost).text.toString().trim()
        val port = findViewById<EditText>(R.id.peerPort).text.toString().toIntOrNull() ?: ChatService.PORT
        if (host.isBlank() || activeWindowSeconds <= 0) return
        executor.execute {
            runCatching {
                ChatService.startSession(this, host, port, activeWindowSeconds)
            }.onSuccess { runOnUiThread { append("Peer erneut für $activeWindowSeconds Sekunden verbunden") } }
                .onFailure { error -> runOnUiThread { append("Peer-Verbindung fehlgeschlagen: ${error.message}") } }
        }
    }

    private fun sendMessage() {
        val host = findViewById<android.widget.EditText>(R.id.peerHost).text.toString().trim()
        val port = findViewById<android.widget.EditText>(R.id.peerPort).text.toString().toIntOrNull() ?: ChatService.PORT
        val text = findViewById<android.widget.EditText>(R.id.message).text.toString()
        if (host.isBlank() || text.isBlank()) return
        executor.execute {
            runCatching { ChatService.sendMessage(this, identity, peers, messages, host, port, text) }
                .onSuccess { runOnUiThread { append("Du: $text") } }
                .onFailure { error ->
                    val pending = messages.enqueue(host, port, text)
                    runOnUiThread { append("Peer offline; Nachricht vorgemerkt (${pending.id.take(8)})") }
                }
        }
    }

    private fun append(text: String) {
        findViewById<TextView?>(R.id.log)?.append("$text\n")
            ?: findViewById<TextView?>(R.id.connectStatus)?.let { it.text = text }
    }
    override fun onPause() {
        if (chatSession) ChatService.setChatInactive(this, sessionHost, sessionPort)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (chatSession) ChatService.setChatActive(this, sessionHost, sessionPort)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (chatSession) ChatService.setChatActive(this, sessionHost, sessionPort)
    }

    override fun onDestroy() {
        if (chatSession) ChatService.setChatInactive(this, sessionHost, sessionPort)
        unregisterReceiver(events); executor.shutdownNow(); super.onDestroy()
    }
}
