package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountSessionTest {
    @Test
    fun officialLoginEntryPointsStayOnTheirRealLoginPages() {
        assertEquals("https://aq.huya.com/p/udb_login.html", AccountPlatform.HUYA.loginUrl)
        assertEquals("https://www.douyu.com/member/login", AccountPlatform.DOUYU.loginUrl)
        assertEquals("https://passport.bilibili.com/login", AccountPlatform.BILIBILI.loginUrl)
        assertTrue(AccountPlatform.HUYA.cookieUrls.any { it.contains("aq.huya.com") })
    }

    // ---------------- Cookie parsing and session detection ----------------

    @Test
    fun parseKeepsEqualsSignsAndTrimsWhitespace() {
        val parsed = AccountCookies.parse(" SESSDATA=abc%2Cdef== ; DedeUserID=42; empty=; broken ")
        assertEquals("abc%2Cdef==", parsed["SESSDATA"])
        assertEquals("42", parsed["DedeUserID"])
        assertEquals("", parsed["empty"])
        assertFalse(parsed.containsKey("broken"))
        assertTrue(AccountCookies.parse(null).isEmpty())
        assertTrue(AccountCookies.parse("   ").isEmpty())
    }

    @Test
    fun mergeLetsLaterNonEmptyValuesWin() {
        val merged = AccountCookies.merge(
            listOf(
                "acf_uid=123; acf_auth=old; acf_stk=; theme=dark",
                null,
                "acf_auth=new==; acf_username=%E5%A4%A7%E8%82%A5%E9%B1%BC",
                "acf_uid=; theme="
            )
        )
        assertEquals(
            "acf_uid=123; acf_auth=new==; theme=dark; acf_username=%E5%A4%A7%E8%82%A5%E9%B1%BC",
            merged
        )
    }

    @Test
    fun bilibiliRequiresSessionAndUid() {
        val p = AccountPlatform.BILIBILI
        assertTrue(AccountCookies.isLoggedIn(p, "SESSDATA=s%2C1; DedeUserID=7788; bili_jct=x"))
        assertFalse(AccountCookies.isLoggedIn(p, "SESSDATA=; DedeUserID=7788"))
        assertFalse(AccountCookies.isLoggedIn(p, "SESSDATA=abc"))
        assertFalse(AccountCookies.isLoggedIn(p, null))
    }

    @Test
    fun douyuRequiresUidAndAuthToken() {
        val p = AccountPlatform.DOUYU
        assertTrue(AccountCookies.isLoggedIn(p, "acf_uid=100; acf_auth=token"))
        assertTrue(AccountCookies.isLoggedIn(p, "acf_uid=100; acf_stk=token"))
        assertFalse(AccountCookies.isLoggedIn(p, "acf_uid=100; acf_stk=; acf_auth="))
        assertFalse(AccountCookies.isLoggedIn(p, "acf_auth=token"))
    }

    @Test
    fun huyaAcceptsEitherUidAndTokenNameAndSkipsBlankFirstChoice() {
        val p = AccountPlatform.HUYA
        assertTrue(AccountCookies.isLoggedIn(p, "yyuid=1; udb_biztoken=t"))
        assertTrue(AccountCookies.isLoggedIn(p, "udb_uid=2; udb_pwToken=t"))
        assertTrue(AccountCookies.isLoggedIn(p, "yyuid=; udb_uid=2; udb_biztoken=; udb_pwToken=t"))
        assertFalse(AccountCookies.isLoggedIn(p, "yyuid=1; udb_pwToken="))
        assertFalse(AccountCookies.isLoggedIn(p, "udb_biztoken=t"))
    }

    @Test
    fun displayNameUsesPlatformIdentityWithoutDecodingFailure() {
        assertEquals("UID 7788", AccountCookies.displayName(AccountPlatform.BILIBILI, "DedeUserID=7788"))
        assertEquals(
            "大肥鱼",
            AccountCookies.displayName(AccountPlatform.DOUYU, "acf_username=%E5%A4%A7%E8%82%A5%E9%B1%BC")
        )
        assertEquals(
            "虎牙观众",
            AccountCookies.displayName(AccountPlatform.HUYA, "udb_username=%E8%99%8E%E7%89%99%E8%A7%82%E4%BC%97")
        )
        assertEquals("已登录账号", AccountCookies.displayName(AccountPlatform.HUYA, "yyuid=1"))
        // A malformed percent escape falls back to the raw value instead of throwing.
        assertEquals("%E0%A4%A", AccountCookies.displayName(AccountPlatform.DOUYU, "acf_username=%E0%A4%A"))
    }

    @Test
    fun platformMappingCoversOnlyTheThreeAccountPlatforms() {
        assertEquals(Platform.HUYA, AccountPlatform.HUYA.toPlatform())
        assertEquals(Platform.DOUYU, AccountPlatform.DOUYU.toPlatform())
        assertEquals(Platform.BILIBILI, AccountPlatform.BILIBILI.toPlatform())
        assertEquals(listOf("huya", "douyu", "bilibili"), AccountPlatform.entries.map { it.key })
    }

    // ---------------- Bilibili quality policy ----------------

    @Test
    fun bilibiliAnonymousKeepsLockedHighTiersVisible() {
        val list = AccountQualityPolicy.bilibili(listOf(30000, 20000, 10000, 400, 250, 150, 80), 250, loggedIn = false)
        assertEquals(listOf("30000", "20000", "10000", "400", "250", "150", "80"), list.map { it.id })
        assertEquals(listOf("杜比", "4K", "原画", "蓝光", "超清", "高清", "流畅"), list.map { it.label })
        assertEquals(listOf(false, false, false, false, true, true, true), list.map { it.enabled })
        assertEquals("登录后解锁", list[0].note)
        assertEquals("当前可用", list[4].note)
        assertEquals("可用", list[5].note)
    }

    @Test
    fun bilibiliLoggedInUnlocksEverythingUpToLineMaximum() {
        val list = AccountQualityPolicy.bilibili(listOf(30000, 20000, 10000, 400, 250, 150, 80), 10000, loggedIn = true)
        assertEquals(listOf(false, false, true, true, true, true, true), list.map { it.enabled })
        assertEquals("当前线路不可用", list[0].note)
        assertEquals("当前可用", list[2].note)
    }

    @Test
    fun bilibiliDeduplicatesAndFallsBackToCurrentTier() {
        val deduped = AccountQualityPolicy.bilibili(listOf(150, 10000, 150, 80, -1, 0), 10000, loggedIn = true)
        assertEquals(listOf("10000", "150", "80"), deduped.map { it.id })
        val fallback = AccountQualityPolicy.bilibili(emptyList(), 400, loggedIn = false)
        assertEquals(1, fallback.size)
        assertEquals("400", fallback[0].id)
        assertEquals("蓝光", fallback[0].label)
        assertTrue(fallback[0].enabled)
        assertTrue(AccountQualityPolicy.bilibili(emptyList(), 0, loggedIn = true).isEmpty())
    }

    // ---------------- Douyu quality policy ----------------

    private fun douyuRaw() = listOf(
        StreamQuality("16", "蓝光16M", "16000 kbps", true),
        StreamQuality("8", "蓝光8M", "8000 kbps", true),
        StreamQuality("4", "蓝光4M", "4000 kbps", true),
        StreamQuality("0", "原画", null, true)
    )

    @Test
    fun douyuAnonymousOnlyOffersRatesAtOrBelowGrantedRate() {
        val list = AccountQualityPolicy.douyu(douyuRaw(), actualRate = 4, loggedIn = false)
        assertEquals(listOf("16", "8", "4", "0"), list.map { it.id })
        assertEquals(listOf(false, false, true, false), list.map { it.enabled })
        assertEquals("登录后解锁", list[0].note)
        assertEquals("4000 kbps", list[2].note)
        assertEquals("登录后解锁", list[3].note)
    }

    @Test
    fun douyuAnonymousBaselineZeroTreatsTiersAsAvailable() {
        val list = AccountQualityPolicy.douyu(douyuRaw(), actualRate = 0, loggedIn = false)
        assertTrue(list.all { it.enabled })
        assertEquals("16000 kbps", list[0].note)
    }

    @Test
    fun douyuLoggedInUnlocksEveryReturnedTier() {
        val list = AccountQualityPolicy.douyu(douyuRaw(), actualRate = 4, loggedIn = true)
        assertTrue(list.all { it.enabled })
        assertEquals("蓝光16M", list[0].label)
        assertEquals("16000 kbps", list[0].note)
    }

    // ---------------- Huya quality policy ----------------

    private val huyaTiers = listOf(
        4000 to "超清",
        0 to "蓝光10M",
        8000 to "蓝光8M",
        2000 to "高清",
        4000 to "重复档位"
    )

    @Test
    fun huyaAnonymousOffersOnlyTiersUpToWebDefault() {
        val list = AccountQualityPolicy.huya(huyaTiers, anonymousMax = 4000, loggedIn = false)
        assertEquals(listOf("0", "8000", "4000", "2000"), list.map { it.id })
        assertEquals(listOf("蓝光10M", "蓝光8M", "超清", "高清"), list.map { it.label })
        assertEquals(listOf(false, false, true, true), list.map { it.enabled })
        assertEquals("最高码率", list[0].note)
        assertEquals("8000 kbps", list[1].note)
    }

    @Test
    fun huyaLoggedInUnlocksZeroBitrateTopTierAndAllOthers() {
        val list = AccountQualityPolicy.huya(huyaTiers, anonymousMax = 4000, loggedIn = true)
        assertTrue(list.all { it.enabled })
        assertEquals("0", list.first().id)
    }

    @Test
    fun huyaHandlesEmptyOrUnusualBaselineWithoutLeavingNothingSelectable() {
        val empty = AccountQualityPolicy.huya(emptyList(), anonymousMax = 0, loggedIn = false)
        assertEquals(listOf("default"), empty.map { it.id })
        assertTrue(empty[0].enabled)
        val unusual = AccountQualityPolicy.huya(listOf(0 to "蓝光10M", 8000 to "蓝光8M"), anonymousMax = 0, loggedIn = false)
        assertEquals(listOf(true, false), unusual.map { it.enabled })
        val onlyZero = AccountQualityPolicy.huya(listOf(0 to "蓝光10M"), anonymousMax = 4000, loggedIn = false)
        assertTrue(onlyZero[0].enabled)
    }
}
