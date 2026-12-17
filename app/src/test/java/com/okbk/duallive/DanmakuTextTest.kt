package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Test

class DanmakuTextTest {
    @Test fun preservesLongMessage() {
        val text = "长弹幕🐳".repeat(120)
        assertEquals(text, text.toDanmakuText())
    }

    @Test fun replacesEachLineBreakWithOneSpace() {
        assertEquals("甲 乙 丙 丁 戊 己 庚", "甲\r\n乙\n丙\r丁\u0085戊\u2028己\u2029庚".toDanmakuText())
    }

    @Test fun capsByCodePointWithoutSplittingEmoji() {
        val prefix = "字".repeat(4095) + "🐳"
        assertEquals(prefix, (prefix + "尾").toDanmakuText())
        assertEquals("🐳".repeat(4096), "🐳".repeat(5000).toDanmakuText())
    }
}
