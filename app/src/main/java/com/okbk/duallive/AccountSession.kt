package com.okbk.duallive

import java.net.URLDecoder

/**
 * Platforms whose official web login can unlock higher stream qualities.
 * Only these three are part of the account feature; Douyin stays anonymous.
 */
enum class AccountPlatform(
    val key: String,
    val displayName: String,
    val badge: String,
    val loginUrl: String,
    val cookieUrls: List<String>
) {
    HUYA(
        "huya", "虎牙直播", "虎",
        "https://aq.huya.com/p/udb_login.html",
        listOf("https://www.huya.com/", "https://m.huya.com/", "https://aq.huya.com/")
    ),
    DOUYU(
        "douyu", "斗鱼直播", "鱼",
        "https://www.douyu.com/member/login",
        listOf("https://www.douyu.com/", "https://passport.douyu.com/")
    ),
    BILIBILI(
        "bilibili", "哔哩哔哩", "B",
        "https://passport.bilibili.com/login",
        listOf("https://www.bilibili.com/", "https://passport.bilibili.com/", "https://live.bilibili.com/")
    );

    fun toPlatform(): Platform = when (this) {
        HUYA -> Platform.HUYA
        DOUYU -> Platform.DOUYU
        BILIBILI -> Platform.BILIBILI
    }
}

data class StoredAccount(
    val platform: AccountPlatform,
    val cookies: String,
    val displayName: String,
    val savedAt: Long
)

/** UI-safe account state. Cookie values never enter AppUiState. */
data class AccountUiState(
    val platform: AccountPlatform,
    val loggedIn: Boolean = false,
    val displayName: String? = null,
    val savedAt: Long = 0L
)

data class AccountLoginUi(
    val platform: AccountPlatform,
    val loggedIn: Boolean = false,
    val statusText: String = "请在下方官方页面完成登录，登录成功后会自动保存到本机。",
    val saving: Boolean = false,
    val failed: Boolean = false
)

/**
 * Pure cookie helpers shared by the WebView collector, the encrypted store and JVM tests.
 * Only cookie names relevant to the three platforms are interpreted here.
 */
object AccountCookies {
    fun parse(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (part in raw.split(';')) {
            val item = part.trim()
            if (item.isEmpty()) continue
            val eq = item.indexOf('=')
            if (eq <= 0) continue
            val name = item.substring(0, eq).trim()
            val value = item.substring(eq + 1).trim()
            if (name.isNotEmpty()) result[name] = value
        }
        return result
    }

    /** Merges cookies collected from several official hosts; later non-empty values win. */
    fun merge(rawCookies: Iterable<String?>): String {
        val merged = LinkedHashMap<String, String>()
        for (raw in rawCookies) {
            for ((name, value) in parse(raw)) {
                if (value.isNotEmpty()) merged[name] = value
            }
        }
        return merged.entries.joinToString("; ") { it.key + "=" + it.value }
    }

    fun isLoggedIn(platform: AccountPlatform, raw: String?): Boolean {
        val c = parse(raw)
        return when (platform) {
            AccountPlatform.BILIBILI -> !c["SESSDATA"].isNullOrBlank() && !c["DedeUserID"].isNullOrBlank()
            AccountPlatform.DOUYU -> !c["acf_uid"].isNullOrBlank() && (!c["acf_auth"].isNullOrBlank() || !c["acf_stk"].isNullOrBlank())
            AccountPlatform.HUYA -> {
                val uid = c["yyuid"]?.takeIf { it.isNotBlank() } ?: c["udb_uid"]
                val token = c["udb_biztoken"]?.takeIf { it.isNotBlank() } ?: c["udb_pwToken"]
                !uid.isNullOrBlank() && !token.isNullOrBlank()
            }
        }
    }

    fun displayName(platform: AccountPlatform, raw: String?): String {
        val c = parse(raw)
        val candidate = when (platform) {
            AccountPlatform.BILIBILI -> c["DedeUserID"]?.takeIf { it.isNotBlank() }?.let { "UID " + it }
            AccountPlatform.DOUYU -> decode(c["acf_username"])
            AccountPlatform.HUYA -> decode(c["udb_username"])
        }
        return candidate?.trim()?.takeIf { it.isNotEmpty() } ?: "已登录账号"
    }

    private fun decode(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
