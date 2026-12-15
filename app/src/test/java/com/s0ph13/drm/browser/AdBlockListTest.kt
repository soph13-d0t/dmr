package com.s0ph13.drm.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockListTest {
    @Test
    fun parsesHostsFileAndAdblockEntries() {
        val hosts = AdBlockList.parseHosts(
            """
            # comment
            0.0.0.0 ads.example.com
            127.0.0.1 tracker.example.net # inline
            ||banner.example.org^
            plain.example.io
            localhost
            """.trimIndent()
        )
        assertEquals(
            setOf("ads.example.com", "tracker.example.net", "banner.example.org", "plain.example.io"),
            hosts
        )
    }

    @Test
    fun matchesSubdomainsAndExactHosts() {
        val hosts = setOf("example.com")
        assertTrue(AdBlockList.matches("example.com", hosts))
        assertTrue(AdBlockList.matches("ads.example.com.", hosts))
        assertFalse(AdBlockList.matches("notexample.com", hosts))
    }
}
