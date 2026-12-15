package com.s0ph13.drm.download.dash

/** Reads the media byte ranges from an ISO BMFF `sidx` box. */
object SidxParser {
    fun parse(data: ByteArray, indexStart: Long): List<LongRange> {
        var position = 0
        while (position + 8 <= data.size) {
            var size = readUInt32(data, position).toLong()
            val type = String(data, position + 4, 4, Charsets.ISO_8859_1)
            val headerSize = if (size == 1L) 16 else 8
            if (size == 1L && position + 16 <= data.size) {
                size = readUInt64(data, position + 8)
            }
            if (size < headerSize || position + size > data.size) break
            if (type == "sidx") {
                return parseBox(data, indexStart + position, position, headerSize, size)
            }
            position += size.toInt()
        }
        return emptyList()
    }

    private fun parseBox(
        data: ByteArray,
        boxStart: Long,
        boxPosition: Int,
        headerSize: Int,
        boxSize: Long
    ): List<LongRange> {
        var position = boxPosition + headerSize
        if (position + 4 > data.size) return emptyList()
        val version = data[position].toInt() and 0xFF
        position += 4 // version + flags
        position += 4 // reference_ID
        position += 4 // timescale
        position += if (version == 0) 8 else 16 // earliest_presentation_time + first_offset
        position += 2 // reserved
        if (position + 2 > data.size) return emptyList()
        val referenceCount = readUInt16(data, position)
        position += 2

        val firstOffset = if (version == 0) {
            readUInt32(data, boxPosition + headerSize + 4 + 4 + 4 + 4)
        } else {
            readUInt64(data, boxPosition + headerSize + 4 + 4 + 4 + 8)
        }
        var mediaStart = boxStart + boxSize + firstOffset
        val ranges = mutableListOf<LongRange>()
        repeat(referenceCount) {
            if (position + 12 > data.size) return ranges
            val reference = readUInt32(data, position)
            val referenceType = (reference ushr 31) and 1L
            val referenceSize = (reference and 0x7FFF_FFFFL).toLong()
            if (referenceType == 0L && referenceSize > 0L) {
                ranges += mediaStart..(mediaStart + referenceSize - 1)
            }
            mediaStart += referenceSize
            position += 12
        }
        return ranges
    }

    private fun readUInt16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun readUInt32(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)

    private fun readUInt64(data: ByteArray, offset: Int): Long =
        (readUInt32(data, offset) shl 32) or readUInt32(data, offset + 4)
}
