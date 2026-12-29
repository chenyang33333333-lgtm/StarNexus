package zed.rainxch.core.presentation.layout

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import zed.rainxch.core.presentation.utils.BottomResizeHandles
import zed.rainxch.core.presentation.utils.PendingResize
import java.awt.Canvas
import java.awt.event.MouseEvent
import javax.swing.JFrame
import javax.swing.SwingUtilities
import zed.rainxch.core.presentation.utils.WindowResize
import java.awt.Dimension
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import zed.rainxch.core.presentation.utils.ResizeEdge

class WindowResizeTest {
    private val start = Rectangle(-1100, 30, 1000, 800)
    private val minimum = Dimension(480, 600)

    @Test
    fun eightDirectionsAndContent() {
        for (edge in ResizeEdge.entries) {
            val x = 500 + edge.dx * 495
            val y = 400 + edge.dy * 395
            assertEquals(edge, ResizeEdge.hit(x, y, 1000, 800))
            val result = edge.resize(start, 20, -15, minimum)
            assertEquals(if (edge.dx < 0) -1080 else -1100, result.x)
            assertEquals(if (edge.dy < 0) 15 else 30, result.y)
            assertEquals(1000 + 20 * edge.dx, result.width)
            assertEquals(800 - 15 * edge.dy, result.height)
        }
        assertEquals(ResizeEdge.TopRight, ResizeEdge.hit(990, 12, 1000, 800))
        assertNull(ResizeEdge.hit(500, 20, 1000, 800))
        assertNull(ResizeEdge.hit(900, 400, 1000, 800))
        assertNull(ResizeEdge.hit(-1, 300, 1000, 800))
    }

    @Test
    fun dragFromTitleAndCanvas() {
        if (java.awt.GraphicsEnvironment.isHeadless()) return
        lateinit var frame: JFrame
        lateinit var resize: WindowResize
        lateinit var canvas: Canvas
        try {
            SwingUtilities.invokeAndWait {
                frame = JFrame()
                resize = WindowResize(frame)
                frame.isUndecorated = true
                frame.minimumSize = minimum
                frame.bounds = start
                canvas = Canvas()
                frame.contentPane.add(canvas)
                frame.jMenuBar = javax.swing.JMenuBar()
                frame.rootPane.setBounds(0, 0, start.width, start.height)
                resize.install()
                frame.rootPane.doLayout()
                frame.jMenuBar.setBounds(0, 0, 1000, 38)
                frame.contentPane.setBounds(0, 38, 1000, 762)
                canvas.setBounds(0, 0, 1000, 762)
            }
            for (edge in ResizeEdge.entries.filter { it.dx != 0 && it.dy != 0 }) {
                SwingUtilities.invokeAndWait {
                    frame.bounds = start
                    val target = if (edge.dy < 0) frame.jMenuBar else canvas
                    val x = if (edge.dx < 0) 6 else 993
                    val y = if (edge.dy < 0) 8 else 734
                    fun send(id: Int, d: Int, button: Int, mask: Int) {
                        target.dispatchEvent(MouseEvent(target, id, 1L, mask, x + d, y + d,
                            start.x + x + d, start.y + y + d, 1, false, button))
                    }
                    send(MouseEvent.MOUSE_PRESSED, 0, 1, MouseEvent.BUTTON1_DOWN_MASK)
                    send(MouseEvent.MOUSE_DRAGGED, 35, 0, MouseEvent.BUTTON1_DOWN_MASK)
                    send(MouseEvent.MOUSE_RELEASED, 35, 1, 0)
                    assertEquals(start, frame.bounds)
                    send(MouseEvent.MOUSE_DRAGGED, 60, 0, MouseEvent.BUTTON1_DOWN_MASK)
                }
                SwingUtilities.invokeAndWait {
                    assertEquals(edge.resize(start, 35, 35, minimum), frame.bounds)
                }
            }
        } finally {
            SwingUtilities.invokeAndWait {
                resize.uninstall()
                frame.dispose()
            }
        }
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun composeBottomCornersResizeBothAxes() {
        for (left in listOf(true, false)) checkCorner(left)
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun checkCorner(left: Boolean) {
        var actual = start
        var calls = 0
        lateinit var scene: ImageComposeScene
        try {
            SwingUtilities.invokeAndWait {
                scene = ImageComposeScene(width = 1000, height = 800) {
                    BottomResizeHandles({ actual }, { minimum }) {
                        calls++
                        actual = it
                        scene.render().close()
                    }
                }
                scene.render().close()
                val point = Offset(if (left) 13f else 987f, 788f)
                val end = point + Offset(if (left) -50f else 50f, 30f)
                scene.sendPointerEvent(PointerEventType.Press, point, type = PointerType.Mouse)
                repeat(40) {
                    scene.sendPointerEvent(PointerEventType.Move, point + (end - point) * ((it + 1) / 40f), type = PointerType.Mouse)
                }
                scene.sendPointerEvent(PointerEventType.Release, end, type = PointerType.Mouse)
                assertEquals(0, calls)
            }
            SwingUtilities.invokeAndWait {
                assertEquals(1, calls)
                assertEquals(Rectangle(if (left) -1150 else -1100, 30, 1050, 830), actual)
            }
        } finally {
            SwingUtilities.invokeAndWait { scene.close() }
        }
    }

    @Test
    fun closingCancelsQueuedResize() {
        var applied = false
        SwingUtilities.invokeAndWait {
            val pending = PendingResize { applied = true }
            pending.request(start)
            pending.dispose()
        }
        SwingUtilities.invokeAndWait { assertEquals(false, applied) }
    }

    @Test
    fun clampAnchorsTheOppositeCorner() {
        assertEquals(Rectangle(-580, 230, 480, 600), ResizeEdge.TopLeft.resize(start, 950, 750, minimum))
        assertEquals(Rectangle(-1100, 30, 480, 600), ResizeEdge.BottomRight.resize(start, -950, -750, minimum))
    }
}
