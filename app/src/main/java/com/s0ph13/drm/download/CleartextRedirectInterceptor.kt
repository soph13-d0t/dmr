package com.s0ph13.drm.download

import okhttp3.Interceptor
import okhttp3.Response
import java.net.ProtocolException

/**
 * Blocks a redirect from an HTTPS origin to a cleartext HTTP URL.
 *
 * The origin scheme is stored on the request as a tag so it survives OkHttp's redirects.
 * A download that starts over HTTP may redirect freely because the user already confirmed
 * the insecure origin; a download that starts over HTTPS must never silently downgrade.
 */
internal class CleartextRedirectInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val origin = request.tag(Origin::class.java)
        if (isCleartextRedirect(origin?.scheme, request.url.scheme)) {
            throw ProtocolException(
                "Blocked a redirect from HTTPS to plain HTTP. " +
                    "Open the HTTP URL directly if you trust it."
            )
        }
        return chain.proceed(request)
    }

    data class Origin(val scheme: String)
}

internal fun isCleartextRedirect(originScheme: String?, targetScheme: String): Boolean =
    originScheme == "https" && targetScheme == "http"
