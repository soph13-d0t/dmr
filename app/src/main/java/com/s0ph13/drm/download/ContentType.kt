package com.s0ph13.drm.download

import java.util.Locale

/**
 * Derives a file extension from an HTTP `Content-Type` header.
 *
 * The media-type-to-extension table is provided by [lookup]; this normalises the header and
 * rejects types that carry no useful extension.
 */
internal object ContentType {

    fun extension(header: String?, lookup: (String) -> String?): String? {
        val mediaType = header?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() && it != "application/octet-stream" }
            ?: return null
        return lookup(mediaType)?.trim()?.takeIf { it.isNotEmpty() }
    }
}
