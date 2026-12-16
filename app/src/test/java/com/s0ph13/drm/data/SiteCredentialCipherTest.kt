package com.s0ph13.drm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SiteCredentialCipherTest {

    private val cipher = object : SecretCipher {
        override fun encrypt(plainText: String): String = "test:" + plainText.reversed()
        override fun decrypt(stored: String): String? =
            stored.removePrefix("test:").reversed().takeIf { stored.startsWith("test:") }
        override fun isEncrypted(stored: String): Boolean = stored.startsWith("test:")
    }

    @Test
    fun `password is encrypted at rest and restored for use`() {
        val plain = SiteCredential("https://example.com:443", "user", "hunter2")

        val stored = plain.encrypted(cipher)
        val restored = stored.decrypted(cipher)

        assertFalse(stored.password.contains("hunter2"))
        assertEquals("hunter2", restored.password)
        assertEquals(plain.origin, restored.origin)
        assertEquals(plain.username, restored.username)
    }

    @Test
    fun `legacy plaintext password is still readable`() {
        val legacy = SiteCredential("https://example.com:443", "user", "hunter2")

        assertEquals("hunter2", legacy.decrypted(cipher).password)
    }
}
