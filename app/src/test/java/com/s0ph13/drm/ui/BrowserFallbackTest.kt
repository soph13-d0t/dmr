package com.s0ph13.drm.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserFallbackTest {

    @Test
    fun `http and https fallbacks are allowed`() {
        assertEquals("https://example.com/", safeBrowserFallback("https://example.com"))
        assertEquals("http://example.com/", safeBrowserFallback("http://example.com"))
    }

    @Test
    fun `non-web fallbacks are rejected`() {
        assertNull(safeBrowserFallback("javascript:alert(1)"))
        assertNull(safeBrowserFallback("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(safeBrowserFallback("file:///data/local/tmp/x"))
        assertNull(safeBrowserFallback(null))
        assertNull(safeBrowserFallback("   "))
    }
}
