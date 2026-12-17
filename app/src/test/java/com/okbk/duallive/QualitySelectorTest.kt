package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualitySelectorTest {
    private val qs = listOf(
        StreamQuality("4000", "蓝光4M"),
        StreamQuality("2000", "超清"),
        StreamQuality("500", "流畅")
    )

    @Test fun autoPicksHighest() = assertEquals("4000", QualitySelector.pick(qs, null, "AUTO")?.id)
    @Test fun mediumPicksMiddle() = assertEquals("2000", QualitySelector.pick(qs, null, "MEDIUM")?.id)
    @Test fun lowPicksLowest() = assertEquals("500", QualitySelector.pick(qs, null, "LOW")?.id)
    @Test fun explicitChoiceWins() = assertEquals("500", QualitySelector.pick(qs, "500", "AUTO")?.id)
    @Test fun disabledQualityIsSkipped() {
        val mixed = listOf(StreamQuality("10000", "原画", "需登录", false), StreamQuality("250", "超清", "当前可用", true))
        assertEquals("250", QualitySelector.pick(mixed, "10000", "AUTO")?.id)
        assertEquals("250", QualitySelector.pick(mixed, null, "AUTO")?.id)
    }
    @Test fun emptyListReturnsNull() = assertNull(QualitySelector.pick(emptyList(), null, "AUTO"))
}
