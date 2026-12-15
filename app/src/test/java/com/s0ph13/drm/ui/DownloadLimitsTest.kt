package com.s0ph13.drm.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadLimitsTest {

    @Test
    fun `speed limits parse megabytes and kilobytes`() {
        assertEquals(2L * 1024 * 1024, parseSpeedLimit("2 MB/s"))
        assertEquals(1536L * 1024, parseSpeedLimit("1.5 MB/s"))
        assertEquals(512L * 1024, parseSpeedLimit("512 KB/s"))
        assertEquals(0L, parseSpeedLimit("0"))
        assertEquals(0L, parseSpeedLimit(""))
    }

    @Test
    fun `invalid speed limits are rejected`() {
        assertNull(parseSpeedLimit("fast"))
        assertNull(parseSpeedLimit("MB/s"))
    }

    @Test
    fun `credential hosts are normalized`() {
        assertEquals("example.com", normalizeCredentialHost("https://Example.com/path"))
        assertEquals("example.com", normalizeCredentialHost("example.com"))
        assertNull(normalizeCredentialHost(""))
        assertNull(normalizeCredentialHost("not a host"))
    }
}
