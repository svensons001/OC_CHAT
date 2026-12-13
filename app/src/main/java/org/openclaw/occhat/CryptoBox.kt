package org.openclaw.occhat

import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** AES-256-GCM payload encryption with RSA-OAEP wrapping for Android 10 compatibility. */
object CryptoBox {
    private const val RSA = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    private const val AES = "AES/GCM/NoPadding"
    fun newIdentity(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair()
    fun publicKeyId(key: PublicKey): String = MessageDigest.getInstance("SHA-256").digest(key.encoded).joinToString("") { "%02x".format(it) }.take(24)
    fun publicKeyBase64(key: PublicKey): String = java.util.Base64.getEncoder().encodeToString(key.encoded)
    fun publicKeyFromBase64(value: String): PublicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(java.util.Base64.getDecoder().decode(value)))

    fun sign(value: String, privateKey: PrivateKey): String {
        val signature = Signature.getInstance("SHA256withRSA")
        signature.initSign(privateKey)
        signature.update(value.toByteArray(StandardCharsets.UTF_8))
        return b64(signature.sign())
    }

    fun verify(value: String, signature: String, publicKey: PublicKey): Boolean = runCatching {
        Signature.getInstance("SHA256withRSA").apply {
            initVerify(publicKey)
            update(value.toByteArray(StandardCharsets.UTF_8))
        }.verify(unb64(signature))
    }.getOrDefault(false)

    fun encrypt(message: String, recipient: PublicKey): String {
        val aes = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val nonce = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
        val body = Cipher.getInstance(AES).apply { init(Cipher.ENCRYPT_MODE, aes, GCMParameterSpec(128, nonce)) }.doFinal(message.toByteArray(StandardCharsets.UTF_8))
        val wrapped = Cipher.getInstance(RSA).apply { init(Cipher.ENCRYPT_MODE, recipient) }.doFinal(aes.encoded)
        return listOf(b64(wrapped), b64(nonce), b64(body)).joinToString(".")
    }

    fun decrypt(envelope: String, privateKey: PrivateKey): String {
        val parts = envelope.split('.')
        require(parts.size == 3) { "invalid envelope" }
        val aes = Cipher.getInstance(RSA).apply { init(Cipher.DECRYPT_MODE, privateKey) }.doFinal(unb64(parts[0]))
        val body = Cipher.getInstance(AES).apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(aes, "AES"), GCMParameterSpec(128, unb64(parts[1]))) }.doFinal(unb64(parts[2]))
        return String(body, StandardCharsets.UTF_8)
    }
    private fun b64(value: ByteArray) = java.util.Base64.getEncoder().encodeToString(value)
    private fun unb64(value: String) = java.util.Base64.getDecoder().decode(value)
}
