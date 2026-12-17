package com.okbk.duallive

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StreamResolverTest {
    @Test
    fun directStreamIsPassedThrough() = runBlocking {
        val url = "https://example.com/live/master.m3u8?token=abc"
        val r = StreamResolver.resolve(url)
        assertEquals(url, r.url)
        assertEquals("直链", r.sourceLabel)
        assertEquals(Platform.DIRECT, r.platform)
    }

    @Test
    fun rtmpIsRejectedWithClearMessage() = runBlocking {
        try {
            StreamResolver.resolve("rtmp://example.com/live/stream")
            fail("RTMP should be rejected")
        } catch (e: StreamResolveException) {
            assertTrue(e.message!!.contains("RTMP"))
        }
    }

    @Test
    fun garbageInputIsRejected() = runBlocking {
        try {
            StreamResolver.resolve("hello world")
            fail("garbage should be rejected")
        } catch (e: StreamResolveException) {
            assertTrue(e.message!!.contains("直播"))
        }
    }

    @Test
    fun bilibiliRoomNumberResolvesToPlayableUrl() = runBlocking {
        val r = StreamResolver.resolve("6")
        println("resolved: " + r.sourceLabel + " | " + r.title + " | " + r.url.take(90))
        assertTrue(r.url.startsWith("http://") || r.url.startsWith("https://"))
        assertTrue(r.sourceLabel.startsWith("哔哩哔哩"))
        assertTrue(r.url.contains(".m3u8") || r.url.contains(".flv"))
        assertEquals(Platform.BILIBILI, r.platform)
        assertEquals(7734200L, r.danmakuRoomId)
    }

    @Test
    fun bilibiliRoomLinkResolves() = runBlocking {
        val r = StreamResolver.resolve("https://live.bilibili.com/6?spm_id_from=333.1007")
        assertTrue(r.sourceLabel.startsWith("哔哩哔哩"))
        assertTrue(r.url.contains(".m3u8") || r.url.contains(".flv"))
    }

    @Test
    fun douyuRoomLinkResolvesToFlv() = runBlocking {
        val r = StreamResolver.resolve("https://www.douyu.com/6657")
        println("douyu: " + r.sourceLabel + " | " + r.title + " | " + r.url.take(120))
        assertEquals(Platform.DOUYU, r.platform)
        assertTrue(r.sourceLabel.startsWith("斗鱼"))
        assertTrue(r.url.startsWith("http"))
        assertTrue(r.url.contains(".flv"))
    }

    @Test
    fun douyuPrefixResolves() = runBlocking {
        val r = StreamResolver.resolve("douyu:6657")
        assertEquals(Platform.DOUYU, r.platform)
        assertTrue(r.url.contains(".flv"))
    }

    @Test
    fun huyaRoomLinkResolvesToHlsOrFlv() = runBlocking {
        val r = StreamResolver.resolve("https://www.huya.com/660000")
        println("huya: " + r.sourceLabel + " | " + r.title + " | " + r.url)
        assertEquals(Platform.HUYA, r.platform)
        assertTrue(r.sourceLabel.startsWith("虎牙"))
        assertTrue(r.url.contains(".m3u8") || r.url.contains(".flv"))
    }

    @Test
    fun huyaPrefixResolves() = runBlocking {
        val r = StreamResolver.resolve("huya:880214")
        println("huya880214: " + r.url)
        assertEquals(Platform.HUYA, r.platform)
        assertTrue(r.url.contains(".m3u8") || r.url.contains(".flv"))
    }

    @Test
    fun douyinRoomLinkResolvesToHls() = runBlocking {
        val r = StreamResolver.resolve("https://live.douyin.com/80017709309")
        println("douyin: " + r.sourceLabel + " | " + r.title + " | " + r.url.take(120))
        assertEquals(Platform.DOUYIN, r.platform)
        assertTrue(r.sourceLabel.startsWith("抖音"))
        assertTrue(r.url.contains(".m3u8") || r.url.contains(".flv"))
    }

    @Test
    fun douyinPrefixResolves() = runBlocking {
        val r = StreamResolver.resolve("douyin:80017709309")
        assertEquals(Platform.DOUYIN, r.platform)
        assertTrue(r.url.contains(".m3u8") || r.url.contains(".flv"))
    }
}
