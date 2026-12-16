package com.s0ph13.drm.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CredentialOriginTest {

    @Test
    fun `bare host defaults to https with the default port`() {
        assertEquals("https://example.com:443", normalizeCredentialOrigin("example.com"))
    }

    @Test
    fun `https origin keeps a non-default port and drops the path`() {
        assertEquals(
            "https://example.com:8443",
            normalizeCredentialOrigin("https://example.com:8443/login")
        )
    }

    @Test
    fun `http origins are rejected`() {
        assertNull(normalizeCredentialOrigin("http://example.com"))
        assertNull(normalizeCredentialOrigin("http://example.com:8080"))
    }

    @Test
    fun `blank input is rejected`() {
        assertNull(normalizeCredentialOrigin(""))
        assertNull(normalizeCredentialOrigin("   "))
    }
}
