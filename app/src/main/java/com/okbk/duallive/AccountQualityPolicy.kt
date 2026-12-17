package com.okbk.duallive

/**
 * Pure quality gating for logged-out / logged-in sessions.
 * Resolver output is always ordered high -> low; locked tiers stay visible but disabled so the UI
 * can explain why a higher quality needs an account.
 */
object AccountQualityPolicy {
    private val biliNames = mapOf(
        30000 to "杜比",
        20000 to "4K",
        10000 to "原画",
        400 to "蓝光",
        250 to "超清",
        150 to "高清",
        80 to "流畅"
    )

    fun bilibili(acceptQn: List<Int>, currentQn: Int, loggedIn: Boolean): List<StreamQuality> {
        val result = acceptQn.filter { it > 0 }.distinct().sortedDescending().map { q ->
            val available = currentQn > 0 && q <= currentQn
            val note = when {
                available -> if (q == currentQn) "当前可用" else "可用"
                !loggedIn -> "登录后解锁"
                else -> "当前线路不可用"
            }
            StreamQuality(q.toString(), biliNames[q] ?: ("qn" + q), note, available)
        }.toMutableList()
        if (result.isEmpty() && currentQn > 0) {
            result.add(StreamQuality(currentQn.toString(), biliNames[currentQn] ?: ("qn" + currentQn), "当前可用", true))
        }
        return result
    }

    /**
     * Douyu's first anonymous response reports the highest rate actually granted in `actualRate`.
     * When logged in, all room tiers are offered; an unavailable request falls back server-side.
     */
    fun douyu(raw: List<StreamQuality>, actualRate: Int, loggedIn: Boolean): List<StreamQuality> =
        raw.map { q ->
            val rate = q.id.toIntOrNull()
            val available = if (loggedIn) true else when {
                rate == null || rate < 0 -> false
                actualRate <= 0 -> true
                rate == 0 -> false
                else -> rate <= actualRate
            }
            q.copy(enabled = available, note = if (available) q.note else "登录后解锁")
        }

    /**
     * Huya exposes AVC tiers (codec 0). Its highest "蓝光NM" tier is encoded as iBitRate=0 and must
     * come first in our high -> low list; the FLV URL omits `ratio` for that tier. Anonymous sessions
     * top out at iWebDefaultBitRate; a logged-in session may select any tier.
     * `tiers` is (bitRate, displayName), order is irrelevant.
     */
    fun huya(tiers: List<Pair<Int, String>>, anonymousMax: Int, loggedIn: Boolean): List<StreamQuality> {
        val sorted = tiers.filter { it.first >= 0 && it.second.isNotBlank() }.distinctBy { it.first }
            .sortedWith(compareBy<Pair<Int, String>> { if (it.first == 0) 0 else 1 }.thenByDescending { it.first })
        if (sorted.isEmpty()) return listOf(StreamQuality("default", "默认", null, true))
        var mapped = sorted.map { (bit, name) ->
            val available = loggedIn || (anonymousMax > 0 && bit > 0 && bit <= anonymousMax)
            StreamQuality(
                id = bit.toString(),
                label = name,
                note = if (bit == 0) "最高码率" else "$bit kbps",
                enabled = available
            )
        }
        // Never leave a room with no selectable tier: if the page reports an unusual baseline,
        // keep its highest tier available rather than breaking playback entirely.
        if (mapped.none { it.enabled }) {
            mapped = mapped.mapIndexed { index, q -> if (index == 0) q.copy(enabled = true) else q }
        }
        return mapped
    }
}
