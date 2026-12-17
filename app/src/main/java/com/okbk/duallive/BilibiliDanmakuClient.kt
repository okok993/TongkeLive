package com.okbk.duallive

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.brotli.dec.BrotliInputStream
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.InflaterInputStream

data class DanmakuMessage(
    val id: Long,
    val text: String,
    val userName: String?,
    val colorArgb: Int,
    val timestampMs: Long,
    val feedId: Long = 0L
)

/**
 * Minimal Bilibili live danmaku client (public web protocol).
 * Connects to the danmaku WebSocket, authenticates, sends heartbeats and decodes DANMU_MSG packets.
 */
class BilibiliDanmakuClient(
    private val roomId: Long,
    private val onMessage: (DanmakuMessage) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onDebug: (String) -> Unit = {}
) : DanmakuClient {
    @Volatile private var closed = false
    @Volatile private var webSocket: WebSocket? = null
    private var heartbeat: ScheduledFuture<*>? = null
    private var token: String = ""
    private var realRoomId: Long = roomId
    private var buvid: String = ""
    private val reconnectPending = AtomicBoolean(false)
    private val messageIds = AtomicLong(0)
    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "bili-danmaku").apply { isDaemon = true }
    }
    private val wsClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFFFFD54F.toInt(), 0xFF80D8FF.toInt(),
        0xFFFF8A80.toInt(), 0xFFB9F6CA.toInt(), 0xFFEA80FC.toInt()
    )

    override fun connect() {
        if (closed) return
        onStatus("弹幕连接中…")
        try {
            executor.execute { fetchAndConnect() }
        } catch (_: Exception) { }
    }

    override fun disconnect() {
        closed = true
        heartbeat?.cancel(false)
        heartbeat = null
        try { webSocket?.close(1000, "bye") } catch (_: Exception) { }
        webSocket = null
        executor.shutdownNow()
        try {
            wsClient.dispatcher.executorService.shutdown()
            wsClient.connectionPool.evictAll()
        } catch (_: Exception) { }
    }

    private fun fetchAndConnect() {
        if (closed) return
        try {
            // Visitor fingerprint (buvid3) + WBI signature are required by the public getDanmuInfo endpoint.
            val spiBody = HttpSupport.getString("https://api.bilibili.com/x/frontend/finger/spi", mapOf("Referer" to "https://www.bilibili.com/"))
            val b3 = JSONObject(spiBody).optJSONObject("data")?.optString("b_3").orEmpty()
            if (b3.isEmpty()) throw IllegalStateException("empty buvid3")
            buvid = b3
            val visitorCookie = "buvid3=" + b3
            val navBody = HttpSupport.getString(
                "https://api.bilibili.com/x/web-interface/nav",
                mapOf("Cookie" to visitorCookie, "Referer" to "https://www.bilibili.com/", "Accept" to "application/json")
            )
            val wbiImg = JSONObject(navBody).optJSONObject("data")?.optJSONObject("wbi_img") ?: throw IllegalStateException("no wbi keys")
            val imgKey = wbiImg.optString("img_url").substringAfterLast('/').substringBefore('.')
            val subKey = wbiImg.optString("sub_url").substringAfterLast('/').substringBefore('.')
            val seed = imgKey + subKey
            if (!Regex("^[0-9a-fA-F]{64}$").matches(seed)) throw IllegalStateException("bad wbi seed")
            val mixinKey = MIXIN.joinToString("") { seed[it].toString() }.take(32)
            val wts = (System.currentTimeMillis() / 1000L).toString()
            val params = mapOf("id" to roomId.toString(), "type" to "0", "web_location" to "444.8", "wts" to wts)
            val query = params.keys.sorted().joinToString("&") { key ->
                java.net.URLEncoder.encode(key, "UTF-8") + "=" + java.net.URLEncoder.encode(params.getValue(key).replace(Regex("[!'()*]"), ""), "UTF-8").replace("+", "%20")
            }
            val wRid = md5Hex(query + mixinKey)
            val infoUrl = "https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo?" + query + "&w_rid=" + wRid
            val info = HttpSupport.getString(
                infoUrl,
                mapOf("Cookie" to visitorCookie, "Referer" to "https://live.bilibili.com/" + roomId, "Origin" to "https://live.bilibili.com", "Accept" to "application/json")
            )
            val root = JSONObject(info)
            if (root.optInt("code", -1) != 0) throw IllegalStateException("getDanmuInfo " + root.optInt("code") + " " + root.optString("message"))
            val data = root.optJSONObject("data") ?: throw IllegalStateException("empty danmu data")
            token = data.optString("token")
            val hosts = data.optJSONArray("host_list")
            if (hosts == null || hosts.length() == 0 || token.isEmpty()) throw IllegalStateException("no danmaku host")
            val hostObj = hosts.optJSONObject(0) ?: throw IllegalStateException("bad host")
            val host = hostObj.optString("host")
            var wssPort = hostObj.optInt("wss_port", 443)
            if (wssPort <= 0) wssPort = 443
            val url = "wss://" + host + ":" + wssPort + "/sub"
            val request = Request.Builder().url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Origin", "https://live.bilibili.com")
                .build()
            val ws = wsClient.newWebSocket(request, socketListener)
            webSocket = ws
        } catch (e: Exception) {
            if (!closed) {
                onStatus("弹幕连接失败，重连中…")
                scheduleReconnect()
            }
        }
    }

    private fun scheduleReconnect() {
        if (closed) return
        if (reconnectPending.compareAndSet(false, true)) {
            try {
                executor.schedule({
                    reconnectPending.set(false)
                    if (!closed) fetchAndConnect()
                }, 3000, TimeUnit.MILLISECONDS)
            } catch (_: Exception) { reconnectPending.set(false) }
        }
    }

    private val socketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (closed) { webSocket.close(1000, "bye"); return }
            try {
                val auth = JSONObject()
                    .put("uid", 0)
                    .put("roomid", realRoomId)
                    .put("protover", 3)
                    .put("platform", "web")
                    .put("type", 2)
                    .put("key", token)
                    .put("buvid", buvid)
                    .put("support_ack", true)
                    .put("scene", "")
                    .toString().toByteArray(Charsets.UTF_8)
                webSocket.send(packet(7, auth).toByteString())
                onDebug("auth sent len=" + auth.size)
                heartbeat?.cancel(false)
                heartbeat = executor.scheduleAtFixedRate({
                    if (!closed) {
                        try { webSocket.send(packet(2, "[object Object]".toByteArray(Charsets.UTF_8)).toByteString()) } catch (_: Exception) { }
                    }
                }, 30, 30, TimeUnit.SECONDS)
            } catch (e: Exception) {
                if (!closed) onStatus("弹幕鉴权失败，重连中…")
                scheduleReconnect()
            }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (closed) return
            try {
                val data = bytes.toByteArray()
                val head = if (data.size >= 16) "len=" + data.size + " pktLen=" + ByteBuffer.wrap(data, 0, 16).order(ByteOrder.BIG_ENDIAN).let { b -> b.int; val hl = b.short.toInt() and 0xFFFF; val ver = b.short.toInt() and 0xFFFF; val op = b.int; "hl=" + hl + " ver=" + ver + " op=" + op } else "short=" + data.size
                onDebug("frame " + head)
                val messages = ArrayList<DanmakuMessage>()
                parsePackets(bytes.toByteArray(), messages)
                if (messages.isNotEmpty()) onDebug("parsed=" + messages.size)
                for (m in messages) onMessage(m)
            } catch (e: Exception) { onDebug("parseErr " + e.javaClass.simpleName + ": " + (e.message ?: "")) }
        }

        override fun onMessage(webSocket: WebSocket, text: String) { }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            try { webSocket.close(1000, null) } catch (_: Exception) { }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (!closed) {
                onStatus("弹幕连接已断开，重连中…")
                scheduleReconnect()
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!closed) {
                onStatus("弹幕连接中断，重连中…")
                scheduleReconnect()
            }
        }
    }

    private fun md5Hex(text: String): String {
        val digest = java.security.MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun packet(op: Int, body: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(16 + body.size).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(16 + body.size)
        buf.putShort(16.toShort())
        buf.putShort(1.toShort())
        buf.putInt(op)
        buf.putInt(1)
        buf.put(body)
        return buf.array()
    }

    private fun parsePackets(data: ByteArray, out: MutableList<DanmakuMessage>) {
        var offset = 0
        while (offset + 16 <= data.size) {
            val buf = ByteBuffer.wrap(data, offset, 16).order(ByteOrder.BIG_ENDIAN)
            val len = buf.int
            val headerLen = buf.short.toInt() and 0xFFFF
            val ver = buf.short.toInt() and 0xFFFF
            val op = buf.int
            if (len < 16 || headerLen < 16 || offset + len > data.size) break
            val body = data.copyOfRange(offset + headerLen, offset + len)
            when (op) {
                5 -> {
                    when (ver) {
                        2, 3 -> {
                            val payload = if (ver == 3) brotli(body) else inflate(body)
                            parsePackets(payload, out)
                        }
                        else -> parseDanmakuJson(body, out)
                    }
                }
                8 -> {
                    onDebug("authReply " + String(body, Charsets.UTF_8).take(120))
                    if (!closed) onStatus("弹幕已连接")
                }
            }
            offset += len
        }
    }

    private fun parseDanmakuJson(payload: ByteArray, out: MutableList<DanmakuMessage>) {
        val text = String(payload, Charsets.UTF_8).trim()
        if (!text.startsWith("{")) { onDebug("nonJson " + text.take(60)); return }
        val obj = JSONObject(text)
        val cmd = obj.optString("cmd")
        if (!cmd.startsWith("DANMU_MSG")) { if (out.isEmpty() && cmd.isNotEmpty()) onDebug("otherCmd " + cmd.take(30)); return }
        val info = obj.optJSONArray("info") ?: return
        val msgText = info.optString(1).trim()
        if (msgText.isEmpty()) return
        val user = info.optJSONArray(2)?.optString(1)?.takeIf { it.isNotBlank() }
        val color = palette[((msgText.hashCode() and 0x7FFFFFFF) % palette.size)]
        val id = messageIds.incrementAndGet()
        out.add(DanmakuMessage(id, msgText.toDanmakuText(), user, color, System.currentTimeMillis()))
    }

    private fun brotli(data: ByteArray): ByteArray = BrotliInputStream(ByteArrayInputStream(data)).use { it.readBytes() }
    private fun inflate(data: ByteArray): ByteArray = InflaterInputStream(ByteArrayInputStream(data)).use { it.readBytes() }

    companion object {
        private val MIXIN = intArrayOf(
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
        )
    }
}
