package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.PendingUpdates
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_check
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_dismiss
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_later
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_move
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_notice
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_saved
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_title
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_result_installed
import java.awt.Window
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.ListSelectionModel

internal suspend fun Window.reviewPendingUpdates(): Boolean {
    val store = PendingUpdates()
    val title = getString(Res.string.zentra_pending_title)
    val options = arrayOf(
        getString(Res.string.zentra_pending_later),
        getString(Res.string.zentra_pending_check),
        getString(Res.string.zentra_pending_dismiss),
    )
    while (true) {
        val tasks = withContext(Dispatchers.IO) { store.list() }
        if (tasks.isEmpty()) return true
        val labels = tasks.map { listOf(it.source, it.label, it.version).joinToString("  |  ") }
        val picker = JList(labels.toTypedArray()).apply {
            selectionMode = ListSelectionModel.SINGLE_SELECTION
            selectedIndex = 0
        }
        val prompt = arrayOf(getString(Res.string.zentra_pending_notice), JScrollPane(picker))
        val action = JOptionPane.showOptionDialog(
            this, prompt, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options.first(),
        )
        if (action < 0) return false
        if (action == 0) return true
        val task = tasks.getOrNull(picker.selectedIndex) ?: continue
        if (action == 2) {
            val choice = JOptionPane.showConfirmDialog(this, labels[picker.selectedIndex], options[2], JOptionPane.OK_CANCEL_OPTION)
            if (choice == JOptionPane.OK_OPTION) withContext(Dispatchers.IO) { store.dismiss(task) }
            continue
        }
        val found = withContext(Dispatchers.IO) { store.preview(task) }
        if (found == null) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pending_unknown), title, JOptionPane.WARNING_MESSAGE)
            continue
        }
        val changed = found.id != task.oldId
        if (changed) {
            val lines = listOf(task.source, found.label, found.version, found.publisher, task.code, task.oldId + " →", found.id)
            val details = JTextArea(lines.joinToString("\n"), 8, 68).apply { isEditable = false }
            val preview = arrayOf(getString(Res.string.zentra_pending_move), JScrollPane(details))
            if (JOptionPane.showConfirmDialog(this, preview, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) continue
            withContext(Dispatchers.IO) { store.confirm(task, found) }
        } else {
            withContext(Dispatchers.IO) { store.dismiss(task) }
        }
        val message = if (changed) Res.string.zentra_pending_saved else Res.string.zentra_result_installed
        JOptionPane.showMessageDialog(this, getString(message), title, JOptionPane.INFORMATION_MESSAGE)
    }
}
