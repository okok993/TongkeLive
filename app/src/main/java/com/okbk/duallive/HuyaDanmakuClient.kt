package com.okbk.duallive

import org.java_websocket.client.WebSocketClient
import org.java_websocket.drafts.Draft_6455
import org.java_websocket.extensions.permessage_deflate.PerMessageDeflateExtension
import org.java_websocket.handshake.ServerHandshake
import java.io.ByteArrayOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Huya anonymous danmaku client (TarsV3 over the public wsapi WebSocket). */
class HuyaDanmakuClient(
    private val roomId: Long,
    private val presenterUid: Long,
    private val onMessage: (DanmakuMessage) -> Unit,
    private val onStatus: (String) -> Unit
) : DanmakuClient {
    @Volatile private var closed = false
    @Volatile private var webSocket: WebSocketClient? = null
    private var keepalive: ScheduledFuture<*>? = null
    private val reconnectPending = AtomicBoolean(false)
    private val ids = AtomicLong(0)
    private val executor = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "huya-danmaku").apply { isDaemon = true } }
    private val palette = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFFFFD54F.toInt(), 0xFF80D8FF.toInt(),
        0xFFFF8A80.toInt(), 0xFFB9F6CA.toInt(), 0xFFEA80FC.toInt()
    )
    private val registration: ByteArray by lazy { encodeRegistration() }

    private class TarsWriter {
        private val out = ByteArrayOutputStream()
        private fun writeIntBE(value: Int, size: Int) { for (i in size - 1 downTo 0) out.write((value shr (8 * i)) and 0xFF) }
        fun head(tag: Int, type: Int) { if (tag < 15) out.write((tag shl 4) or type) else { out.write(0xF0 or type); out.write(tag) } }
        fun int(tag: Int, value: Int) {
            if (value == 0) { head(tag, 12); return }
            val size = when { value in -128..127 -> 1; value in -32768..32767 -> 2; else -> 4 }
            head(tag, if (size == 1) 0 else if (size == 2) 1 else 2); writeIntBE(value, size)
        }
        fun string(tag: Int, value: String) {
            val b = value.toByteArray(Charsets.UTF_8); head(tag, if (b.size <= 255) 6 else 7)
            if (b.size <= 255) out.write(b.size) else writeIntBE(b.size, 4)
            out.write(b)
        }
        fun bytes(tag: Int, data: ByteArray) { head(tag, 13); head(0, 0); int(0, data.size); out.write(data) }
        fun finish(): ByteArray = out.toByteArray()
    }

    private class TarsReader(private val data: ByteArray) {
        private var pos = 0
        private var budget = 4096
        fun done(): Boolean = pos == data.size
        private fun take(n: Int): ByteArray {
            if (n < 0 || pos + n > data.size) throw IllegalArgumentException("eof")
            val b = data.copyOfRange(pos, pos + n); pos += n; return b
        }
        private fun head(): Pair<Int, Int> {
            val b = take(1)[0].toInt() and 0xFF
            val tag = if ((b shr 4) == 15) (take(1)[0].toInt() and 0xFF) else (b shr 4)
            return tag to (b and 15)
        }
        private fun readInt(type: Int): Long {
            if (type == 12) return 0L
            if (type < 0 || type > 3) throw IllegalArgumentException("type")
            val b = take(1 shl type); var v = 0L
            for (x in b) v = (v shl 8) or (x.toLong() and 0xFF)
            if (type == 3) return v
            val bits = 8 * b.size
            if (bits < 64 && (v and (1L shl (bits - 1))) != 0L) v -= (1L shl bits)
            return v
        }
        private fun readString(type: Int): String {
            val size = when (type) {
                6 -> take(1)[0].toInt() and 0xFF
                7 -> { val b = take(4); ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF) }
                else -> -1
            }
            if (size < 0 || size > 16384) throw IllegalArgumentException("str")
            return String(take(size), Charsets.UTF_8)
        }
        private fun readBytes(type: Int): ByteArray {
            if (type != 13) throw IllegalArgumentException("bytes")
            val (tag, element) = head(); if (tag != 0 || element != 0) throw IllegalArgumentException("bytes")
            return take(size())
        }
        private fun size(max: Int = 65536): Int {
            val (tag, type) = head(); val v = readInt(type)
            if (tag != 0 || v < 0 || v > max) throw IllegalArgumentException("size"); return v.toInt()
        }
        fun fields(nested: Boolean = false, depth: Int = 0): Map<Int, Any?> {
            if (depth > 32) throw IllegalArgumentException("depth")
            val map = LinkedHashMap<Int, Any?>()
            while (!done()) {
                val (tag, type) = head()
                if (type == 11) { if (nested) return map else throw IllegalArgumentException("end") }
                if (map.containsKey(tag)) throw IllegalArgumentException("dup")
                map[tag] = value(type, depth)
            }
            if (nested) throw IllegalArgumentException("eof struct")
            return map
        }
        private fun value(type: Int, depth: Int): Any? {
            if (depth > 32 || --budget < 0) throw IllegalArgumentException("budget")
            return when {
                type <= 3 || type == 12 -> readInt(type)
                type == 6 || type == 7 -> readString(type)
                type == 13 -> readBytes(type)
                type == 10 -> fields(true, depth + 1)
                type == 4 || type == 5 -> { take(if (type == 4) 4 else 8); null }
                type == 8 || type == 9 -> {
                    val count = size(256) * (if (type == 8) 2 else 1)
                    val list = ArrayList<Any?>(count)
                    for (i in 0 until count) list.add(value(head().second, depth + 1))
                    list
                }
                else -> throw IllegalArgumentException("wire $type")
            }
        }
    }

    private fun encodeRegistration(): ByteArray {
        val req = TarsWriter()
        req.head(0, 9); req.int(0, 2)
        req.string(0, "live:" + presenterUid)
        req.string(0, "chat:" + presenterUid)
        req.string(1, "")
        val w = TarsWriter(); w.int(0, 16); w.bytes(1, req.finish())
        return w.finish()
    }

    private fun encodeHeartbeat(): ByteArray {
        // Bare wsapi command 20 payload. A generic TarsWriter encoding adds a leading tag byte,
        // gets acked once, and then the server silently stops pushing to this connection.
        return byteArrayOf(0x14, 0x1d, 0x00, 0x0c)
    }

    override fun connect() {
        if (closed) return
        onStatus("弹幕连接中…")
        try {
            executor.execute {
                if (closed) return@execute
                if (presenterUid <= 0L || roomId <= 0L) { onStatus("弹幕连接失败，重连中…"); scheduleReconnect(); return@execute }
                val socket = HuyaSocket(URI("wss://wsapi.huya.com"))
                webSocket = socket
                socket.connect()
            }
        } catch (_: Exception) { }
    }

    override fun disconnect() {
        closed = true
        keepalive?.cancel(false); keepalive = null
        try { webSocket?.close(1000, "bye") } catch (_: Exception) { }
        webSocket = null
        try { executor.shutdownNow() } catch (_: Exception) { }
    }

    private fun scheduleReconnect() {
        if (closed) return
        if (reconnectPending.compareAndSet(false, true)) {
            try { executor.schedule({ reconnectPending.set(false); if (!closed) connect() }, 3000, TimeUnit.MILLISECONDS) } catch (_: Exception) { reconnectPending.set(false) }
        }
    }

    /**
     * Huya negotiates permessage-deflate and stops delivering chat pushes to clients that do not offer it.
     * OkHttp 4 has no WebSocket compression support, so the Huya transport uses Java-WebSocket's RFC 7692 draft.
     */
    private inner class HuyaSocket(uri: URI) : WebSocketClient(
        uri,
        Draft_6455(listOf(PerMessageDeflateExtension())),
        mapOf("User-Agent" to DESKTOP_UA, "Origin" to "https://www.huya.com"),
        10000
    ) {
        override fun onOpen(handshake: ServerHandshake) {
            if (closed) { close(1000, "bye"); return }
            try {
                // Do not use WebSocket control pings: Huya only answers its own Tars heartbeat.
                setConnectionLostTimeout(0)
                send(registration)
                keepalive?.cancel(false)
                val heartbeat = encodeHeartbeat()
                // Wait briefly after registration, then heartbeat every 30 seconds as wsapi expects.
                keepalive = executor.scheduleAtFixedRate({
                    if (!closed) try { send(heartbeat) } catch (_: Exception) { }
                }, 1, 30, TimeUnit.SECONDS)
            } catch (_: Exception) { }
        }

        override fun onMessage(bytes: ByteBuffer) {
            if (closed) return
            try {
                val data = ByteArray(bytes.remaining())
                bytes.get(data)
                decodeFrame(data)
            } catch (_: Throwable) { }
        }
        override fun onMessage(text: String) { }
        override fun onClose(code: Int, reason: String, remote: Boolean) {
            keepalive?.cancel(false); keepalive = null
            if (!closed) { onStatus("弹幕连接已断开，重连中…"); scheduleReconnect() }
        }
        override fun onError(t: Exception) {
            keepalive?.cancel(false); keepalive = null
            if (!closed) { onStatus("弹幕连接中断，重连中…"); scheduleReconnect() }
        }
    }

    internal fun decodeFrame(data: ByteArray) {
        if (data.isEmpty()) return
        val outer = TarsReader(data).fields()
        val cmd = (outer[0] as? Long)?.toInt() ?: return
        when (cmd) {
            2 -> {
                val body = outer[1] as? ByteArray ?: return
                val f = TarsReader(body).fields()
                if ((f[0] as? Long) == 0L) { if (!closed) onStatus("弹幕已连接") } else scheduleReconnect()
            }
            17 -> {
                val body = outer[1] as? ByteArray ?: return
                val rsp = TarsReader(body).fields()
                val code = rsp[0] as? Long ?: -1L
                if (code == 0L) { if (!closed) onStatus("弹幕已连接") } else { scheduleReconnect() }
            }
            7 -> {
                val body = outer[1] as? ByteArray ?: return
                try { pushMap(TarsReader(body).fields()) } catch (_: Exception) { }
            }
            22 -> {
                val body = outer[1] as? ByteArray ?: return
                val list = TarsReader(body).fields()[1] as? List<*> ?: return
                for (item in list) {
                    try { if (item is Map<*, *>) pushBatchItem(item) } catch (_: Exception) { }
                }
            }
            else -> { }
        }
    }

    private fun pushMap(message: Map<*, *>) {
        val uri = (message[1] as? Long) ?: return
        val body = message[2] as? ByteArray ?: return
        push(uri, body)
    }

    private fun pushBatchItem(item: Map<*, *>) {
        val uri = (item[0] as? Long) ?: return
        val body = item[1] as? ByteArray ?: return
        push(uri, body)
    }

    private fun push(uri: Long, body: ByteArray) {
        if (uri == 1400L) {
            val f = TarsReader(body).fields()
            val user = f[0] as? Map<*, *> ?: emptyMap<Any, Any>()
            val text = cleanText(f[3] as? String)
            if (text.isEmpty()) return
            val name = cleanText(user[2] as? String).ifEmpty { "匿名" }
            val color = palette[((text.hashCode() and 0x7FFFFFFF) % palette.size)]
            val id = ids.incrementAndGet()
            onMessage(DanmakuMessage(id, text.toDanmakuText(), name, color, System.currentTimeMillis()))
        }
    }

    private fun cleanText(raw: String?): String = (raw ?: "").replace(Regex("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f]"), "").trim()

    companion object {
        /** Pure parser for a Huya push uri=1400 body (exposed for unit tests). */
        fun parseChatBody(body: ByteArray, id: Long, now: Long): DanmakuMessage? {
            return try {
                val f = TarsReader(body).fields()
                val user = f[0] as? Map<*, *> ?: emptyMap<Any, Any>()
                val text = (f[3] as? String ?: "").replace(Regex("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f]"), "").trim()
                if (text.isEmpty()) null
                else {
                    val name = (user[2] as? String ?: "").replace(Regex("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f]"), "").trim().ifEmpty { "匿名" }
                    DanmakuMessage(id, text.toDanmakuText(), name, 0xFFFFFFFF.toInt(), now)
                }
            } catch (_: Exception) { null }
        }
    }
}
