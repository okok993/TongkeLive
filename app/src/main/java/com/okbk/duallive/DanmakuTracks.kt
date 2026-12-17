package com.okbk.duallive

/** Each canvas owns its active messages, independent of the rolling network snapshot. */
internal class DanmakuTracks {
    data class Item(val message: DanmakuMessage, val lane: Int, val width: Float, var x: Double)
    private val active = mutableListOf<Item>()
    private data class Waiting(val message: DanmakuMessage, val queuedAt: Long)
    private val pending = ArrayDeque<Waiting>()
    private var lastId = Long.MIN_VALUE
    private var previousFrame = -1L
    private var oldWidth = 0f
    private var tails = FloatArray(0)
    private var snapshot: List<DanmakuMessage>? = null
    private var oldDensity = -1f
    private var oldKeywords = ""
    private var keywords = emptyList<String>()

    fun frame(messages: List<DanmakuMessage>, nanos: Long, width: Float, lanes: Int, gap: Float,
              speed: Float, density: Float, blocked: String, measure: (String) -> Float): List<Item> {
        val elapsed = if (previousFrame < 0) 0L else (nanos - previousFrame).coerceIn(0L, 80_000_000L)
        previousFrame = nanos
        // Same velocity for all lengths: a long line cannot catch a short line ahead of it.
        val step = elapsed / 8_000_000_000.0 * width * speed
        if (tails.size != lanes) tails = FloatArray(lanes)
        tails.fill(Float.NEGATIVE_INFINITY)
        val changed = density != oldDensity || blocked != oldKeywords
        if (changed) {
            keywords = DanmakuFilter.parseBlockKeywords(blocked)
            oldKeywords = blocked
            oldDensity = density
            pending.removeAll { !DanmakuFilter.isVisible(it.message, density, keywords) }
        }
        val iterator = active.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (oldWidth != width && oldWidth > 0f) item.x += width - oldWidth
            item.x -= step
            val tail = (item.x + item.width).toFloat()
            if (tail <= 0f || item.lane >= lanes || (changed && !DanmakuFilter.isVisible(item.message, density, keywords))) {
                iterator.remove()
            } else tails[item.lane] = maxOf(tails[item.lane], tail)
        }
        oldWidth = width
        if (snapshot !== messages) {
            val initial = snapshot == null
            snapshot = messages
            for (m in messages) {
                if (m.id <= lastId) continue
                lastId = m.id
                if (initial && m.timestampMs < System.currentTimeMillis() - 2000L) continue
                if (!DanmakuFilter.isVisible(m, density, keywords)) continue
                // Shed only waiting messages under overload, never interrupt an on-screen line.
                while (pending.size >= lanes * 2) pending.removeFirst()
                pending.addLast(Waiting(m, nanos))
            }
        }
        while (pending.isNotEmpty() && nanos - pending.first().queuedAt > 2_000_000_000L) pending.removeFirst()
        for (lane in tails.indices) {
            if (pending.isEmpty()) break
            if (tails[lane] + gap > width) continue
            val m = pending.removeFirst().message
            active.add(Item(m, lane, measure(m.text), width.toDouble()))
        }
        return active
    }
}
