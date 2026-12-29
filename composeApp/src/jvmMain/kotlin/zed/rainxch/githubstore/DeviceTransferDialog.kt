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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import javax.swing.JFileChooser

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
    suspend fun choose(body: String, action: String) =
        ToolSheets.show(title, listOf(cancel, action)) { ToolPreview(body) }
    val fields = listOf(getString(Res.string.pc_sync_bindings), getString(Res.string.pc_sync_settings))
    val note = getString(Res.string.pc_sync_note)
    val privacy = getString(Res.string.pc_sync_privacy)
    var selected by mutableStateOf(emptySet<Int>())
    val actions = listOf(cancel, getString(Res.string.pc_sync_export), getString(Res.string.pc_sync_import))
    val action = ToolSheets.show(title, actions) {
        ToolNote(note)
        ToolNote(privacy)
        ToolChoices(fields, { it in selected }) { selected = if (it in selected) selected - it else selected + it }
    }
    if (action <= 0) return
    var applying = false
    try {
        val koin = GlobalContext.get()
        val store = DeviceTransferStore(koin.get(), koin.get())
        val chooser = JFileChooser().apply { dialogTitle = title }
        if (action == 1) {
            val include = 0 in selected
            val local = withContext(Dispatchers.IO) { store.current(include) }
            val data = local.data.copy(preferences = local.data.preferences.takeIf { 1 in selected })
            val summary = getString(Res.string.pc_sync_excluded) + " · " + local.excluded + "\n" + data.describe()
            if (data == DeviceTransfer.Snapshot()) {
                ToolSheets.notice(getString(Res.string.pc_sync_empty))
                return
            }
            if (choose(summary, getString(Res.string.pc_sync_save)) != 1) return
            chooser.selectedFile = java.io.File("zentra-transfer.zentra")
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return
            val file = chooser.selectedFile.toPath()
            withContext(Dispatchers.IO) {
                DeviceTransfer.write(file, data)
                check(DeviceTransfer.read(file) == data)
            }
            DesktopInbox.history.post(title, getString(Res.string.win_saved))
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
        val replaceLabel = getString(Res.string.pc_sync_replace)
        var replace by mutableStateOf(false)
        if (changes == DeviceTransfer.Snapshot()) {
            ToolSheets.notice(preview, title)
            return
        }
        val merge = ToolSheets.show(title, listOf(cancel, getString(Res.string.pc_sync_merge))) {
            ToolPreview(preview)
            if (changes.preferences != null) ToolChoices(listOf(replaceLabel), { replace }) { replace = !replace }
        }
        if (merge != 1) return
        val prefs = replace && changes.preferences != null
        if (!prefs && changes.copy(preferences = null) == DeviceTransfer.Snapshot()) {
            DesktopInbox.history.post(title, getString(Res.string.pc_sync_empty))
            return
        }
        applying = true
        withContext(Dispatchers.IO) { store.apply(review, prefs) }
        applying = false
        DesktopInbox.history.post(title, getString(Res.string.pc_sync_done))
        if (choose(getString(Res.string.pc_sync_done), getString(Res.string.pc_sync_open)) == 1) editSetupList(open)
    } catch (e: CancellationException) {
        throw e
    } catch (_: ConcurrentModificationException) {
        DesktopInbox.history.post(title, getString(Res.string.pc_sync_stale), true)
    } catch (_: Exception) {
        val error = if (applying) Res.string.pc_sync_partial else Res.string.pc_sync_failed
        DesktopInbox.history.post(title, getString(error), true)
        if (applying) ToolSheets.notice(getString(error), title)
    }
}
