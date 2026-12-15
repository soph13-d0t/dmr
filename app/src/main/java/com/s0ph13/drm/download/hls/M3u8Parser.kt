package com.s0ph13.drm.download.hls

import java.net.URI

data class HlsKey(
    val method: String,
    val uri: String?,
    val iv: ByteArray?
)

data class HlsSegment(
    val url: String,
    val sequence: Long,
    val key: HlsKey?,
    val initUrl: String?,
    val byteRange: LongRange?
)

data class HlsVariant(
    val url: String,
    val bandwidth: Long
)

data class HlsPlaylist(
    val variants: List<HlsVariant> = emptyList(),
    val segments: List<HlsSegment> = emptyList()
) {
    val isMaster: Boolean get() = variants.isNotEmpty()
}

object M3u8Parser {
    fun parse(text: String, baseUrl: String): HlsPlaylist {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            return HlsPlaylist(variants = parseVariants(lines, baseUrl))
        }
        return HlsPlaylist(segments = parseSegments(lines, baseUrl))
    }

    private fun parseVariants(lines: List<String>, baseUrl: String): List<HlsVariant> {
        val variants = mutableListOf<HlsVariant>()
        lines.forEachIndexed { index, line ->
            if (!line.startsWith("#EXT-X-STREAM-INF")) return@forEachIndexed
            val attrs = parseAttributes(line.substringAfter(':', ""))
            val uri = lines.drop(index + 1).firstOrNull { !it.startsWith("#") } ?: return@forEachIndexed
            variants += HlsVariant(
                url = resolve(baseUrl, uri),
                bandwidth = attrs["BANDWIDTH"]?.toLongOrNull()
                    ?: attrs["AVERAGE-BANDWIDTH"]?.toLongOrNull()
                    ?: 0L
            )
        }
        return variants
    }

    private fun parseSegments(lines: List<String>, baseUrl: String): List<HlsSegment> {
        val segments = mutableListOf<HlsSegment>()
        var key: HlsKey? = null
        var initUrl: String? = null
        var sequence = 0L
        var pendingDuration: Double? = null
        var pendingRange: String? = null
        var previousRangeEnd = -1L

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    sequence = line.substringAfter(':').trim().toLongOrNull() ?: sequence
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    key = parseKey(line.substringAfter(':', ""), baseUrl)
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val attrs = parseAttributes(line.substringAfter(':', ""))
                    initUrl = attrs["URI"]?.let { resolve(baseUrl, it) }
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    pendingRange = line.substringAfter(':').trim()
                }
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line.substringAfter(':').substringBefore(',').toDoubleOrNull()
                }
                line.startsWith("#") -> Unit
                pendingDuration != null -> {
                    val range = pendingRange?.let { parseByteRange(it, previousRangeEnd) }
                    segments += HlsSegment(
                        url = resolve(baseUrl, line),
                        sequence = sequence++,
                        key = key,
                        initUrl = initUrl,
                        byteRange = range
                    )
                    range?.let { previousRangeEnd = it.last }
                    pendingDuration = null
                    pendingRange = null
                }
            }
        }
        return segments
    }

    private fun parseKey(value: String, baseUrl: String): HlsKey? {
        val attrs = parseAttributes(value)
        val method = attrs["METHOD"]?.uppercase() ?: return null
        if (method == "NONE") return null
        return HlsKey(
            method = method,
            uri = attrs["URI"]?.let { resolve(baseUrl, it) },
            iv = parseIv(attrs["IV"])
        )
    }

    private fun parseAttributes(value: String): Map<String, String> =
        ATTRIBUTE.findAll(value).associate { match ->
            match.groupValues[1].uppercase() to match.groupValues[2].removeSurrounding("\"")
        }

    private fun parseByteRange(value: String, previousEnd: Long): LongRange? {
        val parts = value.split("@", limit = 2)
        val length = parts[0].toLongOrNull() ?: return null
        val start = parts.getOrNull(1)?.toLongOrNull() ?: (previousEnd + 1)
        return start..(start + length - 1)
    }

    private fun parseIv(value: String?): ByteArray? {
        if (value.isNullOrBlank()) return null
        val hex = value.removePrefix("0x").removePrefix("0X")
        val bytes = hex.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        if (bytes.size >= 16) return bytes.copyOfRange(bytes.size - 16, bytes.size)
        return ByteArray(16).also { bytes.copyInto(it, 16 - bytes.size) }
    }

    private fun resolve(baseUrl: String, reference: String): String =
        runCatching { URI(baseUrl).resolve(reference).toString() }.getOrDefault(reference)

    private val ATTRIBUTE = Regex("([A-Za-z0-9-]+)=(\"[^\"]*\"|[^,]*)")
}
