package com.s0ph13.drm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadHeadersTest {

    private val cipher = object : SecretCipher {
        override fun encrypt(plainText: String): String = PREFIX + plainText.reversed()
        override fun decrypt(stored: String): String? =
            stored.removePrefix(PREFIX).reversed().takeIf { stored.startsWith(PREFIX) }
        override fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)
    }

    @Test
    fun `sensitive headers are encrypted before storage`() {
        val headers = mapOf(
            "Authorization" to "Bearer secret",
            "Cookie" to "session=abc",
            "User-Agent" to "drm"
        )

        val stored = requireNotNull(encodeHeaders(headers, cipher))

        assertTrue(isEncryptedHeaders(stored))
        assertFalse(stored.contains("Bearer secret"))
        assertFalse(stored.contains("session=abc"))
        assertEquals(headers, decodeHeaders(stored, cipher))
    }

    @Test
    fun `legacy plaintext headers still decode`() {
        val stored = """{"User-Agent":"drm","Referer":"https://example.com"}"""

        assertEquals(
            mapOf("User-Agent" to "drm", "Referer" to "https://example.com"),
            decodeHeaders(stored)
        )
    }

    @Test
    fun `encrypted headers are unavailable without a cipher`() {
        val stored = requireNotNull(encodeHeaders(mapOf("Authorization" to "Bearer secret"), cipher))

        assertEquals(emptyMap<String, String>(), decodeHeaders(stored))
    }

    private companion object {
        const val PREFIX = "test:"
    }
}
