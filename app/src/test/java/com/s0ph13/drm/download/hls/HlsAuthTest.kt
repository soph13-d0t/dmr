package com.s0ph13.drm.download.hls

import com.s0ph13.drm.download.RateLimiter
import com.s0ph13.drm.download.originKey
import java.io.File
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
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
    private lateinit var client: OkHttpClient
    private lateinit var partDir: File

    @Before
    fun setUp() {
        val heldCertificate = HeldCertificate.Builder()
            .addSubjectAlternativeName("localhost")
            .build()
        val serverCertificates = HandshakeCertificates.Builder()
            .heldCertificate(heldCertificate)
            .build()
        server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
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
        val clientCertificates = HandshakeCertificates.Builder()
            .addTrustedCertificate(heldCertificate.certificate)
            .build()
        client = OkHttpClient.Builder()
            .sslSocketFactory(
                clientCertificates.sslSocketFactory(),
                clientCertificates.trustManager
            )
            .build()
        partDir = temp.newFolder("parts")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `playlist and segment requests use the origin credential`() {
        val url = server.url("/video/index.m3u8")
        val expected = Credentials.basic("user", "pass")
        HlsDownloader(
            client,
            RateLimiter(),
            emptyMap(),
            authByOrigin = mapOf(url.originKey() to expected)
        ).runBlockingDownload(url)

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
