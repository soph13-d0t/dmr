package com.s0ph13.drm.download

import com.s0ph13.drm.data.SiteCredential
import okhttp3.Credentials

/** Adds HTTP Basic auth unless the caller already supplied an Authorization header. */
fun Map<String, String>.withBasicAuth(credential: SiteCredential?): Map<String, String> {
    if (credential == null) return this
    if (keys.any { it.equals("Authorization", ignoreCase = true) }) return this
    return this + ("Authorization" to credential.basicAuthHeader())
}

fun SiteCredential.basicAuthHeader(): String = Credentials.basic(username, password)
