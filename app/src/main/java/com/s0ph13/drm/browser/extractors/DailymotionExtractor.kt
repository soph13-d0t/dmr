package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/** Extracts Dailymotion MP4 and HLS streams from the player config. */
object DailymotionExtractor : SiteExtractor {
    private val HOSTS = setOf("dailymotion.com", "dai.ly")
    private val META_KEYS = setOf(
        "og:video",
        "og:video:url",
        "og:video:secure_url"
    )
    private val EXPLICIT_KEYS = setOf(
        "stream_h264_url",
        "stream_hls_url",
        "mp4_url",
        "hls_url",
        "mp4",
        "m3u8"
    )
    private val URL_KEYS = setOf("url", "src", "stream")

    override fun matches(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return HOSTS.any { host == it || host.endsWith(".$it") }
    }

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        val blocks = listOfNotNull(
            ExtractorSupport.jsonAfter(html, "window.__PLAYER_CONFIG__"),
            ExtractorSupport.jsonScript(html, "__NEXT_DATA__")
        )
        blocks.forEach { block -> collect(pageUrl, block, found) }
        if (found.isEmpty()) {
            ExtractorSupport.jsonScripts(html).forEach { block -> collect(pageUrl, block, found) }
        }
        ExtractorSupport.metaMedia(pageUrl, html, META_KEYS).forEach { item ->
            found.putIfAbsent(item.url, item)
        }
        return found.values.toList()
    }

    private fun collect(pageUrl: String, block: JSONObject, found: MutableMap<String, MediaItem>) {
        ExtractorSupport.collectJsonMedia(
            pageUrl = pageUrl,
            value = block,
            explicitKeys = EXPLICIT_KEYS,
            urlKeys = URL_KEYS,
            found = found
        )
    }
}
