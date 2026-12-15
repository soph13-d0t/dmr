package com.s0ph13.drm.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserMediaTest {

    @Test
    fun `media extensions are detected`() {
        assertEquals("video/mp4", detectMedia("https://example.com/video.mp4?token=1", emptyMap()))
        assertEquals("video/webm", detectMedia("https://example.com/video.webm#t=1", emptyMap()))
        assertEquals("video/x-matroska", detectMedia("https://example.com/movie.mkv", emptyMap()))
        assertEquals("audio/mpeg", detectMedia("https://example.com/song.MP3", emptyMap()))
        assertEquals("application/vnd.apple.mpegurl", detectMedia("https://example.com/live.m3u8", emptyMap()))
        assertEquals("video/mp2t", detectMedia("https://example.com/segment.ts", emptyMap()))
        assertEquals("audio/aac", detectMedia("https://example.com/audio.aac", emptyMap()))
        assertEquals("video/x-flv", detectMedia("https://example.com/clip.flv", emptyMap()))
        assertEquals("video/quicktime", detectMedia("https://example.com/clip.mov", emptyMap()))
        assertEquals("audio/mp4", detectMedia("https://example.com/audio.m4a", emptyMap()))
    }

    @Test
    fun `media accept headers are detected`() {
        assertEquals(
            "video/mp4",
            detectMedia("https://example.com/stream", mapOf("Accept" to "video/mp4,video/webm;q=0.9"))
        )
        assertEquals(
            "application/vnd.apple.mpegurl",
            detectMedia("https://example.com/playlist", mapOf("accept" to "application/vnd.apple.mpegurl"))
        )
        assertEquals(
            "audio/mpeg",
            detectMedia("https://example.com/stream", mapOf("Content-Type" to "audio/mpeg"))
        )
    }

    @Test
    fun `ordinary pages are not media`() {
        assertNull(detectMedia("https://example.com/page.html", mapOf("Accept" to "text/html")))
        assertNull(detectMedia("https://example.com/page", mapOf("Accept" to "*/*")))
        assertNull(detectMedia("https://example.com/", emptyMap()))
    }
}
