package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class DouyuDanmakuClientTest {
    @Test
    fun parsesSttChatPayloadAndEscapes() {
        val msg = DouyuDanmakuClient.parseChat("type@=chatmsg/nn@=测试@A用户/txt@=你好@S世界/", 7L, 1234L)
        assertEquals("你好/世界", msg?.text)
        assertEquals("测试@用户", msg?.userName)
        assertEquals(1234L, msg?.timestampMs)
        assertNull(DouyuDanmakuClient.parseChat("type@=uenter/nn@=观众/", 1L, 1L))
        assertNull(DouyuDanmakuClient.parseChat("type@=chatmsg/txt@=/nn@=x/", 1L, 1L))
    }

    @Test
    fun connectsAndReceivesFramesFromDouyuRoom() {
        // Live chat volume varies by time of day; assert the anonymous handshake and incoming frames.
        // Chat payload parsing itself is covered deterministically by parsesSttChatPayloadAndEscapes.
        val rooms = listOf(9999L, 288016L, 6657L, 566837L)
        val report = StringBuilder()
        var connected = false
        for (room in rooms) {
            val statuses = CopyOnWriteArrayList<String>()
            val messages = CopyOnWriteArrayList<DanmakuMessage>()
            val debug = CopyOnWriteArrayList<String>()
            val client = DouyuDanmakuClient(room, { m -> messages.add(m) }, { s -> statuses.add(s) }, { d -> if (debug.size < 30) debug.add(d) })
            try {
                client.connect()
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12)
                while (System.nanoTime() < deadline && !statuses.contains("弹幕已连接")) Thread.sleep(150)
                report.append("room=").append(room).append(" statuses=").append(statuses)
                    .append(" messages=").append(messages.take(2).map { (it.userName ?: "") + ": " + it.text })
                    .append(" debug=").append(debug.take(8)).append("\n")
                if (statuses.contains("弹幕已连接")) { connected = true; break }
            } finally { client.disconnect() }
        }
        println(report.toString())
        assertTrue("斗鱼弹幕未能建立连接:\n" + report, connected)
    }
}
