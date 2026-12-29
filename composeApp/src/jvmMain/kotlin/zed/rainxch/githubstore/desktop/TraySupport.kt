package zed.rainxch.githubstore.desktop

import zed.rainxch.core.domain.system.DesktopOs
import java.awt.Image
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities
import java.awt.SystemTray
import java.awt.TrayIcon

// 小尺寸保留星核和两侧汇聚线，避免完整图标缩小后细节糊在一起。
internal fun paintNexusMark(graphics: java.awt.Graphics2D, size: Int) {
    val g = graphics.create() as java.awt.Graphics2D
    try {
        g.scale(size / 32.0, size / 32.0)
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
        g.paint = java.awt.GradientPaint(0f, 0f, java.awt.Color(0x0C8569), 16f, 30f, java.awt.Color(0x012821))
        g.fillRoundRect(0, 0, 32, 32, 13, 13)
        g.color = java.awt.Color(0x7EE9BE)
        g.stroke = java.awt.BasicStroke(1.5f)
        for (x in listOf(3, 29)) for (y in listOf(7, 25)) {
            g.draw(java.awt.geom.QuadCurve2D.Float(x.toFloat(), y.toFloat(), (x + 16) / 2f, 16f, 16f, 16f))
        }
        g.color = java.awt.Color(0xF4FFF0)
        g.fillPolygon(intArrayOf(16, 18, 29, 18, 16, 14, 3, 14), intArrayOf(3, 14, 16, 18, 29, 18, 16, 14), 8)
    } finally {
        g.dispose()
    }
}

internal fun nexusTrayImage(): Image {
    val sizes = listOf(16, 20, 24, 32, 48, 64).map { size ->
        java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB).apply {
            val g = createGraphics()
            try { paintNexusMark(g, size) } finally { g.dispose() }
        }
    }
    return java.awt.image.BaseMultiResolutionImage(*sizes.toTypedArray())
}

internal class TraySupport(
    private val appearance: () -> TrayAppearance,
    private val image: Image,
    private val appName: String,
    private val openLabel: String,
    private val quitLabel: String,
    private val resetLabel: String,
    private val onReset: () -> Unit,
    private val onOpen: () -> Unit,
    private val onQuit: () -> Unit,
) {
    private val popup = TrayPopup()
    private var icon: TrayIcon? = null

    fun install(): Boolean {
        if (!isAvailable() || icon != null) return false
        val trayIcon = TrayIcon(image, appName)
        trayIcon.addMouseListener(object : MouseAdapter() {
            override fun mouseReleased(event: MouseEvent) {
                if (SwingUtilities.isRightMouseButton(event) && icon === trayIcon) {
                    popup.show(
                        appearance(),
                        listOf(openLabel to onOpen, resetLabel to onReset, quitLabel to onQuit),
                    )
                }
            }
        })
        trayIcon.isImageAutoSize = true
        trayIcon.addActionListener { popup.close(); onOpen() }
        return runCatching {
            SystemTray.getSystemTray().add(trayIcon)
            icon = trayIcon
            true
        }.getOrDefault(false)
    }

    fun updateTasks(count: Int) {
        icon?.toolTip = if (count > 0) "$appName ($count)" else appName
    }

    fun dispose() {
        popup.close()
        icon?.let { runCatching { SystemTray.getSystemTray().remove(it) } }
        icon = null
    }

    companion object {
        fun isAvailable(): Boolean = DesktopOs.isWindows && SystemTray.isSupported()
    }
}
