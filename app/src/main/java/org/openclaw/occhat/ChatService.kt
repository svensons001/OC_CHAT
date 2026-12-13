package org.openclaw.occhat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class ChatService : Service() {
    companion object {
        const val PORT = 15339
        const val ACTION_EVENT = "org.openclaw.occhat.EVENT"
        const val EXTRA_EVENT = "event"
        private const val MESSAGE_CHANNEL_ID = "occhat_messages"

        @Volatile private var active: ChatService? = null

        fun connect(context: Context, host: String, port: Int) {
            requireNotNull(active) { "ChatService ist noch nicht gestartet" }.connectPersistent(host, port)
        }

        fun startSession(context: Context, host: String, port: Int, idleSeconds: Int) {
            requireNotNull(active) { "ChatService ist noch nicht gestartet" }.startSession(host, port, idleSeconds)
        }

        fun setChatActive(context: Context, host: String, port: Int) {
            requireNotNull(active) { "ChatService ist noch nicht gestartet" }.setChatActive(host, port, true)
        }

        fun setChatInactive(context: Context, host: String, port: Int) {
            requireNotNull(active) { "ChatService ist noch nicht gestartet" }.setChatActive(host, port, false)
        }

        fun sendMessage(context: Context, identity: IdentityStore, peers: PeerStore, messages: MessageStore, host: String, port: Int, text: String) {
            requireNotNull(active) { "ChatService ist noch nicht gestartet" }.sendPersistent(host, port, text)
        }

        private fun verifiedPeer(json: JSONObject, challenge: String, host: String, port: Int): Peer {
            require(json.optString("type") == "hello_ack") { "peer did not acknowledge handshake" }
            val id = json.getString("id"); val publicKey = json.getString("publicKey"); val key = CryptoBox.publicKeyFromBase64(publicKey)
            require(CryptoBox.publicKeyId(key) == id) { "peer identity fingerprint mismatch" }
            require(json.getString("challenge") == challenge) { "peer challenge mismatch" }
            require(CryptoBox.verify(ChatProtocol.canonicalHello(id, publicKey, challenge), json.getString("signature"), key)) { "peer signature invalid" }
            return Peer(id, publicKey, host, port)
        }

        private const val POLL_INTERVAL_MS = 60_000L
        private const val POLL_CONNECTION_SECONDS = 10L
    }

    private val executor: ScheduledExecutorService = Executors.newScheduledThreadPool(3)
    private var server: ServerSocket? = null
    private lateinit var identity: IdentityStore
    private lateinit var peers: PeerStore
    private lateinit var messages: MessageStore
    private data class Endpoint(val host: String, val port: Int)
    private data class Connection(val endpoint: Endpoint, val socket: Socket, val writer: PrintWriter, val peer: Peer)
    private data class Session(
        val endpoint: Endpoint,
        val idleSeconds: Int,
        @Volatile var chatActive: Boolean = false,
        @Volatile var lastActivity: Long = System.currentTimeMillis(),
        @Volatile var nextPollAt: Long = System.currentTimeMillis(),
    )
    private val sessions = ConcurrentHashMap<String, Session>()
    private val connections = ConcurrentHashMap<String, Connection>()
    private val desiredPeers = ConcurrentHashMap<String, Endpoint>()
    private val connecting = ConcurrentHashMap.newKeySet<String>()

    override fun onCreate() {
        super.onCreate(); active = this; identity = IdentityStore(this); peers = PeerStore(this); messages = MessageStore(this); startForeground(1, notification())
        // Tor startup is disabled in this diagnostic build until the
        // Guardian service lifecycle is isolated from the chat process.
        executor.scheduleWithFixedDelay({ retryOutbox() }, 10, 30, TimeUnit.SECONDS)
        executor.scheduleWithFixedDelay({ maintainConnections() }, 10, 10, TimeUnit.SECONDS)
        executor.execute {
            try {
                server = ServerSocket(PORT)
                while (!server!!.isClosed) {
                    val socket = server!!.accept()
                    executor.execute { handle(socket) }
                }
            } catch (_: Exception) { broadcast("P2P-Port konnte nicht geöffnet werden") }
        }
    }

    private fun retryOutbox() {
        messages.pending().forEach { pending ->
            if (System.currentTimeMillis() - pending.createdAt > 7 * 86_400_000L) { messages.removePending(pending.id); broadcast("Offline-Nachricht verworfen: älter als 7 Tage"); return@forEach }
            if (!desiredPeers.containsKey(key(pending.host, pending.port))) return@forEach
            runCatching { sendMessage(this, identity, peers, messages, pending.host, pending.port, pending.text) }
                .onSuccess { messages.removePending(pending.id); broadcast("Offline-Nachricht zugestellt") }
        }
    }

    private fun key(host: String, port: Int) = "$host:$port"

    private fun connectPersistent(host: String, port: Int) {
        val endpoint = Endpoint(host, port)
        desiredPeers[key(host, port)] = endpoint
        runCatching { establish(endpoint, announceFailure = true) }
            .onFailure { desiredPeers.remove(key(host, port), endpoint); throw it }
    }

    private fun maintainConnections() {
        val now = System.currentTimeMillis()
        sessions.values.forEach { session ->
            val endpoint = session.endpoint
            val endpointKey = key(endpoint.host, endpoint.port)
            if (session.chatActive) {
                establish(endpoint, announceFailure = false)
            } else if (now >= session.nextPollAt && connections[endpointKey] == null) {
                session.nextPollAt = now + POLL_INTERVAL_MS
                runCatching { establish(endpoint, announceFailure = false) }
                executor.schedule({ closeIfBackground(endpointKey) }, POLL_CONNECTION_SECONDS, TimeUnit.SECONDS)
            }
        }
    }

    private fun startSession(host: String, port: Int, idleSeconds: Int) {
        require(idleSeconds > 0) { "Inaktivitätszeit muss positiv sein" }
        val endpoint = Endpoint(host, port)
        val session = Session(endpoint, idleSeconds)
        sessions[key(host, port)] = session
        desiredPeers[key(host, port)] = endpoint
        runCatching { establish(endpoint, announceFailure = true) }
            .onFailure {
                sessions.remove(key(host, port), session)
                desiredPeers.remove(key(host, port), endpoint)
                throw it
            }
    }

    private fun setChatActive(host: String, port: Int, active: Boolean) {
        sessions[key(host, port)]?.let { session ->
            session.chatActive = active
            session.lastActivity = System.currentTimeMillis()
            if (!active) scheduleIdleClose(session)
        }
    }

    private fun touchSession(host: String, port: Int) {
        sessions[key(host, port)]?.let { session ->
            session.lastActivity = System.currentTimeMillis()
            if (session.chatActive) scheduleIdleClose(session)
        }
    }

    private fun scheduleIdleClose(session: Session) {
        val endpointKey = key(session.endpoint.host, session.endpoint.port)
        executor.schedule({ closeIfIdle(endpointKey) }, session.idleSeconds.toLong(), TimeUnit.SECONDS)
    }

    private fun closeIfIdle(endpointKey: String) {
        val session = sessions[endpointKey] ?: return
        if (session.chatActive && System.currentTimeMillis() - session.lastActivity < session.idleSeconds * 1000L) {
            scheduleIdleClose(session)
            return
        }
        if (!session.chatActive) {
            connections.remove(endpointKey)?.let { connection ->
                runCatching { connection.socket.close() }
                broadcast("Peer-Verbindung pausiert; Hintergrundabfrage aktiv")
            }
            session.nextPollAt = System.currentTimeMillis() + POLL_INTERVAL_MS
        }
    }

    private fun closeIfBackground(endpointKey: String) {
        val session = sessions[endpointKey] ?: return
        if (!session.chatActive) closeIfIdle(endpointKey)
    }

    private fun establish(endpoint: Endpoint, announceFailure: Boolean) {
        val key = key(endpoint.host, endpoint.port)
        val current = connections[key]
        if (current != null && !current.socket.isClosed && current.socket.isConnected) return
        if (!connecting.add(key)) return
        try {
            val socket = if (endpoint.host.endsWith(".onion", ignoreCase = true)) TorSocket.open(endpoint.host, endpoint.port) else Socket(endpoint.host, endpoint.port)
            socket.soTimeout = 10_000
            val writer = PrintWriter(socket.getOutputStream(), true)
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val hello = ChatProtocol.hello(identity)
            writer.println(hello)
            val ack = JSONObject(reader.readLine() ?: error("peer closed during handshake"))
            val peer = verifiedPeer(ack, hello.getString("challenge"), endpoint.host, endpoint.port)
            peers.trust(peer)
            writer.println(JSONObject().put("type", "trust").put("id", identity.id))
            socket.soTimeout = 0
            val connection = Connection(endpoint, socket, writer, peer)
            connections[key] = connection
            broadcast("Peer dauerhaft verbunden: ${endpoint.host}:${endpoint.port}")
            executor.execute { readLoop(connection, reader) }
        } catch (error: Exception) {
            if (announceFailure) throw error
        } finally {
            connecting.remove(key)
        }
    }

    private fun sendPersistent(host: String, port: Int, text: String) {
        val openConnection = requireNotNull(connections[key(host, port)]) { "Peer-Verbindung nicht verfügbar" }
        touchSession(host, port)
        val packet = ChatProtocol.message(identity, openConnection.peer, text)
        synchronized(openConnection.writer) { openConnection.writer.println(packet) }
        if (openConnection.writer.checkError()) error("Peer-Verbindung beim Senden abgebrochen")
        messages.append(ChatMessage(packet.getString("id"), openConnection.peer.id, "out", text, packet.getLong("timestamp")))
    }

    private fun readLoop(connection: Connection, reader: BufferedReader) {
        try {
            while (!connection.socket.isClosed) {
                val line = reader.readLine() ?: break
                processPacket(JSONObject(line), connection.peer)
            }
        } catch (error: Exception) {
            if (!connection.socket.isClosed) broadcast("Peer-Verbindung getrennt: ${error.message ?: "unbekannter Fehler"}")
        } finally {
            connections.remove(key(connection.endpoint.host, connection.endpoint.port), connection)
            runCatching { connection.socket.close() }
        }
    }

    private fun handle(socket: Socket) {
        socket.use { connection ->
            connection.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(connection.getInputStream()))
            val writer = PrintWriter(connection.getOutputStream(), true)
            val first = JSONObject(reader.readLine() ?: return)
            if (first.optString("type") != "hello") return
            val peer = runCatching {
                val id = first.getString("id"); val publicKey = first.getString("publicKey"); val challenge = first.getString("challenge"); val key = CryptoBox.publicKeyFromBase64(publicKey)
                require(CryptoBox.publicKeyId(key) == id) { "identity mismatch" }
                require(CryptoBox.verify(ChatProtocol.canonicalHello(id, publicKey, challenge), first.getString("signature"), key)) { "signature invalid" }
                Peer(id, publicKey, connection.inetAddress.hostAddress ?: "unknown", PORT)
            }.getOrElse { broadcast("Handshake abgelehnt: ${it.message}"); return }
            writer.println(ChatProtocol.helloAck(identity, first.getString("challenge")))
            val next = JSONObject(reader.readLine() ?: return)
            if (next.optString("type") != "trust" || next.optString("id") != peer.id) return
            peers.trust(peer)
            val connection = Connection(Endpoint(connectionHost(socket), PORT), socket, writer, peer)
            socket.soTimeout = 0
            readLoop(connection, reader)
        }
    }

    private fun connectionHost(socket: Socket) = socket.inetAddress.hostAddress ?: "unknown"

    private fun processPacket(packet: JSONObject, peer: Peer) {
        if (packet.optString("type") != "message" || packet.optString("senderId") != peer.id || packet.optString("recipientId") != identity.id) return
        val message = ChatMessage(packet.getString("id"), peer.id, "in", CryptoBox.decrypt(packet.getString("envelope"), identity.keyPair.private), packet.getLong("timestamp"))
        val age = System.currentTimeMillis() - message.timestamp
        if (age > 86_400_000L || age < -300_000L || !messages.acceptIncoming(message)) return
        notifyIncomingMessage(message)
        touchSession(peer.host, peer.port)
        broadcast("${peer.id}: ${message.text}")
    }

    private fun notifyIncomingMessage(message: ChatMessage) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, MESSAGE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("OC_CHAT")
            .setContentText("Neue verschlüsselte Nachricht")
            .setSubText("Nachricht von ${message.peerId.take(12)}")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        getSystemService(NotificationManager::class.java).notify(message.id.hashCode(), notification)
    }

    private fun broadcast(value: String) = sendBroadcast(Intent(ACTION_EVENT).putExtra(EXTRA_EVENT, value).setPackage(packageName))
    private fun notification(): Notification {
        val channel = NotificationChannel("occhat", "OC_CHAT", NotificationManager.IMPORTANCE_LOW)
        val messageChannel = NotificationChannel(MESSAGE_CHANNEL_ID, "OC_CHAT-Nachrichten", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Benachrichtigungen für neue verschlüsselte Nachrichten"
            setShowBadge(true)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(channel, messageChannel))
        return Notification.Builder(this, "occhat").setContentTitle("OC_CHAT aktiv").setContentText("P2P-Port $PORT geöffnet").setSmallIcon(android.R.drawable.stat_notify_chat).build()
    }
    override fun onDestroy() { active = null; connections.values.forEach { runCatching { it.socket.close() } }; server?.close(); TorManager.stop(this); executor.shutdownNow(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
