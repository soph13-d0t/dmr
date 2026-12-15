package com.s0ph13.drm.browser.extractors

import com.s0ph13.drm.ui.MediaItem

/** Extracts downloadable media from the HTML of a page. Implementations must be side-effect free. */
interface SiteExtractor {
    fun matches(url: String): Boolean

    fun extract(pageUrl: String, html: String, headers: Map<String, String>): List<MediaItem>
}
