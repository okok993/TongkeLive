package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class AutoAlignerTest {
    private fun synthetic(): List<Long> {
        val rnd = Random(42)
        val seq = ArrayList<Long>()
        var h = rnd.nextLong()
        repeat(40) { seq.add(h); h = java.lang.Long.rotateLeft(h, 1) xor rnd.nextLong() }
        return seq
    }

    @Test
    fun detectsPictureAheadByThreeSeconds() {
        val seq = synthetic()
        val step = 500L
        val start = 10_000L
        val pic = (0 until 24).map { AutoAligner.Sample(start + it * step, seq[it]) }
        // Commentary is 3 seconds behind: at sample i it shows picture's frame i-6.
        val com = (6 until 24).map { AutoAligner.Sample(start + it * step, seq[it - 6]) }
        val est = AutoAligner.estimate(pic, com, step, 10_000L)
        assertNotNull(est)
        assertEquals(3000L, est!!.pictureAheadMs)
        assertEquals(18, est.matches)
    }

    @Test
    fun detectsCommentaryAheadByOneAndHalfSeconds() {
        val seq = synthetic()
        val step = 500L
        val start = 0L
        val com = (0 until 24).map { AutoAligner.Sample(start + it * step, seq[it]) }
        val pic = (3 until 24).map { AutoAligner.Sample(start + it * step, seq[it - 3]) }
        val est = AutoAligner.estimate(pic, com, step, 10_000L)
        assertNotNull(est)
        assertEquals(-1500L, est!!.pictureAheadMs)
    }

    @Test
    fun alignedStreamsGiveZero() {
        val seq = synthetic()
        val step = 500L
        val pic = (0 until 20).map { AutoAligner.Sample(it * step, seq[it]) }
        val com = (0 until 20).map { AutoAligner.Sample(it * step + 20, seq[it]) }
        val est = AutoAligner.estimate(pic, com, step, 10_000L)
        assertNotNull(est)
        assertEquals(0L, est!!.pictureAheadMs)
    }

    @Test
    fun unrelatedContentIsRejected() {
        val rnd = Random(7)
        val step = 500L
        val pic = (0 until 20).map { AutoAligner.Sample(it * step, rnd.nextLong()) }
        val com = (0 until 20).map { AutoAligner.Sample(it * step, rnd.nextLong()) }
        val est = AutoAligner.estimate(pic, com, step, 10_000L)
        assertNull(est)
    }

    @Test
    fun mostlyStaticContentIsRejected() {
        val step = 500L
        val pic = (0 until 20).map { AutoAligner.Sample(it * step, if (it % 7 == 0) 0x5555L else 0x1111L) }
        val com = (0 until 20).map { AutoAligner.Sample(it * step, if (it % 7 == 0) 0x5555L else 0x1111L) }
        assertNull(AutoAligner.estimate(pic, com, step, 10_000L))
    }

    @Test
    fun hammingDistanceBasics() {
        assertEquals(0, AutoAligner.hamming(0b1010L, 0b1010L))
        assertEquals(1, AutoAligner.hamming(0b1010L, 0b1000L))
        assertEquals(64, AutoAligner.hamming(0L, -1L))
    }
}
