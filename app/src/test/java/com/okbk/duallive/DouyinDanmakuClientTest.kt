package com.okbk.duallive

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class DouyinDanmakuClientTest {
    @Test
    fun receivesChatFromDouyinRoom() {
        val statuses = CopyOnWriteArrayList<String>()
        val messages = CopyOnWriteArrayList<DanmakuMessage>()
        val debug = CopyOnWriteArrayList<String>()
        val latch = CountDownLatch(1)
        val client = DouyinDanmakuClient("80017709309", { m -> messages.add(m); latch.countDown() }, { s -> statuses.add(s) }, { d -> if (debug.size < 60) debug.add(d) })
        try {
            client.connect()
            latch.await(30, TimeUnit.SECONDS)
            println("statuses=" + statuses)
            println("messages=" + messages.take(6).map { (it.userName ?: "") + ": " + it.text })
            println("debug=" + debug)
            assertTrue("statuses=" + statuses + " debug=" + debug, statuses.contains("弹幕已连接"))
            assertTrue("没有收到抖音弹幕, statuses=" + statuses + " debug=" + debug, messages.isNotEmpty())
            assertTrue(messages.first().text.isNotBlank())
        } finally { client.disconnect() }
    }
}
