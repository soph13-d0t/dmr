package com.s0ph13.drm.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserUrlsTest {

    @Test
    fun `bare host gets https`() {
        assertEquals("https://example.com", normalizeUrl("example.com"))
        assertEquals("https://example.com/path?q=1", normalizeUrl("example.com/path?q=1"))
    }

    @Test
    fun `localhost and port are treated as hosts`() {
        assertEquals("https://localhost:8080", normalizeUrl("localhost:8080"))
        assertEquals("https://localhost:8080/path", normalizeUrl("localhost:8080/path"))
        assertEquals("https://example.com:8080", normalizeUrl("example.com:8080"))
        assertEquals("https://192.168.1.10:8080", normalizeUrl("192.168.1.10:8080"))
        assertEquals("https://[::1]:8080", normalizeUrl("[::1]:8080"))
    }

    @Test
    fun `explicit schemes are kept`() {
        assertEquals("https://example.com", normalizeUrl("https://example.com"))
        assertEquals("http://example.com", normalizeUrl("  http://example.com  "))
        assertEquals("mailto:user@example.com", normalizeUrl("mailto:user@example.com"))
        assertEquals("intent://scan/#Intent;scheme=zxing;end", normalizeUrl("intent://scan/#Intent;scheme=zxing;end"))
    }

    @Test
    fun `text becomes a search`() {
        assertEquals("https://duckduckgo.com/?q=hello+world", normalizeUrl("hello world"))
        assertEquals("https://duckduckgo.com/?q=hello", normalizeUrl("hello"))
    }

    @Test
    fun `blank input is ignored`() {
        assertNull(normalizeUrl(""))
        assertNull(normalizeUrl("   "))
    }
}
