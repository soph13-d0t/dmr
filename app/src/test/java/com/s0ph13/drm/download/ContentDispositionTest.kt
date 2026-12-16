package com.s0ph13.drm.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContentDispositionTest {

    @Test
    fun `returns null without a filename`() {
        assertNull(ContentDisposition.fileName(null))
        assertNull(ContentDisposition.fileName(""))
        assertNull(ContentDisposition.fileName("attachment; size=42"))
    }

    @Test
    fun `reads quoted filename`() {
        assertEquals("report.pdf", ContentDisposition.fileName("attachment; filename=\"report.pdf\""))
    }

    @Test
    fun `reads unquoted filename`() {
        assertEquals("report.pdf", ContentDisposition.fileName("attachment; filename=report.pdf"))
    }

    @Test
    fun `keeps semicolons inside quotes`() {
        assertEquals("a;b.txt", ContentDisposition.fileName("attachment; filename=\"a;b.txt\""))
    }

    @Test
    fun `handles escaped quotes and backslashes`() {
        assertEquals(
            "say \"hi\".txt",
            ContentDisposition.fileName("attachment; filename=\"say \\\"hi\\\".txt\"")
        )
        assertEquals(
            "a\\b.txt",
            ContentDisposition.fileName("attachment; filename=\"a\\\\b.txt\"")
        )
    }

    @Test
    fun `decodes rfc 5987 filename`() {
        assertEquals(
            "naïve file.txt",
            ContentDisposition.fileName("attachment; filename*=UTF-8''na%C3%AFve%20file.txt")
        )
    }

    @Test
    fun `prefers extended filename`() {
        assertEquals(
            "naïve.txt",
            ContentDisposition.fileName(
                "attachment; filename=\"fallback.txt\"; filename*=UTF-8''na%C3%AFve.txt"
            )
        )
    }

    @Test
    fun `falls back when extended value is malformed`() {
        assertEquals(
            "fallback.txt",
            ContentDisposition.fileName("attachment; filename=\"fallback.txt\"; filename*=broken")
        )
        assertEquals(
            "fallback.txt",
            ContentDisposition.fileName("attachment; filename=\"fallback.txt\"; filename*=UTF-8''")
        )
    }

    @Test
    fun `decodes a non utf-8 charset`() {
        assertEquals(
            "£rates.txt",
            ContentDisposition.fileName("attachment; filename*=ISO-8859-1''%A3rates.txt")
        )
    }

    @Test
    fun `uses utf-8 when the charset is unknown`() {
        assertEquals(
            "naïve.txt",
            ContentDisposition.fileName("attachment; filename*=unknown''na%C3%AFve.txt")
        )
    }
}
