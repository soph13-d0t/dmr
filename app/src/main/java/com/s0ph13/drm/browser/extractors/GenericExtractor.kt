package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem

/** Extracts ordinary `<video>`, `<source>`, Open Graph, and Twitter player media URLs. */
object GenericExtractor : SiteExtractor {
    private val VIDEO_META_KEYS = setOf(
        "og:video",
        "og:video:url",
        "og:video:secure_url",
        "twitter:player:stream"
    )
    private val MEDIA_TAG = Regex("""<(meta|video|source)\b[^>]*>""", RegexOption.IGNORE_CASE)

    override fun matches(url: String): Boolean = ExtractorSupport.isHttpUrl(url)

    override fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> {
        val found = linkedMapOf<String, MediaItem>()
        MEDIA_TAG.findAll(html).forEach { match ->
            val tagName = match.groupValues[1].lowercase()
            val attributes = ExtractorSupport.parseAttributes(match.value)
            when (tagName) {
                "meta" -> {
                    val key = (attributes["property"] ?: attributes["name"] ?: attributes["itemprop"])
                        ?.lowercase()
                    if (key !in VIDEO_META_KEYS) return@forEach
                    val url = ExtractorSupport.resolve(pageUrl, attributes["content"]) ?: return@forEach
                    found.putIfAbsent(
                        url,
                        MediaItem(url, ExtractorSupport.guessMime(url, attributes["type"]))
                    )
                }
                "video" -> {
                    val url = ExtractorSupport.resolve(pageUrl, attributes["src"]) ?: return@forEach
                    found.putIfAbsent(
                        url,
                        MediaItem(url, ExtractorSupport.guessMime(url, attributes["type"]))
                    )
                }
                "source" -> {
                    val url = ExtractorSupport.resolve(pageUrl, attributes["src"]) ?: return@forEach
                    found.putIfAbsent(
                        url,
                        MediaItem(url, ExtractorSupport.guessMime(url, attributes["type"]))
                    )
                }
            }
        }
        return found.values.toList()
    }
}
