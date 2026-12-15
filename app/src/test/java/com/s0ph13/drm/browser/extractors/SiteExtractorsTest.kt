package com.s0ph13.drm.browser.extractors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteExtractorsTest {

    @Test
    fun vimeoReadsProgressiveFilesAndOgVideo() {
        val html = """
            <meta property="og:video" content="/fallback.mp4">
            <script>
              window.playerConfig = {
                "request": {
                  "files": {
                    "progressive": [
                      {"url": "https://cdn.vimeo.com/video.mp4?token=one", "quality": "720p", "mime": "video/mp4"},
                      {"url": "https://cdn.vimeo.com/hd.mp4?token=two", "quality": "1080p", "mime": "video/mp4"}
                    ]
                  }
                }
              };
            </script>
        """.trimIndent()

        val items = VimeoExtractor.extract("https://vimeo.com/123", html, emptyMap())

        assertEquals(
            setOf(
                "https://cdn.vimeo.com/video.mp4?token=one",
                "https://cdn.vimeo.com/hd.mp4?token=two",
                "https://vimeo.com/fallback.mp4"
            ),
            items.map { it.url }.toSet()
        )
        assertTrue(items.all { it.mime == "video/mp4" })
    }

    @Test
    fun twitterReadsMetaAndMp4Variants() {
        val html = """
            <meta name="twitter:player:stream" content="https://video.twimg.com/player.mp4">
            <script id="__NEXT_DATA__" type="application/json">
              {
                "props": {
                  "pageProps": {
                    "video_info": {
                      "variants": [
                        {"content_type": "application/x-mpegURL", "url": "https://video.twimg.com/stream.m3u8"},
                        {"content_type": "video/mp4", "url": "https://video.twimg.com/high.mp4"}
                      ]
                    }
                  }
                }
              }
            </script>
        """.trimIndent()

        val items = TwitterXExtractor.extract("https://x.com/user/status/1", html, emptyMap())

        assertEquals(
            setOf(
                "https://video.twimg.com/player.mp4",
                "https://video.twimg.com/high.mp4"
            ),
            items.map { it.url }.toSet()
        )
    }

    @Test
    fun dailymotionReadsMp4AndHlsQualities() {
        val html = """
            <script>
              window.__PLAYER_CONFIG__ = {
                "metadata": {
                  "qualities": {
                    "auto": [
                      {"url": "https://cdndm.com/video.mp4?auth=one", "type": "video/mp4"},
                      {"url": "https://cdndm.com/video.m3u8?auth=two", "type": "application/x-mpegURL"}
                    ]
                  }
                }
              };
            </script>
        """.trimIndent()

        val items = DailymotionExtractor.extract("https://www.dailymotion.com/video/x1", html, emptyMap())

        assertEquals(
            setOf(
                "https://cdndm.com/video.mp4?auth=one",
                "https://cdndm.com/video.m3u8?auth=two"
            ),
            items.map { it.url }.toSet()
        )
    }

    @Test
    fun tiktokReadsPlayAndDownloadAddresses() {
        val html = """
            <script id="__UNIVERSAL_DATA_FOR_REHYDRATION__" type="application/json">
              {
                "__DEFAULT_SCOPE__": {
                  "webapp.video-detail": {
                    "itemInfo": {
                      "itemStruct": {
                        "video": {
                          "playAddr": {
                            "UrlList": ["https://v16.tiktokcdn.com/play.mp4?token=one"]
                          },
                          "downloadAddr": "https://v16.tiktokcdn.com/download.mp4?token=two"
                        }
                      }
                    }
                  }
                }
              }
            </script>
        """.trimIndent()

        val items = TikTokExtractor.extract("https://www.tiktok.com/@user/video/1", html, emptyMap())

        assertEquals(
            setOf(
                "https://v16.tiktokcdn.com/play.mp4?token=one",
                "https://v16.tiktokcdn.com/download.mp4?token=two"
            ),
            items.map { it.url }.toSet()
        )
    }

    @Test
    fun instagramReadsOgVideoAndVideoVersions() {
        val html = """
            <meta property="og:video" content="https://scontent.cdninstagram.com/og.mp4">
            <script>
              window._sharedData = {
                "entry_data": {
                  "PostPage": [{
                    "graphql": {
                      "shortcode_media": {
                        "video_url": "https://scontent.cdninstagram.com/video.mp4?token=one",
                        "video_versions": [
                          {"url": "https://scontent.cdninstagram.com/video2.mp4?token=two", "type": 101}
                        ]
                      }
                    }
                  }]
                }
              };
            </script>
        """.trimIndent()

        val items = InstagramExtractor.extract("https://www.instagram.com/p/abc/", html, emptyMap())

        assertEquals(
            setOf(
                "https://scontent.cdninstagram.com/og.mp4",
                "https://scontent.cdninstagram.com/video.mp4?token=one",
                "https://scontent.cdninstagram.com/video2.mp4?token=two"
            ),
            items.map { it.url }.toSet()
        )
    }
}
