package com.okbk.duallive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun FloatingLiveWindow(
    label: String,
    showChrome: Boolean,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 9f,
    content: @Composable (Modifier) -> Unit
) {
    val aspect = aspectRatio.coerceAtLeast(.001f)
    var fx by rememberSaveable { mutableFloatStateOf(.98f) }
    var fy by rememberSaveable { mutableFloatStateOf(.26f) }
    var fraction by rememberSaveable { mutableFloatStateOf(.31f) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val vw = constraints.maxWidth.toFloat()
        val vh = constraints.maxHeight.toFloat()
        if (vw < 1 || vh < 1) return@BoxWithConstraints
        val limit = minOf(vw, vh * aspect)
        val minimum = minOf(with(density) { 96.dp.toPx() }, limit)
        fun width() = (fraction * limit).coerceIn(minimum, limit)
        fun transform(pan: Offset, requestedWidth: Float, anchor: Offset) {
            val old = width()
            val next = requestedWidth.coerceIn(minimum, limit)
            val x = fx * (vw - old) + pan.x + (old - next) * anchor.x
            val y = fy * (vh - old / aspect) + pan.y + (old - next) * anchor.y / aspect
            if (vw - next > .1f) fx = (x / (vw - next)).coerceIn(0f, 1f)
            if (vh - next / aspect > .1f) fy = (y / (vh - next / aspect)).coerceIn(0f, 1f)
            fraction = next / limit
        }
        val w = width()
        val shape = RoundedCornerShape(10.dp)
        Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset {
            IntOffset(((vw - w) * fx).roundToInt(), ((vh - w / aspect) * fy).roundToInt())
        }.size(with(density) { w.toDp() }, with(density) { (w / aspect).toDp() })
            .clip(shape).background(Color.Black)
            .then(if (showChrome) Modifier.border(1.dp, Color(0x77FFFFFF), shape) else Modifier)) {
            content(Modifier.fillMaxSize())
            // Separate hit layer: do not route taps or drags to the underlying video or its click listener.
            Box(Modifier.matchParentSize().semantics {
                contentDescription = "${label}小窗"
                customActions = listOf(
                    CustomAccessibilityAction("放大") { transform(Offset.Zero, width() * 1.2f, Offset(.5f,.5f)); true },
                    CustomAccessibilityAction("缩小") { transform(Offset.Zero, width() / 1.2f, Offset(.5f,.5f)); true },
                    CustomAccessibilityAction("向左移动") { fx = (fx - .1f).coerceAtLeast(0f); true },
                    CustomAccessibilityAction("向右移动") { fx = (fx + .1f).coerceAtMost(1f); true },
                    CustomAccessibilityAction("向上移动") { fy = (fy - .1f).coerceAtLeast(0f); true },
                    CustomAccessibilityAction("向下移动") { fy = (fy + .1f).coerceAtMost(1f); true }
                )
            }.pointerInput(vw, vh, minimum, aspect) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val edge = minOf(34.dp.toPx(), size.height * .30f, size.width * .25f)
                    val right = down.position.x >= size.width - edge
                    val bottom = down.position.y >= size.height - edge
                    val corner = (right || down.position.x <= edge) && (bottom || down.position.y <= edge)
                    val fixed = Offset(if (right) 0f else 1f, if (bottom) 0f else 1f)
                    var multi = false
                    do {
                        val event = awaitPointerEvent()
                        val count = event.changes.count { it.pressed }
                        val pan = event.calculatePan()
                        if (count >= 2) {
                            multi = true
                            val focus = event.calculateCentroid(useCurrent = false)
                            if (focus != Offset.Unspecified) {
                                val anchor = Offset(focus.x / width(), focus.y * aspect / width())
                                transform(pan, width() * event.calculateZoom(), anchor)
                            }
                        } else if (count == 1 && corner && !multi) {
                            val dx = if (right) pan.x else -pan.x
                            val dy = if (bottom) pan.y else -pan.y
                            transform(Offset.Zero, width() + (dx + dy / aspect) / (1f + 1f / (aspect * aspect)), fixed)
                        } else if (count == 1) {
                            transform(pan, width(), Offset.Zero)
                        }
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            })
            if (showChrome) Canvas(Modifier.matchParentSize()) {
                val pad = 6.dp.toPx()
                val len = 10.dp.toPx()
                for (sx in listOf(1f, -1f)) for (sy in listOf(1f, -1f)) {
                    val p = Offset(if (sx > 0) pad else size.width - pad, if (sy > 0) pad else size.height - pad)
                    drawLine(Color.White, p + Offset(sx * len, 0f), p + Offset(0f, sy * len), 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}
