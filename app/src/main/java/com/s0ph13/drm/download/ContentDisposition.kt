package com.s0ph13.drm.download

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Locale

/**
 * Extracts a file name from an HTTP `Content-Disposition` header.
 *
 * Handles the RFC 6266 `filename` parameter and the RFC 5987 `filename*` form
 * (`UTF-8''na%C3%AFve%20file.txt`), preferring the latter when both are present.
 */
internal object ContentDisposition {

    fun fileName(header: String?): String? {
        if (header.isNullOrBlank()) return null
        var plain: String? = null
        var extended: String? = null
        for (parameter in splitParameters(header)) {
            val separator = parameter.indexOf('=')
            if (separator <= 0) continue
            val key = parameter.substring(0, separator).trim().lowercase(Locale.ROOT)
            val value = parameter.substring(separator + 1)
            when (key) {
                "filename*" -> if (extended == null) extended = decodeExtValue(unquote(value))
                "filename" -> if (plain == null) plain = unquote(value)
            }
        }
        val chosen = extended?.takeIf { it.isNotBlank() } ?: plain
        return chosen?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Splits on semicolons that are not inside a quoted string. */
    private fun splitParameters(header: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var escaped = false
        for (char in header) {
            when {
                escaped -> {
                    current.append(char)
                    escaped = false
                }
                quoted && char == '\\' -> {
                    current.append(char)
                    escaped = true
                }
                char == '"' -> {
                    quoted = !quoted
                    current.append(char)
                }
                char == ';' && !quoted -> {
                    parts += current.toString()
                    current.setLength(0)
                }
                else -> current.append(char)
            }
        }
        parts += current.toString()
        return parts
    }

    private fun unquote(value: String): String {
        val trimmed = value.trim()
        if (trimmed.length < 2 || trimmed.first() != '"' || trimmed.last() != '"') return trimmed
        val inner = trimmed.substring(1, trimmed.length - 1)
        val result = StringBuilder(inner.length)
        var index = 0
        while (index < inner.length) {
            val char = inner[index]
            if (char == '\\' && index + 1 < inner.length) {
                val next = inner[index + 1]
                if (next == '"' || next == '\\') {
                    result.append(next)
                    index += 2
                    continue
                }
            }
            result.append(char)
            index++
        }
        return result.toString()
    }

    /** Decodes an RFC 5987 ext-value: `charset'language'percent-encoded`. */
    private fun decodeExtValue(value: String): String? {
        val charsetEnd = value.indexOf('\'')
        if (charsetEnd <= 0) return null
        val valueStart = value.indexOf('\'', charsetEnd + 1)
        if (valueStart < 0) return null
        val charsetName = value.substring(0, charsetEnd).trim()
        val bytes = percentDecode(value.substring(valueStart + 1)) ?: return null
        val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        return String(bytes, charset)
    }

    private fun percentDecode(value: String): ByteArray? {
        val out = ByteArrayOutputStream(value.length)
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '%') {
                if (index + 2 >= value.length) return null
                val high = hexDigit(value[index + 1]) ?: return null
                val low = hexDigit(value[index + 2]) ?: return null
                out.write((high shl 4) or low)
                index += 3
            } else {
                val chars = Character.toChars(value.codePointAt(index))
                out.write(String(chars).toByteArray(Charsets.UTF_8))
                index += chars.size
            }
        }
        return out.toByteArray()
    }

    private fun hexDigit(char: Char): Int? = when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + 10
        in 'A'..'F' -> char - 'A' + 10
        else -> null
    }
}
