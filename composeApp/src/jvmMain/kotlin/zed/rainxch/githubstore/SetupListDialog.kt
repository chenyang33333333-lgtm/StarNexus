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
import zed.rainxch.githubstore.core.presentation.res.zentra_list_changed
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_list
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_help
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_save
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_merge
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_export
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_previous
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_bindings
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_invalid
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_io
import zed.rainxch.githubstore.core.presentation.res.zentra_category_conflict
import zed.rainxch.githubstore.core.presentation.res.zentra_category_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_category_known
import zed.rainxch.githubstore.core.presentation.res.zentra_category_new
import zed.rainxch.githubstore.core.presentation.res.zentra_category_rename
import zed.rainxch.githubstore.core.presentation.res.zentra_category_select
import java.awt.Window
import java.io.IOException
import javax.swing.JFileChooser
import javax.swing.JList
import javax.swing.ListSelectionModel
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
    val renameAction = options.size
    options.add(getString(Res.string.zentra_category_rename))
    var loaded = false
    var original = ""
    while (true) {
        try {
            if (!loaded) {
                original = withContext(Dispatchers.IO) { SetupList.current().text }
                editor.text = original
                loaded = true
            }
            val action = JOptionPane.showOptionDialog(
                this, content, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, options.toTypedArray(), options.first(),
            )
            if (action <= 0) return
            val raw = editor.text
            if (action == renameAction) {
                val list = SetupList.parse(raw)
                val from = selectGroups(list, true)?.single() ?: continue
                val to = JOptionPane.showInputDialog(this, options[action], from) ?: continue
                editor.text = list.renameCategory(from, to).text
                continue
            }
            when (action) {
                1 -> {
                    withContext(Dispatchers.IO) { SetupList.parse(raw).save(original) }
                    JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
                    return
                }
                2 -> {
                    val picker = JFileChooser()
                    if (picker.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) continue
                    val file = picker.selectedFile
                    val incoming = withContext(Dispatchers.IO) { SetupList.read(file) }
                    previewMerge(SetupList.parse(raw), incoming)?.let { editor.text = it.text }
                }
                3 -> {
                    val list = SetupList.parse(raw)
                    val subset = list.selectCategories(selectGroups(list) ?: continue)
                    val picker = JFileChooser()
                    if (picker.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) continue
                    val file = picker.selectedFile
                    withContext(Dispatchers.IO) { subset.export(file) }
                    JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
                }
                4 -> {
                    val old = withContext(Dispatchers.IO) { SetupList.previous().text }
                    val preview = JTextArea(old, 14, 65).apply { isEditable = false }
                    if (JOptionPane.showConfirmDialog(this, JScrollPane(preview), title, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                        editor.text = old
                    }
                }
                5 -> {
                    val incoming = withContext(Dispatchers.IO) { SetupList.fromBindings() }
                    previewMerge(SetupList.parse(raw), incoming)?.let { editor.text = it.text }
                }
                6 -> {
                    val list = SetupList.parse(raw)
                    val subset = list.selectCategories(selectGroups(list) ?: continue)
                    val link = checkWindowsSources(subset)
                    if (link != null) {
                        open(link)
                        if (raw == withContext(Dispatchers.IO) { SetupList.current().text }) return
                    }
                }
            }
        } catch (_: java.util.ConcurrentModificationException) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_list_changed), title, JOptionPane.WARNING_MESSAGE)
        } catch (_: IllegalArgumentException) {
            JOptionPane.showMessageDialog(this, invalid, title, JOptionPane.ERROR_MESSAGE)
            if (!loaded) return
        } catch (_: IOException) {
            JOptionPane.showMessageDialog(this, failure, title, JOptionPane.ERROR_MESSAGE)
            if (!loaded) return
        }
    }
}

private suspend fun Window.selectGroups(list: SetupList, single: Boolean = false): Set<String>? {
    val counts = list.categories
    if (counts.isEmpty()) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_category_empty))
        return null
    }
    val names = counts.keys.toList()
    val picker = JList(names.map { "${counts[it]}  ·  $it" }.toTypedArray()).apply {
        if (single) selectionMode = ListSelectionModel.SINGLE_SELECTION
        setSelectionInterval(0, if (single) 0 else names.lastIndex)
    }
    val title = getString(if (single) Res.string.zentra_category_rename else Res.string.zentra_category_select)
    if (JOptionPane.showConfirmDialog(this, JScrollPane(picker), title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return null
    return picker.selectedIndices.map { names[it] }.toSet().takeIf { it.isNotEmpty() }
}

private suspend fun Window.previewMerge(current: SetupList, incoming: SetupList): SetupList? {
    val selected = incoming.selectCategories(selectGroups(incoming) ?: return null)
    val review = current.previewImport(selected)
    val sections = listOf(
        getString(Res.string.zentra_category_new) to review.additions.rows,
        getString(Res.string.zentra_category_known) to review.known,
        getString(Res.string.zentra_category_conflict) to review.conflicts,
    )
    val text = sections.joinToString("\n\n") { (heading, items) ->
        "$heading  (${items.size})\n" + items.joinToString("\n")
    }
    val preview = JScrollPane(JTextArea(text, 18, 72).apply { isEditable = false; caretPosition = 0 })
    val title = getString(Res.string.zentra_setup_merge)
    if (review.additions.rows.isEmpty()) {
        JOptionPane.showMessageDialog(this, preview, title, JOptionPane.INFORMATION_MESSAGE)
        return null
    }
    if (JOptionPane.showConfirmDialog(this, preview, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return null
    return current.merge(review.additions)
}
