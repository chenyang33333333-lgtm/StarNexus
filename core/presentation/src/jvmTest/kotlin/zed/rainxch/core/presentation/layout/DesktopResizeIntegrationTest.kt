package zed.rainxch.core.presentation.layout

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.event.MouseEvent
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import zed.rainxch.core.presentation.utils.BottomResizeHandles
import zed.rainxch.core.presentation.utils.WindowResize

class DesktopResizeIntegrationTest {
    @Test
    fun resizeLiveComposeWindow() {
        if (System.getenv("STARNEXUS_WINDOW_TEST") != "1" || GraphicsEnvironment.isHeadless()) return
        val ready = CountDownLatch(1)
        lateinit var window: ComposeWindow
        lateinit var resize: WindowResize
        SwingUtilities.invokeAndWait {
            window = ComposeWindow()
            window.title = "星枢 · 窗口缩放测试"
            window.isUndecorated = true
            window.isAutoRequestFocus = false
            window.bounds = Rectangle(80, 80, 600, 400)
            window.setContent {
                Box(Modifier.fillMaxSize().onGloballyPositioned { ready.countDown() })
                BottomResizeHandles({ window.bounds }, { window.minimumSize }) { window.bounds = it }
            }
            resize = WindowResize(window)
            resize.install()
            window.isVisible = true
        }
        try {
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            for ((left, top) in listOf(true to true, false to true, true to false, false to false)) {
                lateinit var before: Rectangle
                SwingUtilities.invokeAndWait {
                    before = window.bounds
                    val x = if (left) 14 else window.width - 14
                    val y = if (top) 6 else window.height - 14
                    val target = SwingUtilities.getDeepestComponentAt(window, x, y)
                    val p = SwingUtilities.convertPoint(window, x, y, target)
                    fun send(type: Int, step: Int, button: Int, mask: Int) {
                        val dx = if (left) -step else step
                        val dy = if (top) -step else step
                        target.dispatchEvent(MouseEvent(target, type, System.currentTimeMillis(), mask,
                            p.x + dx, p.y + dy, before.x + x + dx, before.y + y + dy, 1, false, button))
                    }
                    send(MouseEvent.MOUSE_PRESSED, 0, 1, MouseEvent.BUTTON1_DOWN_MASK)
                    for (step in 1..32) send(MouseEvent.MOUSE_DRAGGED, step, 0, MouseEvent.BUTTON1_DOWN_MASK)
                    send(MouseEvent.MOUSE_RELEASED, 32, 1, 0)
                    assertEquals(before, window.bounds)
                }
                SwingUtilities.invokeAndWait {
                    assertEquals(before.width + 32, window.width)
                    assertEquals(before.height + 32, window.height)
                    assertEquals(before.x - if (left) 32 else 0, window.x)
                    assertEquals(before.y - if (top) 32 else 0, window.y)
                    window.validate()
                }
            }
            if (window.toolkit.isFrameStateSupported(java.awt.Frame.MAXIMIZED_BOTH)) {
                lateinit var normal: Rectangle
                SwingUtilities.invokeAndWait {
                    normal = window.bounds
                    window.extendedState = java.awt.Frame.MAXIMIZED_BOTH
                }
                fun awaitWindow(condition: () -> Boolean) {
                    repeat(100) {
                        var matched = false
                        SwingUtilities.invokeAndWait { matched = condition() }
                        if (matched) return
                        Thread.sleep(25)
                    }
                    error("窗口状态未在预期时间内完成切换")
                }
                awaitWindow { window.extendedState == java.awt.Frame.MAXIMIZED_BOTH && window.bounds != normal }
                SwingUtilities.invokeAndWait { window.extendedState = java.awt.Frame.NORMAL }
                awaitWindow { window.extendedState == java.awt.Frame.NORMAL && window.bounds == normal }
            }
        } finally {
            SwingUtilities.invokeAndWait {
                resize.uninstall()
                window.dispose()
            }
        }
    }
}
