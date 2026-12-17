package com.okbk.duallive

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

/**
 * Minimal Huya TarsV3 client for the anonymous getCdnTokenInfoEx WUP call.
 * Protocol reference: biliup/biliup (MIT) as documented in Fy1Sync's huyaWup.ts.
 */
object HuyaWup {
    private const val MAX_PACKET = 65536
    private const val MAX_STRING = 16384

    private class TarsWriter {
        private val out = ByteArrayOutputStream()

        private fun writeIntBE(value: Int, size: Int) {
            for (i in size - 1 downTo 0) out.write((value shr (8 * i)) and 0xFF)
        }

        fun head(tag: Int, type: Int) {
            if (tag < 15) out.write((tag shl 4) or type)
            else { out.write(0xF0 or type); out.write(tag) }
        }

        fun int(tag: Int, value: Int) {
            if (value == 0) { head(tag, 12); return }
            val size = when {
                value in -128..127 -> 1
                value in -32768..32767 -> 2
                else -> 4
            }
            head(tag, if (size == 1) 0 else if (size == 2) 1 else 2)
            writeIntBE(value, size)
        }

        fun string(tag: Int, value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            head(tag, if (bytes.size <= 255) 6 else 7)
            if (bytes.size <= 255) out.write(bytes.size) else writeIntBE(bytes.size, 4)
            out.write(bytes)
        }

        fun bytes(tag: Int, data: ByteArray) {
            head(tag, 13)
            head(0, 0)
            int(0, data.size)
            out.write(data)
        }

        fun finish(): ByteArray = out.toByteArray()
    }

    private class TarsReader(private val data: ByteArray, private val maxPacket: Int = MAX_PACKET) {
        private var pos = 0
        fun done(): Boolean = pos == data.size

        fun take(size: Int): ByteArray {
            if (size < 0 || pos + size > data.size) throw IllegalArgumentException("eof")
            val b = data.copyOfRange(pos, pos + size)
            pos += size
            return b
        }

        fun head(): Pair<Int, Int> {
            val b = take(1)[0].toInt() and 0xFF
            val tag = if ((b shr 4) == 15) (take(1)[0].toInt() and 0xFF) else (b shr 4)
            return tag to (b and 15)
        }

        fun readInt(type: Int): Long {
            if (type == 12) return 0L
            if (type < 0 || type > 3) throw IllegalArgumentException("type")
            val b = take(1 shl type)
            var v = 0L
            for (x in b) v = (v shl 8) or (x.toLong() and 0xFF)
            if (type == 3) return v
            val bits = 8 * b.size
            if (bits < 64 && (v and (1L shl (bits - 1))) != 0L) v -= (1L shl bits)
            return v
        }

        fun size(max: Int = maxPacket): Int {
            val (tag, type) = head()
            val value = readInt(type)
            if (tag != 0 || value < 0 || value > max.toLong()) throw IllegalArgumentException("size")
            return value.toInt()
        }

        fun readString(type: Int): String {
            val size = when (type) {
                6 -> take(1)[0].toInt() and 0xFF
                7 -> {
                    val b = take(4)
                    ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or
                        ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)
                }
                else -> -1
            }
            if (size < 0 || size > MAX_STRING) throw IllegalArgumentException("string")
            return String(take(size), Charsets.UTF_8)
        }

        fun readBytes(type: Int): ByteArray {
            if (type != 13) throw IllegalArgumentException("bytes")
            val (tag, element) = head()
            if (tag != 0 || element != 0) throw IllegalArgumentException("bytes")
            return take(size())
        }

        fun skip(type: Int, depth: Int = 0) {
            if (depth > 32) throw IllegalArgumentException("depth")
            when {
                type <= 3 || type == 12 -> readInt(type)
                type == 4 || type == 5 -> take(if (type == 4) 4 else 8)
                type == 6 || type == 7 -> readString(type)
                type == 13 -> readBytes(type)
                type == 8 || type == 9 -> {
                    val count = size() * (if (type == 8) 2 else 1)
                    for (i in 0 until count) skip(head().second, depth + 1)
                }
                type == 10 -> {
                    while (!done()) {
                        val child = head().second
                        if (child == 11) return
                        skip(child, depth + 1)
                    }
                }
                else -> throw IllegalArgumentException("skip")
            }
        }
    }

    private fun encodeTokenRequest(streamName: String, huyaUA: String = "pc_exe&7000000&official"): ByteArray {
        val req = TarsWriter()
        req.head(0, 10); req.string(0, ""); req.string(1, streamName); req.int(2, 0)
        req.head(3, 10); req.int(0, 0); req.string(1, ""); req.string(2, ""); req.string(3, huyaUA)
        req.string(4, ""); req.int(5, 0); req.string(6, ""); req.string(7, "")
        req.head(0, 11); req.int(4, 66); req.head(0, 11)
        val payload = TarsWriter()
        payload.head(0, 8); payload.int(0, 1); payload.string(0, "tReq"); payload.bytes(1, req.finish())
        val packet = TarsWriter()
        packet.int(1, 3); packet.int(2, 0); packet.int(3, 0); packet.int(4, 1)
        packet.string(5, "liveui"); packet.string(6, "getCdnTokenInfoEx"); packet.bytes(7, payload.finish()); packet.int(8, 0)
        for (tag in intArrayOf(9, 10)) { packet.head(tag, 8); packet.int(0, 0) }
        val body = packet.finish()
        val out = ByteArrayOutputStream()
        out.write(((body.size + 4) ushr 24) and 0xFF)
        out.write(((body.size + 4) ushr 16) and 0xFF)
        out.write(((body.size + 4) ushr 8) and 0xFF)
        out.write((body.size + 4) and 0xFF)
        out.write(body)
        return out.toByteArray()
    }

    private fun decodeTokenResponse(bytes: ByteArray): String? {
        try {
            if (bytes.size < 4 || bytes.size > MAX_PACKET) return null
            val len = ((bytes[0].toInt() and 0xFF) shl 24) or ((bytes[1].toInt() and 0xFF) shl 16) or
                ((bytes[2].toInt() and 0xFF) shl 8) or (bytes[3].toInt() and 0xFF)
            if (len != bytes.size) return null
            val packet = TarsReader(bytes.copyOfRange(4, bytes.size))
            var payload: ByteArray? = null
            var version = 0L
            while (!packet.done()) {
                val (tag, type) = packet.head()
                when (tag) {
                    1 -> version = packet.readInt(type)
                    7 -> { if (payload != null) return null; payload = packet.readBytes(type) }
                    else -> packet.skip(type)
                }
            }
            if (version != 3L || payload == null) return null
            val map = TarsReader(payload)
            val first = map.head()
            if (first.first != 0 || first.second != 8) return null
            val count = map.size()
            var token: String? = null
            for (i in 0 until count) {
                val keyHead = map.head()
                if (keyHead.first != 0) return null
                val key = map.readString(keyHead.second)
                val valueHead = map.head()
                if (valueHead.first != 1) return null
                val value = map.readBytes(valueHead.second)
                if (key != "tRsp") continue
                if (token != null) return null
                val rsp = TarsReader(value)
                val structHead = rsp.head()
                if (structHead.first != 0 || structHead.second != 10) return null
                var ended = false
                while (!rsp.done()) {
                    val (field, fieldType) = rsp.head()
                    if (fieldType == 11) { ended = true; break }
                    if (field == 0) {
                        if (token != null) return null
                        token = rsp.readString(fieldType)
                    } else rsp.skip(fieldType)
                }
                if (!ended || !rsp.done()) return null
            }
            return if (map.done() && token != null) token else null
        } catch (_: Exception) {
            return null
        }
    }

    fun fetchToken(streamName: String): String? {
        return try {
            val body = encodeTokenRequest(streamName).toRequestBody("application/octet-stream".toMediaType())
            val request = Request.Builder().url("https://wup.huya.com")
                .header("User-Agent", DESKTOP_UA)
                .header("Referer", "https://www.huya.com/")
                .header("Content-Type", "application/octet-stream")
                .post(body).build()
            HttpSupport.client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                decodeTokenResponse(bytes)
            }
        } catch (_: Exception) { null }
    }
}
