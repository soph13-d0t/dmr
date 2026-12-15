package com.s0ph13.drm.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserAdBlockTest {

    @Test
    fun `blocked hosts match exactly and by subdomain`() {
        assertTrue(isBlockedHost("doubleclick.net"))
        assertTrue(isBlockedHost("ads.doubleclick.net"))
        assertTrue(isBlockedHost("secure.ads.doubleclick.net"))
        assertTrue(isBlockedHost("GOOGLETAGMANAGER.COM."))
    }

    @Test
    fun `lookalike and normal hosts are allowed`() {
        assertFalse(isBlockedHost("notdoubleclick.net"))
        assertFalse(isBlockedHost("doubleclick.net.example.com"))
        assertFalse(isBlockedHost("example.com"))
        assertFalse(isBlockedHost(null))
        assertFalse(isBlockedHost("   "))
    }
}
