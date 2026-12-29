package zed.rainxch.githubstore

import zed.rainxch.core.presentation.components.surfaces.GlassMode
import zed.rainxch.githubstore.desktop.TrayAppearance
import zed.rainxch.githubstore.desktop.trayLocation
import zed.rainxch.githubstore.desktop.trayPanel
import java.awt.Point
import java.awt.Rectangle
import java.awt.image.BufferedImage
import javax.swing.JButton
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrayPopupTest {
    @Test
    fun restoreAfterMonitorRemovalAndScaleChange() {
        val store = zed.rainxch.githubstore.desktop.WindowStateStore
        val main = Rectangle(0, 24, 1200, 720)
        val second = Rectangle(-1600, 0, 1600, 840)
        val previous = Rectangle(-1500, 40, 1400, 800)
        assertEquals(previous, store.fitBounds(previous, listOf(main, second), false, false))
        assertEquals(main, store.fitBounds(previous, listOf(main), false, false))
        assertEquals(Rectangle(300, 144, 900, 600),
            store.fitBounds(Rectangle(700, 480, 900, 600), listOf(main), false, false))
        val restored = store.fitBounds(main, listOf(main), false, true)
        assertTrue(main.contains(restored) && restored.width < main.width && restored.height < main.height)
    }

    @Test
    fun restoreHiddenFrameFromRemovedScreen() {
        if (!zed.rainxch.core.domain.system.DesktopOs.isWindows || System.getenv("STARNEXUS_WINDOW_TEST") != "1" || java.awt.GraphicsEnvironment.isHeadless()) return
        SwingUtilities.invokeAndWait {
            val frame = javax.swing.JFrame()
            try {
                frame.isUndecorated = true
                frame.bounds = Rectangle(-50000, -50000, 640, 600)
                zed.rainxch.githubstore.desktop.WindowStateStore.recoverHiddenWindow(frame)
                assertTrue(java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
                    .defaultConfiguration.bounds.contains(frame.bounds))
            } finally {
                frame.dispose()
            }
        }
    }

    @Test
    fun fitsSecondaryMonitorAndTaskbar() {
        val area = Rectangle(-1600, 24, 1600, 840)
        for (point in listOf(Point(-4, 880), Point(-1599, 2), Point(-400, 600))) {
            val location = trayLocation(point, area, 180, 140)
            assertTrue(area.contains(Rectangle(location.x, location.y, 180, 140)))
        }
    }

    @Test
    fun rendersReadableLabelsAndDismissesBeforeActions() {
        SwingUtilities.invokeAndWait {
            for (mode in GlassMode.entries) for (dark in listOf(false, true)) {
                val events = mutableListOf<Int>()
                val labels = listOf("打开主窗口", "恢复关闭询问", "退出")
                val menu = trayPanel(
                    TrayAppearance(dark, mode, 0x537BAB),
                    labels.mapIndexed { index, label -> label to { events += index } },
                ) { events.add(-1) }
                menu.size = menu.preferredSize
                menu.doLayout()
                val image = BufferedImage(menu.width, menu.height, BufferedImage.TYPE_INT_ARGB)
                val graphics = image.createGraphics()
                menu.printAll(graphics)
                graphics.dispose()
                if (System.getenv("STARNEXUS_TRAY_PREVIEW") != null) {
                    javax.imageio.ImageIO.write(image, "png", java.io.File(System.getenv("STARNEXUS_TRAY_PREVIEW"), "tray-108-$dark.png"))
                }
                menu.components.forEachIndexed { index, item ->
                    val button = item as JButton
                    if (System.getProperty("os.name").startsWith("Windows")) {
                        assertEquals(-1, button.font.canDisplayUpTo(labels[index]))
                    }
                    assertTrue(button.width >= button.getFontMetrics(button.font).stringWidth(labels[index]) + 68)
                    for (key in listOf(38, 40, 36, 35, 10)) {
                        val stroke = javax.swing.KeyStroke.getKeyStroke(key, 0)
                        val action = requireNotNull(button.getActionForKeyStroke(stroke))
                        action.actionPerformed(java.awt.event.ActionEvent(button, 0, "test"))
                    }
                }
                assertEquals(listOf(-1, 0, -1, 1, -1, 2), events)
            }
        }
    }
}
