package com.s0ph13.drm.ui

import java.net.URLEncoder

internal const val BROWSER_SEARCH_URL = "https://duckduckgo.com/?q="

private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
private val PORT_SUFFIX = Regex("^\\d+(/.*)?$")
private val HOST_WITH_PORT = Regex("^[a-zA-Z0-9.-]+:\\d+(/.*)?$")
private val IPV6_HOST = Regex("^\\[[0-9a-fA-F:]+](:\\d+)?(/.*)?$")

/**
 * Turns typed text into a URL: known hosts get https, explicit schemes are kept, and
 * anything else becomes a web search. A bare `host:port` is treated as a host, not a scheme.
 */
internal fun normalizeUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    val scheme = SCHEME.find(trimmed)?.value
    if (scheme != null && !PORT_SUFFIX.matches(trimmed.substring(scheme.length))) {
        return trimmed
    }

    if (trimmed.any { it.isWhitespace() }) return searchUrl(trimmed)

    val looksLikeHost = trimmed.contains('.') ||
        trimmed.startsWith("localhost", ignoreCase = true) ||
        HOST_WITH_PORT.matches(trimmed) ||
        IPV6_HOST.matches(trimmed)
    return if (looksLikeHost) "https://$trimmed" else searchUrl(trimmed)
}

private fun searchUrl(query: String): String =
    BROWSER_SEARCH_URL + URLEncoder.encode(query, "UTF-8")
