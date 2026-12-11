package com.s0ph13.drm.download

import java.text.Normalizer

/**
 * Turns a server- or user-supplied name into a safe file name.
 *
 * Normalizes compatibility characters first (so full-width separators and look-alike
 * extensions are handled), then removes path components, Unicode control and format
 * characters (including bidi overrides and zero-width characters), and characters that
 * are invalid in Android file names. Falls back to "download" when nothing usable
 * remains.
 */
internal object FileNameSanitizer {

    private val invisible = Regex("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]")
    private val invalid = Regex("[\\\\/:*?\"<>|]")

    fun sanitize(name: String): String {
        val normalized = Normalizer.normalize(name, Normalizer.Form.NFKC)
        val base = normalized.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base
            .replace(invisible, "")
            .replace(invalid, "_")
            .trim()
        return cleaned.takeUnless { it.isEmpty() || it == "." || it == ".." } ?: "download"
    }
}
