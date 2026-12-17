package com.okbk.duallive

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Anonymous Douyu danmaku client using the STT protocol over the public WebSocket endpoint. */
class DouyuDanmakuClient(
    private val roomId: Long,
    private val onMessage: (DanmakuMessage) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onDebug: (String) -> Unit = {}
) : DanmakuClient {
    @Volatile private var closed = false
    @Volatile private var webSocket: WebSocket? = null
    private var keepalive: ScheduledFuture<*>? = null
    private val reconnectPending = AtomicBoolean(false)
    private val ids = AtomicLong(0)
    private val debugCount = AtomicLong(0)
    private val seenTypes = java.util.Collections.synchronizedSet(HashSet<String>())
    private val buffer = ByteArrayOutputStream()
    private val executor = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "douyu-danmaku").apply { isDaemon = true } }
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
            executor.execute {
                if (closed) return@execute
                val request = Request.Builder().url("wss://danmuproxy.douyu.com:8506/")
                    .header("User-Agent", DESKTOP_UA)
                    .header("Origin", "https://www.douyu.com")
                    .build()
                webSocket = wsClient.newWebSocket(request, listener)
            }
        } catch (_: Exception) { }
    }

    override fun disconnect() {
        closed = true
        keepalive?.cancel(false); keepalive = null
        try { webSocket?.close(1000, "bye") } catch (_: Exception) { }
        webSocket = null
        try {
            wsClient.dispatcher.executorService.shutdown()
            wsClient.connectionPool.evictAll()
            executor.shutdownNow()
        } catch (_: Exception) { }
    }

    private fun sttEscape(value: String): String = value.replace("@", "@A").replace("/", "@S")
    private fun serializeStt(fields: List<Pair<String, String>>): String = fields.joinToString("/") { (k, v) -> sttEscape(k) + "@=" + sttEscape(v) } + "/"
    private fun frame(payload: String): ByteArray {
        val body = payload.toByteArray(Charsets.UTF_8)
        val buf = ByteBuffer.allocate(body.size + 13).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(body.size + 9).putInt(body.size + 9).putShort(689.toShort()).put(0).put(0).put(body).put(0)
        return buf.array()
    }
    private fun sendText(payload: String): Boolean {
        return try { webSocket?.send(frame(payload).toByteString()) ?: false } catch (_: Exception) { false }
    }
    private fun sendLoginAndJoin() {
        sendText(serializeStt(listOf("type" to "loginreq", "roomid" to roomId.toString())))
        sendText(serializeStt(listOf("type" to "joingroup", "rid" to roomId.toString(), "gid" to "-9999")))
    }

    private fun scheduleReconnect() {
        if (closed) return
        if (reconnectPending.compareAndSet(false, true)) {
            try {
                executor.schedule({ reconnectPending.set(false); if (!closed) connect() }, 3000, TimeUnit.MILLISECONDS)
            } catch (_: Exception) { reconnectPending.set(false) }
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (closed) { webSocket.close(1000, "bye"); return }
            sendLoginAndJoin()
            keepalive?.cancel(false)
            keepalive = try {
                executor.scheduleAtFixedRate({
                    if (!closed) sendText(serializeStt(listOf("type" to "mrkl", "tick" to (System.currentTimeMillis() / 1000L).toString())))
                }, 40, 40, TimeUnit.SECONDS)
            } catch (_: Exception) { null }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (closed) return
            try { ingest(bytes.toByteArray()) } catch (e: Exception) { onDebug("douyu parseErr " + e.message) }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (closed || text.isEmpty()) return
            try { handlePayload(text) } catch (e: Exception) { onDebug("douyu text parseErr " + e.message) }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { try { webSocket.close(1000, null) } catch (_: Exception) { } }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (!closed) { onStatus("弹幕连接已断开，重连中…"); scheduleReconnect() }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!closed) { onDebug("douyu failure " + (t.message ?: t.javaClass.simpleName)); onStatus("弹幕连接中断，重连中…"); scheduleReconnect() }
        }
    }

    private fun ingest(data: ByteArray) {
        synchronized(buffer) { buffer.write(data) }
        val bytes = synchronized(buffer) { buffer.toByteArray() }
        var offset = 0
        val payloads = ArrayList<String>()
        while (offset + 12 <= bytes.size) {
            val len = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val repeated = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (len < 9 || len > 1048576 || repeated != len) {
                onDebug("douyu invalid frame len=$len repeated=$repeated")
                synchronized(buffer) { buffer.reset() }
                scheduleReconnect()
                return
            }
            val end = offset + 4 + len
            if (end > bytes.size) break
            val payload = String(bytes, offset + 12, end - 1 - (offset + 12), Charsets.UTF_8)
            if (payload.isNotEmpty()) payloads.add(payload)
            offset = end
        }
        synchronized(buffer) {
            buffer.reset()
            if (offset < bytes.size) buffer.write(bytes, offset, bytes.size - offset)
        }
        for (payload in payloads) handlePayload(payload)
    }

    private fun handlePayload(payload: String) {
        val map = HashMap<String, String>()
        for (pair in payload.split("/")) {
            val sep = pair.indexOf("@=")
            if (sep <= 0) continue
            val key = unescape(pair.substring(0, sep))
            val value = unescape(pair.substring(sep + 2))
            map[key] = value
        }
        val type = map["type"] ?: return
        if (seenTypes.add(type) || type == "chatmsg") onDebug("type=" + type + (if (type == "chatmsg") " txt=" + (map["txt"] ?: "").take(20) else ""))
        if (type == "loginres") {
            sendText(serializeStt(listOf("type" to "joingroup", "rid" to roomId.toString(), "gid" to "-9999")))
        }
        if (type == "loginres" || type == "keeplive" || type == "mrkl") {
            val code = map["code"] ?: map["error"]
            if (code != null && code != "0") { onDebug("douyu login code=$code"); scheduleReconnect(); return }
            if (type == "loginres" || type == "keeplive") if (!closed) onStatus("弹幕已连接")
            return
        }
        if (type == "error") { onDebug("douyu error payload"); scheduleReconnect(); return }
        if (type != "chatmsg") return
        val text = map["txt"]?.trim().orEmpty()
        if (text.isEmpty()) return
        val user = map["nn"]?.trim()?.takeIf { it.isNotEmpty() }
        val color = palette[((text.hashCode() and 0x7FFFFFFF) % palette.size)]
        val id = ids.incrementAndGet()
        onMessage(DanmakuMessage(id, text.toDanmakuText(), user, color, System.currentTimeMillis()))
    }

    private fun unescape(value: String): String = value.replace("@S", "/").replace("@A", "@")

    companion object {
        private fun unescapeStt(value: String): String = value.replace("@S", "/").replace("@A", "@")

        /** Pure STT parser for chatmsg payloads (exposed for unit tests). */
        fun parseChat(payload: String, id: Long, now: Long): DanmakuMessage? {
            val map = HashMap<String, String>()
            for (pair in payload.split("/")) {
                val sep = pair.indexOf("@=")
                if (sep <= 0) continue
                map[unescapeStt(pair.substring(0, sep))] = unescapeStt(pair.substring(sep + 2))
            }
            if (map["type"] != "chatmsg") return null
            val text = map["txt"]?.trim().orEmpty()
            if (text.isEmpty()) return null
            val user = map["nn"]?.trim()?.takeIf { it.isNotEmpty() }
            return DanmakuMessage(id, text.toDanmakuText(), user, 0xFFFFFFFF.toInt(), now)
        }
    }
}
