package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Extracts Instagram video URLs from Open Graph tags and shared-data JSON. */
object InstagramExtractor : SiteExtractor {
    private val META_KEYS = setOf(
        "og:video",
        "og:video:url",
        "og:video:secure_url"
    )
    private val EXPLICIT_KEYS = setOf("video_url", "videourl")
    private val URL_KEYS = setOf("url", "src")

    override fun matches(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return host == "instagram.com" || host.endsWith(".instagram.com")
    }

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        ExtractorSupport.metaMedia(pageUrl, html, META_KEYS).forEach { item ->
            found.putIfAbsent(item.url, item)
        }
        val blocks = listOfNotNull(
            ExtractorSupport.jsonAfter(html, "window._sharedData"),
            ExtractorSupport.jsonAfter(html, "__additionalDataLoaded"),
            ExtractorSupport.jsonScript(html, "__NEXT_DATA__")
        )
        blocks.forEach { block ->
            collect(pageUrl, block, found)
            collectVideoVersions(pageUrl, block, found)
        }
        if (blocks.isEmpty()) {
            ExtractorSupport.jsonScripts(html).forEach { block -> collect(pageUrl, block, found) }
        }
        return found.values.toList()
    }

    private fun collectVideoVersions(
        pageUrl: String,
        value: Any?,
        found: MutableMap<String, MediaItem>
    ) {
        when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val child = value.opt(key)
                    if (key.equals("video_versions", ignoreCase = true) && child is JSONArray) {
                        ExtractorSupport.collectJsonMedia(
                            pageUrl,
                            child,
                            explicitKeys = setOf("url"),
                            urlKeys = emptySet(),
                            found = found
                        )
                    } else {
                        collectVideoVersions(pageUrl, child, found)
                    }
                }
            }
            is JSONArray -> {
                for (index in 0 until value.length()) {
                    collectVideoVersions(pageUrl, value.opt(index), found)
                }
            }
        }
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
