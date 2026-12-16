package com.s0ph13.drm.download.dash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MpdParserTest {
    @Test
    fun parsesTemplateRepresentationsAndResolvesUrls() {
        val manifest = MpdParser.parse(
            """
            <MPD mediaPresentationDuration="PT4S">
              <BaseURL>https://cdn.example.com/video/</BaseURL>
              <Period>
                <AdaptationSet mimeType="video/mp4">
                  <SegmentTemplate timescale="1" duration="2" startNumber="1"
                    initialization="init-${'$'}RepresentationID${'$'}.mp4"
                    media="chunk-${'$'}Number%03d${'$'}.m4s"/>
                  <Representation id="720" bandwidth="2000000" width="1280" height="720"/>
                </AdaptationSet>
                <AdaptationSet mimeType="audio/mp4">
                  <Representation id="audio" bandwidth="128000">
                    <BaseURL>audio.mp4</BaseURL>
                    <SegmentBase indexRange="0-100">
                      <Initialization range="0-50"/>
                    </SegmentBase>
                  </Representation>
                </AdaptationSet>
              </Period>
            </MPD>
            """.trimIndent(),
            "https://cdn.example.com/manifest.mpd"
        )

        val video = manifest.bestVideo()!!
        assertEquals("720", video.id)
        assertEquals("https://cdn.example.com/video/init-720.mp4", video.initialization?.url)
        assertEquals(
            listOf(
                "https://cdn.example.com/video/chunk-001.m4s",
                "https://cdn.example.com/video/chunk-002.m4s"
            ),
            video.segments.map { it.url }
        )
        assertEquals("audio", manifest.bestAudio()?.id)
        assertTrue(manifest.bestAudio()?.segmentBase != null)
    }
}
