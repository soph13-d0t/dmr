package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem

/** Ordered site extractors. Site-specific extractors run before the generic fallback. */
object SiteExtractorRegistry {
    private val extractors: List<SiteExtractor> = listOf(
        YouTubeExtractor,
        VimeoExtractor,
        TwitterXExtractor,
        DailymotionExtractor,
        TikTokExtractor,
        InstagramExtractor,
        GenericExtractor
    )

    fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem> =
        extractors.asSequence()
            .filter { it.matches(pageUrl) }
            .flatMap { extractor ->
                runCatching { extractor.extract(pageUrl, html, headers) }.getOrDefault(emptyList()).asSequence()
            }
            .filter { ExtractorSupport.isHttpUrl(it.url) }
            .distinctBy { ExtractorSupport.canonicalMediaKey(it.url) }
            .take(MAX_RESULTS)
            .toList()

    private const val MAX_RESULTS = 100
}
