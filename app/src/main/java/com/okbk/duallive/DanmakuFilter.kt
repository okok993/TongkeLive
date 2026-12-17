package com.okbk.duallive

import kotlin.math.abs
import kotlin.math.roundToInt
import java.util.Locale

/**
 * Pure helpers behind the danmaku settings panel: keyword blocking, stable density sampling,
 * lane limits and speed labels. Kept free of Android/Compose types so they can be unit tested.
 */
object DanmakuFilter {
    private val splitRegex = Regex("[\\s,，、;；]+")

    /** Splits the raw keyword field on whitespace / commas / 顿号, lowercases and de-duplicates. */
    fun parseBlockKeywords(raw: String): List<String> =
        raw.split(splitRegex)
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

    /** Stable 0..9999 bucket derived from a message id + timestamp, so density changes never flicker. */
    fun densityBucket(message: DanmakuMessage): Int {
        var x = message.id * 2654435761L + message.timestampMs
        x = (x xor (x ushr 33)) * 2246822519L
        x = x xor (x ushr 29)
        return ((x ushr 1) % 10000L).toInt()
    }

    /** True when the message survives both the density sample and the keyword block list. */
    fun isVisible(message: DanmakuMessage, density: Float, keywords: List<String>): Boolean {
        val d = density.coerceIn(0.10f, 1f)
        if (d < 0.999f && densityBucket(message) >= (d * 10000f).roundToInt()) return false
        if (keywords.isNotEmpty()) {
            val text = message.text.lowercase(Locale.ROOT)
            if (keywords.any { text.contains(it) }) return false
        }
        return true
    }

    /** Filters a batch of messages; returns the original list untouched at 100% density with no keywords. */
    fun filter(messages: List<DanmakuMessage>, density: Float, rawKeywords: String): List<DanmakuMessage> {
        val keywords = parseBlockKeywords(rawKeywords)
        if (density >= 0.999f && keywords.isEmpty()) return messages
        return messages.filter { isVisible(it, density, keywords) }
    }

    /** Time (ms) a message needs to cross the screen at 1.0×; actual time is this / speed. */
    fun baseDurationMs(textLength: Int): Long = 8000L + textLength.coerceAtMost(40) * 85L

    /** 0 means unlimited; otherwise the usable lane count is capped at 1..8. */
    fun effectiveLaneCount(availableLanes: Int, maxLines: Int): Int {
        val available = availableLanes.coerceAtLeast(1)
        return if (maxLines <= 0) available else minOf(available, maxLines.coerceIn(1, 8))
    }

    /** "慢 0.5×" / "较慢 0.75×" / "中 1.0×" / "较快 1.25×" / "快 1.5×" / "极快 2.0×". */
    fun speedLabel(speed: Float): String {
        val v = ((speed.coerceIn(0.5f, 2f)) * 4f).roundToInt() / 4f
        val name = when {
            v < 0.7f -> "慢"
            v < 0.9f -> "较慢"
            v < 1.15f -> "中"
            v < 1.4f -> "较快"
            v < 1.8f -> "快"
            else -> "极快"
        }
        val tenths = v * 10f
        val number = if (abs(tenths - tenths.roundToInt()) < 0.001f) String.format(Locale.US, "%.1f", v)
        else String.format(Locale.US, "%.2f", v)
        return "$name ${number}×"
    }
}
