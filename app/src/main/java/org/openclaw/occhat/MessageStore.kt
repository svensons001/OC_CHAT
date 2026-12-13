package org.openclaw.occhat

import android.content.Context
import org.json.JSONObject
import java.io.File

data class ChatMessage(val id: String, val peerId: String, val direction: String, val text: String, val timestamp: Long)
data class PendingMessage(val id: String, val host: String, val port: Int, val text: String, val createdAt: Long)

class MessageStore(context: Context) {
    private val file = File(context.filesDir, "messages.jsonl")
    private val seenFile = File(context.filesDir, "seen-message-ids")
    private val outboxFile = File(context.filesDir, "outbox.jsonl")
    private val seen = seenFile.takeIf { it.exists() }?.readLines()?.toMutableSet() ?: mutableSetOf()

    @Synchronized fun append(message: ChatMessage) {
        file.appendText(JSONObject().put("id", message.id).put("peerId", message.peerId).put("direction", message.direction).put("text", message.text).put("timestamp", message.timestamp).toString() + "\n")
        if (message.direction == "in") { seen.add(message.id); seenFile.appendText(message.id + "\n") }
    }

    @Synchronized fun acceptIncoming(message: ChatMessage): Boolean {
        if (seen.contains(message.id)) return false
        append(message)
        return true
    }

    @Synchronized fun all(): List<ChatMessage> = if (!file.exists()) emptyList() else file.readLines().filter { it.isNotBlank() }.map { val json = JSONObject(it); ChatMessage(json.getString("id"), json.getString("peerId"), json.getString("direction"), json.getString("text"), json.getLong("timestamp")) }

    @Synchronized fun enqueue(host: String, port: Int, text: String): PendingMessage {
        val pending = PendingMessage(java.util.UUID.randomUUID().toString(), host, port, text, System.currentTimeMillis())
        outboxFile.appendText(JSONObject().put("id", pending.id).put("host", host).put("port", port).put("text", text).put("createdAt", pending.createdAt).toString() + "\n")
        return pending
    }

    @Synchronized fun pending(): List<PendingMessage> = if (!outboxFile.exists()) emptyList() else outboxFile.readLines().filter { it.isNotBlank() }.map { val json = JSONObject(it); PendingMessage(json.getString("id"), json.getString("host"), json.getInt("port"), json.getString("text"), json.getLong("createdAt")) }

    @Synchronized fun removePending(id: String) {
        val remaining = pending().filterNot { it.id == id }
        outboxFile.writeText(remaining.joinToString("\n") { JSONObject().put("id", it.id).put("host", it.host).put("port", it.port).put("text", it.text).put("createdAt", it.createdAt).toString() } + if (remaining.isEmpty()) "" else "\n")
    }
}
