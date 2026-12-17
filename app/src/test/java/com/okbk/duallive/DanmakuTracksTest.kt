package com.okbk.duallive

import org.junit.Assert.*
import org.junit.Test

class DanmakuTracksTest {
    private val tracks = DanmakuTracks()
    private var measured = 0
    private fun msg(id: Int, text: String = "短") = DanmakuMessage(id.toLong(), text, null, -1, System.currentTimeMillis())
    private fun frame(ms: Int, batch: List<DanmakuMessage>, lanes: Int = 2, speed: Float = 1f, block: String = "") =
        tracks.frame(batch, ms * 1_000_000L, 800f, lanes, 20f, speed, 1f, block) { measured++; it.length * 10f }

    @Test fun evictionNeverMovesOrDropsActiveMessages() {
        frame(0, listOf(msg(1), msg(2)))
        repeat(400) { i ->
            val batch = (i+3..i+102).map { msg(it) }
            val second = frame((i+1)*16, batch).single { it.message.id == 2L }
            assertEquals(1, second.lane)
            assertEquals(800.0 - (i+1)*1.6, second.x, .001)
        }
    }
    @Test fun longTailLeavesBeforeRemovalAndLayoutMeasuredOnce() {
        val batch = listOf(msg(1, "字".repeat(120)))
        for (i in 0 until 400) assertEquals(1, frame(i*50, batch).size)
        assertTrue(frame(20000, batch).isEmpty())
        assertEquals(1, measured)
    }
    @Test fun speedChangesAndDuplicateFramesDoNotTeleport() {
        val batch = listOf(msg(1))
        frame(0, batch)
        assertEquals(795.0, frame(50, batch).first().x, .001)
        assertEquals(795.0, frame(50, batch, speed=2f).first().x, .001)
        assertEquals(785.0, frame(100, batch, speed=2f).first().x, .001)
        assertEquals(781.0, frame(10100, batch, speed=.5f).first().x, .001)
    }
    @Test fun longerFollowerNeverCatchesUp() {
        val batch = listOf(msg(1),msg(2,"字".repeat(100)))
        for (i in 0..160) {
            val items = frame(i*50, batch, 1)
            if (i>=6) {
                assertEquals(2, items.size)
                assertTrue(items[1].x >= items[0].x + items[0].width + 20)
            }
        }
    }
    @Test fun blockListRemovesActiveAndWaitingWithoutReplay() {
        val batch = listOf(msg(1),msg(2))
        frame(0,batch,1)
        assertTrue(frame(20,batch,1,block="短").isEmpty())
        assertTrue(frame(40,batch,1).isEmpty())
    }
}
