package com.okbk.duallive

import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest

enum class Platform { BILIBILI, DOUYU, HUYA, DOUYIN, DIRECT }

object PlatformResolvers {

    private fun md5Hex(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun extractFirst(pattern: String, text: String): String? =
        Regex(pattern).find(text)?.groupValues?.get(1)

    // ---------------- Douyu ----------------
    private fun douyuShortId(input: String): String =
        input.trim().removePrefix("douyu:").trim().let { s ->
            if (s.startsWith("http", true)) {
                extractFirst("""douyu\.com/(?:room/)?(\d+)""", s)
                    ?: extractFirst("""[?&]rid=(\d+)""", s)
                    ?: throw StreamResolveException("没有从链接里找到斗鱼房间号")
            } else s.filter { it.isDigit() }.ifEmpty { throw StreamResolveException("请输入斗鱼房间号或直播间链接") }
        }
    private fun douyuPage(pageUrl: String, cookieHeaders: Map<String, String>): String =
        try {
            HttpSupport.getString(pageUrl, mapOf("Accept" to "text/html,application/xhtml+xml", "Accept-Language" to "zh-CN,zh;q=0.9") + cookieHeaders)
        } catch (e: StreamResolveException) {
            throw StreamResolveException("打开斗鱼直播间页面失败：" + (e.message ?: "网络错误"))
        }

    internal fun douyuPageMetadata(html: String): RoomMetadata {
        // Current Douyu pages embed the room under a quoted Next.js Flight chunk. Decode each
        // chunk as JSON so Unicode, quotes and backslashes in a nickname round-trip correctly.
        val room = Regex("""self\.__next_f\.push\(\[1,("(?:\\.|[^"\\]++)*+")""").findAll(html)
            .mapNotNull { match ->
                val quoted = match.groupValues[1]
                if (!quoted.contains("""\"owner_name\"""")) return@mapNotNull null
                val chunk = runCatching { JSONArray("[$quoted]").optString(0) }.getOrNull() ?: return@mapNotNull null
                pageObject(chunk, Regex(""""room"\s*:\s*(?=\{\s*"room_id")"""))
            }.firstOrNull()
            ?: pageObject(html, Regex("""\${'$'}ROOM\s*=\s*"""))
        return RoomMetadata(
            room?.text("owner_name") ?: room?.text("nickname") ?: room?.text("ownerName")
                ?: room?.text("nick_name") ?: room?.text("nickName"),
            room?.text("room_name") ?: room?.text("roomName")
        )
    }

    internal fun resolveDouyuMetadata(input: String, cookie: String?): RoomMetadata {
        val id = douyuShortId(input)
        val pageUrl = "https://www.douyu.com/" + id
        val cookieHeaders = cookie?.let { mapOf("Cookie" to it) }.orEmpty()
        val metadata = douyuPageMetadata(douyuPage(pageUrl, cookieHeaders))
        if (metadata.streamerName != null) return metadata
        // The mobile room-detail response can retain owner metadata when playback is unavailable.
        val detail = runCatching {
            JSONObject(HttpSupport.getString("https://m.douyu.com/api/room/room/" + id)).optJSONObject("data")
        }.getOrNull()
        return RoomMetadata(detail?.text("nickname") ?: detail?.text("owner_name"),
            metadata.streamTitle ?: detail?.text("room_name"))
    }

    fun resolveDouyu(
        input: String,
        preferredQuality: String = "AUTO",
        qualityId: String? = null,
        cookie: String? = null
    ): ResolvedStream {
        val loggedIn = cookie != null && AccountCookies.isLoggedIn(AccountPlatform.DOUYU, cookie)
        val cookieHeaders = if (loggedIn) mapOf("Cookie" to cookie!!) else emptyMap()
        val shortId = douyuShortId(input)
        val pageUrl = "https://www.douyu.com/" + shortId
        val html = douyuPage(pageUrl, cookieHeaders)
        val metadata = douyuPageMetadata(html)
        val roomId = extractFirst("""room_id\D{0,12}(\d{4,})""", html)?.toLongOrNull()
            ?: shortId.toLongOrNull()
            ?: throw StreamResolveException("没有解析到斗鱼直播间编号")
        val pageTitle = Regex("""<title>([\s\S]*?)</title>""").find(html)?.groupValues?.get(1)?.substringBefore("_")?.trim()?.takeIf { it.isNotEmpty() }

        val did = "10000000000000000000000000001501"
        val headers = mapOf("Referer" to pageUrl, "Origin" to "https://www.douyu.com", "Accept" to "application/json, text/plain, */*") + cookieHeaders
        val encBody = try {
            HttpSupport.getString("https://www.douyu.com/wgapi/livenc/liveweb/websec/getEncryption?did=" + did, headers)
        } catch (e: Exception) {
            throw StreamResolveException("斗鱼加密参数请求失败：" + (e.message ?: "网络错误"))
        }
        val encRoot = JSONObject(encBody)
        if (encRoot.optInt("error", -1) != 0) throw StreamResolveException("斗鱼加密参数返回错误：" + encRoot.optString("msg"))
        val data = encRoot.optJSONObject("data") ?: throw StreamResolveException("斗鱼加密参数为空")
        val key = data.optString("key")
        val randStr = data.optString("rand_str")
        val encTime = data.optInt("enc_time", 1).coerceIn(1, 100)
        val encData = data.optString("enc_data")
        if (key.isEmpty() || randStr.isEmpty() || encData.isEmpty()) throw StreamResolveException("斗鱼加密参数不完整")
        val ts = System.currentTimeMillis() / 1000L
        var sign = randStr
        repeat(encTime) { sign = md5Hex(sign + key) }
        val extra = if (data.optInt("is_special", 0) == 1) "" else roomId.toString() + ts.toString()
        sign = md5Hex(sign + key + extra)

        fun requestPlay(rate: Int): JSONObject {
            val form = FormBody.Builder()
                .add("enc_data", encData)
                .add("tt", ts.toString())
                .add("did", did)
                .add("auth", sign)
                .add("cdn", "")
                .add("ver", "Douyu_new")
                .add("rate", rate.toString())
                .add("hevc", "0")
                .add("fa", "0")
                .add("ive", "0")
                .build()
            val requestBuilder = Request.Builder().url("https://www.douyu.com/lapi/live/getH5PlayV1/" + roomId)
                .header("User-Agent", DESKTOP_UA).header("Referer", pageUrl).header("Origin", "https://www.douyu.com")
                .header("Accept", "application/json, text/plain, */*")
            if (loggedIn) requestBuilder.header("Cookie", cookie!!)
            val request = requestBuilder.post(form).build()
            val playBody = try {
                HttpSupport.client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) throw StreamResolveException("斗鱼接口返回 HTTP " + resp.code)
                    resp.body?.string() ?: ""
                }
            } catch (e: StreamResolveException) {
                throw e
            } catch (e: IOException) {
                throw StreamResolveException("斗鱼播放地址请求失败：" + (e.message ?: "网络错误"))
            }
            val root = JSONObject(playBody)
            val err = root.optInt("error", -1)
            if (err != 0) {
                val msg = root.optString("msg")
                throw StreamResolveException(if (msg.contains("未开播") || msg.contains("下播")) "这个斗鱼直播间当前未开播" + (pageTitle?.let { "：$it" } ?: "") else "斗鱼返回错误（" + err + "）：" + msg)
            }
            return root
        }

        val firstRoot = requestPlay(qualityId?.toIntOrNull() ?: -1)
        var pd = firstRoot.optJSONObject("data") ?: throw StreamResolveException("斗鱼播放数据为空")
        val mult = pd.optJSONArray("multirates")
        val rawQualities = ArrayList<StreamQuality>()
        if (mult != null) {
            for (i in 0 until mult.length()) {
                val r = mult.optJSONObject(i) ?: continue
                val rate = r.optInt("rate", -1)
                val name = r.optString("name").trim()
                if (rate < 0 || name.isEmpty()) continue
                val bit = r.optInt("bit", 0)
                rawQualities.add(StreamQuality(rate.toString(), name, if (bit > 0) bit.toString() + " kbps" else null, true))
            }
        }
        var actualRate = pd.optInt("rate", qualityId?.toIntOrNull() ?: 0)
        val qualities = if (rawQualities.isEmpty()) listOf(StreamQuality("0", "默认", null, true))
        else AccountQualityPolicy.douyu(rawQualities, actualRate, loggedIn)
        if (qualityId == null && preferredQuality.uppercase() != "AUTO") {
            val desired = QualitySelector.pick(qualities, null, preferredQuality)
            val desiredRate = desired?.id?.toIntOrNull()
            if (desired != null && desiredRate != null && desiredRate != actualRate) {
                val secondRoot = requestPlay(desiredRate)
                val pd2 = secondRoot.optJSONObject("data")
                if (pd2 != null) {
                    pd = pd2
                    actualRate = pd.optInt("rate", desiredRate)
                }
            }
        }
        var url = pd.optString("rtmp_url").trimEnd('/') + "/" + pd.optString("rtmp_live")
        if (pd.optString("rtmp_url").isBlank() || pd.optString("rtmp_live").isBlank()) {
            url = pd.optString("mixed_url").trimEnd('/') + "/" + pd.optString("mixed_live")
        }
        if (url.startsWith("/") || url == "/") throw StreamResolveException("斗鱼没有返回可播放的直播流，可能尚未开播")
        if (!url.startsWith("http")) url = "https://" + url
        val selectedLabel = qualities.firstOrNull { it.id == actualRate.toString() }?.label ?: qualities.first().label
        return ResolvedStream(url, metadata.streamTitle ?: pageTitle, "斗鱼 · FLV", Platform.DOUYU, roomId, qualities = qualities, selectedQualityId = actualRate.toString(), selectedQualityLabel = selectedLabel, streamerName = metadata.streamerName, streamTitle = metadata.streamTitle)
    }

    // ---------------- Huya ----------------
    private data class HuyaLine(
        val cdn: String, val name: String, val base: String, val antiCode: String,
        val presenter: Long, val priority: Int, val channelId: Long, val subChannelId: Long
    )

    private fun findHuyaJson(page: String, marker: Regex, maxLen: Int): String? {
        val m = marker.find(page) ?: return null
        var i = m.range.last + 1
        while (i < page.length && page[i].isWhitespace()) i++
        if (i >= page.length || (page[i] != '{' && page[i] != '[')) return null
        val startIdx = i
        var depth = 0
        var inQuote = false
        var escaped = false
        while (i < page.length && i - startIdx <= maxLen) {
            val c = page[i]
            if (inQuote) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') inQuote = false
            } else {
                when (c) {
                    '"' -> inQuote = true
                    '{', '[' -> depth++
                    '}', ']' -> {
                        depth--
                        if (depth == 0) return page.substring(startIdx, i + 1)
                    }
                }
            }
            i++
        }
        return null
    }

    private fun pageObject(page: String, marker: Regex): JSONObject? =
        runCatching { findHuyaJson(page, marker, 65536)?.let { JSONObject(it) } }.getOrNull()

    /** Rotate only the low 32 bits of the presenter uid left by 8 bits (Huya web auth). */
    private fun rotateHuyaUid(uid: Long): Long {
        val low = uid and 0xFFFFFFFFL
        val rotated = ((low shl 8) or (low ushr 24)) and 0xFFFFFFFFL
        return ((uid ushr 32) shl 32) or rotated
    }

    private fun buildHuyaAuth(streamName: String, token: String, presenterUid: Long, now: Long): String? {
        val map = linkedMapOf<String, String>()
        for (part in token.replace("&amp;", "&").split("&")) {
            val idx = part.indexOf('=')
            if (idx <= 0) continue
            map[part.substring(0, idx)] = part.substring(idx + 1)
        }
        val ctype = map["ctype"] ?: "huya_live"
        val t = map["t"] ?: "100"
        val fs = map["fs"] ?: "bgct"
        val rawFm = map["fm"] ?: return null
        val fm = try { java.net.URLDecoder.decode(rawFm, "UTF-8") } catch (_: Exception) { return null }
        val prefix = try {
            String(java.util.Base64.getDecoder().decode(fm), Charsets.UTF_8).substringBefore("_")
        } catch (_: Exception) { return null }
        if (prefix.isEmpty()) return null
        var user = presenterUid
        if (user <= 0L) user = if (Math.random() < 0.5) 12340000L + (Math.random() * 10000).toLong() else 1400000000000L + (Math.random() * 10000000).toLong()
        val seqid = user + now
        var wsTime = map["wsTime"] ?: return null
        val wsTimeLong = try { wsTime.toLong(16) } catch (_: Exception) { return null }
        if (wsTimeLong < now / 1000L + 1200L) wsTime = (now / 1000L + 86400L).toString(16)
        val converted = rotateHuyaUid(user)
        val uidForSecret = if (t == "103") user.toString() else converted.toString()
        val secret = md5Hex(prefix + "_" + uidForSecret + "_" + streamName + "_" + md5Hex(seqid.toString() + "|" + ctype + "|" + t) + "_" + wsTime)
        val pairs = ArrayList<Pair<String, String>>()
        pairs.add("wsSecret" to secret)
        pairs.add("wsTime" to wsTime)
        pairs.add("seqid" to seqid.toString())
        pairs.add("ctype" to ctype)
        pairs.add("ver" to "1")
        pairs.add("fs" to fs)
        pairs.add("fm" to fm)
        pairs.add("t" to t)
        if (t == "103") {
            pairs.add("uid" to user.toString())
            pairs.add("uuid" to ((Math.random() * 4294967295.0).toLong()).toString())
        } else {
            pairs.add("u" to converted.toString())
        }
        return pairs.joinToString("&") { (k, v) -> java.net.URLEncoder.encode(k, "UTF-8") + "=" + java.net.URLEncoder.encode(v, "UTF-8").replace("+", "%20") }
    }

    private fun huyaRoomId(input: String): String =
        input.trim().removePrefix("huya:").trim().let { s ->
            if (s.startsWith("http", true)) {
                extractFirst("""huya\.com/(?:[\w-]+/)?(\d+)""", s)
                    ?: extractFirst("""[?&]roomid=(\d+)""", s)
                    ?: throw StreamResolveException("没有从链接里找到虎牙房间号")
            } else s.filter { it.isDigit() }.ifEmpty { throw StreamResolveException("请输入虎牙房间号或直播间链接") }
        }
    private fun huyaPage(roomId: String, cookie: String?): String =
        try {
            val pageUrl = "https://www.huya.com/" + roomId
            HttpSupport.getString(pageUrl, mapOf(
                "Referer" to "https://www.huya.com/",
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language" to "zh-CN,zh;q=0.9"
            ) + cookie?.let { mapOf("Cookie" to it) }.orEmpty())
        } catch (e: Exception) {
            throw StreamResolveException("打开虎牙直播间页面失败：" + (e.message ?: "网络错误"))
        }

    private fun huyaStreamObject(html: String): JSONObject? =
        runCatching { findHuyaJson(html, Regex("""\bstream\s*:\s*"""), 1048576)?.let { JSONObject(it) } }.getOrNull()

    private fun huyaMetadata(html: String, room: JSONObject?, liveInfo: JSONObject?): RoomMetadata {
        val profile = pageObject(html, Regex("""\bTT_PROFILE_INFO\s*=\s*"""))
        return RoomMetadata(
            profile?.text("nick") ?: profile?.text("nickname") ?: room?.text("nick")
                ?: liveInfo?.text("nick") ?: liveInfo?.text("sNick"),
            liveInfo?.text("roomName") ?: liveInfo?.text("introduction") ?: room?.text("introduction")
        )
    }

    internal fun huyaPageMetadata(html: String): RoomMetadata {
        val room = pageObject(html, Regex("""\bTT_ROOM_DATA\s*=\s*"""))
        val liveInfo = huyaStreamObject(html)?.optJSONArray("data")?.optJSONObject(0)?.optJSONObject("gameLiveInfo")
        return huyaMetadata(html, room, liveInfo)
    }

    internal fun resolveHuyaMetadata(input: String, cookie: String?): RoomMetadata = huyaPageMetadata(huyaPage(huyaRoomId(input), cookie))

    fun resolveHuya(
        input: String,
        preferredQuality: String = "AUTO",
        qualityId: String? = null,
        cookie: String? = null
    ): ResolvedStream {
        val loggedIn = cookie != null && AccountCookies.isLoggedIn(AccountPlatform.HUYA, cookie)
        val roomId = huyaRoomId(input)
        val html = huyaPage(roomId, cookie?.takeIf { loggedIn })
        if (html.contains("找不到这个主播")) throw StreamResolveException("没有找到这个虎牙直播间")
        val roomJson = pageObject(html, Regex("""\bTT_ROOM_DATA\s*=\s*"""))
        val state = roomJson?.optString("state").orEmpty()
        val streamJson = huyaStreamObject(html)
        val data0 = streamJson?.optJSONArray("data")?.optJSONObject(0)
        val liveInfo = data0?.optJSONObject("gameLiveInfo")
        val metadata = huyaMetadata(html, roomJson, liveInfo)
        val title = metadata.streamTitle
        if (state == "OFF" || state == "REPLAY" || roomJson?.optBoolean("isReplay", false) == true || data0 == null) {
            val suffix = if (title != null) "：" + title else ""
            throw StreamResolveException("这个虎牙直播间当前未开播或正在播放回放" + suffix)
        }
        val tiers = ArrayList<Pair<Int, String>>()
        val multi = streamJson?.optJSONArray("vMultiStreamInfo")
        if (multi != null) {
            for (i in 0 until multi.length()) {
                val q = multi.optJSONObject(i) ?: continue
                val bit = q.optInt("iBitRate", 0)
                val name = q.optString("sDisplayName").trim()
                // The player requests codec=264 (AVC); HEVC/HDR entries cannot be played by this FLV path.
                if (q.optInt("iCodecType", 0) != 0) continue
                if (bit < 0 || name.isEmpty()) continue
                tiers.add(bit to name)
            }
        }
        val anonymousMax = streamJson?.optInt("iWebDefaultBitRate", 0) ?: 0
        val qualities = AccountQualityPolicy.huya(tiers, anonymousMax, loggedIn)
        val chosen = QualitySelector.pick(qualities, qualityId, preferredQuality) ?: qualities.first()
        val lineArr = data0?.optJSONArray("gameStreamInfoList") ?: throw StreamResolveException("虎牙页面没有返回直播线路")
        val lines = ArrayList<HuyaLine>()
        for (i in 0 until lineArr.length()) {
            val l = lineArr.optJSONObject(i) ?: continue
            val cdn = l.optString("sCdnType").uppercase()
            if (cdn == "HY" || cdn == "HUYA" || cdn == "HYZJ") continue
            val name = l.optString("sStreamName")
            var base = l.optString("sFlvUrl").trimEnd('/')
            val suffix = l.optString("sFlvUrlSuffix", "flv")
            val anti = l.optString("sFlvAntiCode")
            val presenter = l.optLong("lPresenterUid", 0L).let { if (it != 0L) it else l.optString("lPresenterUid").toLongOrNull() ?: 0L }
            if (name.isBlank() || base.isBlank() || anti.isBlank() || suffix != "flv") continue
            if (base.startsWith("http://", true)) {
                val host = try { java.net.URI(base).host?.lowercase().orEmpty() } catch (_: Exception) { "" }
                if (host == "huya.com" || host.endsWith(".huya.com")) base = "https://" + base.substring(7)
            }
            if (!base.startsWith("http://", true) && !base.startsWith("https://", true)) continue
            val channelId = l.optLong("lChannelId", 0L).let { if (it != 0L) it else l.optString("lChannelId").toLongOrNull() ?: 0L }
            val subChannelId = l.optLong("lSubChannelId", 0L).let { if (it != 0L) it else l.optString("lSubChannelId").toLongOrNull() ?: 0L }
            lines.add(HuyaLine(cdn, name, base, anti, presenter, l.optInt("iWebPriorityRate", 0), channelId, subChannelId))
        }
        lines.sortWith(compareBy<HuyaLine> { if (it.priority < 0) 1 else 0 }.thenByDescending { it.priority })
        for (line in lines) {
            val wupToken = HuyaWup.fetchToken(line.name)
            // Sign as late as possible: Huya rejects URLs whose seqid/wsTime are visibly stale.
            val authNow = System.currentTimeMillis()
            val auth = (if (wupToken != null) buildHuyaAuth(line.name, wupToken, line.presenter, authNow) else null)
                ?: buildHuyaAuth(line.name, line.antiCode, line.presenter, authNow)
                ?: continue
            // Huya encodes its top "蓝光NM" tier as iBitRate=0; that tier is selected by omitting ratio.
            val chosenBitRate = chosen.id.toIntOrNull() ?: 0
            val ratioParam = if (chosenBitRate > 0) "&ratio=" + chosenBitRate else ""
            val url = line.base + "/" + line.name + ".flv?" + auth + "&codec=264" + ratioParam
            val topSid = roomJson?.optLong("topSid", 0L)?.takeIf { it > 0L } ?: line.channelId
            val subSid = roomJson?.optLong("subSid", 0L)?.takeIf { it > 0L } ?: line.subChannelId
            return ResolvedStream(url, title, "虎牙 · FLV", Platform.HUYA, roomId.toLongOrNull(), huyaPresenterUid = line.presenter, huyaTopSid = topSid, huyaSubSid = subSid, qualities = qualities, selectedQualityId = chosen.id, selectedQualityLabel = chosen.label, streamerName = metadata.streamerName)
        }
        throw StreamResolveException("虎牙没有返回可用的 FLV 直播线路，请稍后重试")
    }

    // ---------------- Douyin ----------------
    @Volatile private var ttwidCookie: String? = null

    private fun fetchTtwid(): String {
        try {
            HttpSupport.get("https://live.douyin.com/", mapOf("Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8", "Accept-Language" to "zh-CN,zh;q=0.9")).use { resp ->
                for (header in resp.headers("Set-Cookie")) {
                    if (header.startsWith("ttwid=")) {
                        val cookie = header.substringBefore(";")
                        ttwidCookie = cookie
                        return cookie
                    }
                }
            }
        } catch (e: Exception) {
            throw StreamResolveException("获取抖音访客凭证失败：" + (e.message ?: "网络错误"))
        }
        throw StreamResolveException("抖音没有下发访客凭证（ttwid），请检查网络后重试")
    }

    private fun extractDouyinRid(input: String): String {
        val direct = extractFirst("""live\.douyin\.com/(\d{5,})""", input)
            ?: extractFirst("""[?&]web_rid=(\d{5,})""", input)
        if (direct != null) return direct
        if (input.startsWith("http", true)) {
            // Short links (v.douyin.com/xxxx) or share pages: follow redirects and inspect the final URL.
            var finalUrl = input
            try {
                HttpSupport.get(input, mapOf("Accept" to "text/html,application/xhtml+xml")).use { resp ->
                    finalUrl = resp.request.url.toString()
                }
            } catch (e: Exception) {
                throw StreamResolveException("抖音短链接解析失败，请改用 live.douyin.com/房间号 形式的链接")
            }
            val rid = extractFirst("""live\.douyin\.com/(\d{5,})""", finalUrl)
                ?: extractFirst("""[?&]web_rid=(\d{5,})""", finalUrl)
                ?: extractFirst("""/(?:share/)?live/(\d{6,})""", finalUrl)
            if (rid != null) return rid
            throw StreamResolveException("没有从抖音链接里找到直播间号，请使用直播间完整链接")
        }
        throw StreamResolveException("请输入抖音直播间链接（live.douyin.com/房间号）或 douyin:房间号")
    }

    private fun douyinQuery(webRid: String): String {
        val params = listOf(
            "aid" to "6383",
            "app_name" to "douyin_web",
            "live_id" to "1",
            "device_platform" to "web",
            "language" to "zh-CN",
            "browser_language" to "zh-CN",
            "browser_platform" to "Win32",
            "browser_name" to "Chrome",
            "browser_version" to "131.0.0.0",
            "web_rid" to webRid,
            "msToken" to ""
        )
        return params.joinToString("&") { (k, v) -> URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8") }
    }

    private fun douyinWebRid(input: String): String {
        val trimmed = input.trim().removePrefix("douyin:").trim()
        return if (trimmed.startsWith("http", true)) extractDouyinRid(trimmed) else trimmed.filter { it.isDigit() }.ifEmpty { throw StreamResolveException("请输入抖音直播间链接或 douyin:房间号") }
    }

    private fun douyinRoomData(webRid: String): JSONObject {
        val referer = "https://live.douyin.com/" + webRid
        var body = ""
        for (attempt in 0 until 2) {
            val cookie = if (attempt == 0) (ttwidCookie ?: fetchTtwid()) else { ttwidCookie = null; fetchTtwid() }
            val query = douyinQuery(webRid)
            val aBogus = BogusSigner.sign(query, DESKTOP_UA)
            val url = "https://live.douyin.com/webcast/room/web/enter/?" + query + "&a_bogus=" + aBogus
            try {
                HttpSupport.get(url, mapOf("Cookie" to cookie, "Referer" to referer, "Accept" to "application/json, text/plain, */*")).use { resp ->
                    if (!resp.isSuccessful) throw StreamResolveException("抖音接口返回 HTTP " + resp.code)
                    body = resp.body?.string() ?: ""
                }
            } catch (e: StreamResolveException) {
                throw e
            } catch (e: IOException) {
                throw StreamResolveException("抖音接口请求失败：" + (e.message ?: "网络错误"))
            }
            if (body.isNotBlank()) break
        }
        if (body.isBlank()) throw StreamResolveException("抖音接口返回空内容（可能触发风控），请稍后重试")
        val root = try { JSONObject(body) } catch (e: Exception) { throw StreamResolveException("抖音返回数据无法解析") }
        return root.optJSONObject("data") ?: throw StreamResolveException("抖音房间数据为空（status_code=" + root.optInt("status_code") + "）")
    }

    internal fun douyinMetadata(data: JSONObject): RoomMetadata {
        val room = data.optJSONArray("data")?.optJSONObject(0)
        val owner = room?.optJSONObject("owner")
        return RoomMetadata(owner?.text("nickname") ?: data.optJSONObject("user")?.text("nickname"),
            room?.text("title"))
    }

    internal fun resolveDouyinMetadata(input: String): RoomMetadata = douyinMetadata(douyinRoomData(douyinWebRid(input)))

    fun resolveDouyin(input: String, preferredQuality: String = "AUTO", qualityId: String? = null): ResolvedStream {
        val webRid = douyinWebRid(input)
        val data = douyinRoomData(webRid)
        val rooms = data.optJSONArray("data")
        if (rooms == null || rooms.length() == 0) throw StreamResolveException("没有找到这个抖音直播间，可能尚未开播或链接有误")
        val room = rooms.optJSONObject(0) ?: throw StreamResolveException("抖音房间数据为空")
        val metadata = douyinMetadata(data)
        val title = listOfNotNull(metadata.streamerName, metadata.streamTitle).joinToString("：").ifEmpty { null }
        if (room.optInt("status", 0) != 2) {
            val suffix = if (title != null) "：" + title else ""
            throw StreamResolveException("这个抖音直播间当前未开播或已结束" + suffix)
        }
        val streamUrl = room.optJSONObject("stream_url") ?: throw StreamResolveException("抖音没有返回直播流，可能该直播类型暂不支持网页端播放")
        val pullData = streamUrl.optJSONObject("live_core_sdk_data")?.optJSONObject("pull_data")
        val sdkStreamData = pullData?.optString("stream_data").orEmpty()
        val sdkJson = try { if (sdkStreamData.isNotBlank()) JSONObject(sdkStreamData) else null } catch (_: Exception) { null }
        val sdkMap = sdkJson?.optJSONObject("data")
        val qualities = ArrayList<StreamQuality>()
        val optionArr = pullData?.optJSONObject("options")?.optJSONArray("qualities")
        if (optionArr != null) {
            val temp = ArrayList<Pair<Int, StreamQuality>>()
            for (i in 0 until optionArr.length()) {
                val q = optionArr.optJSONObject(i) ?: continue
                val key = q.optString("sdk_key")
                val name = q.optString("name").trim()
                if (key.isBlank() || name.isEmpty()) continue
                val main = sdkMap?.optJSONObject(key)?.optJSONObject("main")
                val hasStream = main != null && (main.optString("hls").isNotBlank() || main.optString("flv").isNotBlank())
                val res = q.optString("resolution").trim()
                val fps = q.optInt("fps", 0)
                val note = listOf(res, if (fps > 0) fps.toString() + "fps" else "").filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() }
                temp.add((q.optInt("level", 0)) to StreamQuality(key, name, note, hasStream))
            }
            temp.sortByDescending { it.first }
            temp.forEach { qualities.add(it.second) }
        }
        val hlsMap = streamUrl.optJSONObject("hls_pull_url_map")
        if (qualities.isEmpty() && hlsMap != null) {
            val names = mapOf("FULL_HD1" to "原画", "HD1" to "高清", "SD1" to "标清", "SD2" to "流畅")
            for (i in 0 until hlsMap.length()) {
                val key = hlsMap.names()?.optString(i) ?: continue
                val u = hlsMap.optString(key)
                if (u.isNotBlank()) qualities.add(StreamQuality(key, names[key] ?: key, null, true))
            }
        }
        if (qualities.isEmpty()) qualities.add(StreamQuality("origin", "默认", null, true))
        val chosen = QualitySelector.pick(qualities, qualityId, preferredQuality) ?: qualities.first()
        var hls: String? = null
        val chosenMain = sdkMap?.optJSONObject(chosen.id)?.optJSONObject("main")
        val chosenBase = chosenMain?.optString("hls").orEmpty()
        if (chosenBase.isNotBlank()) {
            val codec = try { JSONObject(chosenMain?.optString("sdk_params") ?: "{}").optString("VCodec") } catch (_: Exception) { "" }
            hls = if (codec.isNotBlank() && !chosenBase.contains("codec=")) chosenBase + "&codec=" + codec else chosenBase
        }
        if (hls.isNullOrBlank() && hlsMap != null) {
            val fallbackKey = when (chosen.id) { "origin", "uhd" -> "FULL_HD1"; "hd" -> "HD1"; "sd" -> "SD1"; "ld" -> "SD2"; else -> chosen.id }
            hls = hlsMap.optString(chosen.id).takeIf { it.isNotBlank() }
                ?: hlsMap.optString(fallbackKey).takeIf { it.isNotBlank() }
                ?: hlsMap.optString("FULL_HD1").takeIf { it.isNotBlank() }
                ?: hlsMap.keys().asSequence().map { hlsMap.optString(it) }.firstOrNull { it.isNotBlank() }
        }
        if (hls.isNullOrBlank()) {
            val flvMap = streamUrl.optJSONObject("flv_pull_url")
            val flv = flvMap?.optString(chosen.id)?.takeIf { it.isNotBlank() }
                ?: flvMap?.optString("FULL_HD1")?.takeIf { it.isNotBlank() }
                ?: flvMap?.keys()?.asSequence()?.map { flvMap.optString(it) }?.firstOrNull { it.isNotBlank() }
            if (flv != null) return ResolvedStream(flv, title, "抖音 · FLV", Platform.DOUYIN, null, douyinWebRid = webRid, qualities = qualities, selectedQualityId = chosen.id, selectedQualityLabel = chosen.label, streamerName = metadata.streamerName, streamTitle = metadata.streamTitle)
            throw StreamResolveException("抖音没有返回可播放的 HLS / FLV 地址")
        }
        return ResolvedStream(hls!!, title, "抖音 · HLS", Platform.DOUYIN, null, douyinWebRid = webRid, qualities = qualities, selectedQualityId = chosen.id, selectedQualityLabel = chosen.label, streamerName = metadata.streamerName, streamTitle = metadata.streamTitle)
    }
}
