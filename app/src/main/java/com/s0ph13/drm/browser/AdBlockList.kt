package com.s0ph13.drm.browser

import android.content.Context
import java.io.File

/**
 * Host-based ad blocker. A downloaded hosts/domain list in app storage takes precedence;
 * the built-in list is used until a list has been saved.
 */
class AdBlockList(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)

    @Volatile
    private var hosts: Set<String> = emptySet()

    init {
        reload()
    }

    fun reload() {
        hosts = runCatching {
            if (file.isFile) parseHosts(file.readText()) else emptySet()
        }.getOrDefault(emptySet())
    }

    fun isBlocked(host: String?): Boolean = matches(host, if (hosts.isEmpty()) BUILT_IN else hosts)

    /** Saves a hosts-file or plain-domain list and returns the number of parsed hosts. */
    fun save(text: String): Int {
        val parsed = parseHosts(text)
        if (parsed.isEmpty()) return 0
        file.writeText(text)
        hosts = parsed
        return parsed.size
    }

    companion object {
        private const val FILE_NAME = "adblock_hosts.txt"

        val BUILT_IN: Set<String> = setOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.com",
            "amazon-adsystem.com",
            "scorecardresearch.com",
            "quantserve.com",
            "outbrain.com",
            "taboola.com",
            "criteo.com",
            "criteo.net",
            "adnxs.com",
            "rubiconproject.com",
            "pubmatic.com",
            "openx.net",
            "casalemedia.com",
            "moatads.com",
            "adsrvr.org",
            "bidswitch.net",
            "33across.com",
            "sharethrough.com",
            "teads.tv",
            "spotxchange.com",
            "yieldmo.com",
            "gumgum.com",
            "zedo.com",
            "revcontent.com",
            "mgid.com",
            "google-analytics.com",
            "googletagmanager.com",
            "hotjar.com",
            "mixpanel.com",
            "segment.io",
            "amplitude.com",
            "appsflyer.com",
            "adjust.com"
        )

        fun matches(host: String?, hosts: Set<String>): Boolean {
            val normalized = normalizeHost(host) ?: return false
            return hosts.any { normalized == it || normalized.endsWith(".$it") }
        }

        /**
         * Accepts hosts-file lines (`0.0.0.0 example.com`, `127.0.0.1 example.com`),
         * plain domains, and simple adblock-style `||example.com^` entries.
         */
        fun parseHosts(text: String): Set<String> = buildSet {
            text.lineSequence().forEach { rawLine ->
                var line = rawLine.substringBefore('#').trim()
                if (line.isEmpty()) return@forEach
                if (line.startsWith("||")) line = line.removePrefix("||").removeSuffix("^")
                val parts = line.split(Regex("\\s+"))
                val candidate = when {
                    parts.size >= 2 && parts[0] in HOSTS_FILE_ADDRESSES -> parts[1]
                    parts.size == 1 -> parts[0]
                    else -> return@forEach
                }
                normalizeHost(candidate)?.let { host ->
                    if (host !in LOCAL_HOSTS) add(host)
                }
            }
        }

        private val HOSTS_FILE_ADDRESSES = setOf("0.0.0.0", "127.0.0.1", "::", "::1")
        private val LOCAL_HOSTS = setOf(
            "localhost", "localhost.localdomain", "broadcasthost", "local", "ip6-localhost"
        )

        private fun normalizeHost(host: String?): String? {
            val normalized = host?.trim()?.trimEnd('.')?.lowercase() ?: return null
            if (normalized.isEmpty() || normalized.any { it.isWhitespace() || it == '/' }) return null
            if (normalized.startsWith("*.")) return normalized.removePrefix("*.")
            return normalized
        }
    }
}
