package com.s0ph13.drm.data

import org.json.JSONObject

private val MANAGED_HEADERS = setOf(
    "host", "content-length", "connection", "transfer-encoding",
    "range", "if-range", "accept-encoding"
)

private const val ENCRYPTED_HEADERS_PREFIX = "enc:"

fun encodeHeaders(headers: Map<String, String>, cipher: SecretCipher? = null): String? {
    val clean = headers.filterKeys {
        it.isNotBlank() && it.lowercase() !in MANAGED_HEADERS
    }.filterValues {
        it.isNotBlank() && '\n' !in it && '\r' !in it
    }
    if (clean.isEmpty()) return null
    val json = JSONObject(clean).toString()
    return cipher?.let { ENCRYPTED_HEADERS_PREFIX + it.encrypt(json) } ?: json
}

fun decodeHeaders(json: String?, cipher: SecretCipher? = null): Map<String, String> {
    if (json.isNullOrBlank()) return emptyMap()
    val raw = if (json.startsWith(ENCRYPTED_HEADERS_PREFIX)) {
        cipher?.decrypt(json.removePrefix(ENCRYPTED_HEADERS_PREFIX)) ?: return emptyMap()
    } else {
        json
    }
    return runCatching {
        val objectValue = JSONObject(raw)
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

fun DownloadItem.headers(cipher: SecretCipher? = null): Map<String, String> =
    decodeHeaders(headersJson, cipher)

internal fun isEncryptedHeaders(json: String?): Boolean =
    json?.startsWith(ENCRYPTED_HEADERS_PREFIX) == true
