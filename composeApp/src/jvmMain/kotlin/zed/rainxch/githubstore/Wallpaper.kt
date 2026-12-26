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
import javax.swing.JButton
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JSlider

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
    val opacity = JSlider(0, 60, values.level("opacity", 25, 60))
    val blur = JSlider(0, 40, values.level("blur", 12, 40))
    val label = getString(Res.string.star_choose)
    val pick = JButton(values.getProperty("path")?.let { File(it).name } ?: label)
    pick.addActionListener {
        val chooser = JFileChooser()
        chooser.fileFilter = javax.swing.filechooser.FileNameExtensionFilter("PNG / JPEG", "png", "jpg", "jpeg")
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            values.setProperty("path", chooser.selectedFile.absolutePath)
            pick.text = chooser.selectedFile.name
        }
    }
    val reset = JButton(getString(Res.string.star_reset))
    reset.addActionListener {
        values.clear()
        pick.text = label
        opacity.value = 25
        blur.value = 12
    }
    val fields = arrayOf<Any>(pick, getString(Res.string.star_opacity), opacity, getString(Res.string.star_blur), blur, reset)
    if (JOptionPane.showConfirmDialog(this, fields, getString(Res.string.star_wallpaper), 2, -1) != 0) return
    values.setProperty("opacity", opacity.value.toString())
    values.setProperty("blur", blur.value.toString())
    val result = withContext(Dispatchers.IO) { runCatching { decode(values) } }
    if (result.isFailure) {
        JOptionPane.showMessageDialog(this, getString(Res.string.star_invalid))
        return
    }
    val saved = withContext(Dispatchers.IO) { runCatching { file.outputStream().use { values.store(it, null) } } }
    if (saved.isSuccess) apply(result.getOrNull()) else JOptionPane.showMessageDialog(this, getString(Res.string.pc_failed))
}
