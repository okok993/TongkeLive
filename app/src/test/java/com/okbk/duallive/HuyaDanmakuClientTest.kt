package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class HuyaDanmakuClientTest {
    private fun tarsString(tag: Int, value: String): ByteArray {
        val b = value.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        out.write((tag shl 4) or if (b.size <= 255) 6 else 7)
        if (b.size <= 255) out.write(b.size) else { out.write(b.size ushr 24); out.write(b.size ushr 16); out.write(b.size ushr 8); out.write(b.size) }
        out.write(b)
        return out.toByteArray()
    }

    @Test
    fun parsesChatPushBody() {
        // body: field 0 = user struct { field 2 = nickname }, field 3 = text
        val body = ByteArrayOutputStream().apply {
            write(0x0A) // tag 0, struct
            write(tarsString(2, "测试观众"))
            write(0x0B) // end struct
            write(tarsString(3, "虎牙你好"))
        }.toByteArray()
        println("bodyHex=" + body.joinToString("") { "%02x".format(it) })
        val msg = HuyaDanmakuClient.parseChatBody(body, 9L, 5678L)
        assertEquals("虎牙你好", msg?.text)
        assertEquals("测试观众", msg?.userName)
        assertEquals(5678L, msg?.timestampMs)
        assertNull(HuyaDanmakuClient.parseChatBody(byteArrayOf(0x0B), 1L, 1L))
    }

    @Test
    fun connectsAndReceivesChatFromHuyaRoom() {
        // Regression guard: a registered but silent socket is a failure (the wsapi server only keeps
        // pushing chat when the client negotiates permessage-deflate and sends the right heartbeat).
        // Chat payload parsing is covered deterministically by parsesChatPushBody.
        val rooms = listOf(189201L to 1724691L, 257085L to 2368274334L, 441195L to 17363578L, 775178L to 1199533993543L, 152684L to 1199560888996L)
        val report = StringBuilder()
        var receivedChat = false
        for ((room, presenter) in rooms) {
            val statuses = CopyOnWriteArrayList<String>()
            val messages = CopyOnWriteArrayList<DanmakuMessage>()
            val client = HuyaDanmakuClient(room, presenter, { m -> messages.add(m) }, { s -> statuses.add(s) })
            try {
                client.connect()
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
                while (System.nanoTime() < deadline && messages.isEmpty()) Thread.sleep(150)
                report.append("room=").append(room).append(" statuses=").append(statuses)
                    .append(" messages=").append(messages.take(2).map { (it.userName ?: "") + ": " + it.text })
                    .append("\n")
                if (messages.isNotEmpty()) { receivedChat = true; break }
            } finally { client.disconnect() }
        }
        println(report.toString())
        assertTrue("虎牙弹幕连接后未收到任何聊天消息:\n" + report, receivedChat)
    }
}
