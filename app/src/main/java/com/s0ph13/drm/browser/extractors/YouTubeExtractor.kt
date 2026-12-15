package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/**
 * Resolves YouTube's progressive `streamingData.formats` entries from
 * `ytInitialPlayerResponse`.
 *
 * Limitation: adaptive-only formats and formats protected by `signatureCipher`/`cipher`
 * are intentionally skipped. Resolving those requires running YouTube's player JavaScript
 * or a signature-decipher service, which is outside this lightweight extractor.
 */
object YouTubeExtractor : SiteExtractor {
    private val HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be"
    )

    override fun matches(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return host in HOSTS || host.endsWith(".youtube.com")
    }

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val json = extractPlayerJson(html) ?: return emptyList()
        val streamingData = runCatching { JSONObject(json).optJSONObject("streamingData") }
            .getOrNull() ?: return emptyList()
        val formats = streamingData.optJSONArray("formats") ?: return emptyList()
        val found = linkedMapOf<String, MediaItem>()
        for (index in 0 until formats.length()) {
            val format = formats.optJSONObject(index) ?: continue
            if (format.has("signatureCipher") || format.has("cipher")) continue
            val url = format.optString("url").trim()
            if (!ExtractorSupport.isHttpUrl(url)) continue
            val mime = format.optString("mimeType").substringBefore(';')
                .ifBlank { ExtractorSupport.guessMime(url) }
            found.putIfAbsent(url, MediaItem(url, mime))
        }
        return found.values.toList()
    }

    private fun extractPlayerJson(html: String): String? {
        val marker = html.indexOf("ytInitialPlayerResponse")
        if (marker < 0) return null
        val start = html.indexOf('{', marker)
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until html.length) {
            val char = html[index]
            if (inString) {
                when {
                    escaped -> escaped = false
                    char == '\\' -> escaped = true
                    char == '"' -> inString = false
                }
                continue
            }
            when (char) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return html.substring(start, index + 1)
                }
            }
        }
        return null
    }
}
