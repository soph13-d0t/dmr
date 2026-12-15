package com.s0ph13.drm.download

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Reuses the in-app browser's cookies so downloads from a signed-in page are authorized.
 * CookieManager is best-effort: if it is unavailable, requests simply go out without cookies.
 */
internal class WebViewCookieJar : CookieJar {
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val header = runCatching { CookieManager.getInstance().getCookie(url.toString()) }
            .getOrNull()
            ?: return emptyList()
        return header.split(';').mapNotNull { Cookie.parse(url, it.trim()) }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        runCatching {
            val manager = CookieManager.getInstance()
            cookies.forEach { manager.setCookie(url.toString(), it.toString()) }
        }
    }
}
