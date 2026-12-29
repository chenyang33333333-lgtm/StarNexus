package zed.rainxch.core.presentation.utils

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.EventQueue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import java.awt.Cursor
import java.awt.Dimension
import java.awt.Rectangle
import java.awt.event.MouseEvent
import kotlin.math.roundToInt

// 在鼠标分发返回后再变更窗口，避免 Skia 在输入处理期间同步重入绘制。
internal class PendingResize(private val apply: (Rectangle) -> Unit) {
    private var latest: Rectangle? = null
    private var disposed = false

    fun request(next: Rectangle) {
        if (disposed) return
        val scheduled = latest != null
        latest = next
        if (!scheduled) {
            EventQueue.invokeLater {
                val target = latest ?: return@invokeLater
                latest = null
                apply(target)
            }
        }
    }

    fun dispose() {
        disposed = true
        latest = null
    }
}

@Composable
fun BottomResizeHandles(bounds: () -> Rectangle, minimum: () -> Dimension, resize: (Rectangle) -> Unit) {
    val callback = rememberUpdatedState(resize)
    val pending = remember { PendingResize { callback.value(it) } }
    DisposableEffect(pending) { onDispose { pending.dispose() } }
    Box(Modifier.fillMaxSize().zIndex(20f)) {
        for (edge in listOf(ResizeEdge.BottomLeft, ResizeEdge.BottomRight)) {
            Box(
                Modifier.align(if (edge.dx < 0) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight)
                    .size(26.dp)
                    .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(edge.cursorType)))
                    .pointerInput(edge) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                            down.consume()
                            val start = bounds()
                            val origin = (currentEvent.nativeEvent as? MouseEvent)?.locationOnScreen
                            // 左下角拖动会改变窗口原点，使用屏幕坐标避免局部坐标随窗口移动。
                            val local = down.position
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed || !event.buttons.isPrimaryPressed) break
                                val screen = (event.nativeEvent as? MouseEvent)?.locationOnScreen
                                if (origin != null && screen == null) continue
                                val delta = (change.position - local) / density
                                val dx = if (screen != null && origin != null) screen.x - origin.x
                                    else bounds().x - start.x + delta.x.roundToInt()
                                val dy = if (screen != null && origin != null) screen.y - origin.y
                                    else bounds().height - start.height + delta.y.roundToInt()
                                pending.request(edge.resize(start, dx, dy, minimum()))
                            }
                        }
                    },
            )
        }
    }
}
