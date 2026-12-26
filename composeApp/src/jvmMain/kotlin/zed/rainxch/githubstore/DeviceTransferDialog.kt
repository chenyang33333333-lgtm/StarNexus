package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.services.external.DeviceTransfer
import zed.rainxch.core.data.services.external.DeviceTransferStore
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.win_saved
import zed.rainxch.githubstore.core.presentation.res.pc_sync_title
import zed.rainxch.githubstore.core.presentation.res.pc_sync_export
import zed.rainxch.githubstore.core.presentation.res.pc_sync_import
import zed.rainxch.githubstore.core.presentation.res.pc_sync_note
import zed.rainxch.githubstore.core.presentation.res.pc_sync_privacy
import zed.rainxch.githubstore.core.presentation.res.pc_sync_bindings
import zed.rainxch.githubstore.core.presentation.res.pc_sync_settings
import zed.rainxch.githubstore.core.presentation.res.pc_sync_replace
import zed.rainxch.githubstore.core.presentation.res.pc_sync_favorites
import zed.rainxch.githubstore.core.presentation.res.pc_sync_groups
import zed.rainxch.githubstore.core.presentation.res.pc_sync_setup
import zed.rainxch.githubstore.core.presentation.res.pc_sync_excluded
import zed.rainxch.githubstore.core.presentation.res.pc_sync_conflicts
import zed.rainxch.githubstore.core.presentation.res.pc_sync_known
import zed.rainxch.githubstore.core.presentation.res.pc_sync_merge
import zed.rainxch.githubstore.core.presentation.res.pc_sync_empty
import zed.rainxch.githubstore.core.presentation.res.pc_sync_done
import zed.rainxch.githubstore.core.presentation.res.pc_sync_failed
import zed.rainxch.githubstore.core.presentation.res.pc_sync_partial
import zed.rainxch.githubstore.core.presentation.res.pc_sync_stale
import zed.rainxch.githubstore.core.presentation.res.pc_sync_changes
import zed.rainxch.githubstore.core.presentation.res.pc_sync_system
import zed.rainxch.githubstore.core.presentation.res.pc_sync_open
import zed.rainxch.githubstore.core.presentation.res.pc_sync_save
import java.awt.Window
import java.util.ConcurrentModificationException
import javax.swing.JCheckBox
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea

private fun transferText(text: String) = JScrollPane(
    JTextArea(text, 18, 68).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        caretPosition = 0
    },
)

private suspend fun DeviceTransfer.Snapshot.describe() = buildString {
    appendLine(getString(Res.string.pc_sync_favorites) + " · " + favorites.size)
    favorites.forEach { appendLine(it.source + "  #" + it.id) }
    appendLine(getString(Res.string.pc_sync_groups) + " · " + groups.values.sumOf { it.size })
    groups.forEach { (name, keys) -> keys.forEach { appendLine("$name | $it") } }
    appendLine(getString(Res.string.pc_sync_setup))
    appendLine(setup)
    preferences?.let {
        appendLine(it.theme.name + " · " + it.font.name + " · " + (it.language ?: getString(Res.string.pc_sync_system)))
    }
}

internal suspend fun Window.deviceTransfer(open: (String) -> Unit) {
    val title = getString(Res.string.pc_sync_title)
    val cancel = getString(Res.string.win_cancel)
    fun choose(body: Any, vararg actions: String): Int =
        JOptionPane.showOptionDialog(
            this, body, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
            null, arrayOf(cancel, *actions), cancel,
        )
    val bindings = JCheckBox(getString(Res.string.pc_sync_bindings))
    val settings = JCheckBox(getString(Res.string.pc_sync_settings))
    val menu = arrayOf(getString(Res.string.pc_sync_note), getString(Res.string.pc_sync_privacy), bindings, settings)
    val action = choose(menu, getString(Res.string.pc_sync_export), getString(Res.string.pc_sync_import))
    if (action <= 0) return
    var applying = false
    try {
        val koin = GlobalContext.get()
        val store = DeviceTransferStore(koin.get(), koin.get())
        val chooser = JFileChooser().apply { dialogTitle = title }
        if (action == 1) {
            val include = bindings.isSelected
            val local = withContext(Dispatchers.IO) { store.current(include) }
            val data = local.data.copy(preferences = local.data.preferences.takeIf { settings.isSelected })
            val summary = getString(Res.string.pc_sync_excluded) + " · " + local.excluded + "\n" + data.describe()
            if (data == DeviceTransfer.Snapshot()) {
                JOptionPane.showMessageDialog(this, getString(Res.string.pc_sync_empty))
                return
            }
            if (choose(transferText(summary), getString(Res.string.pc_sync_save)) != 1) return
            chooser.selectedFile = java.io.File("zentra-transfer.zentra")
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return
            val file = chooser.selectedFile.toPath()
            withContext(Dispatchers.IO) {
                DeviceTransfer.write(file, data)
                check(DeviceTransfer.read(file) == data)
            }
            JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
            return
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
        val file = chooser.selectedFile.toPath()
        val review = withContext(Dispatchers.IO) { store.review(file) }
        val delta = review.delta
        val changes = delta.additions
        val preview = buildString {
            appendLine(getString(Res.string.pc_sync_changes))
            appendLine(getString(Res.string.pc_sync_known) + " · " + delta.duplicates)
            appendLine(getString(Res.string.pc_sync_conflicts) + " · " + delta.conflicts.size)
            delta.conflicts.forEach { appendLine(it) }
            appendLine(changes.describe())
        }
        val replace = JCheckBox(getString(Res.string.pc_sync_replace)).apply { isVisible = changes.preferences != null }
        if (changes == DeviceTransfer.Snapshot()) {
            JOptionPane.showMessageDialog(this, transferText(preview), title, JOptionPane.INFORMATION_MESSAGE)
            return
        }
        if (choose(arrayOf<Any>(transferText(preview), replace), getString(Res.string.pc_sync_merge)) != 1) return
        val prefs = replace.isSelected
        if (!prefs && changes.copy(preferences = null) == DeviceTransfer.Snapshot()) return
        applying = true
        withContext(Dispatchers.IO) { store.apply(review, prefs) }
        applying = false
        if (choose(getString(Res.string.pc_sync_done), getString(Res.string.pc_sync_open)) == 1) editSetupList(open)
    } catch (e: CancellationException) {
        throw e
    } catch (_: ConcurrentModificationException) {
        JOptionPane.showMessageDialog(this, getString(Res.string.pc_sync_stale), title, JOptionPane.WARNING_MESSAGE)
    } catch (_: Exception) {
        val error = if (applying) Res.string.pc_sync_partial else Res.string.pc_sync_failed
        JOptionPane.showMessageDialog(this, getString(error), title, JOptionPane.ERROR_MESSAGE)
    }
}
