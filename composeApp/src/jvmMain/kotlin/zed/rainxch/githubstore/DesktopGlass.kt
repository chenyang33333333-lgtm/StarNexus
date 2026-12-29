package zed.rainxch.githubstore

import zed.rainxch.core.presentation.components.surfaces.GlassMode
import zed.rainxch.githubstore.desktop.applyWindowsImmersiveDarkMode
import java.awt.AWTEvent
import java.awt.Color
import java.awt.Component
import java.awt.Container
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.WindowEvent
import javax.swing.AbstractButton
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JDialog
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JMenu
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.border.EmptyBorder
import javax.swing.plaf.basic.BasicButtonUI
import javax.swing.text.JTextComponent

internal object DesktopGlass {
    private var listener: AWTEventListener? = null

    fun install(frame: JFrame, dark: Boolean, mode: GlassMode, tint: Int, actions: List<Pair<String, () -> Unit>>) {
        if (frame.isUndecorated && frame.rootPane.getClientProperty("star.rounded") == null) {
            frame.rootPane.putClientProperty("star.rounded", true)
            fun roundWindow() {
                if (frame.width <= 0 || frame.height <= 0) return
                val maximized = frame.extendedState and JFrame.MAXIMIZED_BOTH != 0
                runCatching {
                    frame.shape = if (maximized) null else java.awt.geom.RoundRectangle2D.Double(
                        0.0, 0.0, frame.width.toDouble(), frame.height.toDouble(), 28.0, 28.0,
                    )
                }
            }
            frame.addComponentListener(object : java.awt.event.ComponentAdapter() {
                override fun componentResized(event: java.awt.event.ComponentEvent) = roundWindow()
            })
            frame.addWindowStateListener {
                roundWindow()
                val button = frame.rootPane.getClientProperty("star.maximize") as? JButton
                if (button != null) updateMaximize(frame, button)
            }
            roundWindow()
        }
        val toolkit = Toolkit.getDefaultToolkit()
        listener?.let { toolkit.removeAWTEventListener(it) }
        val palette = Palette(dark, mode, Color(tint))
        palette.defaults()
        SwingUtilities.invokeLater {
            frame.jMenuBar?.apply {
                background = palette.base
                border = palette.edge(3, 10, 0)
                for (index in 0 until menuCount) getMenu(index)?.let(palette::menu)
                if (frame.isUndecorated) palette.title(frame, this, actions)
                revalidate()
                repaint()
            }
        }
        listener = AWTEventListener { event ->
            if (event.id != WindowEvent.WINDOW_OPENED) return@AWTEventListener
            val dialog = event.source as? JDialog ?: return@AWTEventListener
            if (generateSequence(dialog.owner) { it.owner }.none { it === frame }) return@AWTEventListener
            applyWindowsImmersiveDarkMode(dialog, dark, mode == GlassMode.FULL, palette.base)
            val root = dialog.contentPane
            if (root is javax.swing.JFileChooser || root.components.any { it is javax.swing.JFileChooser }) return@AWTEventListener
            dialog.rootPane.background = palette.base
            dialog.layeredPane.background = palette.base
            root.background = palette.base
            palette.style(root)
            if (root is JPanel && root.components.none { it is JOptionPane }) {
                root.border = palette.edge(16, 20, 0)
            }
            dialog.pack()
            val bounds = dialog.graphicsConfiguration.bounds
            dialog.setSize(minOf(dialog.width, bounds.width - 32), minOf(dialog.height, bounds.height - 64))
            dialog.setLocationRelativeTo(dialog.owner)
        }.also { toolkit.addAWTEventListener(it, AWTEvent.WINDOW_EVENT_MASK) }
    }

    fun updateInbox(frame: JFrame, label: String, unread: Int) {
        frame.rootPane.putClientProperty("star.unread", unread)
        val button = frame.rootPane.getClientProperty("star.inbox") as? JButton ?: return
        button.toolTipText = if (unread == 0) label else "$label ($unread)"
        button.accessibleContext.accessibleName = button.toolTipText
        button.repaint()
    }

    private class TitleIcon(val kind: Int, val frame: JFrame) : javax.swing.Icon {
        override fun getIconWidth() = if (kind == 2) 32 else 22
        override fun getIconHeight() = 22
        override fun paintIcon(c: Component, g: Graphics, x: Int, y: Int) {
            val p = g.create() as Graphics2D
            try {
                p.translate(x, y)
                p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                p.color = c.foreground
                p.stroke = java.awt.BasicStroke(1.65f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
                when (kind) {
                    -1 -> zed.rainxch.githubstore.desktop.paintNexusMark(p, 22)
                    0 -> {
                        p.drawOval(3, 3, 12, 12)
                        p.drawLine(14, 14, 19, 19)
                    }
                    1 -> {
                        p.drawLine(11, 3, 11, 14)
                        p.drawLine(6, 9, 11, 14)
                        p.drawLine(16, 9, 11, 14)
                        p.drawLine(4, 15, 4, 18)
                        p.drawLine(4, 18, 18, 18)
                        p.drawLine(18, 15, 18, 18)
                    }
                    2 -> {
                        p.translate(3, 0)
                        p.drawArc(5, 4, 12, 12, 0, 180)
                        p.drawPolyline(intArrayOf(5, 5, 3, 19, 17, 17), intArrayOf(10, 12, 16, 16, 12, 10), 6)
                        p.drawArc(9, 17, 4, 3, 180, 180)
                        p.drawLine(11, 2, 11, 4)
                        val count = frame.rootPane.getClientProperty("star.unread") as? Int ?: 0
                        if (count > 0) {
                            val value = if (count > 99) "99+" else count.toString()
                            p.font = Font("Dialog", Font.BOLD, 9)
                            val width = maxOf(14, p.fontMetrics.stringWidth(value) + 5)
                            p.color = Color(0xBD2748)
                            p.fillRoundRect(29 - width, 0, width, 13, 13, 13)
                            p.color = Color.WHITE
                            p.drawString(value, 29 - (width + p.fontMetrics.stringWidth(value)) / 2, 10)
                        }
                    }
                }
            } finally {
                p.dispose()
            }
        }
    }

    private fun updateMaximize(frame: JFrame, button: JButton) {
        val restore = frame.extendedState and JFrame.MAXIMIZED_BOTH != 0
        button.toolTipText = UIManager.getString(
            if (restore) "InternalFrame.restoreButtonToolTip" else "InternalFrame.maxButtonToolTip",
        )
        button.accessibleContext.accessibleName = button.toolTipText
        button.icon = object : javax.swing.Icon {
            override fun getIconWidth() = 14
            override fun getIconHeight() = 14
            override fun paintIcon(c: Component, g: Graphics, x: Int, y: Int) {
                val pen = g.create() as Graphics2D
                try {
                    pen.color = c.foreground
                    pen.stroke = java.awt.BasicStroke(1.25f)
                    pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                    if (restore) {
                        pen.drawPolyline(
                            intArrayOf(x + 4, x + 4, x + 13, x + 13, x + 10),
                            intArrayOf(y + 4, y + 1, y + 1, y + 10, y + 10), 5,
                        )
                        pen.drawRoundRect(x + 1, y + 4, 9, 9, 2, 2)
                    } else {
                        pen.drawRoundRect(x + 2, y + 2, 10, 10, 2, 2)
                    }
                } finally {
                    pen.dispose()
                }
            }
        }
    }

    private class Palette(val dark: Boolean, val mode: GlassMode, val tint: Color) {
        private fun mix(a: Color, b: Color, percent: Int): Color {
            fun channel(x: Int, y: Int) = (x * (100 - percent) + y * percent) / 100
            return Color(channel(a.red, b.red), channel(a.green, b.green), channel(a.blue, b.blue))
        }

        val base = mix(if (dark) Color(0x16171B) else Color.WHITE, tint, if (dark) 3 else 9)
        private val ink = Color(if (dark) 0xF5F5F7 else 0x172335)
        private val field = mix(base, if (dark) Color.BLACK else Color.WHITE, 50)
        private val accent = mix(tint, ink, 20)
        private val selected = mix(base, tint, if (dark) 16 else 22)
        private val font = Font("Microsoft YaHei UI", Font.PLAIN, 13)

        fun title(frame: JFrame, bar: javax.swing.JMenuBar, actions: List<Pair<String, () -> Unit>>) {
            val existing = bar.getClientProperty("star.title") as? JPanel
            if (existing != null) {
                bar.remove(existing)
            }
            bar.getMenu(0)?.apply {
                icon = TitleIcon(-1, frame)
                foreground = accent
                toolTipText = "StarNexus"
                accessibleContext.accessibleName = "StarNexus"
                border = EmptyBorder(5, 10, 5, 10)
            }
            val controls = JPanel(java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 2, 2)).apply { isOpaque = false }
            val brand = if (frame.title == "StarNexus") frame.title else "StarNexus  ·  ${frame.title}"
            val caption = JLabel(brand, JLabel.CENTER).apply {
                foreground = ink
                font = this@Palette.font.deriveFont(Font.BOLD)
            }
            val row = object : JPanel(null) {
                override fun getPreferredSize() = java.awt.Dimension(360, 34)
                override fun getMinimumSize() = preferredSize
                override fun doLayout() {
                    val right = width - controls.preferredSize.width
                    controls.setBounds(right, 0, width - right, height)
                    caption.setBounds(0, 0, right, height)
                    val center = bar.width / 2 - this.x
                    val inset = (center * 2 - right).coerceIn(0, (right - 145).coerceAtLeast(0))
                    if (caption.insets.left != inset) caption.border = EmptyBorder(0, inset, 0, 0)
                }
            }.apply { isOpaque = false }
            fun maximize() {
                frame.extendedState = if (frame.extendedState and JFrame.MAXIMIZED_BOTH != 0) JFrame.NORMAL else JFrame.MAXIMIZED_BOTH
            }
            val drag = object : java.awt.event.MouseAdapter() {
                var anchor = java.awt.Point()
                override fun mousePressed(e: java.awt.event.MouseEvent) {
                    anchor = SwingUtilities.convertPoint(caption, e.point, frame)
                }
                override fun mouseClicked(e: java.awt.event.MouseEvent) {
                    if (e.clickCount == 2 && SwingUtilities.isLeftMouseButton(e)) maximize()
                }
                override fun mouseDragged(e: java.awt.event.MouseEvent) {
                    if (!SwingUtilities.isLeftMouseButton(e)) return
                    if (frame.extendedState and JFrame.MAXIMIZED_BOTH != 0) {
                        frame.extendedState = JFrame.NORMAL
                        anchor.x = minOf(anchor.x, frame.width / 2)
                    }
                    frame.setLocation(e.xOnScreen - anchor.x, e.yOnScreen - anchor.y)
                }
            }
            caption.addMouseListener(drag)
            caption.addMouseMotionListener(drag)
            row.add(caption)
            actions.forEachIndexed { index, (label, action) ->
                controls.add(JButton(TitleIcon(index, frame)).apply {
                    toolTipText = label
                    accessibleContext.accessibleName = label
                    preferredSize = java.awt.Dimension(if (index == 2) 40 else 34, 30)
                    putClientProperty("star.control", true)
                    addActionListener { action() }
                    style(this)
                    border = EmptyBorder(0, 0, 0, 0)
                    if (index == 2) frame.rootPane.putClientProperty("star.inbox", this)
                })
            }
            updateInbox(frame, actions.last().first, frame.rootPane.getClientProperty("star.unread") as? Int ?: 0)
            controls.add(javax.swing.Box.createHorizontalStrut(8))
            fun control(symbol: String, key: String, action: () -> Unit) {
                controls.add(JButton(symbol).apply {
                    toolTipText = UIManager.getString("InternalFrame.$key" + "ButtonToolTip")
                    preferredSize = java.awt.Dimension(38, 30)
                    addActionListener { action() }
                    putClientProperty("star.control", true)
                    if (key == "max") {
                        frame.rootPane.putClientProperty("star.maximize", this)
                        updateMaximize(frame, this)
                    }
                    style(this)
                    font = Font("Dialog", Font.PLAIN, 15)
                    border = EmptyBorder(0, 0, 0, 0)
                })
            }
            control("−", "icon") { frame.extendedState = JFrame.ICONIFIED }
            control("", "max") { maximize() }
            control("×", "close") { frame.dispatchEvent(WindowEvent(frame, WindowEvent.WINDOW_CLOSING)) }
            row.add(controls, java.awt.BorderLayout.EAST)
            bar.add(row)
            bar.putClientProperty("star.title", row)
        }

        fun defaults() {
            for (key in listOf("Menu", "MenuItem", "CheckBoxMenuItem", "PopupMenu", "Label", "Button", "ComboBox", "CheckBox")) {
                UIManager.put("$key.font", font)
                UIManager.put("$key.background", base)
                UIManager.put("$key.foreground", ink)
                UIManager.put("$key.selectionBackground", selected)
                UIManager.put("$key.selectionForeground", ink)
            }
            UIManager.put("OptionPane.messageForeground", ink)
            UIManager.put("Panel.background", base)
            UIManager.put("OptionPane.background", base)
        }

        fun menu(menu: JMenu) {
            if (menu.isTopLevelMenu) {
                menu.setUI(object : javax.swing.plaf.basic.BasicMenuUI() {
                    override fun paintBackground(g: Graphics, item: javax.swing.JMenuItem, bg: Color) {
                        if (!item.isSelected && !item.model.isRollover && !item.isArmed) return
                        val canvas = g.create() as Graphics2D
                        try {
                            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                            canvas.color = selected
                            val arc = if (mode == GlassMode.OFF) 0 else 12
                            canvas.fillRoundRect(3, 3, item.width - 6, item.height - 6, arc, arc)
                        } finally {
                            canvas.dispose()
                        }
                    }
                })
                menu.isRolloverEnabled = true
            }
            menu.font = font
            menu.foreground = ink
            menu.isOpaque = false
            menu.background = base
            menu.border = EmptyBorder(6, 14, 6, 14)
            menu.popupMenu.apply {
                background = base
                border = edge(7, 7, 16)
            }
            for (item in menu.menuComponents) {
                if (item is JMenu) {
                    menu(item)
                } else if (item is AbstractButton) {
                    item.font = font
                    item.foreground = ink
                    item.background = base
                    item.border = EmptyBorder(5, 12, 5, 14)
                }
            }
        }

        private fun checkIcon() = object : javax.swing.Icon {
            override fun getIconWidth() = 18
            override fun getIconHeight() = 18
            override fun paintIcon(c: Component, g: Graphics, x: Int, y: Int) {
                val canvas = g.create() as Graphics2D
                try {
                    val checked = (c as? AbstractButton)?.isSelected == true
                    canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                    canvas.color = if (checked) accent else mix(field, ink, 26)
                    canvas.fillRoundRect(x, y, 18, 18, 10, 10)
                    canvas.color = field
                    if (checked) {
                        canvas.stroke = java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
                        canvas.drawPolyline(intArrayOf(x + 4, x + 8, x + 14), intArrayOf(y + 9, y + 13, y + 5), 3)
                    } else {
                        canvas.fillRoundRect(x + 1, y + 1, 16, 16, 9, 9)
                    }
                } finally {
                    canvas.dispose()
                }
            }
        }

        fun style(component: Component) {
            when (component) {
                is JOptionPane -> {
                    component.isOpaque = false
                    component.border = edge(20, 24, 0)
                    if (component.messageType == JOptionPane.QUESTION_MESSAGE) {
                        component.messageType = JOptionPane.PLAIN_MESSAGE
                    }
                }
                is JPanel -> component.isOpaque = false
                is JLabel -> {
                    if (!component.text.isNullOrBlank()) {
                        component.border = EmptyBorder(6, 2, 6, 2)
                    }
                    component.foreground = ink
                    component.font = font
                }
                is JButton -> {
                    val surface = edge(8, 14, if (component.getClientProperty("star.control") == true) 10 else 26)
                    component.setUI(object : BasicButtonUI() {
                        override fun paint(g: Graphics, c: javax.swing.JComponent) {
                            surface.paintBorder(c, g, 0, 0, c.width, c.height)
                            super.paint(g, c)
                        }
                    })
                    component.font = font
                    component.foreground = ink
                    component.isContentAreaFilled = false
                    component.isRolloverEnabled = true
                    component.border = EmptyBorder(8, 14, 8, 14)
                    return
                }
                is JTextComponent -> {
                    component.background = field
                    component.foreground = ink
                    component.caretColor = ink
                    component.selectionColor = selected
                    component.selectedTextColor = ink
                    component.font = font
                    component.isOpaque = false
                    component.border = EmptyBorder(9, 12, 9, 12)
                    if (component is javax.swing.JTextField) {
                        if (component !is javax.swing.JPasswordField && component !is javax.swing.JFormattedTextField) {
                            val surface = edge(10, 14, 22)
                            component.setUI(object : javax.swing.plaf.basic.BasicTextFieldUI() {
                                override fun paintSafely(g: Graphics) {
                                    surface.paintBorder(component, g, 0, 0, component.width, component.height)
                                    super.paintSafely(g)
                                }
                            })
                            component.isOpaque = false
                            component.border = EmptyBorder(10, 14, 10, 14)
                        } else {
                            component.isOpaque = true
                        }
                    }
                }
                is JList<*> -> {
                    component.background = field
                    component.foreground = ink
                    component.selectionBackground = selected
                    component.selectionForeground = ink
                    component.font = font
                    if (component.cellRenderer is javax.swing.DefaultListCellRenderer) {
                        component.fixedCellHeight = maxOf(26, component.fixedCellHeight)
                    }
                }
                is javax.swing.JCheckBox -> {
                    component.isOpaque = false
                    component.foreground = ink
                    component.font = font
                    component.icon = checkIcon()
                    component.selectedIcon = component.icon
                    component.iconTextGap = 10
                    component.border = EmptyBorder(5, 10, 5, 10)
                }
                is javax.swing.JSlider -> {
                    component.isOpaque = false
                    component.foreground = accent
                }
                is javax.swing.JProgressBar -> {
                    component.background = field
                    component.foreground = accent
                }
                is JComboBox<*> -> {
                    component.border = javax.swing.BorderFactory.createCompoundBorder(
                        javax.swing.BorderFactory.createLineBorder(selected, 1, true), EmptyBorder(4, 8, 4, 4),
                    )
                    component.background = field
                    component.foreground = ink
                    return
                }
                is JScrollPane -> {
                    component.isOpaque = false
                    component.viewport.isOpaque = false
                    component.border = edge(7, 8, 24)
                    component.verticalScrollBar.unitIncrement = 18
                }
            }
            if (component is Container) component.components.forEach(::style)
        }

        fun edge(vertical: Int, horizontal: Int, radius: Int) =
            object : EmptyBorder(vertical, horizontal, vertical, horizontal) {
                override fun paintBorder(c: Component, g: Graphics, x: Int, y: Int, width: Int, height: Int) {
                    val canvas = g.create() as Graphics2D
                    try {
                        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                        val button = c as? JButton
                        val hot = button?.model?.let { it.isPressed || it.isRollover } == true
                        val control = button?.getClientProperty("star.control") == true
                        if (control && !hot && !c.hasFocus()) return
                        val fill = when {
                            button?.model?.isPressed == true -> mix(selected, ink, 12)
                            hot -> selected
                            control && c.hasFocus() -> mix(base, tint, 10)
                            button != null || c is JScrollPane || c is javax.swing.JTextField -> field
                            else -> base
                        }
                        val arc = if (mode == GlassMode.OFF) 0 else radius
                        val top = mix(fill, if (dark) tint else Color.WHITE, if (dark) 4 else 85)
                        canvas.paint = if (mode == GlassMode.FULL && !hot) {
                            GradientPaint(0f, 0f, top, width * 0.28f, height.toFloat(), fill)
                        } else fill
                        canvas.fillRoundRect(x, y, width, height, arc, arc)
                        if (mode == GlassMode.FULL && (c is JOptionPane || c is JPanel) && width > 0 && height > 0) {
                            canvas.paint = java.awt.RadialGradientPaint(
                                width * 0.88f, height * 0.8f, maxOf(width, height) * 0.76f,
                                floatArrayOf(0f, 1f),
                                arrayOf(Color(tint.red, tint.green, tint.blue, 36), Color(tint.red, tint.green, tint.blue, 0)),
                            )
                            canvas.fillRoundRect(x, y, width, height, arc, arc)
                        }
                        if (c is javax.swing.JMenuBar) {
                            if (mode == GlassMode.FULL) {
                                canvas.color = Color(255, 255, 255, if (dark) 16 else 100)
                                canvas.drawLine(x, y, x + width - 1, y)
                            }
                            return
                        }
                        if (control && !c.hasFocus()) return
                        canvas.color = if (c.hasFocus() || button?.isDefaultButton == true) accent else Color(128, 146, 175, 90)
                        canvas.drawRoundRect(x, y, width - 1, height - 1, arc, arc)
                    } finally {
                        canvas.dispose()
                    }
                }
            }
    }
}
