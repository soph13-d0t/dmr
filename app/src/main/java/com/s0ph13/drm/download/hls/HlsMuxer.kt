package com.s0ph13.drm.download.hls

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Remuxes an MPEG-TS file into MP4 without re-encoding. Returns false if the device cannot do it. */
object HlsMuxer {
    fun remux(input: File, output: File): Boolean {
        if (!input.exists() || input.length() == 0L) return false
        output.delete()
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        var success = false
        try {
            extractor.setDataSource(input.absolutePath)
            val mux = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mux
            val trackMap = mutableMapOf<Int, Int>()
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                trackMap[index] = mux.addTrack(format)
                extractor.selectTrack(index)
            }
            if (trackMap.isEmpty()) {
                output.delete()
                return false
            }

            mux.start()
            started = true
            val buffer = ByteBuffer.allocateDirect(BUFFER_SIZE)
            val info = MediaCodec.BufferInfo()
            while (true) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val outputTrack = trackMap[extractor.sampleTrackIndex]
                    ?: throw IllegalStateException("Unknown track")
                info.offset = 0
                info.size = size
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                mux.writeSampleData(outputTrack, buffer, info)
                extractor.advance()
            }
            success = true
        } catch (_: Exception) {
            output.delete()
        } finally {
            if (started && !runCatching { muxer?.stop() }.isSuccess) {
                output.delete()
                success = false
            }
            runCatching { muxer?.release() }
            extractor.release()
        }
        return success
    }

    private const val BUFFER_SIZE = 8 * 1024 * 1024
}
