package com.s0ph13.drm.download

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SegmentedResumeTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val total = 4_000L
    private val ranges = listOf(
        SegmentRange(0, 0, 999),
        SegmentRange(1, 1_000, 1_999),
        SegmentRange(2, 2_000, 2_999),
        SegmentRange(3, 3_000, 3_999)
    )

    private fun target(): File = temp.newFile("video.mp4")

    private fun writeManifest(target: File, manifestTotal: Long = total) {
        File(target.parentFile, "${target.name}.parts").writeText(
            buildString {
                appendLine("DRM_PARTS 1")
                appendLine("total $manifestTotal")
                ranges.forEach { appendLine("range ${it.index} ${it.start} ${it.end}") }
            }
        )
    }

    @Test
    fun `resume keeps completed parts and only schedules unfinished ranges`() = runBlocking {
        val target = target()
        writeManifest(target)
        partFile(target, 0).writeBytes(ByteArray(1_000))
        partFile(target, 1).writeBytes(ByteArray(1_000))
        partFile(target, 2).writeBytes(ByteArray(300))

        val manifest = File(target.parentFile, "${target.name}.parts")
        val read = readSegmentManifest(manifest)
        assertTrue(read is SegmentManifestRead.Valid)
        assertEquals(total, (read as SegmentManifestRead.Valid).total)

        val resume = buildSegmentResume(target, ranges)
        assertEquals(2_300L, resume.doneBytes)
        assertEquals(setOf(0, 1), resume.completed)
        assertEquals(2, resume.plan.remainingCount())

        val fetched = mutableListOf<Int>()
        while (true) {
            val range = resume.plan.takeLargest() ?: break
            val part = partFile(target, range.index)
            if (part.length() != range.size) fetched += range.index
        }

        assertEquals(listOf(2, 3), fetched.sorted())
        assertEquals(1_000L, partFile(target, 0).length())
        assertEquals(1_000L, partFile(target, 1).length())
        assertEquals(300L, partFile(target, 2).length())
    }

    @Test
    fun `manifest total mismatch keeps a reusable prefix`() {
        val existing = listOf(SegmentRange(0, 0, 999), SegmentRange(1, 1_000, 1_999))

        val extended = revalidateSegmentRanges(2_000, existing, 3_000, 2)

        assertTrue(extended != null)
        val result = requireNotNull(extended)
        assertEquals(0L, result.first().start)
        assertEquals(2_999L, result.last().end)
        assertTrue(result.zipWithNext().all { (current, next) -> current.end + 1 == next.start })
        assertEquals(existing, result.take(existing.size))
    }

    @Test
    fun `manifest with an old total is parsed so it can be revalidated`() {
        val manifest = temp.newFile("old.parts")
        manifest.writeText("DRM_PARTS 1\ntotal 2000\nrange 0 0 999\nrange 1 1000 1999\n")

        val read = readSegmentManifest(manifest)

        assertTrue(read is SegmentManifestRead.Valid)
        assertEquals(2_000L, (read as SegmentManifestRead.Valid).total)
    }

    @Test
    fun `manifest total mismatch is discarded when the server shrank`() {
        assertNull(revalidateSegmentRanges(4_000, ranges, 3_000, 2))
    }

    @Test
    fun `invalid manifest is reported instead of treated as missing`() {
        val manifest = temp.newFile("broken.parts")
        manifest.writeText("DRM_PARTS 1\ntotal 4000\nrange 0 0 999\n")

        val read = readSegmentManifest(manifest)

        assertTrue(read is SegmentManifestRead.Invalid)
    }
}
