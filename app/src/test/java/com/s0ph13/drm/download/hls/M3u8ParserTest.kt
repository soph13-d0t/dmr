package com.s0ph13.drm.download.hls

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3u8ParserTest {
    @Test
    fun parsesMediaPlaylistWithKeysAndInitSegment() {
        val playlist = M3u8Parser.parse(
            """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-MEDIA-SEQUENCE:10
            #EXT-X-KEY:METHOD=AES-128,URI="keys/key.bin",IV=0x000102030405060708090A0B0C0D0E0F
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:4.0,
            seg1.ts
            #EXTINF:4.0,
            seg2.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "https://example.com/video/index.m3u8"
        )

        assertEquals(2, playlist.segments.size)
        assertEquals("https://example.com/video/seg1.ts", playlist.segments[0].url)
        assertEquals(10L, playlist.segments[0].sequence)
        assertEquals(11L, playlist.segments[1].sequence)
        assertEquals("https://example.com/video/init.mp4", playlist.segments[0].initUrl)
        assertEquals("https://example.com/video/keys/key.bin", playlist.segments[0].key?.uri)
        assertArrayEquals(
            byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
            playlist.segments[0].key?.iv
        )
    }

    @Test
    fun parsesMasterPlaylistAndResolvesVariants() {
        val playlist = M3u8Parser.parse(
            """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            low/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2400000,RESOLUTION=1920x1080
            high/index.m3u8
            """.trimIndent(),
            "https://cdn.example.com/movie/master.m3u8"
        )

        assertTrue(playlist.isMaster)
        assertEquals(2, playlist.variants.size)
        assertEquals("https://cdn.example.com/movie/low/index.m3u8", playlist.variants[0].url)
        assertEquals(2_400_000L, playlist.variants.maxByOrNull { it.bandwidth }?.bandwidth)
    }

    @Test
    fun parsesByteRanges() {
        val playlist = M3u8Parser.parse(
            """
            #EXTM3U
            #EXT-X-BYTERANGE:100@0
            #EXTINF:4.0,
            media.ts
            #EXT-X-BYTERANGE:50
            #EXTINF:4.0,
            media.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "https://example.com/media.m3u8"
        )

        assertEquals(0L..99L, playlist.segments[0].byteRange)
        assertEquals(100L..149L, playlist.segments[1].byteRange)
    }

    @Test
    fun padsShortIvToSixteenBytes() {
        val playlist = M3u8Parser.parse(
            """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin",IV=0x1
            #EXTINF:4.0,
            seg.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "https://example.com/index.m3u8"
        )

        assertArrayEquals(
            ByteArray(15) + byteArrayOf(1),
            playlist.segments.single().key?.iv
        )
    }

    @Test
    fun ignoresMethodNoneKeys() {
        val playlist = M3u8Parser.parse(
            """
            #EXTM3U
            #EXT-X-KEY:METHOD=NONE
            #EXTINF:4.0,
            seg.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "https://example.com/index.m3u8"
        )

        assertEquals(null, playlist.segments.single().key)
    }
}
