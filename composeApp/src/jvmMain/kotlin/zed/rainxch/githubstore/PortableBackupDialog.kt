package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.PortableBackup
import zed.rainxch.core.data.services.external.PortableLibrary
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_saved
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_dest
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_note
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_source
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_backup_only
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_changed
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_compare
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_local_only
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_pick
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_restore_note
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_same
import javax.swing.JCheckBox
import javax.swing.JList
import java.awt.Window
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea

internal suspend fun Window.copyPortableData(
    library: PortableLibrary,
    entry: PortableLibrary.Entry,
    title: String,
    restore: Boolean,
) {
    fun choose(label: String): Path? {
        val chooser = JFileChooser().apply {
            dialogTitle = label
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null
        return chooser.selectedFile.toPath()
    }
    try {
        val backup = if (restore) choose(getString(Res.string.zentra_pb_source)) ?: return else null
        val note = getString(if (restore) Res.string.zentra_pb_restore_note else Res.string.zentra_pb_note)
        val source = listOf(note, entry.program, backup ?: entry.data).joinToString("\n")
        val compare = JCheckBox(getString(Res.string.zentra_pb_compare))
        val consent = if (restore) arrayOf(source, compare, entry.data.toString()) else arrayOf(source)
        if (JOptionPane.showConfirmDialog(this, consent, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        val plan = PortableBackup.preview(entry, backup)
        val names = if (restore) selectBackupEntries(plan, compare.isSelected, title) ?: return else null
        val approved = PortableBackup.selected(plan, names)
        val parent = choose(getString(Res.string.zentra_pb_dest)) ?: return
        val details = approved.joinToString("\n") { "${it.bytes} B   ${it.name}" }
        val output = JTextArea(details, 14, 70).apply {
            isEditable = false
            caretPosition = 0
        }
        val prompt = arrayOf(source, "→ $parent", "${approved.sumOf { it.bytes }} B", JScrollPane(output))
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        val result = PortableBackup.copy(library, plan, parent, names)
        JOptionPane.showMessageDialog(this, getString(Res.string.win_saved) + "\n" + result)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_backup_failed), title, JOptionPane.ERROR_MESSAGE)
    }
}

private suspend fun Window.selectBackupEntries(plan: PortableBackup.Plan, compare: Boolean, title: String): Set<String>? {
    val differences = if (compare) PortableBackup.compare(plan) else emptyMap()
    val labels = mapOf(
        PortableBackup.Difference.SAME to getString(Res.string.zentra_pb_same),
        PortableBackup.Difference.CHANGED to getString(Res.string.zentra_pb_changed),
        PortableBackup.Difference.BACKUP_ONLY to getString(Res.string.zentra_pb_backup_only),
    )
    val rows = plan.files.map { item ->
        val status = labels[differences[item.name]].orEmpty()
        val size = if (item.digest == "dir") "📁" else "${item.bytes} B"
        "$size   $status   ${item.name}"
    }
    val picker = JList(rows.toTypedArray()).apply {
        setSelectionInterval(0, rows.lastIndex)
        visibleRowCount = 12
    }
    val scroll = JScrollPane(picker).apply { preferredSize = java.awt.Dimension(760, 260) }
    val content = mutableListOf<Any>(getString(Res.string.zentra_pb_pick), scroll)
    val local = differences.filterValues { it == PortableBackup.Difference.LOCAL_ONLY }.keys
    if (local.isNotEmpty()) {
        content.add(getString(Res.string.zentra_pb_local_only))
        content.add(JScrollPane(JTextArea(local.joinToString("\n"), 4, 60).apply { isEditable = false }))
    }
    if (JOptionPane.showConfirmDialog(this, content.toTypedArray(), title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return null
    return picker.selectedIndices.map { plan.files[it].name }.toSet().takeIf { it.isNotEmpty() }
}
