package org.openclaw.occhat

import android.content.Context
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

class IdentityStore(context: Context) {
    private val prefs = context.getSharedPreferences("identity", Context.MODE_PRIVATE)
    val keyPair: KeyPair = loadOrCreate()
    val id: String = CryptoBox.publicKeyId(keyPair.public)

    private fun loadOrCreate(): KeyPair {
        val public = prefs.getString("public", null)
        val private = prefs.getString("private", null)
        if (public != null && private != null) {
            val factory = KeyFactory.getInstance("RSA")
            return KeyPair(factory.generatePublic(X509EncodedKeySpec(java.util.Base64.getDecoder().decode(public))), factory.generatePrivate(PKCS8EncodedKeySpec(java.util.Base64.getDecoder().decode(private))))
        }
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair()
        prefs.edit().putString("public", java.util.Base64.getEncoder().encodeToString(pair.public.encoded)).putString("private", java.util.Base64.getEncoder().encodeToString(pair.private.encoded)).apply()
        return pair
    }
}
