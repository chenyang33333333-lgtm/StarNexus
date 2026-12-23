package zed.rainxch.githubstore.desktop

import zed.rainxch.core.domain.system.DesktopOs
import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon

class TraySupport(
    private val image: Image,
    private val appName: String,
    private val openLabel: String,
    private val quitLabel: String,
    private val onOpen: () -> Unit,
    private val onQuit: () -> Unit,
) {
    private var icon: TrayIcon? = null

    fun install(): Boolean {
        if (!isAvailable() || icon != null) return false
        val popup = PopupMenu()
        popup.add(MenuItem(openLabel).apply { addActionListener { onOpen() } })
        popup.add(MenuItem(quitLabel).apply { addActionListener { onQuit() } })
        val trayIcon = TrayIcon(image, appName, popup)
        trayIcon.isImageAutoSize = true
        trayIcon.addActionListener { onOpen() }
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
        icon?.let { runCatching { SystemTray.getSystemTray().remove(it) } }
        icon = null
    }

    companion object {
        fun isAvailable(): Boolean = DesktopOs.isWindows && SystemTray.isSupported()
    }
}
