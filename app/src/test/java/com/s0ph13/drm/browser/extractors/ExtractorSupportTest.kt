package com.s0ph13.drm.browser.extractors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ExtractorSupportTest {

    @Test
    fun volatileQueryParamsDoNotCreateDuplicateKeys() {
        val first = ExtractorSupport.canonicalMediaKey(
            "https://cdn.example.com/video.mp4?token=one&expires=1&quality=hd"
        )
        val second = ExtractorSupport.canonicalMediaKey(
            "https://cdn.example.com/video.mp4?quality=hd&token=two&expires=2"
        )

        assertEquals(first, second)
        assertEquals("https://cdn.example.com/video.mp4?quality=hd", first)
    }

    @Test
    fun differentPathsStayDistinct() {
        assertNotEquals(
            ExtractorSupport.canonicalMediaKey("https://cdn.example.com/a/video.mp4"),
            ExtractorSupport.canonicalMediaKey("https://cdn.example.com/b/video.mp4")
        )
    }

    @Test
    fun httpAndHttpsShareAKey() {
        assertEquals(
            ExtractorSupport.canonicalMediaKey("http://Example.com/video.mp4?token=one#start"),
            ExtractorSupport.canonicalMediaKey("https://example.com/video.mp4/?token=two")
        )
    }

    @Test
    fun queryParamsAreSortedAndCacheBustersRemoved() {
        assertEquals(
            "https://example.com/video.mp4?a=1&b=2",
            ExtractorSupport.canonicalMediaKey(
                "https://example.com/video.mp4?b=2&utm_source=feed&_=123&cb=9&a=1"
            )
        )
    }

    @Test
    fun malformedUrlsFallBackToTheRawString() {
        assertEquals("not a url", ExtractorSupport.canonicalMediaKey("not a url"))
        assertEquals("", ExtractorSupport.canonicalMediaKey(""))
    }
}
