package com.okbk.duallive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class StreamResolveException(message: String) : Exception(message)

data class ResolvedStream(
    val url: String,
    val title: String?,
    val sourceLabel: String,
    val platform: Platform = Platform.DIRECT,
    val danmakuRoomId: Long? = null,
    val huyaPresenterUid: Long? = null,
    val huyaTopSid: Long? = null,
    val huyaSubSid: Long? = null,
    val douyinWebRid: String? = null,
    val qualities: List<StreamQuality> = emptyList(),
    val selectedQualityId: String? = null,
    val selectedQualityLabel: String? = null,
    val streamerName: String? = null,
    val streamTitle: String? = title
)

/**
 * Turns what the user pasted into a playable stream URL.
 * MVP: direct http(s) streams + Bilibili live rooms (public web API, anonymous quality).
 */
object StreamResolver {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val roomRegex = Regex("""live\.bilibili\.com/(?:blanc/|h5/)?(\d+)""")
    private val digitsRegex = Regex("""^\d{1,12}$""")

    suspend fun resolve(
        rawInput: String,
        preferredQuality: String = "AUTO",
        qualityId: String? = null,
        accountCookies: Map<Platform, String> = emptyMap()
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val input = rawInput.trim()
        if (input.isEmpty()) throw StreamResolveException("直播源地址为空")
        val lower = input.lowercase()
        val douyuCookie = accountCookies[Platform.DOUYU]?.takeIf { AccountCookies.isLoggedIn(AccountPlatform.DOUYU, it) }
        val huyaCookie = accountCookies[Platform.HUYA]?.takeIf { AccountCookies.isLoggedIn(AccountPlatform.HUYA, it) }
        val biliCookie = accountCookies[Platform.BILIBILI]?.takeIf { AccountCookies.isLoggedIn(AccountPlatform.BILIBILI, it) }
        when {
            lower.startsWith("douyu:") -> PlatformResolvers.resolveDouyu(input, preferredQuality, qualityId, douyuCookie)
            lower.startsWith("huya:") -> PlatformResolvers.resolveHuya(input, preferredQuality, qualityId, huyaCookie)
            lower.startsWith("douyin:") -> PlatformResolvers.resolveDouyin(input, preferredQuality, qualityId)
            lower.startsWith("bilibili:") -> resolveBilibili(input.substringAfter(":"), preferredQuality, qualityId, biliCookie)
            input.startsWith("http://", true) || input.startsWith("https://", true) -> {
                when {
                    isBilibiliInput(input) -> resolveBilibili(input, preferredQuality, qualityId, biliCookie)
                    lower.contains("douyu.com") || lower.contains("douyu.tv") -> PlatformResolvers.resolveDouyu(input, preferredQuality, qualityId, douyuCookie)
                    lower.contains("huya.com") -> PlatformResolvers.resolveHuya(input, preferredQuality, qualityId, huyaCookie)
                    lower.contains("douyin.com") || lower.contains("iesdouyin.com") -> PlatformResolvers.resolveDouyin(input, preferredQuality, qualityId)
                    else -> ResolvedStream(input, null, "直链")
                }
            }
            digitsRegex.matches(input) -> resolveBilibili(input, preferredQuality, qualityId, biliCookie)
            input.startsWith("rtmp://", true) || input.startsWith("rtmps://", true) ->
                throw StreamResolveException("暂不支持 RTMP 地址，请填写 http(s) 的 m3u8 / flv 播放地址")
            else -> throw StreamResolveException("请输入 http(s) 直播流地址，或直播间链接（B站 / 斗鱼 / 虎牙 / 抖音）；纯数字按 B 站房间号解析")
        }
    }

    private fun isBilibiliInput(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("live.bilibili.com") || lower.contains("b23.tv") || lower.contains("bili2233.cn")
    }

    internal suspend fun resolveRoomMetadata(favorite: FavoriteRoom, accountCookies: Map<Platform, String>): RoomMetadata =
        withContext(Dispatchers.IO) {
            val input = favorite.room
            // Automatic lookup should not follow a pasted external URL merely because it was
            // given a platform prefix; direct streams and malformed favorites need no request.
            if (input.startsWith("http", ignoreCase = true)) {
                val host = input.toHttpUrlOrNull()?.host ?: return@withContext RoomMetadata()
                val domains = when (favorite.platform) {
                    Platform.BILIBILI.name -> listOf("live.bilibili.com", "b23.tv", "bili2233.cn")
                    Platform.DOUYU.name -> listOf("douyu.com", "douyu.tv")
                    Platform.HUYA.name -> listOf("huya.com")
                    Platform.DOUYIN.name -> listOf("douyin.com", "iesdouyin.com")
                    else -> emptyList()
                }
                if (domains.none { host == it || host.endsWith(".$it") }) return@withContext RoomMetadata()
            }
            when (favorite.platform) {
                Platform.BILIBILI.name -> {
                    val cookie = accountCookies[Platform.BILIBILI]?.takeIf { AccountCookies.isLoggedIn(AccountPlatform.BILIBILI, it) }
                    val roomId = bilibiliRoomId(input)
                    val info = bilibiliRoomInfo(roomId, cookie)
                    RoomMetadata(bilibiliStreamerName(info, roomId, cookie), info.text("title"))
                }
                Platform.DOUYU.name -> PlatformResolvers.resolveDouyuMetadata(input,
                    accountCookies[Platform.DOUYU]?.takeIf { AccountCookies.isLoggedIn(AccountPlatform.DOUYU, it) })
                Platform.HUYA.name -> PlatformResolvers.resolveHuyaMetadata(input,
                    accountCookies[Platform.HUYA]?.takeIf { AccountCookies.isLoggedIn(AccountPlatform.HUYA, it) })
                Platform.DOUYIN.name -> PlatformResolvers.resolveDouyinMetadata(input)
                else -> RoomMetadata()
            }
        }

    private fun httpGet(url: String, cookie: String? = null): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", "https://live.bilibili.com/")
            .header("Origin", "https://live.bilibili.com")
            .header("Accept", "application/json, text/plain, */*")
        if (cookie != null) builder.header("Cookie", cookie)
        val request = builder.build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw StreamResolveException("服务器返回 HTTP " + response.code)
                return response.body?.string() ?: throw StreamResolveException("服务器返回空内容")
            }
        } catch (e: StreamResolveException) {
            throw e
        } catch (e: IOException) {
            throw StreamResolveException("网络请求失败，请检查网络后重试（" + (e.message ?: e.javaClass.simpleName) + "）")
        }
    }

    private fun bilibiliRoomId(input: String): Long {
        var text = input.trim()
        if (text.startsWith("http", true) && (text.contains("b23.tv") || text.contains("bili2233.cn"))) {
            val req = Request.Builder().url(text).header("User-Agent", UA).build()
            try {
                client.newCall(req).execute().use { resp ->
                    text = resp.request.url.toString()
                }
            } catch (e: IOException) {
                throw StreamResolveException("短链接解析失败，请改用完整直播间链接或房间号")
            }
        }
        return if (digitsRegex.matches(text)) {
            text.toLong()
        } else {
            roomRegex.find(text)?.groupValues?.get(1)?.toLongOrNull()
                ?: throw StreamResolveException("没有从链接里找到哔哩哔哩房间号")
        }
    }

    private fun bilibiliRoomInfo(roomId: Long, cookie: String?): JSONObject {
        val infoJson = JSONObject(httpGet("https://api.live.bilibili.com/room/v1/Room/get_info?room_id=" + roomId, cookie))
        if (infoJson.optInt("code", -1) != 0) {
            val msg = infoJson.optString("message").ifEmpty { infoJson.optString("msg") }
            throw StreamResolveException("哔哩哔哩接口返回错误：" + msg)
        }
        return infoJson.optJSONObject("data") ?: throw StreamResolveException("房间信息为空")
    }

    private fun bilibiliStreamerName(info: JSONObject, roomId: Long, cookie: String?): String? {
        info.text("uname")?.let { return it }
        val canonicalId = info.optLong("room_id", roomId)
        return runCatching {
            val root = JSONObject(httpGet("https://api.live.bilibili.com/live_user/v1/UserInfo/get_anchor_in_room?roomid=" + canonicalId, cookie))
            root.optJSONObject("data")?.optJSONObject("info")?.text("uname")
        }.getOrNull()
    }

    private fun resolveBilibili(
        input: String,
        preferredQuality: String = "AUTO",
        qualityId: String? = null,
        cookie: String? = null
    ): ResolvedStream {
        val roomId = bilibiliRoomId(input)
        val info = bilibiliRoomInfo(roomId, cookie)
        val canonicalId = info.optLong("room_id", roomId)
        val liveStatus = info.optInt("live_status", 0)
        val title = info.text("title")
        if (liveStatus != 1) {
            val suffix = if (title != null) "：" + title else ""
            throw StreamResolveException("这个直播间当前未开播" + suffix)
        }

        val requestedQn = qualityId?.toIntOrNull()?.coerceAtLeast(80) ?: 10000
        val api = "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo?room_id=" + canonicalId +
            "&protocol=0,1&format=0,1,2&codec=0,1&qn=" + requestedQn + "&platform=web&ptype=8&dolby=5&panorama=1"
        val playJson = JSONObject(httpGet(api, cookie))
        if (playJson.optInt("code", -1) != 0) {
            throw StreamResolveException("获取播放地址失败：" + playJson.optString("message"))
        }
        val data = playJson.optJSONObject("data")
        val playurl = data?.optJSONObject("playurl_info")?.optJSONObject("playurl")
        val streams = playurl?.optJSONArray("stream")
        if (streams == null || streams.length() == 0) {
            throw StreamResolveException("没有拿到可播放的直播流，可能尚未开播或需要登录")
        }

        // Prefer HLS + AVC: plays well with Media3 and supports live target offset.
        val prefs = listOf("http_hls" to listOf("ts", "fmp4"), "http_stream" to listOf("flv"))
        for ((proto, formats) in prefs) {
            for (i in 0 until streams.length()) {
                val s = streams.optJSONObject(i) ?: continue
                if (s.optString("protocol_name") != proto) continue
                val formatArr = s.optJSONArray("format") ?: continue
                for (fmtName in formats) {
                    for (j in 0 until formatArr.length()) {
                        val f = formatArr.optJSONObject(j) ?: continue
                        if (f.optString("format_name") != fmtName) continue
                        val codecs = f.optJSONArray("codec") ?: continue
                        for (k in 0 until codecs.length()) {
                            val c = codecs.optJSONObject(k) ?: continue
                            if (c.optString("codec_name") != "avc") continue
                            val urls = c.optJSONArray("url_info") ?: continue
                            val u = urls.optJSONObject(0) ?: continue
                            val host = u.optString("host")
                            val base = c.optString("base_url")
                            val extra = u.optString("extra")
                            if (host.isNotBlank() && base.isNotBlank()) {
                                val url = if (base.startsWith("http")) base else host + base + extra
                                val qn = c.optInt("current_qn", 0)
                                val label = if (proto == "http_hls") "哔哩哔哩 · HLS" else "哔哩哔哩 · FLV"
                                val withQn = if (qn > 0) label + " · qn" + qn else label
                                val accept = c.optJSONArray("accept_qn")
                                val acceptQn = ArrayList<Int>()
                                if (accept != null) for (qi in 0 until accept.length()) acceptQn.add(accept.optInt(qi, -1))
                                val qualities = AccountQualityPolicy.bilibili(acceptQn, qn, cookie != null)
                                val actualLabel = qualities.firstOrNull { it.id == qn.toString() }?.label ?: ("qn" + qn)
                                return ResolvedStream(url, title, withQn, Platform.BILIBILI, canonicalId, qualities = qualities, selectedQualityId = qn.toString(), selectedQualityLabel = actualLabel, streamerName = info.text("uname"))
                            }
                        }
                    }
                }
            }
        }
        throw StreamResolveException("没有找到可用的 AVC 直播流，请稍后重试或到官方直播间确认")
    }
}
