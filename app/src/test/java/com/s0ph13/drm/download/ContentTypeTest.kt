package com.s0ph13.drm.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContentTypeTest {

    private val lookup: (String) -> String? = { mime ->
        when (mime) {
            "text/plain" -> "txt"
            "image/png" -> "png"
            "application/pdf" -> "pdf"
            else -> null
        }
    }

    @Test
    fun `returns null without a header`() {
        assertNull(ContentType.extension(null, lookup))
    }

    @Test
    fun `returns null for a blank header`() {
        assertNull(ContentType.extension("   ", lookup))
    }

    @Test
    fun `ignores parameters`() {
        assertEquals("txt", ContentType.extension("text/plain; charset=UTF-8", lookup))
    }

    @Test
    fun `normalises case and whitespace`() {
        assertEquals("png", ContentType.extension("  IMAGE/PNG  ", lookup))
    }

    @Test
    fun `skips application octet-stream`() {
        assertNull(ContentType.extension("application/octet-stream", lookup))
    }

    @Test
    fun `returns null for an unknown media type`() {
        assertNull(ContentType.extension("application/x-made-up", lookup))
    }

    @Test
    fun `treats a blank lookup result as absent`() {
        assertNull(ContentType.extension("text/plain") { "" })
    }
}
