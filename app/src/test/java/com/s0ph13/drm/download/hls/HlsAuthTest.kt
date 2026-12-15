package com.s0ph13.drm.download.hls

import com.s0ph13.drm.download.RateLimiter
import java.io.File
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HlsAuthTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var partDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                when (request.path) {
                    "/video/index.m3u8" -> MockResponse().setBody(
                        """
                        #EXTM3U
                        #EXTINF:1.0,
                        seg1.ts
                        #EXTINF:1.0,
                        seg2.ts
                        #EXT-X-ENDLIST
                        """.trimIndent()
                    )
                    "/video/seg1.ts" -> MockResponse().setBody("one")
                    "/video/seg2.ts" -> MockResponse().setBody("two")
                    else -> MockResponse().setResponseCode(404)
                }
        }
        server.start()
        partDir = temp.newFolder("parts")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `playlist and segment requests use the host credential`() {
        val host = server.url("/video/index.m3u8").host
        val expected = Credentials.basic("user", "pass")
        HlsDownloader(
            OkHttpClient(),
            RateLimiter(),
            emptyMap(),
            authByHost = mapOf(host to expected)
        ).runBlockingDownload(server.url("/video/index.m3u8"))

        repeat(3) {
            assertEquals(expected, server.takeRequest().getHeader("Authorization"))
        }
    }

    private fun HlsDownloader.runBlockingDownload(url: okhttp3.HttpUrl) {
        kotlinx.coroutines.runBlocking {
            download(url, partDir) { }
        }
    }
}
