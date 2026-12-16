package com.s0ph13.drm.download

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNameSanitizerTest {

    @Test
    fun `keeps a normal file name`() {
        assertEquals("report.pdf", FileNameSanitizer.sanitize("report.pdf"))
    }

    @Test
    fun `removes bidi overrides and isolates`() {
        assertEquals(
            "invoicetxt.exe",
            FileNameSanitizer.sanitize("invoice\u202Etxt.exe")
        )
        assertEquals(
            "filename.txt",
            FileNameSanitizer.sanitize("file\u2066name\u2069.txt")
        )
    }

    @Test
    fun `removes zero-width and soft-hyphen characters`() {
        assertEquals("photo.png", FileNameSanitizer.sanitize("photo\u200B.png"))
        assertEquals("report.pdf", FileNameSanitizer.sanitize("re\u00ADport.pdf"))
        assertEquals("report.pdf", FileNameSanitizer.sanitize("\uFEFFreport.pdf"))
    }

    @Test
    fun `removes control and line separator characters`() {
        assertEquals("ab.txt", FileNameSanitizer.sanitize("a\u0000b.txt"))
        assertEquals("ab.txt", FileNameSanitizer.sanitize("a\u007Fb.txt"))
        assertEquals("linebreak.txt", FileNameSanitizer.sanitize("line\u0085break.txt"))
        assertEquals("ab.txt", FileNameSanitizer.sanitize("a\u2028b.txt"))
        assertEquals("ab.txt", FileNameSanitizer.sanitize("a\u2029b.txt"))
    }

    @Test
    fun `keeps legitimate unicode`() {
        assertEquals("naïve 文件 😀.txt", FileNameSanitizer.sanitize("naïve 文件 😀.txt"))
    }

    @Test
    fun `normalizes compatibility characters before sanitizing`() {
        assertEquals("é.txt", FileNameSanitizer.sanitize("e\u0301.txt"))
        assertEquals("file.txt", FileNameSanitizer.sanitize("\uFB01le.txt"))
        assertEquals("report.exe", FileNameSanitizer.sanitize("report\uFF0E\uFF45\uFF58\uFF45"))
        assertEquals("passwd", FileNameSanitizer.sanitize("..\uFF0F..\uFF0Fetc\uFF0Fpasswd"))
    }

    @Test
    fun `strips path components`() {
        assertEquals("passwd", FileNameSanitizer.sanitize("../../etc/passwd"))
        assertEquals("system32", FileNameSanitizer.sanitize("..\\..\\windows\\system32"))
        assertEquals("bar.txt", FileNameSanitizer.sanitize("foo/..\\..\\bar.txt"))
    }

    @Test
    fun `replaces characters that are invalid in file names`() {
        assertEquals(
            "a_b_c_d_e_f_g_h.txt",
            FileNameSanitizer.sanitize("a:b*c?d\"e<f>g|h.txt")
        )
    }

    @Test
    fun `falls back when nothing usable remains`() {
        assertEquals("download", FileNameSanitizer.sanitize(""))
        assertEquals("download", FileNameSanitizer.sanitize("   "))
        assertEquals("download", FileNameSanitizer.sanitize("."))
        assertEquals("download", FileNameSanitizer.sanitize(".."))
        assertEquals("download", FileNameSanitizer.sanitize("\u202E"))
    }

    @Test
    fun `trims surrounding whitespace`() {
        assertEquals("report.pdf", FileNameSanitizer.sanitize("  report.pdf  "))
    }
}
