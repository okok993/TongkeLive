package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure danmaku settings helpers (keyword blocking, density sampling,
 * lane limits, speed labels). No Android or Compose types are involved.
 */
class DanmakuFilterTest {

    private fun msg(id: Long, text: String, ts: Long = 1_700_000_000_000L + id) =
        DanmakuMessage(id = id, text = text, userName = "u$id", colorArgb = -1, timestampMs = ts)

    // ---------- parseBlockKeywords ----------

    @Test fun emptyRawGivesNoKeywords() {
        assertEquals(emptyList<String>(), DanmakuFilter.parseBlockKeywords(""))
        assertEquals(emptyList<String>(), DanmakuFilter.parseBlockKeywords("   "))
    }

    @Test fun onlySeparatorsGivesNoKeywords() {
        assertEquals(emptyList<String>(), DanmakuFilter.parseBlockKeywords(" , ，、 ; ； \t\n "))
    }

    @Test fun splitsOnEverySupportedSeparator() {
        assertEquals(
            listOf("广告", "加群", "刷屏", "666"),
            DanmakuFilter.parseBlockKeywords("广告 加群,刷屏，666")
        )
        assertEquals(
            listOf("a", "b", "c", "d"),
            DanmakuFilter.parseBlockKeywords("a;b；c、d")
        )
        assertEquals(
            listOf("x", "y"),
            DanmakuFilter.parseBlockKeywords("x\t\ny")
        )
    }

    @Test fun trimsLowercasesAndDeduplicates() {
        assertEquals(
            listOf("abc", "def"),
            DanmakuFilter.parseBlockKeywords("  ABC , abc ,  Def ,DEF ")
        )
    }

    @Test fun singleKeywordKeptAsIs() {
        assertEquals(listOf("明显"), DanmakuFilter.parseBlockKeywords("明显"))
    }

    // ---------- density ----------

    @Test fun fullDensityWithoutKeywordsReturnsSameList() {
        val list = listOf(msg(1, "a"), msg(2, "b"))
        assertSame(list, DanmakuFilter.filter(list, 1f, ""))
        assertSame(list, DanmakuFilter.filter(list, 1.5f, "   "))
    }

    @Test fun densityBucketIsStableAndInRange() {
        for (id in 1L..500L) {
            val m = msg(id, "t$id")
            val b1 = DanmakuFilter.densityBucket(m)
            val b2 = DanmakuFilter.densityBucket(m)
            assertEquals("bucket must be deterministic", b1, b2)
            assertTrue("bucket in 0..9999 but was $b1", b1 in 0..9999)
        }
    }

    @Test fun lowDensityKeepsRoughlyTheRequestedRatio() {
        val list = (1L..4000L).map { msg(it, "弹幕$it") }
        val half = DanmakuFilter.filter(list, 0.5f, "")
        val ratio = half.size.toDouble() / list.size
        assertTrue("50% density kept ${half.size}/${list.size}", ratio in 0.45..0.55)

        val tenth = DanmakuFilter.filter(list, 0.10f, "")
        val ratio10 = tenth.size.toDouble() / list.size
        assertTrue("10% density kept ${tenth.size}/${list.size}", ratio10 in 0.07..0.13)
        assertTrue("10% density must still keep something", tenth.isNotEmpty())
    }

    @Test fun densitySamplingIsStableAcrossCalls() {
        val list = (1L..1000L).map { msg(it, "弹幕$it") }
        val first = DanmakuFilter.filter(list, 0.3f, "")
        val second = DanmakuFilter.filter(list, 0.3f, "")
        assertEquals(first.map { it.id }, second.map { it.id })
    }

    @Test fun densityIsClampedAndMonotonic() {
        val list = (1L..2000L).map { msg(it, "弹幕$it") }
        val below = DanmakuFilter.filter(list, 0f, "").size
        val at10 = DanmakuFilter.filter(list, 0.10f, "").size
        val at50 = DanmakuFilter.filter(list, 0.50f, "").size
        val at100 = DanmakuFilter.filter(list, 1f, "").size
        val above = DanmakuFilter.filter(list, 2f, "").size
        assertEquals("below range clamps to 10%", at10, below)
        assertEquals("above range clamps to 100%", at100, above)
        assertTrue("monotonic: $at10 <= $at50 <= $at100", at10 <= at50 && at50 <= at100)
    }

    // ---------- keywords ----------

    @Test fun keywordHitIsHiddenAndOthersKept() {
        val list = listOf(msg(1, "666 太强了"), msg(2, "这波可以"), msg(3, "广告 加群"))
        val kept = DanmakuFilter.filter(list, 1f, "666 广告")
        assertEquals(listOf(2L), kept.map { it.id })
    }

    @Test fun keywordMatchIsCaseInsensitiveAndSubstring() {
        val list = listOf(msg(1, "GG WP"), msg(2, "good game"))
        assertEquals(listOf(2L), DanmakuFilter.filter(list, 1f, "gg").map { it.id })
    }

    @Test fun emptyKeywordListKeepsEverything() {
        val list = listOf(msg(1, "a"), msg(2, "b"))
        assertEquals(2, DanmakuFilter.filter(list, 1f, "").size)
        assertEquals(2, DanmakuFilter.filter(list, 1f, " , 、 ").size)
    }

    @Test fun isVisibleCombinesDensityAndKeywords() {
        val m = msg(7, "刷屏 666")
        assertFalse(DanmakuFilter.isVisible(m, 1f, listOf("666")))
        assertTrue(DanmakuFilter.isVisible(m, 1f, listOf("不存在")))
        // density below 1 may drop it; whatever the bucket, a keyword hit always drops it
        assertFalse(DanmakuFilter.isVisible(m, 0.5f, listOf("刷屏")))
    }

    // ---------- lanes / duration / labels ----------

    @Test fun effectiveLaneCountBoundaries() {
        assertEquals(1, DanmakuFilter.effectiveLaneCount(0, 0))
        assertEquals(1, DanmakuFilter.effectiveLaneCount(-3, 0))
        assertEquals(5, DanmakuFilter.effectiveLaneCount(5, 0))
        assertEquals(3, DanmakuFilter.effectiveLaneCount(5, 3))
        assertEquals(2, DanmakuFilter.effectiveLaneCount(2, 8))
        assertEquals(8, DanmakuFilter.effectiveLaneCount(20, 20))
        assertEquals(10, DanmakuFilter.effectiveLaneCount(10, -1))
    }

    @Test fun baseDurationMsIsCapped() {
        assertEquals(8000L, DanmakuFilter.baseDurationMs(0))
        assertEquals(8000L + 10 * 85L, DanmakuFilter.baseDurationMs(10))
        assertEquals(8000L + 40 * 85L, DanmakuFilter.baseDurationMs(40))
        assertEquals(8000L + 40 * 85L, DanmakuFilter.baseDurationMs(120))
    }

    @Test fun speedLabelCoversEveryStep() {
        assertEquals("慢 0.5×", DanmakuFilter.speedLabel(0.5f))
        assertEquals("较慢 0.75×", DanmakuFilter.speedLabel(0.75f))
        assertEquals("中 1.0×", DanmakuFilter.speedLabel(1.0f))
        assertEquals("较快 1.25×", DanmakuFilter.speedLabel(1.25f))
        assertEquals("快 1.5×", DanmakuFilter.speedLabel(1.5f))
        assertEquals("极快 2.0×", DanmakuFilter.speedLabel(2.0f))
    }

    @Test fun speedLabelClampsOutOfRangeValues() {
        assertEquals("慢 0.5×", DanmakuFilter.speedLabel(0.1f))
        assertEquals("极快 2.0×", DanmakuFilter.speedLabel(5f))
        assertEquals("中 1.0×", DanmakuFilter.speedLabel(1.04f))
    }
}
