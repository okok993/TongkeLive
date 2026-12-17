package com.okbk.duallive

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Estimates how far one live stream is ahead of the other by comparing perceptual frame hashes
 * sampled from both players over a short window. Pure logic (plus one bitmap helper) so it is unit-testable.
 */
object AutoAligner {
    data class Sample(val timeMs: Long, val hash: Long)

    data class Estimate(
        /** Positive: picture is ahead of commentary by this many ms. Negative: commentary is ahead. */
        val pictureAheadMs: Long,
        val matches: Int,
        val confidence: Float
    )

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** 64-bit horizontal-gradient hash sampled from the central region of the frame (ignores letterbox bars). */
    fun dHash(bitmap: Bitmap): Long {
        val w = bitmap.width
        val h = bitmap.height
        val cols = 9
        val rows = 8
        val left = (w * 0.16f).toInt()
        val right = (w * 0.84f).toInt()
        val top = (h * 0.16f).toInt()
        val bottom = (h * 0.84f).toInt()
        val cellW = maxOf(1, (right - left) / cols)
        val cellH = maxOf(1, (bottom - top) / rows)
        val gray = Array(rows) { IntArray(cols) }
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x0 = left + c * cellW
                val y0 = top + r * cellH
                var sum = 0L
                var count = 0
                for (y in y0 until minOf(y0 + cellH, h)) {
                    val rowBase = y * w
                    for (x in x0 until minOf(x0 + cellW, w)) {
                        val p = pixels[rowBase + x]
                        val rr = (p shr 16) and 0xFF
                        val gg = (p shr 8) and 0xFF
                        val bb = p and 0xFF
                        sum += (rr * 299 + gg * 587 + bb * 114) / 1000
                        count++
                    }
                }
                gray[r][c] = if (count > 0) (sum / count).toInt() else 0
            }
        }
        var hash = 0L
        var bit = 0
        for (r in 0 until rows) {
            for (c in 0 until cols - 1) {
                if (gray[r][c] > gray[r][c + 1]) hash = hash or (1L shl bit)
                bit++
            }
        }
        return hash
    }

    /**
     * Find lag maximizing hash agreement. pictureAheadMs > 0 means picture showed the same frame earlier.
     * Returns null when the match is too weak or ambiguous.
     */
    fun estimate(picture: List<Sample>, commentary: List<Sample>, stepMs: Long, maxLagMs: Long): Estimate? {
        if (picture.size < 6 || commentary.size < 6 || stepMs <= 0L) return null
        // Mostly static frames (waiting cards, paused slides) match at every lag; refuse to guess.
        if (picture.map { it.hash }.distinct().size < 5 || commentary.map { it.hash }.distinct().size < 5) return null
        data class Score(val lagMs: Long, val matches: Int, val similarity: Int, val used: Int)
        val scores = ArrayList<Score>()
        var lag = -maxLagMs
        val tolerance = stepMs / 2L + 60L
        while (lag <= maxLagMs) {
            var matches = 0
            var similarity = 0
            var used = 0
            for (p in picture) {
                val target = p.timeMs + lag
                var bestC: Sample? = null
                var bestDiff = Long.MAX_VALUE
                for (c in commentary) {
                    val d = abs(c.timeMs - target)
                    if (d < bestDiff) { bestDiff = d; bestC = c }
                }
                if (bestC == null || bestDiff > tolerance) continue
                used++
                val d = hamming(p.hash, bestC.hash)
                if (d <= 14) { matches++; similarity += (64 - d) }
            }
            scores.add(Score(lag, matches, similarity, used))
            lag += stepMs
        }
        if (scores.isEmpty()) return null
        val best = scores.maxWithOrNull(compareBy<Score> { it.matches }.thenBy { it.similarity }.thenBy { -abs(it.lagMs) }) ?: return null
        if (best.matches < 3) return null
        // Ambiguity check: any clearly different lag with equal or better match count invalidates the estimate.
        val competing = scores.filter { abs(it.lagMs - best.lagMs) > stepMs && it.matches >= best.matches && it.similarity >= best.similarity }
        if (competing.isNotEmpty()) return null
        val confidence = if (best.used > 0) best.matches.toFloat() / best.used.toFloat() else 0f
        if (confidence < 0.25f) return null
        val quantized = Math.round(best.lagMs.toDouble() / stepMs.toDouble()) * stepMs
        return Estimate(quantized, best.matches, confidence)
    }
}
