package com.s0ph13.drm.download

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ProtocolException

class CleartextRedirectInterceptorTest {

    @Test
    fun `blocks a cleartext request whose origin was https`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("should not be reached"))
            val client = OkHttpClient.Builder()
                .addNetworkInterceptor(CleartextRedirectInterceptor())
                .build()
            val request = Request.Builder()
                .url(server.url("/file"))
                .tag(
                    CleartextRedirectInterceptor.Origin::class.java,
                    CleartextRedirectInterceptor.Origin("https")
                )
                .build()

            val error = assertThrows(ProtocolException::class.java) {
                client.newCall(request).execute().use { }
            }

            assertTrue(error.message!!.contains("HTTPS to plain HTTP"))
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `allows a cleartext request whose origin was http`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("ok"))
            val client = OkHttpClient.Builder()
                .addNetworkInterceptor(CleartextRedirectInterceptor())
                .build()
            val request = Request.Builder()
                .url(server.url("/file"))
                .tag(
                    CleartextRedirectInterceptor.Origin::class.java,
                    CleartextRedirectInterceptor.Origin("http")
                )
                .build()

            client.newCall(request).execute().use { response ->
                assertEquals(200, response.code)
                assertEquals("ok", response.body?.string())
            }
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `keeps the origin tag across redirects`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(302)
                    .setHeader("Location", server.url("/final").toString())
            )
            server.enqueue(MockResponse().setBody("ok"))
            val seen = mutableListOf<String?>()
            val client = OkHttpClient.Builder()
                .addNetworkInterceptor(CleartextRedirectInterceptor())
                .addNetworkInterceptor { chain ->
                    seen += chain.request()
                        .tag(CleartextRedirectInterceptor.Origin::class.java)?.scheme
                    chain.proceed(chain.request())
                }
                .build()
            val request = Request.Builder()
                .url(server.url("/start"))
                .tag(
                    CleartextRedirectInterceptor.Origin::class.java,
                    CleartextRedirectInterceptor.Origin("http")
                )
                .build()

            client.newCall(request).execute().use { response ->
                assertEquals(200, response.code)
            }
            assertEquals(listOf("http", "http"), seen)
            assertEquals(2, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `only blocks the https to http downgrade`() {
        assertTrue(isCleartextRedirect("https", "http"))
        assertEquals(false, isCleartextRedirect("http", "http"))
        assertEquals(false, isCleartextRedirect("http", "https"))
        assertEquals(false, isCleartextRedirect("https", "https"))
        assertEquals(false, isCleartextRedirect(null, "http"))
    }
}
