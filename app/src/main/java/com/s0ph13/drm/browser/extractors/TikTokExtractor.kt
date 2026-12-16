package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/** Extracts TikTok play/download addresses from the rehydration state. */
object TikTokExtractor : SiteExtractor {
    private val META_KEYS = setOf(
        "og:video",
        "og:video:url",
        "og:video:secure_url"
    )
    private val EXPLICIT_KEYS = setOf(
        "playaddr",
        "play_addr",
        "downloadaddr",
        "download_addr",
        "playurl",
        "play_url",
        "downloadurl",
        "download_url",
        "urllist",
        "url_list"
    )
    private val URL_KEYS = setOf("url", "src")

    override fun matches(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return host == "tiktok.com" || host.endsWith(".tiktok.com")
    }

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        val blocks = listOfNotNull(
            ExtractorSupport.jsonScript(html, "__UNIVERSAL_DATA_FOR_REHYDRATION__"),
            ExtractorSupport.jsonScript(html, "SIGI_STATE"),
            ExtractorSupport.jsonAfter(html, "SIGI_STATE")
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
