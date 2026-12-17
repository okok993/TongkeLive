package com.okbk.duallive

import android.webkit.CookieManager

/** Thin bridge between the official login WebView's cookie jar and the encrypted account store. */
object AccountWeb {
    fun collectCookies(platform: AccountPlatform): String {
        val manager = CookieManager.getInstance()
        return AccountCookies.merge(platform.cookieUrls.map { url -> manager.getCookie(url) })
    }

    /**
     * WebView only exists for these official logins, so wiping its jar is safe and avoids leaving
     * a second, plaintext copy of the session behind after it has been encrypted into AccountStore.
     */
    fun clearAllCookies(onCleared: (() -> Unit)? = null) {
        val manager = CookieManager.getInstance()
        manager.removeAllCookies {
            manager.flush()
            onCleared?.invoke()
        }
    }
}
