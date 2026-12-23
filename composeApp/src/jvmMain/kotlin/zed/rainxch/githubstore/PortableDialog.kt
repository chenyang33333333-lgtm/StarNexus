package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.PortableZip
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_confirm
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_done
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_error
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_title
import java.awt.Window
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.filechooser.FileNameExtensionFilter

internal suspend fun Window.extractPortableZip() {
    val title = getString(Res.string.zentra_zip_title)
    val file = JFileChooser().apply {
        dialogTitle = title
        fileFilter = FileNameExtensionFilter("ZIP", "zip")
        isAcceptAllFileFilterUsed = false
    }
    if (file.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
    try {
        val source = file.selectedFile.toPath()
        val preview = PortableZip.inspect(source)
        val folder = JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        }
        if (folder.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
        val parent = folder.selectedFile.toPath()
        val target = parent.resolve(file.selectedFile.nameWithoutExtension)
        val message = listOf(
            getString(Res.string.zentra_zip_confirm),
            target.toString(),
            "SHA-256  ${preview.sha256}",
            "${preview.bytes} B · EXE × ${preview.programs.size}",
            preview.programs.take(5).joinToString("\n"),
        ).joinToString("\n")
        if (JOptionPane.showConfirmDialog(this, message, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        val result = PortableZip.unpack(source, parent, preview)
        offerPortableRegistration(result, preview, getString(Res.string.zentra_zip_done))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_zip_error), title, JOptionPane.ERROR_MESSAGE)
    }
}
