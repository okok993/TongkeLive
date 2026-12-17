package com.okbk.duallive

import java.security.MessageDigest
import java.util.Random

/**
 * Compact local handshake signer for Douyin's webcast WebSocket, ported from jwwsjlm/douyinLive (MIT)
 * as documented in Fy1Sync's douyinSigner.ts. Used only for anonymous viewer connections.
 */
object DouyinSigner {
    private const val ALPHABET = "Dkdpgh4ZKsQB80/Mfvw36XI1R25+WUAlEi7NLboqYTOPuzmFjJnryx9HVGcaStCe"
    private val EMPTY: ByteArray = md5(ByteArray(0))
    private val random = Random()
    private var counter = 0

    private fun md5(data: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(data)
    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
    private fun hexToBytes(text: String): ByteArray = ByteArray(text.length / 2) { i -> text.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    private fun randomByteExcluding255(): Int {
        while (true) { val v = random.nextInt(256); if (v != 255) return v }
    }

    private fun signingStub(roomId: String, userUniqueId: String): String {
        val text = "live_id=1,aid=6383,version_code=180800,webcast_sdk_version=1.0.15,room_id=" + roomId +
            ",sub_room_id=,sub_channel_id=,did_rule=3,user_unique_id=" + userUniqueId +
            ",device_platform=web,device_type=,ac=,identity=audience"
        return hex(md5(text.toByteArray(Charsets.UTF_8)))
    }

    @Synchronized
    fun sign(roomId: String, userUniqueId: String): String {
        val stub = signingStub(roomId, userUniqueId)
        val digest = md5(hexToBytes(stub))
        val flag = random.nextInt(256) and 1
        counter = (counter + 1) and 63
        val payloadRandom = randomByteExcluding255()
        val keyRandom = randomByteExcluding255()
        val payload = IntArray(10)
        payload[0] = counter and 63
        payload[1] = 0
        payload[2] = 1
        payload[3] = 14
        payload[4] = EMPTY[14].toInt() and 255
        payload[5] = EMPTY[15].toInt() and 255
        payload[6] = digest[14].toInt() and 255
        payload[7] = digest[15].toInt() and 255
        payload[8] = payloadRandom
        payload[9] = 0
        for (i in 0 until 9) payload[9] = payload[9] xor payload[i]

        val state = IntArray(256) { it }
        var j = 0
        for (i in 0 until 256) {
            j = (j + state[i] + keyRandom) and 255
            val tmp = state[i]; state[i] = state[j]; state[j] = tmp
        }
        val result = IntArray(2 + payload.size)
        result[0] = 64 or (if (flag != 0) 16 else 0)
        result[1] = keyRandom
        for (i in payload.indices) result[2 + i] = payload[i]
        var i = 0
        j = 0
        for (index in 2 until result.size) {
            i = (i + 1) and 255
            j = (j + state[i]) and 255
            val tmp = state[i]; state[i] = state[j]; state[j] = tmp
            result[index] = result[index] xor state[(state[i] + state[j]) and 255]
        }
        val sb = StringBuilder()
        var off = 0
        while (off < result.size) {
            val b0 = result[off] and 255
            val b1 = if (off + 1 < result.size) result[off + 1] and 255 else 0
            val b2 = if (off + 2 < result.size) result[off + 2] and 255 else 0
            val value = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(ALPHABET[(value ushr 18) and 63])
            sb.append(ALPHABET[(value ushr 12) and 63])
            sb.append(ALPHABET[(value ushr 6) and 63])
            sb.append(ALPHABET[value and 63])
            off += 3
        }
        return sb.toString()
    }
}
