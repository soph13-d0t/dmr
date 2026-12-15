package com.s0ph13.drm.data

import org.json.JSONObject

private val MANAGED_HEADERS = setOf(
    "host", "content-length", "connection", "transfer-encoding",
    "range", "if-range", "accept-encoding"
)

fun encodeHeaders(headers: Map<String, String>): String? {
    val clean = headers.filterKeys {
        it.isNotBlank() && it.lowercase() !in MANAGED_HEADERS
    }.filterValues {
        it.isNotBlank() && '\n' !in it && '\r' !in it
    }
    if (clean.isEmpty()) return null
    return JSONObject(clean).toString()
}

fun decodeHeaders(json: String?): Map<String, String> {
    if (json.isNullOrBlank()) return emptyMap()
    return runCatching {
        val objectValue = JSONObject(json)
        buildMap {
            objectValue.keys().forEach { key ->
                val value = objectValue.optString(key)
                if (key.isNotBlank() && key.lowercase() !in MANAGED_HEADERS && value.isNotBlank()) {
                    put(key, value)
                }
            }
        }
    }.getOrDefault(emptyMap())
}

fun DownloadItem.headers(): Map<String, String> = decodeHeaders(headersJson)
