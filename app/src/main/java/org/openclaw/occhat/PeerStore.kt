package org.openclaw.occhat

import android.content.Context
import org.json.JSONObject

data class Peer(val id: String, val publicKey: String, val host: String, val port: Int)

class PeerStore(context: Context) {
    private val prefs = context.getSharedPreferences("peers", Context.MODE_PRIVATE)
    fun get(id: String): Peer? = prefs.getString(id, null)?.let { val json = JSONObject(it); Peer(id, json.getString("publicKey"), json.getString("host"), json.getInt("port")) }
    fun trust(peer: Peer) { prefs.edit().putString(peer.id, JSONObject().put("publicKey", peer.publicKey).put("host", peer.host).put("port", peer.port).toString()).apply() }
    fun isTrusted(id: String) = prefs.contains(id)
}
