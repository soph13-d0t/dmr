package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Extracts Vimeo progressive files from the inline player config. */
object VimeoExtractor : SiteExtractor {
    private val HOSTS = setOf(
        "vimeo.com",
        "www.vimeo.com",
        "player.vimeo.com",
        "m.vimeo.com"
    )
    private val META_KEYS = setOf(
        "og:video",
        "og:video:url",
        "og:video:secure_url"
    )

    override fun matches(url: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return false
        return host in HOSTS || host.endsWith(".vimeo.com")
    }

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        val configs = listOfNotNull(
            ExtractorSupport.jsonAfter(html, "window.playerConfig"),
            ExtractorSupport.jsonAfter(html, "config_url"),
            ExtractorSupport.jsonScript(html, "__NEXT_DATA__")
        )
        configs.forEach { config ->
            val progressive = findProgressive(config) ?: return@forEach
            ExtractorSupport.collectJsonMedia(
                pageUrl,
                progressive,
                explicitKeys = setOf("url"),
                urlKeys = emptySet(),
                found = found
            )
        }
        if (found.isEmpty()) {
            ExtractorSupport.jsonScripts(html)
                .mapNotNull(::findProgressive)
                .forEach { progressive ->
                    ExtractorSupport.collectJsonMedia(
                        pageUrl,
                        progressive,
                        explicitKeys = setOf("url"),
                        urlKeys = emptySet(),
                        found = found
                    )
                }
        }
        ExtractorSupport.metaMedia(pageUrl, html, META_KEYS).forEach { item ->
            found.putIfAbsent(item.url, item)
        }
        return found.values.toList()
    }

    private fun findProgressive(value: Any?): JSONArray? = when (value) {
        is JSONObject -> {
            val direct = value.optJSONArray("progressive")
            if (direct != null) {
                direct
            } else {
                value.keys().asSequence()
                    .mapNotNull { key -> findProgressive(value.opt(key)) }
                    .firstOrNull()
            }
        }
        is JSONArray -> (0 until value.length())
            .mapNotNull { index -> findProgressive(value.opt(index)) }
            .firstOrNull()
        else -> null
    }
}
