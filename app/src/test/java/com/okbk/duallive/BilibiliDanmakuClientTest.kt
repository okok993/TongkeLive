package com.okbk.duallive

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class BilibiliDanmakuClientTest {
    @Test
    fun connectsAuthenticatesAndReceivesFrames() {
        val statuses = CopyOnWriteArrayList<String>()
        val messages = CopyOnWriteArrayList<DanmakuMessage>()
        val debug = CopyOnWriteArrayList<String>()
        val client = BilibiliDanmakuClient(545068L, { msg ->
            messages.add(msg)
        }, { status -> statuses.add(status) }, { line -> if (debug.size < 80) debug.add(line) })
        try {
            client.connect()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
            while (System.nanoTime() < deadline) {
                if (statuses.contains("弹幕已连接") && debug.any { it.startsWith("frame") }) break
                Thread.sleep(200)
            }
            // Give the busy room a short extra window to deliver DANMU_MSG frames.
            if (messages.isEmpty()) Thread.sleep(2000)
            println("statuses=" + statuses)
            println("messages=" + messages.take(5).map { (it.userName ?: "") + ": " + it.text })
            println("debug=" + debug.take(12))
            assertTrue("没有完成弹幕握手, statuses=" + statuses, statuses.contains("弹幕已连接"))
            assertTrue("没有收到弹幕数据帧, debug=" + debug, debug.any { it.startsWith("frame") })
            assertTrue("收到消息但文本为空", messages.all { it.text.isNotBlank() })
        } finally {
            client.disconnect()
        }
    }
}
