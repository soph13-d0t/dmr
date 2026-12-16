package com.s0ph13.drm.download

import com.s0ph13.drm.data.SiteCredential
import okhttp3.Credentials
import okhttp3.HttpUrl

private const val AUTHORIZATION = "Authorization"
private const val COOKIE = "Cookie"

/** Adds HTTP Basic auth unless the caller already supplied an Authorization header. */
fun Map<String, String>.withBasicAuth(credential: SiteCredential?): Map<String, String> {
    if (credential == null) return this
    if (keys.any { it.equals(AUTHORIZATION, ignoreCase = true) }) return this
    return this + (AUTHORIZATION to credential.basicAuthHeader())
}

fun SiteCredential.basicAuthHeader(): String = Credentials.basic(username, password)

/** Stable credential key: scheme, host, and port. Default ports are kept explicit. */
internal fun HttpUrl.originKey(): String {
    val hostPart = if (':' in host && !host.startsWith("[")) "[$host]" else host
    return "$scheme://$hostPart:$port"
}

internal fun Map<String, String>.withoutSensitiveHeaders(): Map<String, String> =
    filterKeys {
        !it.equals(AUTHORIZATION, ignoreCase = true) && !it.equals(COOKIE, ignoreCase = true)
    }

internal fun Map<String, String>.authorizationValue(): String? =
    entries.firstOrNull { it.key.equals(AUTHORIZATION, ignoreCase = true) }?.value

/**
 * Applies credentials only to their exact HTTPS origin. Cleartext requests never carry
 * Authorization or Cookie headers, even when the caller supplied them explicitly.
 */
internal fun Map<String, String>.withCredentialsFor(
    url: HttpUrl,
    authByOrigin: Map<String, String>
): Map<String, String> {
    if (!url.scheme.equals("https", ignoreCase = true)) return withoutSensitiveHeaders()
    if (keys.any { it.equals(AUTHORIZATION, ignoreCase = true) }) return this
    val auth = authByOrigin[url.originKey()] ?: return this
    return this + (AUTHORIZATION to auth)
}
