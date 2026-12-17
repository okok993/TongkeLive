package com.okbk.duallive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BogusSignerTest {
    @Test
    fun sm3MatchesKnownVector() {
        val hex = Sm3Hash.hash("abc").joinToString("") { "%02x".format(it) }
        assertEquals("66c7f0f462eeedd9d1f2d46bdc10e4e24167c4875cf2f7a2297da02b8f4ba8e0", hex)
    }

    @Test
    fun abSignProducesSignature() {
        val sig = BogusSigner.sign("aid=6383&app_name=douyin_web&web_rid=80017709309", DESKTOP_UA)
        println("a_bogus length=" + sig.length + " value=" + sig.take(60))
        assertTrue(sig.length > 100)
        assertTrue(sig.endsWith("="))
    }
}
