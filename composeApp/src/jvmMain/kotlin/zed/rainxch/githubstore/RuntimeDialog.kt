package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.RuntimeInventory
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_note
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_title
import java.awt.Window
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea

internal suspend fun Window.showRuntimeInventory() {
    val title = getString(Res.string.zentra_runtime_title)
    val report =
        withContext(Dispatchers.IO) {
            val apps = WindowsInventory.scan()
            RuntimeInventory.classify(apps)
        }
    val missing = getString(Res.string.zentra_runtime_missing)
    val text =
        report.entries.joinToString("\n\n") { (family, matches) ->
            val details =
                matches.joinToString("\n") { app ->
                    listOf(app.label, app.version).filter { it.isNotBlank() }.joinToString(" · ")
                }
            family.title + "\n" + details.ifEmpty { missing }
        }
    val output =
        JTextArea(text + "\n\n" + getString(Res.string.zentra_runtime_note), 22, 72).apply {
            isEditable = false
            lineWrap = true
            wrapStyleWord = true
            caretPosition = 0
        }
    JOptionPane.showMessageDialog(this, JScrollPane(output), title, JOptionPane.PLAIN_MESSAGE)
}
