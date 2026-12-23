package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.PortableLibrary
import zed.rainxch.core.data.services.external.PortableShortcut
import zed.rainxch.core.data.services.external.PortableZip
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_shortcut
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_backup
import zed.rainxch.githubstore.core.presentation.res.zentra_pb_restore
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_pick
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_link_error
import zed.rainxch.githubstore.core.presentation.res.win_saved
import java.nio.file.Path
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_add
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_data
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_error
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_forget
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_ok
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_title
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_verify
import java.awt.Window
import javax.swing.JFileChooser
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.ListSelectionModel
import javax.swing.filechooser.FileNameExtensionFilter

internal suspend fun Window.managePortableApps() {
    val title = getString(Res.string.zentra_portable_title)
    val actions = arrayOf(
        getString(Res.string.zentra_portable_add),
        getString(Res.string.zentra_portable_verify),
        getString(Res.string.zentra_portable_forget),
        getString(Res.string.zentra_portable_shortcut),
        getString(Res.string.zentra_pb_backup),
        getString(Res.string.zentra_pb_restore),
        getString(Res.string.win_cancel),
    )
    try {
        val library = withContext(Dispatchers.IO) { PortableLibrary() }
        while (true) {
            val entries = withContext(Dispatchers.IO) { library.entries() }
            val list = JList(entries.toTypedArray()).apply {
                selectionMode = ListSelectionModel.SINGLE_SELECTION
                if (entries.isNotEmpty()) selectedIndex = 0
            }
            val choice = JOptionPane.showOptionDialog(
                this, JScrollPane(list), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, actions, actions.last(),
            )
            if (choice !in 0..5) return
            val entry = if (choice == 0) choosePortable(library) else list.selectedValue
            if (entry == null) continue
            if (choice >= 4) {
                copyPortableData(library, entry, actions[choice], choice == 5)
                continue
            }
            if (choice == 3) {
                createShortcut(library, entry, actions[choice])
                continue
            }
            val details = listOf(actions[choice], entry.program, entry.data, entry.digest).joinToString("\n")
            if (choice == 1) {
                val same = withContext(Dispatchers.IO) { library.preview(entry.program, entry.data) == entry }
                val status = if (same) Res.string.zentra_portable_ok else Res.string.zentra_portable_error
                JOptionPane.showMessageDialog(this, details + "\n" + getString(status))
            } else if (JOptionPane.showConfirmDialog(this, details, title, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                withContext(Dispatchers.IO) {
                    if (choice == 0) library.register(entry) else library.forget(entry)
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_portable_error), title, JOptionPane.ERROR_MESSAGE)
    }
}

private suspend fun Window.createShortcut(library: PortableLibrary, entry: PortableLibrary.Entry, title: String) {
    val folder = JFileChooser().apply {
        dialogTitle = title
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    if (folder.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
    try {
        val parent = folder.selectedFile.toPath()
        val target = withContext(Dispatchers.IO) { PortableShortcut.destination(entry, parent) }
        val prompt = listOf(entry.program, entry.digest, target).joinToString("\n")
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        withContext(Dispatchers.IO) { PortableShortcut.create(library, entry, target) }
        JOptionPane.showMessageDialog(this, getString(Res.string.win_saved) + "\n" + target)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_portable_link_error), title, JOptionPane.ERROR_MESSAGE)
    }
}

internal suspend fun Window.offerPortableRegistration(root: Path, archive: PortableZip.Preview, done: String) {
    val title = getString(Res.string.zentra_portable_pick)
    val list = JList(archive.programs.toTypedArray()).apply {
        putClientProperty("html.disable", true)
        selectionMode = ListSelectionModel.SINGLE_SELECTION
    }
    val options = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_portable_add))
    val choice = JOptionPane.showOptionDialog(
        this, arrayOf("$done\n$root", JScrollPane(list)), title, JOptionPane.DEFAULT_OPTION,
        JOptionPane.PLAIN_MESSAGE, null, options, options.first(),
    )
    if (choice != 1) return
    val name = list.selectedValue ?: return
    try {
        val folder = chooseDataFolder(root) ?: return
        val library = withContext(Dispatchers.IO) { PortableLibrary() }
        val entry = withContext(Dispatchers.IO) { library.extracted(root, archive, name, folder) }
        val details = listOf(options.last(), entry.program, entry.data, entry.digest).joinToString("\n")
        if (JOptionPane.showConfirmDialog(this, details, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        withContext(Dispatchers.IO) { library.register(entry) }
        JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_portable_error), title, JOptionPane.ERROR_MESSAGE)
    }
}

private suspend fun Window.choosePortable(library: PortableLibrary): PortableLibrary.Entry? {
    val file = JFileChooser().apply {
        fileFilter = FileNameExtensionFilter("EXE", "exe")
        isAcceptAllFileFilterUsed = false
    }
    if (file.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null
    val program = file.selectedFile.toPath()
    val folder = chooseDataFolder(program.parent) ?: return null
    return withContext(Dispatchers.IO) { library.preview(program, folder) }
}

private suspend fun Window.chooseDataFolder(parent: Path): Path? {
    val data = JFileChooser(parent.toFile()).apply {
        dialogTitle = getString(Res.string.zentra_portable_data)
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    if (data.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null
    return data.selectedFile.toPath()
}
