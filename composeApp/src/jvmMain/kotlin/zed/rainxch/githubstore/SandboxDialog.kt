package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.SandboxTrial
import zed.rainxch.core.data.services.SandboxTrial.Check
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.sandbox_architecture
import zed.rainxch.githubstore.core.presentation.res.sandbox_blocked
import zed.rainxch.githubstore.core.presentation.res.sandbox_clean
import zed.rainxch.githubstore.core.presentation.res.sandbox_cleanup
import zed.rainxch.githubstore.core.presentation.res.sandbox_client
import zed.rainxch.githubstore.core.presentation.res.sandbox_cores
import zed.rainxch.githubstore.core.presentation.res.sandbox_disk
import zed.rainxch.githubstore.core.presentation.res.sandbox_done
import zed.rainxch.githubstore.core.presentation.res.sandbox_edition
import zed.rainxch.githubstore.core.presentation.res.sandbox_error
import zed.rainxch.githubstore.core.presentation.res.sandbox_fail
import zed.rainxch.githubstore.core.presentation.res.sandbox_feature
import zed.rainxch.githubstore.core.presentation.res.sandbox_launch
import zed.rainxch.githubstore.core.presentation.res.sandbox_launcher
import zed.rainxch.githubstore.core.presentation.res.sandbox_memory
import zed.rainxch.githubstore.core.presentation.res.sandbox_notice
import zed.rainxch.githubstore.core.presentation.res.sandbox_pass
import zed.rainxch.githubstore.core.presentation.res.sandbox_pick
import zed.rainxch.githubstore.core.presentation.res.sandbox_title
import zed.rainxch.githubstore.core.presentation.res.sandbox_unknown
import zed.rainxch.githubstore.core.presentation.res.sandbox_virtualization
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import java.awt.Window
import java.io.IOException
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JTextArea
import javax.swing.filechooser.FileNameExtensionFilter

private fun sandboxText(value: String) =
    JTextArea(value, 0, 48).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        isOpaque = false
    }

internal suspend fun Window.sandboxTrial() {
    val title = getString(Res.string.sandbox_title)
    val cancel = getString(Res.string.win_cancel)

    fun accept(
        message: String,
        action: String,
    ): Boolean =
        JOptionPane.showOptionDialog(
            this,
            sandboxText(message),
            title,
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.WARNING_MESSAGE,
            null,
            arrayOf(cancel, action),
            cancel,
        ) == 1

    try {
        val checks = withContext(Dispatchers.IO) { SandboxTrial.inspect() }
        val report =
            checks
                .map { (key, value) ->
                    val name =
                        when (key) {
                            Check.Client -> Res.string.sandbox_client
                            Check.Edition -> Res.string.sandbox_edition
                            Check.Architecture -> Res.string.sandbox_architecture
                            Check.Memory -> Res.string.sandbox_memory
                            Check.Disk -> Res.string.sandbox_disk
                            Check.Cores -> Res.string.sandbox_cores
                            Check.Virtualization -> Res.string.sandbox_virtualization
                            Check.Feature -> Res.string.sandbox_feature
                            Check.Launcher -> Res.string.sandbox_launcher
                        }
                    val result =
                        when (value) {
                            true -> Res.string.sandbox_pass
                            false -> Res.string.sandbox_fail
                            null -> Res.string.sandbox_unknown
                        }
                    getString(name) + "    " + getString(result)
                }.joinToString("\n") + "\n\n"
        if (checks.values.any { it != true }) {
            val text = report + getString(Res.string.sandbox_blocked)
            JOptionPane.showMessageDialog(this, sandboxText(text), title, JOptionPane.WARNING_MESSAGE)
            return
        }
        if (!accept(report + getString(Res.string.sandbox_notice), getString(Res.string.sandbox_pick))) return
        val chooser =
            JFileChooser().apply {
                dialogTitle = title
                fileFilter = FileNameExtensionFilter("*.exe, *.msi", "exe", "msi")
                isAcceptAllFileFilterUsed = false
            }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
        val file = chooser.selectedFile.toPath()
        val action = getString(Res.string.sandbox_launch)
        val root =
            withContext(Dispatchers.IO) {
                SandboxTrial.launch(file) { review -> reviewInstaller(review, "$title · ${file.fileName}", action) }
            } ?: return
        if (accept(getString(Res.string.sandbox_done) + "\n$root", getString(Res.string.sandbox_clean))) {
            try {
                withContext(Dispatchers.IO) { SandboxTrial.clean(root) }
            } catch (_: IOException) {
                val text = getString(Res.string.sandbox_cleanup) + "\n$root"
                JOptionPane.showMessageDialog(this, sandboxText(text), title, JOptionPane.ERROR_MESSAGE)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.sandbox_error), title, JOptionPane.ERROR_MESSAGE)
    }
}
