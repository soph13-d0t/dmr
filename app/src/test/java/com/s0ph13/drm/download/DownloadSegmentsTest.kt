package com.s0ph13.drm.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadSegmentsTest {

    @Test
    fun `ranges cover the file without gaps or overlap`() {
        val total = 1_000_003L
        val ranges = segmentRanges(total, 4)

        assertEquals(4, ranges.size)
        assertEquals(0L, ranges.first().first)
        assertEquals(total - 1, ranges.last().last)
        ranges.zipWithNext().forEach { (current, next) ->
            assertEquals(current.last + 1, next.first)
        }
        assertEquals(total, ranges.sumOf { it.last - it.first + 1 })
    }

    @Test
    fun `small files still produce valid ranges`() {
        val ranges = segmentRanges(10, 4)

        assertEquals(0L..1L, ranges[0])
        assertEquals(2L..4L, ranges[1])
        assertEquals(5L..6L, ranges[2])
        assertEquals(7L..9L, ranges[3])
        assertTrue(ranges.all { it.first <= it.last })
    }
}
