package org.openclaw.occhat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CryptoBoxTest {
    @Test fun roundTripUsesRandomizedAesGcmEnvelope() {
        val recipient = CryptoBox.newIdentity()
        val first = CryptoBox.encrypt("hallo", recipient.public)
        val second = CryptoBox.encrypt("hallo", recipient.public)
        assertEquals("hallo", CryptoBox.decrypt(first, recipient.private))
        assertEquals("hallo", CryptoBox.decrypt(second, recipient.private))
        assertNotEquals(first, second)
    }

    @Test fun identitySignsAndVerifiesHandshakeMaterial() {
        val identity = CryptoBox.newIdentity()
        val material = "id|public-key|challenge"
        val signature = CryptoBox.sign(material, identity.private)
        org.junit.Assert.assertTrue(CryptoBox.verify(material, signature, identity.public))
        org.junit.Assert.assertFalse(CryptoBox.verify("tampered", signature, identity.public))
    }
}
