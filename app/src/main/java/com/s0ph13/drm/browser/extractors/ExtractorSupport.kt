package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

internal object ExtractorSupport {
    private val MIME_BY_EXTENSION = mapOf(
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "webm" to "video/webm",
        "mkv" to "video/x-matroska",
        "mov" to "video/quicktime",
        "flv" to "video/x-flv",
        "ts" to "video/mp2t",
        "m3u8" to "application/vnd.apple.mpegurl",
        "mpd" to "application/dash+xml",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "wav" to "audio/wav",
        "flac" to "audio/flac"
    )

    fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)

    /**
     * Builds a stable dedup key for media URLs whose signatures and cache-busters change
     * between requests. The original URL is still used for downloading.
     */
    fun canonicalMediaKey(url: String): String {
        val parsed = url.toHttpUrlOrNull() ?: return url
        val path = parsed.encodedPath.trimEnd('/').ifEmpty { "/" }
        val params = parsed.queryParameterNames
            .flatMap { name ->
                parsed.queryParameterValues(name).map { value -> name.lowercase() to value }
            }
            .filterNot { (name, _) -> isVolatileQueryParam(name) }
            .sortedWith(compareBy({ it.first }, { it.second }))
        return buildString {
            append("https://")
            val host = parsed.host.lowercase()
            append(if (host.contains(':')) "[$host]" else host)
            val defaultPort = if (parsed.scheme == "http") 80 else 443
            if (parsed.port != defaultPort) append(':').append(parsed.port)
            append(path)
            if (params.isNotEmpty()) {
                append('?')
                append(params.joinToString("&") { (name, value) -> "$name=$value" })
            }
        }
    }

    private fun isVolatileQueryParam(name: String): Boolean =
        name in VOLATILE_QUERY_PARAMS ||
            name.startsWith("utm_") ||
            name.startsWith("_")

    private val VOLATILE_QUERY_PARAMS = setOf(
        "expire",
        "expires",
        "sig",
        "signature",
        "token",
        "auth",
        "key",
        "sessionid",
        "range",
        "rn",
        "rb",
        "cb"
    )

    fun resolve(pageUrl: String, raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val base = pageUrl.toHttpUrlOrNull() ?: return null
        val resolved = runCatching { base.resolve(value) }.getOrNull() ?: return null
        return resolved.toString().takeIf(::isHttpUrl)
    }

    fun guessMime(url: String, explicit: String? = null): String {
        val declared = explicit?.substringBefore(';')?.trim()?.lowercase()
        if (!declared.isNullOrEmpty()) return declared
        val extension = url.substringBefore('#').substringBefore('?')
            .substringAfterLast('/', "").substringAfterLast('.', "").lowercase()
        return MIME_BY_EXTENSION[extension] ?: "video/mp4"
    }

    fun parseAttributes(tag: String): Map<String, String> {
        val attributes = linkedMapOf<String, String>()
        ATTRIBUTE.findAll(tag).forEach { match ->
            val name = match.groupValues[1].lowercase()
            val value = match.groupValues.drop(2).firstOrNull { it.isNotEmpty() } ?: ""
            attributes[name] = decodeEntities(value)
        }
        return attributes
    }

    fun decodeEntities(value: String): String = value
        .replace("&amp;", "&")
        .replace("&#38;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private val ATTRIBUTE = Regex(
        """([a-zA-Z_:][\w:.-]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))"""
    )
}
