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

    fun metaMedia(pageUrl: String, html: String, keys: Set<String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        META_TAG.findAll(html).forEach { match ->
            val attributes = parseAttributes(match.value)
            val key = (attributes["property"] ?: attributes["name"] ?: attributes["itemprop"])
                ?.lowercase() ?: return@forEach
            if (key !in keys) return@forEach
            val url = resolve(pageUrl, attributes["content"]) ?: return@forEach
            found.putIfAbsent(
                url,
                MediaItem(url, guessMime(url, attributes["type"]))
            )
        }
        return found.values.toList()
    }

    /** Finds a balanced JSON object after [marker] in an inline script assignment. */
    fun jsonAfter(html: String, marker: String): JSONObject? {
        val markerIndex = html.indexOf(marker)
        if (markerIndex < 0) return null
        val start = html.indexOf('{', markerIndex)
        if (start < 0) return null
        return parseJson(balancedJson(html, start))
    }

    /** Parses a script element by id whose body is JSON or a JSON assignment. */
    fun jsonScript(html: String, id: String): JSONObject? =
        SCRIPT_TAG.findAll(html)
            .firstOrNull { parseAttributes(it.value.substringBefore('>'))["id"] == id }
            ?.groupValues?.get(1)
            ?.let(::parseScriptJson)

    /** Parses every script body that contains a standalone JSON object. */
    fun jsonScripts(html: String): List<JSONObject> =
        SCRIPT_TAG.findAll(html).mapNotNull { match ->
            parseScriptJson(match.groupValues[1])
        }.toList()

    /**
     * Walks embedded JSON and collects video URLs. [explicitKeys] are trusted video fields;
     * [urlKeys] are only accepted when the object declares a video MIME or the URL looks
     * like media, which avoids picking up thumbnails and page links.
     */
    fun collectJsonMedia(
        pageUrl: String,
        value: Any?,
        explicitKeys: Set<String>,
        urlKeys: Set<String>,
        found: MutableMap<String, MediaItem>,
        accept: (String) -> Boolean = ::isLikelyVideoUrl,
        acceptMime: (String) -> Boolean = { true }
    ) {
        when (value) {
            is JSONObject -> {
                val mime = MIME_KEYS.firstNotNullOfOrNull { key ->
                    value.optString(key).takeIf(::isVideoMime)
                }
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val child = value.opt(key)
                    val normalized = key.lowercase()
                    when {
                        normalized in explicitKeys -> addExplicit(
                            pageUrl,
                            child,
                            mime,
                            explicitKeys,
                            urlKeys,
                            found,
                            accept,
                            acceptMime
                        )
                        normalized in urlKeys && child is String -> {
                            if (accept(child) || (mime != null && acceptMime(mime))) {
                                addMediaUrl(pageUrl, child, mime, found)
                            }
                        }
                        else -> collectJsonMedia(
                            pageUrl,
                            child,
                            explicitKeys,
                            urlKeys,
                            found,
                            accept,
                            acceptMime
                        )
                    }
                }
            }
            is JSONArray -> {
                for (index in 0 until value.length()) {
                    collectJsonMedia(
                        pageUrl,
                        value.opt(index),
                        explicitKeys,
                        urlKeys,
                        found,
                        accept,
                        acceptMime
                    )
                }
            }
        }
    }

    private fun isVideoMime(mime: String): Boolean {
        val lower = mime.lowercase()
        return lower.startsWith("video/") ||
            lower.contains("mpegurl") ||
            lower.contains("dash+xml")
    }

    fun isLikelyVideoUrl(url: String): Boolean {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return VIDEO_EXTENSIONS.any { path.endsWith(".$it") }
    }

    private fun addExplicit(
        pageUrl: String,
        value: Any?,
        mime: String?,
        explicitKeys: Set<String>,
        urlKeys: Set<String>,
        found: MutableMap<String, MediaItem>,
        accept: (String) -> Boolean,
        acceptMime: (String) -> Boolean
    ) {
        when (value) {
            is String -> addMediaUrl(pageUrl, value, mime, found)
            is JSONArray -> {
                for (index in 0 until value.length()) {
                    val child = value.opt(index)
                    if (child is String) {
                        addMediaUrl(pageUrl, child, mime, found)
                    } else {
                        collectJsonMedia(pageUrl, child, explicitKeys, urlKeys, found, accept, acceptMime)
                    }
                }
            }
            is JSONObject -> collectJsonMedia(
                pageUrl,
                value,
                explicitKeys,
                urlKeys,
                found,
                accept,
                acceptMime
            )
        }
    }

    private fun addMediaUrl(
        pageUrl: String,
        raw: String,
        mime: String?,
        found: MutableMap<String, MediaItem>
    ) {
        val url = resolve(pageUrl, raw) ?: return
        if (!isHttpUrl(url)) return
        found.putIfAbsent(url, MediaItem(url, guessMime(url, mime)))
    }

    private val MIME_KEYS = listOf("mime", "mimeType", "mime_type", "content_type", "type")
    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "webm", "mkv", "mov", "flv", "ts", "m3u8", "mpd"
    )

    private fun parseScriptJson(raw: String): JSONObject? {
        val content = raw.trim()
        if (content.isEmpty()) return null
        val start = content.indexOf('{')
        if (start < 0) return null
        val json = if (start == 0) content else balancedJson(content, start) ?: return null
        return parseJson(json)
    }

    private fun parseJson(raw: String?): JSONObject? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { JSONObject(decodeEntities(text)) }.getOrNull()
    }

    private fun balancedJson(text: String, start: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until text.length) {
            val char = text[index]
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
                    if (depth == 0) return text.substring(start, index + 1)
                }
            }
        }
        return null
    }

    private val META_TAG = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val SCRIPT_TAG = Regex("""<script\b[^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)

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
