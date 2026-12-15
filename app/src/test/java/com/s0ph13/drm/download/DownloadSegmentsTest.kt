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

    @Test
    fun `plan claims the largest range first and requeues failures`() = kotlinx.coroutines.runBlocking {
        val plan = SegmentPlan(
            listOf(
                SegmentRange(0, 0, 999),
                SegmentRange(1, 1_000, 9_999),
                SegmentRange(2, 10_000, 10_999)
            )
        )

        val largest = plan.takeLargest()
        assertEquals(1, largest?.index)
        plan.requeue(requireNotNull(largest))
        assertEquals(largest, plan.takeLargest())
    }

    @Test
    fun `plan splits the largest unstarted range without gaps`() = kotlinx.coroutines.runBlocking {
        val total = 4_999_999L
        val plan = SegmentPlan(
            listOf(
                SegmentRange(0, 0, 3_999_999),
                SegmentRange(1, 4_000_000, total)
            )
        )

        assertTrue(plan.splitLargestUnstarted(maxRemaining = 2))

        val ranges = plan.snapshot()
        assertEquals(3, ranges.size)
        assertEquals(0L, ranges.first().start)
        assertEquals(total, ranges.last().end)
        ranges.zipWithNext().forEach { (current, next) ->
            assertEquals(current.end + 1, next.start)
        }
    }
}
