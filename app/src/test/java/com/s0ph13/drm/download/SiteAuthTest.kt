package com.s0ph13.drm.download

import com.s0ph13.drm.data.SiteCredential
import okhttp3.Credentials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SiteAuthTest {

    @Test
    fun `basic auth is added when no authorization header exists`() {
        val headers = mapOf("Referer" to "https://example.com").withBasicAuth(
            SiteCredential("example.com", "user", "pass")
        )

        assertEquals("https://example.com", headers["Referer"])
        assertEquals(Credentials.basic("user", "pass"), headers["Authorization"])
    }

    @Test
    fun `caller authorization header wins`() {
        val headers = mapOf("authorization" to "Bearer token").withBasicAuth(
            SiteCredential("example.com", "user", "pass")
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
}
