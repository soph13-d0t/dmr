package com.s0ph13.drm.download.dash

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Writes fMP4 video and audio tracks into one MP4 without re-encoding. */
object DashMuxer {
    fun mux(video: File, audio: File?, output: File): Boolean {
        if (!video.exists() || video.length() == 0L) return false
        output.delete()
        val extractors = mutableListOf<MediaExtractor>()
        val sources = mutableListOf<Source>()
        var muxer: MediaMuxer? = null
        var started = false
        var success = false
        try {
            val mux = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mux
            val separateAudio = audio != null && audio.exists() && audio.length() > 0L
            addSource(video, mux, extractors, sources) { mime ->
                if (separateAudio) mime.startsWith("video/")
                else mime.startsWith("video/") || mime.startsWith("audio/")
            }
            if (separateAudio) {
                addSource(audio!!, mux, extractors, sources) { it.startsWith("audio/") }
            }
            if (sources.isEmpty()) {
                output.delete()
                return false
            }

            mux.start()
            started = true
            while (true) {
                val source = sources.filter { !it.done }.minByOrNull { it.sampleTime() } ?: break
                val time = source.sampleTime()
                if (time < 0) {
                    source.done = true
                    continue
                }
                source.buffer.clear()
                val size = source.extractor.readSampleData(source.buffer, 0)
                if (size < 0) {
                    source.done = true
                    continue
                }
                val track = source.trackMap[source.extractor.sampleTrackIndex]
                    ?: throw IllegalStateException("Unknown DASH track")
                source.info.offset = 0
                source.info.size = size
                source.info.presentationTimeUs = time
                source.info.flags =
                    if (source.extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else {
                        0
                    }
                mux.writeSampleData(track, source.buffer, source.info)
                source.extractor.advance()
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
            extractors.forEach { runCatching { it.release() } }
        }
        return success
    }

    private fun addSource(
        file: File,
        muxer: MediaMuxer,
        extractors: MutableList<MediaExtractor>,
        sources: MutableList<Source>,
        wanted: (String) -> Boolean
    ) {
        val extractor = MediaExtractor()
        extractors += extractor
        extractor.setDataSource(file.absolutePath)
        val trackMap = mutableMapOf<Int, Int>()
        for (index in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (!wanted(mime)) continue
            trackMap[index] = muxer.addTrack(format)
            extractor.selectTrack(index)
        }
        if (trackMap.isNotEmpty()) {
            sources += Source(extractor, trackMap)
        }
    }

    private class Source(
        val extractor: MediaExtractor,
        val trackMap: Map<Int, Int>
    ) {
        val buffer: ByteBuffer = ByteBuffer.allocateDirect(BUFFER_SIZE)
        val info = MediaCodec.BufferInfo()
        var done = false

        fun sampleTime(): Long = extractor.sampleTime
    }

    private const val BUFFER_SIZE = 8 * 1024 * 1024
}
