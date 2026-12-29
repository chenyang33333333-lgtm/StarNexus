package zed.rainxch.core.presentation.utils

import java.awt.Cursor
import java.awt.Dimension
import java.awt.Rectangle
import java.awt.AWTEvent
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.JFrame
import javax.swing.SwingUtilities

enum class ResizeEdge(val cursorType: Int, val dx: Int, val dy: Int) {
    Left(Cursor.W_RESIZE_CURSOR, -1, 0),
    Right(Cursor.E_RESIZE_CURSOR, 1, 0),
    Top(Cursor.N_RESIZE_CURSOR, 0, -1),
    Bottom(Cursor.S_RESIZE_CURSOR, 0, 1),
    TopLeft(Cursor.NW_RESIZE_CURSOR, -1, -1),
    TopRight(Cursor.NE_RESIZE_CURSOR, 1, -1),
    BottomLeft(Cursor.SW_RESIZE_CURSOR, -1, 1),
    BottomRight(Cursor.SE_RESIZE_CURSOR, 1, 1);

    fun resize(start: Rectangle, x: Int, y: Int, minimum: Dimension): Rectangle {
        val width = (start.width + dx * x).coerceAtLeast(minimum.width)
        val height = (start.height + dy * y).coerceAtLeast(minimum.height)
        return Rectangle(
            if (dx < 0) start.x + start.width - width else start.x,
            if (dy < 0) start.y + start.height - height else start.y,
            width, height,
        )
    }

    companion object {
        fun hit(x: Int, y: Int, width: Int, height: Int): ResizeEdge? {
            if (x !in 0 until width || y !in 0 until height) return null
            val horizontal = minOf(x, width - 1 - x)
            val vertical = minOf(y, height - 1 - y)
            val corner = (horizontal < 28 && vertical < 10) ||
                (horizontal < 12 && vertical < 28) ||
                (horizontal < 22 && vertical < if (y < height / 2) 14 else 22)
            if (!corner && horizontal >= 7 && vertical >= 7) return null
            val dx = if (!corner && horizontal >= 7) 0 else if (x < width / 2) -1 else 1
            val dy = if (!corner && vertical >= 7) 0 else if (y < height / 2) -1 else 1
            return entries.first { it.dx == dx && it.dy == dy }
        }
    }
}

// 只接收最外圈的鼠标事件，内部点击和滚动继续由菜单及 Compose 处理。
class WindowResize(private val frame: JFrame) : JComponent() {
    private fun enabledForResize() = frame.isResizable && frame.extendedState == JFrame.NORMAL
    private fun edge(x: Int, y: Int) = if (enabledForResize()) ResizeEdge.hit(x, y, width, height) else null

    private fun bottomHandle(x: Int, y: Int) =
        y >= height - 26 && (x < 26 || x >= width - 26)

    override fun contains(x: Int, y: Int) = !bottomHandle(x, y) && edge(x, y) != null

    // Skia 的重量级画布可能直接收到鼠标事件，统一换算为主窗口坐标。
    private val pending = PendingResize { next ->
        if (isVisible && enabledForResize() && frame.bounds != next) frame.bounds = next
    }
    private var side: ResizeEdge? = null
    private var origin = java.awt.Point()
    private var start = Rectangle()
    private val events = AWTEventListener { event ->
        if (event !is MouseEvent) return@AWTEventListener
        val target = event.component ?: return@AWTEventListener
        if (target !== frame && SwingUtilities.getWindowAncestor(target) !== frame) return@AWTEventListener
        val point = SwingUtilities.convertPoint(target, event.point, frame)
        if (side == null && bottomHandle(point.x, point.y)) return@AWTEventListener
        val hit = edge(point.x, point.y)
        when (event.id) {
            MouseEvent.MOUSE_ENTERED, MouseEvent.MOUSE_MOVED -> {
                cursor = Cursor.getPredefinedCursor(hit?.cursorType ?: Cursor.DEFAULT_CURSOR)
            }
            MouseEvent.MOUSE_PRESSED -> {
                if (!SwingUtilities.isLeftMouseButton(event)) return@AWTEventListener
                side = hit ?: return@AWTEventListener
                origin = event.locationOnScreen
                start = frame.bounds
                event.consume()
            }
            MouseEvent.MOUSE_DRAGGED -> {
                val direction = side ?: return@AWTEventListener
                if (!enabledForResize() || !SwingUtilities.isLeftMouseButton(event)) return@AWTEventListener
                pending.request(direction.resize(start, event.xOnScreen - origin.x, event.yOnScreen - origin.y, frame.minimumSize))
                event.consume()
            }
            MouseEvent.MOUSE_RELEASED -> if (SwingUtilities.isLeftMouseButton(event)) {
                if (side != null) event.consume()
                side = null
            }
        }
    }

    init {
        enableEvents(AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK)
    }

    fun install() {
        frame.glassPane = this
        isVisible = true
        frame.toolkit.addAWTEventListener(events, AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK)
    }

    fun uninstall() {
        frame.toolkit.removeAWTEventListener(events)
        pending.dispose()
        side = null
        isVisible = false
    }
}
