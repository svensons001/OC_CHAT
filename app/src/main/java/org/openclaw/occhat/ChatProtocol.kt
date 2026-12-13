package org.openclaw.occhat

import org.json.JSONObject
import java.util.UUID

object ChatProtocol {
    fun hello(identity: IdentityStore, challenge: String = UUID.randomUUID().toString()) = JSONObject().apply {
        put("type", "hello"); put("id", identity.id); put("publicKey", CryptoBox.publicKeyBase64(identity.keyPair.public)); put("challenge", challenge)
        put("signature", CryptoBox.sign(canonicalHello(identity.id, getString("publicKey"), challenge), identity.keyPair.private))
    }

    fun helloAck(identity: IdentityStore, challenge: String) = JSONObject().apply {
        put("type", "hello_ack"); put("id", identity.id); put("publicKey", CryptoBox.publicKeyBase64(identity.keyPair.public)); put("challenge", challenge)
        put("signature", CryptoBox.sign(canonicalHello(identity.id, getString("publicKey"), challenge), identity.keyPair.private))
    }

    fun message(identity: IdentityStore, peer: Peer, text: String): JSONObject {
        val id = UUID.randomUUID().toString()
        return JSONObject().apply {
            put("type", "message"); put("id", id); put("senderId", identity.id); put("recipientId", peer.id)
            put("timestamp", System.currentTimeMillis()); put("envelope", CryptoBox.encrypt(text, CryptoBox.publicKeyFromBase64(peer.publicKey)))
        }
    }

    fun canonicalHello(id: String, publicKey: String, challenge: String) = "$id|$publicKey|$challenge"
}
