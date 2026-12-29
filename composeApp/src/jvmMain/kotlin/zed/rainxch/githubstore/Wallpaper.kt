package zed.rainxch.githubstore

import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.presentation.components.surfaces.GlassWallpaper
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.pc_failed
import zed.rainxch.githubstore.core.presentation.res.star_wallpaper
import zed.rainxch.githubstore.core.presentation.res.star_opacity
import zed.rainxch.githubstore.core.presentation.res.star_blur
import zed.rainxch.githubstore.core.presentation.res.star_choose
import zed.rainxch.githubstore.core.presentation.res.star_reset
import zed.rainxch.githubstore.core.presentation.res.star_invalid
import java.awt.Window
import java.io.File
import java.util.Properties
import javax.imageio.ImageIO
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.sn_apply
import javax.swing.JFileChooser

private fun settings(file: File) = Properties().apply {
    if (file.isFile) file.inputStream().use { load(it) }
}

private fun decode(settings: Properties): GlassWallpaper? {
    val path = settings.getProperty("path")?.takeIf { it.isNotBlank() } ?: return null
    require(!path.startsWith("\\\\") && !path.startsWith("//"))
    val source = File(path)
    require(source.isAbsolute && source.isFile && source.length() in 1..20_000_000L)
    val image = javax.imageio.stream.FileImageInputStream(source).use { stream ->
        val reader = ImageIO.getImageReaders(stream).next()
        try {
            reader.input = stream
            require(reader.formatName.lowercase() in setOf("png", "jpeg"))
            require(reader.getWidth(0).toLong() * reader.getHeight(0) <= 24_000_000L)
            reader.read(0).toComposeImageBitmap()
        } finally {
            reader.dispose()
        }
    }
    return GlassWallpaper(image, settings.level("opacity", 25, 60), settings.level("blur", 12, 40))
}

private fun Properties.level(key: String, default: Int, max: Int) =
    getProperty(key)?.toIntOrNull()?.coerceIn(0, max) ?: default

internal fun readWallpaper(file: File) = decode(settings(file))

internal suspend fun Window.editWallpaper(file: File, apply: (GlassWallpaper?) -> Unit) {
    val values = withContext(Dispatchers.IO) { runCatching { settings(file) }.getOrDefault(Properties()) }
    var opacity by mutableStateOf(values.level("opacity", 25, 60))
    var blur by mutableStateOf(values.level("blur", 12, 40))
    var path by mutableStateOf(values.getProperty("path").orEmpty())
    val label = getString(Res.string.star_choose)
    val clear = getString(Res.string.star_reset)
    val opacityLabel = getString(Res.string.star_opacity)
    val blurLabel = getString(Res.string.star_blur)
    val buttons = listOf(getString(Res.string.win_cancel), getString(Res.string.sn_apply))
    val choice = ToolSheets.show(getString(Res.string.star_wallpaper), buttons) {
        if (path.isNotBlank()) ToolNote(File(path).name)
        androidx.compose.foundation.layout.Row {
            androidx.compose.material3.OutlinedButton(onClick = {
                val chooser = JFileChooser()
                chooser.fileFilter = javax.swing.filechooser.FileNameExtensionFilter("PNG / JPEG", "png", "jpg", "jpeg")
                if (chooser.showOpenDialog(java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow ?: this@editWallpaper) == JFileChooser.APPROVE_OPTION) {
                    path = chooser.selectedFile.absolutePath
                }
            }) { androidx.compose.material3.Text(label) }
            androidx.compose.material3.TextButton(onClick = {
                path = ""
                opacity = 25
                blur = 12
            }) { androidx.compose.material3.Text(clear) }
        }
        ToolNote("$opacityLabel  $opacity%")
        androidx.compose.material3.Slider(
            value = opacity.toFloat(), onValueChange = { opacity = it.toInt() }, valueRange = 0f..60f,
        )
        ToolNote("$blurLabel  $blur dp")
        androidx.compose.material3.Slider(
            value = blur.toFloat(), onValueChange = { blur = it.toInt() }, valueRange = 0f..40f,
        )
    }
    if (choice != 1) return
    if (path.isBlank()) values.clear() else values.setProperty("path", path)
    values.setProperty("opacity", opacity.toString())
    values.setProperty("blur", blur.toString())
    val result = withContext(Dispatchers.IO) { runCatching { decode(values) } }
    if (result.isFailure) {
        ToolSheets.notice(getString(Res.string.star_invalid))
        return
    }
    val saved = withContext(Dispatchers.IO) { runCatching { file.outputStream().use { values.store(it, null) } } }
    if (saved.isSuccess) apply(result.getOrNull()) else ToolSheets.notice(getString(Res.string.pc_failed))
}
