package com.s0ph13.drm.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadSpeedTest {
    @Test
    fun `speed tracker reports bytes per second`() {
        val tracker = SpeedTracker(startMs = 0, startBytes = 0, alpha = 1.0)
        assertEquals(1000L, tracker.sample(nowMs = 1000, bytes = 1000))
        assertEquals(2000L, tracker.sample(nowMs = 2000, bytes = 3000))
    }

    @Test
    fun `eta rounds up and ignores impossible values`() {
        assertEquals(3L, etaSeconds(remainingBytes = 2500, bytesPerSecond = 1000))
        assertNull(etaSeconds(remainingBytes = 0, bytesPerSecond = 1000))
        assertNull(etaSeconds(remainingBytes = 100, bytesPerSecond = 0))
    }

    @Test
    fun `duration formatting uses compact units`() {
        assertEquals("45s", formatDuration(45))
        assertEquals("3m 20s", formatDuration(200))
        assertEquals("2h 05m", formatDuration(7500))
        assertEquals("1d 4h", formatDuration(100_800))
    }
}
