package com.okbk.duallive

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun CommentaryCropEditor(
    frame: Bitmap,
    initial: Rect?,
    onApply: (Rect) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler(onBack = onCancel)
    val image = remember(frame) { frame.asImageBitmap() }
    var selection by remember(frame, initial) {
        mutableStateOf(initial?.intersect(Rect(0f, 0f, 1f, 1f))?.takeIf { it.width > 0 && it.height > 0 })
    }
    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("拖动框选解说画面，拖动四角调整范围", color = Color.White, modifier = Modifier.padding(8.dp))
        Canvas(
            Modifier.fillMaxWidth().weight(1f).pointerInput(frame, initial) {
                val radius = 22.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val video = fitFrame(frame, size)
                    if (down.position !in video) return@awaitEachGesture
                    val previous = selection
                    val box = previous?.inFrame(video)
                    val corner = box?.handles()?.minByOrNull { (it - down.position).getDistance() }
                        ?.takeIf { (it - down.position).getDistance() <= radius }
                    val anchor = if (corner != null && box != null) box.center * 2f - corner else down.position
                    val start = video.normalized(anchor)
                    val finished = drag(down.id) { change ->
                        change.consume()
                        val end = video.normalized(change.position)
                        selection = Rect(
                            minOf(start.x, end.x), minOf(start.y, end.y),
                            maxOf(start.x, end.x), maxOf(start.y, end.y),
                        )
                    }
                    val result = selection
                    if (!finished || result == null || result.width * video.width < 4.dp.toPx() ||
                        result.height * video.height < 4.dp.toPx()) selection = previous
                }
            },
        ) {
            val video = fitFrame(frame, IntSize(size.width.toInt(), size.height.toInt()))
            drawImage(
                image,
                dstOffset = IntOffset(video.left.toInt(), video.top.toInt()),
                dstSize = IntSize(video.width.toInt(), video.height.toInt()),
            )
            val box = selection?.inFrame(video) ?: return@Canvas
            val shade = Color.Black.copy(alpha = 0.62f)
            drawRect(shade, video.topLeft, Size(video.width, box.top - video.top))
            drawRect(shade, Offset(video.left, box.bottom), Size(video.width, video.bottom - box.bottom))
            drawRect(shade, Offset(video.left, box.top), Size(box.left - video.left, box.height))
            drawRect(shade, box.topRight, Size(video.right - box.right, box.height))
            drawRect(Color.White, box.topLeft, box.size, style = Stroke(2.dp.toPx()))
            box.handles().forEach { drawCircle(Color.White, 5.dp.toPx(), it) }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) { Text("取消", color = Color.White) }
            TextButton(onClick = { selection = null }) { Text("重选", color = Color.White) }
            Button(
                enabled = selection?.isEmpty == false,
                onClick = { selection?.takeUnless { it.isEmpty }?.let(onApply) },
            ) { Text("应用到小窗") }
        }
    }
}

// Use the same rounded pixel bounds for rendering and pointer coordinates.
private fun fitFrame(frame: Bitmap, area: IntSize): Rect {
    val scale = minOf(area.width.toFloat() / frame.width, area.height.toFloat() / frame.height)
    val width = (frame.width * scale).roundToInt().coerceAtLeast(1)
    val height = (frame.height * scale).roundToInt().coerceAtLeast(1)
    val origin = Offset(((area.width - width) / 2).toFloat(), ((area.height - height) / 2).toFloat())
    return Rect(origin, Size(width.toFloat(), height.toFloat()))
}

private fun Rect.normalized(point: Offset) = Offset(
    ((point.x - left) / width).coerceIn(0f, 1f),
    ((point.y - top) / height).coerceIn(0f, 1f),
)

private fun Rect.inFrame(video: Rect) = Rect(
    video.left + left * video.width, video.top + top * video.height,
    video.left + right * video.width, video.top + bottom * video.height,
)

private fun Rect.handles() = listOf(topLeft, topRight, bottomLeft, bottomRight)
