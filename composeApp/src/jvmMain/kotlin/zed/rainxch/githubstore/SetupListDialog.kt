package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.SetupList
import zed.rainxch.core.domain.system.DesktopOs
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.win_saved
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_check
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_list
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_help
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_save
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_merge
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_export
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_previous
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_bindings
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_invalid
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_io
import java.awt.Window
import java.io.IOException
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea

internal suspend fun Window.editSetupList(open: (String) -> Unit) {
    val title = getString(Res.string.zentra_setup_list)
    val invalid = getString(Res.string.zentra_setup_invalid)
    val failure = getString(Res.string.zentra_setup_io)
    val editor = JTextArea(17, 70)
    val content = arrayOf(
        getString(Res.string.zentra_setup_help),
        "Tools | winget:Microsoft.PowerToys | github:microsoft/PowerToys",
        JScrollPane(editor),
    )
    val options = mutableListOf(
        getString(Res.string.win_cancel),
        getString(Res.string.zentra_setup_save),
        getString(Res.string.zentra_setup_merge),
        getString(Res.string.zentra_setup_export),
        getString(Res.string.zentra_setup_previous),
    )
    if (DesktopOs.isWindows) {
        options.add(getString(Res.string.zentra_setup_bindings))
        options.add(getString(Res.string.zentra_pre_check))
    }
    var loaded = false
    while (true) {
        try {
            if (!loaded) {
                editor.text = withContext(Dispatchers.IO) { SetupList.current().text }
                loaded = true
            }
            val action = JOptionPane.showOptionDialog(
                this, content, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, options.toTypedArray(), options.first(),
            )
            if (action <= 0) return
            val raw = editor.text
            when (action) {
                1 -> {
                    withContext(Dispatchers.IO) { SetupList.parse(raw).save() }
                    JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
                    return
                }
                2 -> {
                    val picker = JFileChooser()
                    if (picker.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) continue
                    val file = picker.selectedFile
                    editor.text = withContext(Dispatchers.IO) { SetupList.parse(raw).merge(SetupList.read(file)).text }
                }
                3 -> {
                    val picker = JFileChooser()
                    if (picker.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) continue
                    val file = picker.selectedFile
                    withContext(Dispatchers.IO) { SetupList.parse(raw).export(file) }
                    JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
                }
                4 -> {
                    val old = withContext(Dispatchers.IO) { SetupList.previous().text }
                    val preview = JTextArea(old, 14, 65).apply { isEditable = false }
                    if (JOptionPane.showConfirmDialog(this, JScrollPane(preview), title, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                        editor.text = old
                    }
                }
                5 -> editor.text = withContext(Dispatchers.IO) { SetupList.parse(raw).merge(SetupList.fromBindings()).text }
                6 -> {
                    val link = checkWindowsSources(SetupList.parse(raw))
                    if (link != null) {
                        open(link)
                        if (raw == withContext(Dispatchers.IO) { SetupList.current().text }) return
                    }
                }
            }
        } catch (_: IllegalArgumentException) {
            JOptionPane.showMessageDialog(this, invalid, title, JOptionPane.ERROR_MESSAGE)
            if (!loaded) return
        } catch (_: IOException) {
            JOptionPane.showMessageDialog(this, failure, title, JOptionPane.ERROR_MESSAGE)
            if (!loaded) return
        }
    }
}
