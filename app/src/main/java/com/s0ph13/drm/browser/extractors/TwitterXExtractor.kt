package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/** Extracts Twitter/X video streams from player metadata and embedded JSON. */
object TwitterXExtractor : SiteExtractor {
    private val HOSTS = setOf("twitter.com", "x.com")
    private val META_KEYS = setOf(
        "twitter:player:stream",
        "og:video",
        "og:video:url",
        "og:video:secure_url"
    )
    private val EXPLICIT_KEYS = setOf(
        "video_url",
        "videourl",
        "playback_url",
        "playbackurl",
        "content_url"
    )
    private val URL_KEYS = setOf("url", "src")

    override fun matches(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return HOSTS.any { host == it || host.endsWith(".$it") }
    }

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        ExtractorSupport.metaMedia(pageUrl, html, META_KEYS).forEach { item ->
            found.putIfAbsent(item.url, item)
        }
        val blocks = listOfNotNull(
            ExtractorSupport.jsonAfter(html, "__INITIAL_STATE__"),
            ExtractorSupport.jsonScript(html, "__NEXT_DATA__")
        )
        blocks.forEach { block -> collect(pageUrl, block, found) }
        if (blocks.isEmpty()) {
            ExtractorSupport.jsonScripts(html).forEach { block -> collect(pageUrl, block, found) }
        }
        return found.values.toList()
    }

    private fun isMp4(url: String): Boolean =
        url.substringBefore('#').substringBefore('?').lowercase().endsWith(".mp4")

    private fun isMp4Mime(mime: String): Boolean =
        mime.startsWith("video/mp4", ignoreCase = true)

    private fun collect(pageUrl: String, block: JSONObject, found: MutableMap<String, MediaItem>) {
        ExtractorSupport.collectJsonMedia(
            pageUrl = pageUrl,
            value = block,
            explicitKeys = EXPLICIT_KEYS,
            urlKeys = URL_KEYS,
            found = found,
            accept = ::isMp4,
            acceptMime = ::isMp4Mime
        )
    }
}
