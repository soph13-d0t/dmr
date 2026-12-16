package com.s0ph13.drm.download

import com.s0ph13.drm.data.SiteCredential
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SiteAuthTest {

    @Test
    fun `basic auth is added when no authorization header exists`() {
        val headers = mapOf("Referer" to "https://example.com").withBasicAuth(
            SiteCredential("https://example.com:443", "user", "pass")
        )

        assertEquals("https://example.com", headers["Referer"])
        assertEquals(Credentials.basic("user", "pass"), headers["Authorization"])
    }

    @Test
    fun `caller authorization header wins`() {
        val headers = mapOf("authorization" to "Bearer token").withBasicAuth(
            SiteCredential("https://example.com:443", "user", "pass")
        )

        assertEquals(1, headers.size)
        assertFalse(headers.containsKey("Authorization"))
        assertEquals("Bearer token", headers["authorization"])
    }

    @Test
    fun `missing credential leaves headers unchanged`() {
        val headers = mapOf("Accept" to "*/*")

        assertEquals(headers, headers.withBasicAuth(null))
    }

    @Test
    fun `credentials are scoped to the exact https origin`() {
        val auth = mapOf("https://example.com:443" to "Basic abc")

        val sameOrigin = emptyMap<String, String>()
            .withCredentialsFor("https://example.com/file".toHttpUrl(), auth)
        val differentHost = emptyMap<String, String>()
            .withCredentialsFor("https://other.example/file".toHttpUrl(), auth)
        val differentPort = emptyMap<String, String>()
            .withCredentialsFor("https://example.com:8443/file".toHttpUrl(), auth)
        val cleartext = emptyMap<String, String>()
            .withCredentialsFor("http://example.com/file".toHttpUrl(), auth)

        assertEquals("Basic abc", sameOrigin["Authorization"])
        assertNull(differentHost["Authorization"])
        assertNull(differentPort["Authorization"])
        assertNull(cleartext["Authorization"])
    }

    @Test
    fun `cleartext requests drop explicit sensitive headers`() {
        val headers = mapOf(
            "Authorization" to "Bearer token",
            "Cookie" to "session=abc",
            "User-Agent" to "drm"
        )

        val result = headers.withCredentialsFor("http://example.com/file".toHttpUrl(), emptyMap())

        assertNull(result["Authorization"])
        assertNull(result["Cookie"])
        assertEquals("drm", result["User-Agent"])
    }

    @Test
    fun `origin key keeps the scheme host and port`() {
        assertEquals("https://example.com:443", "https://example.com/a".toHttpUrl().originKey())
        assertEquals(
            "https://example.com:8443",
            "https://example.com:8443/a".toHttpUrl().originKey()
        )
        assertEquals("http://example.com:80", "http://example.com/a".toHttpUrl().originKey())
        assertEquals("https://[::1]:443", "https://[::1]/a".toHttpUrl().originKey())
    }
}
