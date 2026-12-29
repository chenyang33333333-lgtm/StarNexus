package zed.rainxch.githubstore.desktop

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import zed.rainxch.core.domain.system.DesktopOs
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import java.io.File

@Serializable
private data class PersistedWindowState(
    val x: Float? = null,
    val y: Float? = null,
    val width: Float,
    val height: Float,
    val placement: String,
)

object WindowStateStore {
    private const val FILE_NAME = "window-state.json"
    private const val MIN_WIDTH = 480f
    private const val MIN_HEIGHT = 600f
    private const val DEFAULT_WIDTH = 1280f
    private const val DEFAULT_HEIGHT = 840f
    private const val VISIBLE_TITLEBAR_X_INSET = 40
    private const val VISIBLE_TITLEBAR_Y_INSET = 20

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private val configFile: File by lazy {
        val home = File(System.getProperty("user.home"))
        val dir =
            when {
                DesktopOs.isMac -> {
                    File(home, "Library/Application Support/Komi-Store")
                }

                DesktopOs.isWindows -> {
                    val appData = System.getenv("APPDATA")?.let(::File) ?: File(home, "AppData/Roaming")
                    File(appData, "Komi-Store")
                }

                else -> {
                    val xdg =
                        System
                            .getenv("XDG_CONFIG_HOME")
                            ?.takeIf { it.isNotBlank() }
                            ?.let(::File)
                            ?: File(home, ".config")
                    File(xdg, "Komi-Store")
                }
            }
        File(dir, FILE_NAME)
    }

    val minimumSize get() = java.awt.Dimension(MIN_WIDTH.toInt(), MIN_HEIGHT.toInt())

    @Volatile
    private var normal: PersistedWindowState? = null

    fun load(): WindowState {
        val stored =
            runCatching {
                configFile
                    .takeIf { it.isFile }
                    ?.readText()
                    ?.let { json.decodeFromString<PersistedWindowState>(it) }
            }.getOrNull()
        val placement = parsePlacement(stored?.placement)
        val saved = if (DesktopOs.isWindows) {
            val bounds = Rectangle(
                stored?.x?.toInt() ?: 0, stored?.y?.toInt() ?: 0,
                stored?.width?.toInt() ?: DEFAULT_WIDTH.toInt(), stored?.height?.toInt() ?: DEFAULT_HEIGHT.toInt(),
            )
            val fit = fitBounds(bounds, workAreas(), stored?.x == null || stored.y == null, placement == WindowPlacement.Maximized)
            PersistedWindowState(fit.x.toFloat(), fit.y.toFloat(), fit.width.toFloat(), fit.height.toFloat(), placement.name)
        } else stored
        normal = saved
        val width = (saved?.width ?: DEFAULT_WIDTH).coerceAtLeast(MIN_WIDTH)
        val height = (saved?.height ?: DEFAULT_HEIGHT).coerceAtLeast(MIN_HEIGHT)
        val savedX = saved?.x
        val savedY = saved?.y
        val position =
            if (
                savedX != null &&
                savedY != null &&
                isTitleBarVisible(savedX, savedY, width, height)
            ) {
                WindowPosition(savedX.dp, savedY.dp)
            } else {
                WindowPosition.Aligned(Alignment.Center)
            }
        return WindowState(
            placement = placement,
            position = position,
            size = DpSize(width.dp, height.dp),
        )
    }

    // 使用 AWT 逻辑坐标，避免高 DPI 屏幕重复换算。
    private fun workAreas(): List<Rectangle> {
        val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
        return (listOf(env.defaultScreenDevice) + env.screenDevices).distinct().map { device ->
            val cfg = device.defaultConfiguration
            val bounds = cfg.bounds
            val inset = Toolkit.getDefaultToolkit().getScreenInsets(cfg)
            Rectangle(bounds.x + inset.left, bounds.y + inset.top,
                bounds.width - inset.left - inset.right, bounds.height - inset.top - inset.bottom)
        }.filterNot { it.isEmpty }
    }

    internal fun fitBounds(bounds: Rectangle, screens: List<Rectangle>, center: Boolean, maximized: Boolean): Rectangle {
        if (screens.isEmpty()) return bounds
        val original = if (center) null else screens.firstOrNull {
            it.contains(bounds.x + VISIBLE_TITLEBAR_X_INSET, bounds.y + VISIBLE_TITLEBAR_Y_INSET)
        }
        val area = original ?: screens.first()
        val reset = maximized && bounds.width >= area.width - 16 && bounds.height >= area.height - 16
        val w = (if (reset) minOf(DEFAULT_WIDTH.toInt(), area.width * 4 / 5) else bounds.width)
            .coerceAtLeast(MIN_WIDTH.toInt()).coerceAtMost(area.width)
        val h = (if (reset) minOf(DEFAULT_HEIGHT.toInt(), area.height * 4 / 5) else bounds.height)
            .coerceAtLeast(MIN_HEIGHT.toInt()).coerceAtMost(area.height)
        val x = if (original == null || reset) area.x + (area.width - w) / 2 else bounds.x.coerceIn(area.x, area.x + area.width - w)
        val y = if (original == null || reset) area.y + (area.height - h) / 2 else bounds.y.coerceIn(area.y, area.y + area.height - h)
        return Rectangle(x, y, w, h)
    }

    fun recoverHiddenWindow(frame: java.awt.Window) {
        if (!DesktopOs.isWindows || frame !is java.awt.Frame || frame.extendedState != java.awt.Frame.NORMAL) return
        val bounds = frame.bounds
        val screens = workAreas()
        if (screens.none { it.contains(bounds.x + VISIBLE_TITLEBAR_X_INSET, bounds.y + VISIBLE_TITLEBAR_Y_INSET) }) {
            frame.bounds = fitBounds(bounds, screens, center = true, maximized = false)
        }
    }

    @Synchronized
    fun save(state: WindowState) {
        if (state.isMinimized) return
        if (!state.size.isSpecified) return
        val width = state.size.width.value
        val height = state.size.height.value
        if (width.isNaN() || height.isNaN()) return
        runCatching {
            val pos = state.position
            val (x, y) =
                if (pos is WindowPosition.Absolute) {
                    pos.x.value to pos.y.value
                } else {
                    null to null
                }
            val current =
                PersistedWindowState(
                    x = x,
                    y = y,
                    width = width,
                    height = height,
                    placement = state.placement.name,
                )
            val persisted = if (DesktopOs.isWindows && state.placement != WindowPlacement.Floating) {
                normal?.copy(placement = current.placement) ?: PersistedWindowState(
                    width = DEFAULT_WIDTH, height = DEFAULT_HEIGHT, placement = current.placement,
                )
            } else {
                normal = current
                current
            }
            val parent = configFile.parentFile
            if (parent != null && !parent.isDirectory) parent.mkdirs()
            configFile.writeText(json.encodeToString(persisted))
        }
    }

    private fun parsePlacement(name: String?): WindowPlacement =
        when (name) {
            WindowPlacement.Maximized.name -> WindowPlacement.Maximized
            WindowPlacement.Fullscreen.name -> WindowPlacement.Fullscreen
            else -> WindowPlacement.Floating
        }

    private fun isTitleBarVisible(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ): Boolean {
        if (width <= 0f || height <= 0f) return false
        val rect = Rectangle(x.toInt(), y.toInt(), width.toInt(), height.toInt())
        val ge =
            runCatching {
                GraphicsEnvironment.getLocalGraphicsEnvironment()
            }.getOrNull() ?: return false
        val toolkit = runCatching { Toolkit.getDefaultToolkit() }.getOrNull()
        return ge.screenDevices.any { device ->
            device.configurations.any { cfg ->
                val usable =
                    runCatching {
                        val insets = toolkit?.getScreenInsets(cfg)
                        if (insets != null) {
                            Rectangle(
                                cfg.bounds.x + insets.left,
                                cfg.bounds.y + insets.top,
                                cfg.bounds.width - insets.left - insets.right,
                                cfg.bounds.height - insets.top - insets.bottom,
                            )
                        } else {
                            cfg.bounds
                        }
                    }.getOrDefault(cfg.bounds)
                usable.intersects(rect) &&
                    usable.contains(
                        rect.x + VISIBLE_TITLEBAR_X_INSET,
                        rect.y + VISIBLE_TITLEBAR_Y_INSET,
                    )
            }
        }
    }
}
