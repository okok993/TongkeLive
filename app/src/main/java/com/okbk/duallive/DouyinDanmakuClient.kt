package com.okbk.duallive

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream

/** Anonymous Douyin webcast danmaku client (protobuf subset; public web endpoints). */
class DouyinDanmakuClient(
    private val webRoom: String,
    private val onMessage: (DanmakuMessage) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onDebug: (String) -> Unit = {}
) : DanmakuClient {
    private data class SessionMeta(
        val roomId: String,
        val userUniqueId: String,
        val ttwid: String,
        val pushServer: String,
        val cursor: String,
        val internalExt: String,
        val heartbeatMs: Long
    )

    private data class ProtoField(val id: Int, val wire: Int, val intValue: Long, val bytes: ByteArray?)

    private class ProtoReader(private val data: ByteArray) {
        private var pos = 0
        private var budget = 32768

        private fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (true) {
                if (pos >= data.size) throw IllegalArgumentException("eof varint")
                val b = data[pos++].toInt() and 255
                result = result or ((b and 127).toLong() shl shift)
                if ((b and 128) == 0) return result
                shift += 7
                if (shift > 63) throw IllegalArgumentException("varint too long")
            }
        }

        fun readFields(): List<ProtoField> {
            val out = ArrayList<ProtoField>()
            while (pos < data.size) {
                if (--budget < 0) throw IllegalArgumentException("too many fields")
                val key = readVarint()
                val wire = (key and 7L).toInt()
                val id = (key ushr 3).toInt()
                if (id <= 0) throw IllegalArgumentException("bad id")
                when (wire) {
                    0 -> out.add(ProtoField(id, wire, readVarint(), null))
                    2 -> {
                        val len = readVarint()
                        if (len < 0 || len > (data.size - pos).toLong()) throw IllegalArgumentException("bad length")
                        val n = len.toInt()
                        out.add(ProtoField(id, wire, 0L, data.copyOfRange(pos, pos + n)))
                        pos += n
                    }
                    1 -> { if (pos + 8 > data.size) throw IllegalArgumentException("eof"); pos += 8 }
                    5 -> { if (pos + 4 > data.size) throw IllegalArgumentException("eof"); pos += 4 }
                    else -> throw IllegalArgumentException("wire " + wire)
                }
            }
            return out
        }
    }

    private data class ProtoResponse(
        val messages: List<Triple<String, ByteArray, Long>>,
        val cursor: String,
        val internalExt: String,
        val heartbeatMs: Long,
        val needAck: Boolean,
        val pushServer: String
    )

    @Volatile private var closed = false
    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var currentMeta: SessionMeta? = null
    private var keepalive: ScheduledFuture<*>? = null
    private val reconnectPending = AtomicBoolean(false)
    private val ids = AtomicLong(0)
    private val executor = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "douyin-danmaku").apply { isDaemon = true } }
    private val wsClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFFFFD54F.toInt(), 0xFF80D8FF.toInt(),
        0xFFFF8A80.toInt(), 0xFFB9F6CA.toInt(), 0xFFEA80FC.toInt()
    )

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    override fun connect() {
        if (closed) return
        onStatus("弹幕连接中…")
        try { executor.execute { fetchAndConnect() } } catch (_: Exception) { }
    }

    override fun disconnect() {
        closed = true
        keepalive?.cancel(false); keepalive = null
        try { webSocket?.close(1000, "bye") } catch (_: Exception) { }
        webSocket = null
        try { wsClient.dispatcher.executorService.shutdown(); wsClient.connectionPool.evictAll(); executor.shutdownNow() } catch (_: Exception) { }
    }

    private fun scheduleReconnect() {
        if (closed) return
        if (reconnectPending.compareAndSet(false, true)) {
            try { executor.schedule({ reconnectPending.set(false); if (!closed) fetchAndConnect() }, 3000, TimeUnit.MILLISECONDS) } catch (_: Exception) { reconnectPending.set(false) }
        }
    }

    private fun fetchPage(webRoom: String): Pair<String, String> {
        val pageUrl = "https://live.douyin.com/" + webRoom
        var ttwid = ""
        val html = HttpSupport.get(pageUrl, mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "zh-CN,zh;q=0.9",
            "Referer" to "https://live.douyin.com/"
        )).use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("page HTTP " + resp.code)
            for (h in resp.headers("Set-Cookie")) {
                if (h.startsWith("ttwid=")) { ttwid = h.substringBefore(";"); break }
            }
            resp.body?.string() ?: ""
        }
        if (ttwid.isEmpty()) {
            HttpSupport.get("https://live.douyin.com/", mapOf("Accept" to "text/html,application/xhtml+xml", "Referer" to "https://live.douyin.com/")).use { resp ->
                for (h in resp.headers("Set-Cookie")) {
                    if (h.startsWith("ttwid=")) { ttwid = h.substringBefore(";"); break }
                }
            }
        }
        return html to ttwid
    }

    private fun fetchAndConnect() {
        if (closed) return
        try {
            val (html, ttwid) = fetchPage(webRoom)
            if (ttwid.isEmpty()) throw IllegalStateException("no ttwid")
            val roomId = Regex("""roomId\D{0,16}(\d{10,})""").find(html)?.groupValues?.get(1)
                ?: throw IllegalStateException("roomId not found")
            val userUniqueId = Regex("""user_unique_id\D{0,12}(\d{10,})""").find(html)?.groupValues?.get(1)
                ?: throw IllegalStateException("user_unique_id not found")
            val fetchQuery = listOf(
                "resp_content_type" to "protobuf", "did_rule" to "3", "device_id" to "",
                "app_name" to "douyin_web", "endpoint" to "live_pc", "support_wrds" to "1",
                "user_unique_id" to userUniqueId, "identity" to "audience", "need_persist_msg_count" to "15",
                "insert_task_id" to "", "live_reason" to "", "room_id" to roomId, "version_code" to "180800",
                "last_rtt" to "0", "live_id" to "1", "aid" to "6383", "fetch_rule" to "1", "cursor" to "",
                "internal_ext" to "", "device_platform" to "web", "cookie_enabled" to "true",
                "screen_width" to "1920", "screen_height" to "1080", "browser_language" to "zh-CN",
                "browser_platform" to "Win32", "browser_name" to "Mozilla",
                "browser_version" to DESKTOP_UA.substring(8), "browser_online" to "true",
                "tz_name" to "Asia/Shanghai", "msToken" to ""
            ).joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }
            val fetchUrl = "https://live.douyin.com/webcast/im/fetch/?" + fetchQuery
            val bytes = HttpSupport.get(fetchUrl, mapOf("Cookie" to ttwid, "Referer" to "https://live.douyin.com/", "Accept" to "*/*")).use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("im fetch HTTP " + resp.code)
                resp.body?.bytes() ?: ByteArray(0)
            }
            if (bytes.isEmpty()) throw IllegalStateException("empty im fetch")
            val response = decodeResponse(bytes) ?: throw IllegalStateException("bad im response")
            val push = normalizePushServer(response.pushServer) ?: throw IllegalStateException("bad push server")
            val heartbeatMs = response.heartbeatMs.coerceIn(10_000L, 60_000L)
            val meta = SessionMeta(roomId, userUniqueId, ttwid, push, response.cursor, response.internalExt, heartbeatMs)
            currentMeta = meta
            val wsUrl = buildWebSocketUrl(meta)
            val request = Request.Builder().url(wsUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Origin", "https://live.douyin.com")
                .header("Referer", "https://live.douyin.com/")
                .header("Cookie", ttwid)
                .build()
            webSocket = wsClient.newWebSocket(request, listener)
        } catch (e: Exception) {
            if (!closed) {
                onDebug("douyin connect err " + (e.message ?: e.javaClass.simpleName))
                onStatus("弹幕连接失败，重连中…")
                scheduleReconnect()
            }
        }
    }

    private fun normalizePushServer(raw: String): String? {
        if (raw.isBlank()) return null
        val value = when {
            raw.startsWith("https://") -> raw.replaceFirst("https://", "wss://")
            raw.contains("://") -> raw
            else -> "wss://" + raw
        }
        return try {
            val uri = URI(value)
            val host = uri.host ?: return null
            if (!Regex("""webcast[1-9][0-9]{0,2}-ws-web-(lf|hl|lq)\.douyin\.com""").matches(host)) return null
            var path = uri.path ?: ""
            if (path.isEmpty() || path == "/") path = "/webcast/im/push/v2/"
            if (path != "/webcast/im/push/v2/") return null
            "wss://" + host + path
        } catch (_: Exception) { null }
    }

    private fun buildWebSocketUrl(meta: SessionMeta): String {
        val params = listOf(
            "app_name" to "douyin_web", "version_code" to "180800", "webcast_sdk_version" to "1.0.15",
            "update_version_code" to "1.0.15", "compress" to "gzip", "device_platform" to "web",
            "cookie_enabled" to "true", "screen_width" to "1920", "screen_height" to "1080",
            "browser_language" to "zh-CN", "browser_platform" to "Win32", "browser_name" to "Mozilla",
            "browser_version" to DESKTOP_UA.substring(8), "browser_online" to "true",
            "tz_name" to "Asia/Shanghai", "cursor" to meta.cursor, "internal_ext" to meta.internalExt,
            "host" to "https://live.douyin.com", "aid" to "6383", "live_id" to "1", "did_rule" to "3",
            "endpoint" to "live_pc", "support_wrds" to "1", "user_unique_id" to meta.userUniqueId,
            "im_path" to "/webcast/im/fetch/", "identity" to "audience", "need_persist_msg_count" to "15",
            "insert_task_id" to "", "live_reason" to "", "room_id" to meta.roomId,
            "heartbeatDuration" to "0", "signature" to DouyinSigner.sign(meta.roomId, meta.userUniqueId)
        )
        return meta.pushServer + "?" + params.joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (closed) { webSocket.close(1000, "bye"); return }
            try {
                webSocket.send(encodeHeartbeat().toByteString())
                keepalive?.cancel(false)
                val hbSeconds = ((currentMeta?.heartbeatMs ?: 10_000L) / 1000L).coerceIn(10L, 60L)
                keepalive = executor.scheduleAtFixedRate({ if (!closed) try { webSocket.send(encodeHeartbeat().toByteString()) } catch (_: Exception) { } }, hbSeconds, hbSeconds, TimeUnit.SECONDS)
            } catch (e: Exception) { onDebug("douyin open err " + e.message) }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (closed) return
            try { ingest(bytes.toByteArray()) } catch (e: Exception) { onDebug("douyin parseErr " + (e.message ?: e.javaClass.simpleName)) }
        }
        override fun onMessage(webSocket: WebSocket, text: String) { }
        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { try { webSocket.close(1000, null) } catch (_: Exception) { } }
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { if (!closed) { onStatus("弹幕连接已断开，重连中…"); scheduleReconnect() } }
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { if (!closed) { onDebug("douyin failure " + (t.message ?: t.javaClass.simpleName)); onStatus("弹幕连接中断，重连中…"); scheduleReconnect() } }
    }

    private fun ingest(data: ByteArray) {
        if (data.isEmpty()) return
        val fields = ProtoReader(data).readFields()
        val kind = str(fields, 7)
        if (kind == "hb") return
        if (kind != "msg") { onDebug("douyin kind=" + kind.take(20)); return }
        val headers = LinkedHashMap<String, String>()
        for (f in fields) {
            if (f.id == 5 && f.wire == 2 && f.bytes != null) {
                val hf = ProtoReader(f.bytes).readFields()
                val k = str(hf, 1)
                if (k.isNotEmpty()) headers[k] = str(hf, 2)
            }
        }
        val encoding = str(fields, 6)
        val compression = headers["compress_type"] ?: if (encoding == "gzip") "gzip" else ""
        val payload = bytes(fields, 8) ?: return
        if (payload.isEmpty()) return
        val compressed = compression == "gzip" || (payload.size > 1 && payload[0].toInt() == 0x1f && (payload[1].toInt() and 0xFF) == 0x8b)
        val responseBytes = if (compressed) {
            GZIPInputStream(ByteArrayInputStream(payload)).use { it.readBytes() }
        } else payload
        val response = decodeResponse(responseBytes) ?: return
        val logId = int(fields, 2)
        val ackExt = headers["im-internal_ext"] ?: if (response.needAck) response.internalExt else ""
        if (ackExt.isNotEmpty()) {
            try { webSocket?.send(encodeAck(logId, ackExt).toByteString()) } catch (_: Exception) { }
        }
        if (!closed) onStatus("弹幕已连接")
        val roomIdLong = currentMeta?.roomId?.toLongOrNull() ?: 0L
        for ((method, messagePayload, messageId) in response.messages) {
            try {
                when (method) {
                    "WebcastChatMessage", "WebcastEmojiChatMessage", "WebcastRoomMessage" -> decodeChatMessage(method, messagePayload, messageId, roomIdLong)
                    "WebcastGiftMessage" -> { /* gifts are not shown as chat in this MVP */ }
                }
            } catch (e: Exception) { onDebug("douyin msg err " + (e.message ?: "")) }
        }
    }

    private fun decodeChatMessage(method: String, payload: ByteArray, messageId: Long, roomIdLong: Long) {
        val chat = ProtoReader(payload).readFields()
        val common = bytes(chat, 1)?.let { ProtoReader(it).readFields() } ?: return
        val msgRoomId = int(common, 3)
        if (roomIdLong != 0L && msgRoomId != roomIdLong) return
        val id = int(common, 2).takeIf { it != 0L } ?: messageId
        if (id == 0L) return
        val user = if (method == "WebcastRoomMessage") emptyList() else bytes(chat, 2)?.let { ProtoReader(it).readFields() } ?: emptyList()
        val username = clean(str(user, 3)).ifEmpty { if (method == "WebcastRoomMessage") "系统" else "观众" }
        val text = when (method) {
            "WebcastEmojiChatMessage" -> {
                val fallback = clean(str(chat, 5))
                if (fallback.isNotEmpty()) fallback else {
                    val rich = bytes(chat, 4)?.let { ProtoReader(it).readFields() }
                    val pieces = rich?.filter { it.id == 4 && it.wire == 2 && it.bytes != null }?.mapNotNull { piece ->
                        val pf = ProtoReader(piece.bytes!!).readFields()
                        val t = clean(str(pf, 11))
                        if (t.isNotEmpty()) t else if (pf.any { it.id == 25 }) "[表情]" else ""
                    }?.joinToString("").orEmpty()
                    if (pieces.isNotEmpty()) pieces else "[表情]"
                }
            }
            "WebcastRoomMessage" -> clean(str(chat, 2))
            else -> clean(str(chat, 3))
        }
        if (text.isEmpty()) return
        val color = palette[((text.hashCode() and 0x7FFFFFFF) % palette.size)]
        val idNum = ids.incrementAndGet()
        onMessage(DanmakuMessage(idNum, text.toDanmakuText(), username, color, System.currentTimeMillis()))
    }

    private fun decodeResponse(bytes: ByteArray): ProtoResponse? {
        return try {
            val fields = ProtoReader(bytes).readFields()
            val messages = ArrayList<Triple<String, ByteArray, Long>>()
            for (f in fields) {
                if (f.id == 1 && f.wire == 2 && f.bytes != null) {
                    val mf = ProtoReader(f.bytes).readFields()
                    val method = str(mf, 1)
                    val payload = bytes(mf, 2) ?: ByteArray(0)
                    val messageId = int(mf, 3)
                    messages.add(Triple(method, payload, messageId))
                }
            }
            val cursor = str(fields, 2)
            val internalExt = str(fields, 5)
            val seconds = int(fields, 8)
            val heartbeatMs = if (seconds > 0L) maxOf(10_000L, minOf(60_000L, seconds * 1000L)) else 10_000L
            val needAck = int(fields, 9) == 1L
            val pushServer = str(fields, 14).ifEmpty { str(fields, 10).ifEmpty { str(fields, 13) } }
            ProtoResponse(messages, cursor, internalExt, heartbeatMs, needAck, pushServer)
        } catch (_: Exception) { null }
    }

    private fun str(fields: List<ProtoField>, id: Int): String = bytes(fields, id)?.toString(Charsets.UTF_8) ?: ""
    private fun bytes(fields: List<ProtoField>, id: Int): ByteArray? = fields.lastOrNull { it.id == id && it.wire == 2 }?.bytes
    private fun int(fields: List<ProtoField>, id: Int): Long = fields.lastOrNull { it.id == id && it.wire == 0 }?.intValue ?: 0L
    private fun clean(raw: String): String = raw.replace(Regex("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f]"), "").trim()

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while (true) {
            if ((v and 0x7FL.inv()) == 0L) { out.write(v.toInt()); return }
            out.write(((v and 0x7F) or 0x80).toInt()); v = v ushr 7
        }
    }
    private fun fieldVarint(out: ByteArrayOutputStream, id: Int, value: Long) { writeVarint(out, ((id shl 3) or 0).toLong()); writeVarint(out, value) }
    private fun fieldBytes(out: ByteArrayOutputStream, id: Int, data: ByteArray) { writeVarint(out, ((id shl 3) or 2).toLong()); writeVarint(out, data.size.toLong()); out.write(data) }
    private fun encodeHeartbeat(): ByteArray { val out = ByteArrayOutputStream(); fieldBytes(out, 7, "hb".toByteArray(Charsets.UTF_8)); return out.toByteArray() }
    private fun encodeAck(logId: Long, internalExt: String): ByteArray {
        val out = ByteArrayOutputStream()
        fieldVarint(out, 2, logId)
        fieldBytes(out, 7, "ack".toByteArray(Charsets.UTF_8))
        fieldBytes(out, 8, internalExt.toByteArray(Charsets.UTF_8))
        return out.toByteArray()
    }
}
