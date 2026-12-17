package com.okbk.duallive

/**
 * Pure Kotlin port of the public a_bogus query signer used by the Douyin web live page.
 * Algorithm reference: ihmily/DouyinLiveRecorder (GPL-3.0) public src/ab_sign.py, itself a port of the web JS.
 * This file is an independent Kotlin re-implementation for interoperability; signatures can expire or change.
 */
internal object Sm3Hash {
    private val IV = intArrayOf(
        0x7380166f, 0x4914b2b9, 0x172442d7, 0xDA8A0600.toInt(), 0xA96F30BC.toInt(), 0x163138AA, 0xE38DEE4D.toInt(), 0xB0FB0E4E.toInt()
    )

    private fun p0(x: Int): Int = x xor Integer.rotateLeft(x, 9) xor Integer.rotateLeft(x, 17)
    private fun p1(x: Int): Int = x xor Integer.rotateLeft(x, 15) xor Integer.rotateLeft(x, 23)
    private fun ff(j: Int, x: Int, y: Int, z: Int): Int = if (j < 16) x xor y xor z else (x and y) or (x and z) or (y and z)
    private fun gg(j: Int, x: Int, y: Int, z: Int): Int = if (j < 16) x xor y xor z else (x and y) or (x.inv() and z)

    fun hash(data: ByteArray): ByteArray {
        val bitLen = data.size.toLong() * 8L
        val padLen = (56 - (data.size + 1) % 64 + 64) % 64
        val msg = ByteArray(data.size + 1 + padLen + 8)
        System.arraycopy(data, 0, msg, 0, data.size)
        msg[data.size] = 0x80.toByte()
        for (i in 0 until 8) {
            msg[msg.size - 1 - i] = ((bitLen ushr (8 * i)) and 0xFFL).toByte()
        }
        val v = IV.copyOf()
        val w = IntArray(68)
        val w1 = IntArray(64)
        var off = 0
        while (off < msg.size) {
            for (i in 0 until 16) {
                val p = off + i * 4
                w[i] = ((msg[p].toInt() and 0xFF) shl 24) or ((msg[p + 1].toInt() and 0xFF) shl 16) or
                    ((msg[p + 2].toInt() and 0xFF) shl 8) or (msg[p + 3].toInt() and 0xFF)
            }
            for (j in 16 until 68) {
                w[j] = p1(w[j - 16] xor w[j - 9] xor Integer.rotateLeft(w[j - 3], 15)) xor
                    Integer.rotateLeft(w[j - 13], 7) xor w[j - 6]
            }
            for (j in 0 until 64) w1[j] = w[j] xor w[j + 4]
            var a = v[0]; var b = v[1]; var c = v[2]; var d = v[3]
            var e = v[4]; var f = v[5]; var g = v[6]; var h = v[7]
            for (j in 0 until 64) {
                val tj = if (j < 16) 0x79cc4519 else 0x7a879d8a
                val a12 = Integer.rotateLeft(a, 12)
                val ss1 = Integer.rotateLeft(a12 + e + Integer.rotateLeft(tj, j), 7)
                val ss2 = ss1 xor a12
                val tt1 = ff(j, a, b, c) + d + ss2 + w1[j]
                val tt2 = gg(j, e, f, g) + h + ss1 + w[j]
                d = c
                c = Integer.rotateLeft(b, 9)
                b = a
                a = tt1
                h = g
                g = Integer.rotateLeft(f, 19)
                f = e
                e = tt2 xor Integer.rotateLeft(tt2, 9) xor Integer.rotateLeft(tt2, 17)
            }
            v[0] = v[0] xor a; v[1] = v[1] xor b; v[2] = v[2] xor c; v[3] = v[3] xor d
            v[4] = v[4] xor e; v[5] = v[5] xor f; v[6] = v[6] xor g; v[7] = v[7] xor h
            off += 64
        }
        val out = ByteArray(32)
        for (i in 0 until 8) {
            out[i * 4] = (v[i] ushr 24).toByte()
            out[i * 4 + 1] = (v[i] ushr 16).toByte()
            out[i * 4 + 2] = (v[i] ushr 8).toByte()
            out[i * 4 + 3] = v[i].toByte()
        }
        return out
    }

    fun hash(text: String): ByteArray = hash(text.toByteArray(Charsets.UTF_8))
}

object BogusSigner {
    private const val TABLE_S3 = "ckdp1h4ZKsUB80/Mfvw36XIgR25+WQAlEi7NLboqYTOPuzmFjJnryx9HVGDaStCe"
    private const val TABLE_S4 = "Dkdpgh2ZmsQB80/MfvV36XI1R45-WUAlEixNLwoqYTOPuzKFjJnry79HbGcaStCe"

    private fun rc4Encrypt(plaintext: String, key: String): String {
        val s = IntArray(256) { it }
        var j = 0
        for (i in 0 until 256) {
            j = (j + s[i] + key[i % key.length].code) % 256
            val t = s[i]; s[i] = s[j]; s[j] = t
        }
        var i = 0; j = 0
        val sb = StringBuilder(plaintext.length)
        for (ch in plaintext) {
            i = (i + 1) % 256
            j = (j + s[i]) % 256
            val t = s[i]; s[i] = s[j]; s[j] = t
            sb.append((s[(s[i] + s[j]) % 256] xor ch.code).toChar())
        }
        return sb.toString()
    }

    private fun resultEncrypt(longStr: String, table: String): String {
        val masks = intArrayOf(16515072, 258048, 4032, 63)
        val shifts = intArrayOf(18, 12, 6, 0)
        val sb = StringBuilder()
        val total = Math.ceil(longStr.length / 3.0 * 4.0).toInt()
        for (i in 0 until total) {
            val round = i / 4
            val pos = round * 3
            val c1 = if (pos < longStr.length) longStr[pos].code else 0
            val c2 = if (pos + 1 < longStr.length) longStr[pos + 1].code else 0
            val c3 = if (pos + 2 < longStr.length) longStr[pos + 2].code else 0
            val longInt = (c1 shl 16) or (c2 shl 8) or c3
            val idx = i % 4
            sb.append(table[(longInt and masks[idx]) shr shifts[idx]])
        }
        return sb.toString()
    }

    private fun generRandom(randomNum: Int, option: IntArray): IntArray {
        val byte1 = randomNum and 255
        val byte2 = (randomNum shr 8) and 255
        return intArrayOf(
            (byte1 and 170) or (option[0] and 85),
            (byte1 and 85) or (option[0] and 170),
            (byte2 and 170) or (option[1] and 85),
            (byte2 and 85) or (option[1] and 170)
        )
    }

    private fun randomStr(): String {
        val out = ArrayList<Int>(12)
        out.addAll(generRandom((0.123456789 * 10000).toInt(), intArrayOf(3, 45)).toList())
        out.addAll(generRandom((0.987654321 * 10000).toInt(), intArrayOf(1, 0)).toList())
        out.addAll(generRandom((0.555555555 * 10000).toInt(), intArrayOf(1, 5)).toList())
        return String(out.map { it.toChar() }.toCharArray())
    }

    private fun bytes4(num: Long): IntArray = intArrayOf(
        ((num shr 24) and 255).toInt(), ((num shr 16) and 255).toInt(),
        ((num shr 8) and 255).toInt(), (num and 255).toInt()
    )

    private fun generateRc4BbStr(urlSearchParams: String, userAgent: String, windowEnvStr: String, suffix: String = "cus"): String {
        val urlList = Sm3Hash.hash(Sm3Hash.hash((urlSearchParams + suffix).toByteArray(Charsets.UTF_8)))
        val cus = Sm3Hash.hash(Sm3Hash.hash(suffix.toByteArray(Charsets.UTF_8)))
        val uaKey = String(charArrayOf(0.toChar(), 1.toChar(), 14.toChar()))
        val uaEnc = resultEncrypt(rc4Encrypt(userAgent, uaKey), TABLE_S3)
        val ua = Sm3Hash.hash(uaEnc.toByteArray(Charsets.UTF_8))

        val startTime = System.currentTimeMillis()
        val endTime = startTime + 100
        val b = IntArray(73)
        b[8] = 3
        b[16] = 0
        b[18] = 44
        val startBytes = bytes4(startTime)
        for (i in 0 until 4) b[20 + i] = startBytes[i]
        b[24] = ((startTime ushr 32) and 255).toInt()
        b[25] = ((startTime ushr 40) and 255).toInt()

        val arguments = intArrayOf(0, 1, 14)
        val arg0 = bytes4(arguments[0].toLong())
        for (i in 0 until 4) b[26 + i] = arg0[i]
        b[30] = (arguments[1] shr 8) and 255
        b[31] = arguments[1] and 255
        val arg1 = bytes4(arguments[1].toLong())
        b[32] = arg1[0]; b[33] = arg1[1]
        val arg2 = bytes4(arguments[2].toLong())
        for (i in 0 until 4) b[34 + i] = arg2[i]

        b[38] = urlList[21].toInt() and 255
        b[39] = urlList[22].toInt() and 255
        b[40] = cus[21].toInt() and 255
        b[41] = cus[22].toInt() and 255
        b[42] = ua[23].toInt() and 255
        b[43] = ua[24].toInt() and 255

        val endBytes = bytes4(endTime)
        for (i in 0 until 4) b[44 + i] = endBytes[i]
        b[48] = b[8]
        b[49] = ((endTime ushr 32) and 255).toInt()
        b[50] = ((endTime ushr 40) and 255).toInt()

        val pageId = 110624
        val aid = 6383
        b[51] = pageId
        val pageBytes = bytes4(pageId.toLong())
        for (i in 0 until 4) b[52 + i] = pageBytes[i]
        b[56] = aid
        b[57] = aid and 255
        b[58] = (aid shr 8) and 255
        b[59] = (aid shr 16) and 255
        b[60] = (aid shr 24) and 255

        val windowEnvList = IntArray(windowEnvStr.length) { windowEnvStr[it].code }
        b[64] = windowEnvList.size
        b[65] = b[64] and 255
        b[66] = (b[64] shr 8) and 255
        b[69] = 0; b[70] = 0; b[71] = 0

        var checksum = 0
        for (idx in intArrayOf(18,20,26,30,38,40,42,21,27,31,35,39,41,43,22,28,32,36,23,29,33,37,44,45,46,47,48,49,50,24,25,52,53,54,55,57,58,59,60,65,66,70,71)) checksum = checksum xor b[idx]
        b[72] = checksum

        val bb = intArrayOf(
            18,20,52,26,30,34,58,38,40,53,42,21,27,54,55,31,35,57,39,41,43,22,28,32,60,36,23,29,33,37,
            44,45,59,46,47,48,49,50,24,25,65,66,70,71
        ).map { b[it] }.toMutableList()
        bb.addAll(windowEnvList.toList())
        bb.add(b[72])
        val raw = String(bb.map { it.toChar() }.toCharArray())
        return rc4Encrypt(raw, "y")
    }

    fun sign(urlSearchParams: String, userAgent: String): String {
        val windowEnv = "1920|1080|1920|1040|0|30|0|0|1872|92|1920|1040|1857|92|1|24|Win32"
        return resultEncrypt(randomStr() + generateRc4BbStr(urlSearchParams, userAgent, windowEnv), TABLE_S4) + "="
    }
}
