package com.s0ph13.drm.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserScriptMatcherTest {
    @Test
    fun matchesGlobHostAndPath() {
        assertTrue(UserScriptMatcher.matches("*://*.example.com/*", "https://www.example.com/page"))
        assertFalse(UserScriptMatcher.matches("*://*.example.com/*", "https://example.org/page"))
        assertTrue(UserScriptMatcher.matches("https://example.com/watch*", "https://example.com/watch?v=1"))
        assertFalse(UserScriptMatcher.matches("https://example.com/watch*", "https://example.com/other"))
    }

    @Test
    fun blankPatternDoesNotMatch() {
        assertFalse(UserScriptMatcher.matches("", "https://example.com/"))
    }
}
