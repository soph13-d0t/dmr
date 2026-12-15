package com.s0ph13.drm.download.dash

import org.junit.Assert.assertEquals
import org.junit.Test

class SidxParserTest {
    @Test
    fun readsReferenceRangesRelativeToTheBoxEnd() {
        val box = ByteArray(56)
        writeUInt32(box, 0, box.size.toLong())
        "sidx".toByteArray().copyInto(box, 4)
        writeUInt32(box, 8, 0) // version + flags
        writeUInt32(box, 12, 1) // reference_ID
        writeUInt32(box, 16, 1000) // timescale
        writeUInt32(box, 20, 0) // earliest_presentation_time
        writeUInt32(box, 24, 0) // first_offset
        writeUInt16(box, 28, 0) // reserved
        writeUInt16(box, 30, 2) // reference_count
        writeUInt32(box, 32, 100) // reference 1: type 0, size 100
        writeUInt32(box, 36, 0)
        writeUInt32(box, 40, 0)
        writeUInt32(box, 44, 250) // reference 2: type 0, size 250
        writeUInt32(box, 48, 0)
        writeUInt32(box, 52, 0)

        val ranges = SidxParser.parse(box, indexStart = 1000)
        assertEquals(listOf(1056L..1155L, 1156L..1405L), ranges)
    }

    private fun writeUInt32(data: ByteArray, offset: Int, value: Long) {
        data[offset] = (value ushr 24).toByte()
        data[offset + 1] = (value ushr 16).toByte()
        data[offset + 2] = (value ushr 8).toByte()
        data[offset + 3] = value.toByte()
    }

    private fun writeUInt16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = (value ushr 8).toByte()
        data[offset + 1] = value.toByte()
    }
}
