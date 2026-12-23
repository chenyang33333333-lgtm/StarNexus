package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.services.external.FavoriteCollections
import zed.rainxch.core.domain.repository.FavouritesRepository
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.win_saved
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_export
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_manage
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_merge
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_note
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_pick
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_rename
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_add
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_all
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_error
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_hint
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_name
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_none
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_remove
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_title
import zed.rainxch.githubstore.core.presentation.res.zentra_list_add
import java.awt.Window
import javax.swing.JComboBox
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane

internal suspend fun Window.favoriteCollections() {
    val title = getString(Res.string.zentra_collection_title)
    val actions = arrayOf(
        getString(Res.string.win_cancel), getString(Res.string.zentra_collection_add),
        getString(Res.string.zentra_collection_remove), getString(Res.string.zentra_list_add),
        getString(Res.string.zentra_collection_manage),
    )
    try {
        val store = withContext(Dispatchers.IO) { FavoriteCollections() }
        var current: String? = null
        while (true) {
            val (groups, projects) = withContext(Dispatchers.IO) {
                val favorites = GlobalContext.get().get<FavouritesRepository>().getAllFavorites().first()
                store.read() to favorites.mapNotNull(FavoriteCollections::project)
            }
            val names = groups.keys.sorted()
            val selector = JComboBox((listOf(getString(Res.string.zentra_collection_all)) + names.map { "· $it" }).toTypedArray())
            selector.selectedIndex = names.indexOf(current) + 1
            val list = JList<String>()
            val none = getString(Res.string.zentra_collection_none)
            val status = javax.swing.JLabel()
            fun selectedGroup() = names.getOrNull(selector.selectedIndex - 1)
            fun visible() = FavoriteCollections.members(projects, selectedGroup()?.let { groups[it] })
            fun refresh() {
                val items = visible()
                list.setListData(items.map { it.url }.toTypedArray())
                status.text = if (items.isEmpty()) none else items.size.toString()
            }
            selector.addActionListener { refresh() }
            refresh()
            val prompt = arrayOf(getString(Res.string.zentra_collection_hint), selector, status, JScrollPane(list))
            val action = JOptionPane.showOptionDialog(
                this, prompt, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, actions, actions.first(),
            )
            if (action <= 0) return
            current = selectedGroup()
            if (action == 4) {
                current = manageGroups(store, groups, current)
                continue
            }
            val rows = visible()
            val selected = list.selectedIndices.map { rows[it] }
            if (selected.isEmpty()) continue
            if (action == 3) {
                addSearchProjects(selected)
                continue
            }
            val target = if (action == 1) {
                val input = JComboBox(names.toTypedArray()).apply { isEditable = true; selectedItem = current ?: "" }
                val question = arrayOf(getString(Res.string.zentra_collection_name), input)
                if (JOptionPane.showConfirmDialog(this, question, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) continue
                input.editor.item.toString().trim()
            } else current ?: continue
            val preview = javax.swing.JTextArea(target + "\n" + selected.joinToString("\n") { it.url }, 10, 60)
            preview.isEditable = false
            if (JOptionPane.showConfirmDialog(this, JScrollPane(preview), actions[action], JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) continue
            withContext(Dispatchers.IO) { store.change(groups, target, selected, action == 1) }
            current = target
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_collection_error), title, JOptionPane.ERROR_MESSAGE)
    }
}

private suspend fun Window.manageGroups(
    store: FavoriteCollections,
    groups: Map<String, Set<String>>,
    current: String?,
): String? {
    val title = getString(Res.string.zentra_collection_manage)
    val options = arrayOf(
        getString(Res.string.win_cancel), getString(Res.string.zentra_collection_rename),
        getString(Res.string.zentra_collection_export), getString(Res.string.zentra_collection_merge),
    )
    val scope = current ?: getString(Res.string.zentra_collection_all)
    val choice = JOptionPane.showOptionDialog(
        this, javax.swing.JTextArea(scope).apply { isEditable = false }, title, JOptionPane.DEFAULT_OPTION,
        JOptionPane.PLAIN_MESSAGE, null, options, options.first(),
    )
    if (choice <= 0) return current
    if (choice == 1) {
        if (current == null) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_collection_pick))
            return null
        }
        val name = JOptionPane.showInputDialog(this, options[1], current)?.trim() ?: return current
        if (name == current) return current
        withContext(Dispatchers.IO) { store.rename(groups, current, name) }
        return name
    }
    val picker = javax.swing.JFileChooser()
    val exporting = choice == 2
    val answer = if (exporting) picker.showSaveDialog(this) else picker.showOpenDialog(this)
    if (answer != javax.swing.JFileChooser.APPROVE_OPTION) return current
    val file = picker.selectedFile.toPath()
    val items = if (exporting) {
        if (current == null) groups else mapOf(current to groups.getValue(current))
    } else {
        withContext(Dispatchers.IO) { FavoriteCollections.importFrom(file) }
    }
    if (items.isEmpty()) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_collection_none))
        return current
    }
    val text = items.entries.joinToString("\n\n") { (name, keys) -> name + "\n" + keys.joinToString("\n") }
    val preview = javax.swing.JTextArea(text, 14, 64).apply { isEditable = false; caretPosition = 0 }
    val prompt = arrayOf(getString(Res.string.zentra_collection_note), file.toString(), JScrollPane(preview))
    if (JOptionPane.showConfirmDialog(this, prompt, options[choice], JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return current
    withContext(Dispatchers.IO) {
        if (exporting) FavoriteCollections.exportTo(file, items) else store.merge(groups, items)
    }
    JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
    return current
}
