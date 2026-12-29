package zed.rainxch.githubstore.desktop

import zed.rainxch.core.presentation.components.surfaces.GlassMode
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Frame
import java.awt.GradientPaint
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GraphicsEnvironment
import java.awt.GridLayout
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.KeyEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.geom.RoundRectangle2D
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JDialog
import javax.swing.JPanel
import javax.swing.KeyStroke
import javax.swing.SwingConstants

internal data class TrayAppearance(val dark: Boolean, val mode: GlassMode, val tint: Int)

internal fun trayLocation(pointer: Point, area: Rectangle, width: Int, height: Int): Point {
    val x = if (pointer.x + width > area.maxX) pointer.x - width else pointer.x
    val y = if (pointer.y - height - 6 < area.y) pointer.y + 6 else pointer.y - height - 6
    return Point(
        x.coerceIn(area.x, maxOf(area.x, area.x + area.width - width)),
        y.coerceIn(area.y, maxOf(area.y, area.y + area.height - height)),
    )
}

internal class TrayPopup {
    private var current: JDialog? = null

    fun close() {
        current?.dispose()
        current = null
    }

    fun show(style: TrayAppearance, actions: List<Pair<String, () -> Unit>>) {
        close()
        val pointer = MouseInfo.getPointerInfo() ?: return
        val config = pointer.device.defaultConfiguration
        val area = Rectangle(config.bounds)
        val inset = Toolkit.getDefaultToolkit().getScreenInsets(config)
        area.setBounds(
            area.x + inset.left, area.y + inset.top,
            area.width - inset.left - inset.right, area.height - inset.top - inset.bottom,
        )
        val dialog = JDialog(null as Frame?, "", false, config)
        current = dialog
        dialog.apply {
            isUndecorated = true
            type = Window.Type.POPUP
            isAlwaysOnTop = true
            if (style.mode != GlassMode.OFF && config.isTranslucencyCapable) {
                background = Color(0, 0, 0, 0)
            }
            contentPane = trayPanel(style, actions) { close() }
            rootPane.registerKeyboardAction(
                { close() }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW,
            )
            addWindowFocusListener(object : WindowAdapter() {
                override fun windowLostFocus(e: WindowEvent) {
                    if (current === dialog) close()
                }
            })
            pack()
            runCatching { shape = RoundRectangle2D.Double(0.0, 0.0, width.toDouble(), height.toDouble(), 24.0, 24.0) }
            location = trayLocation(pointer.location, area, width, height)
            isVisible = true
            requestFocus()
            contentPane.components.firstOrNull()?.requestFocusInWindow()
        }
    }
}

private fun menuFont(label: String): Font {
    val preferred = sequenceOf("Microsoft YaHei UI", "Microsoft YaHei", "Microsoft JhengHei UI", "Dialog")
    return (preferred + GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.asSequence())
        .map { Font(it, Font.PLAIN, 14) }
        .firstOrNull { it.canDisplayUpTo(label) == -1 } ?: Font("Dialog", Font.PLAIN, 14)
}

internal fun trayPanel(
    style: TrayAppearance,
    actions: List<Pair<String, () -> Unit>>,
    dismiss: () -> Unit,
): JPanel {
    val ink = Color(if (style.dark) 0xF1F5FA else 0x182432)
    val base = if (style.dark) Color(28, 33, 41) else Color(249, 251, 254)
    val tint = Color(style.tint)
    val opacity = (255 * style.mode.tabAlpha).toInt()
    val panel = object : JPanel(GridLayout(0, 1, 0, 3)) {
        override fun paintComponent(g: Graphics) {
            val p = g.create() as Graphics2D
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            p.color = Color(base.red, base.green, base.blue, opacity)
            p.fillRoundRect(0, 0, width, height, 24, 24)
            if (style.mode != GlassMode.OFF) {
                p.paint = GradientPaint(0f, 0f, Color(tint.red, tint.green, tint.blue, 38), 0f, height.toFloat(), Color(255, 255, 255, 3))
                p.fillRoundRect(0, 0, width, height, 24, 24)
            }
            p.color = Color(ink.red, ink.green, ink.blue, 38)
            p.drawRoundRect(0, 0, width - 1, height - 1, 24, 24)
            val last = getComponent(componentCount - 1)
            p.drawLine(14, last.y - 2, width - 14, last.y - 2)
            p.dispose()
        }
    }
    panel.isOpaque = false
    panel.border = BorderFactory.createEmptyBorder(7, 7, 7, 7)
    actions.forEachIndexed { index, (label, action) ->
        val button = object : JButton(label) {
            override fun paintComponent(g: Graphics) {
                val p = g.create() as Graphics2D
                p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                if (model.isRollover || model.isPressed || (hasFocus() && !panel.components.any { (it as JButton).model.isRollover })) {
                    p.color = Color(tint.red, tint.green, tint.blue, if (model.isPressed) 80 else 44)
                    p.fillRoundRect(0, 0, width, height, 16, 16)
                }
                p.translate(12, height / 2 - 8)
                p.color = foreground
                p.stroke = BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                when (index) {
                    0 -> {
                        p.drawRoundRect(1, 2, 14, 12, 3, 3)
                        p.drawLine(1, 6, 15, 6)
                    }
                    1 -> {
                        p.drawArc(2, 2, 12, 12, 150, 288)
                        p.drawPolyline(intArrayOf(1, 2, 6), intArrayOf(1, 6, 5), 3)
                    }
                    else -> {
                        p.drawArc(2, 2, 12, 12, 130, 280)
                        p.drawLine(8, 0, 8, 7)
                    }
                }
                p.dispose()
                super.paintComponent(g)
            }
        }
        button.apply {
            font = menuFont(label)
            foreground = ink
            horizontalAlignment = SwingConstants.LEFT
            border = BorderFactory.createEmptyBorder(10, 40, 10, 28)
            isOpaque = false
            isContentAreaFilled = false
            isFocusPainted = false
            isRolloverEnabled = true
            for (key in listOf(KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_HOME, KeyEvent.VK_END, KeyEvent.VK_ENTER)) {
                registerKeyboardAction({
                    val target = when (key) {
                        KeyEvent.VK_UP -> (index + actions.size - 1) % actions.size
                        KeyEvent.VK_DOWN -> (index + 1) % actions.size
                        KeyEvent.VK_HOME -> 0
                        KeyEvent.VK_END -> actions.lastIndex
                        else -> null
                    }
                    if (target == null) doClick(0) else panel.getComponent(target).requestFocusInWindow()
                }, KeyStroke.getKeyStroke(key, 0), JComponent.WHEN_FOCUSED)
            }
            addActionListener {
                dismiss()
                action()
            }
        }
        panel.add(button)
    }
    return panel
}
