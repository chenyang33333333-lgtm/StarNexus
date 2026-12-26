package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.data.services.external.InstallReview
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.pc_review
import zed.rainxch.githubstore.core.presentation.res.pc_related
import zed.rainxch.githubstore.core.presentation.res.pc_running
import zed.rainxch.githubstore.core.presentation.res.pc_unknown
import zed.rainxch.githubstore.core.presentation.res.pc_open
import zed.rainxch.githubstore.core.presentation.res.pc_history
import zed.rainxch.githubstore.core.presentation.res.pc_check
import zed.rainxch.githubstore.core.presentation.res.pc_present
import zed.rainxch.githubstore.core.presentation.res.pc_missing
import zed.rainxch.githubstore.core.presentation.res.pc_left
import zed.rainxch.githubstore.core.presentation.res.pc_failed
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Window
import java.io.File
import java.net.URI
import java.time.Instant
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea

private fun reviewText(text: String) =
    JScrollPane(JTextArea(text).apply { isEditable = false }).apply { preferredSize = Dimension(760, 340) }

internal suspend fun Window.reviewInstalled() {
    val title = getString(Res.string.pc_review)
    val history = getString(Res.string.pc_history)
    val cancel = getString(Res.string.win_cancel)
    val open = getString(Res.string.pc_open)
    try {
        val log = File(DesktopAppDataPaths.appDataDir(), "removal-checks.txt")
        while (true) {
            val (apps, commands) = withContext(Dispatchers.IO) {
                WindowsInventory.scan() to ProcessHandle.allProcesses().use { stream ->
                    stream.map { it.info().command().orElse("") }.toList()
                }
            }
            val related = InstallReview.related(apps)
            val labels = apps.map {
                val running = InstallReview.matches(it.directory, commands)
                listOfNotNull(
                    it.label, it.version, it.publisher,
                    if (it.id in related) getString(Res.string.pc_related) else null,
                    getString(if (running) Res.string.pc_running else Res.string.pc_unknown),
                    it.directory,
                ).joinToString("  ·  ")
            }
            val list = JList(labels.toTypedArray()).apply {
                cellRenderer = javax.swing.DefaultListCellRenderer().apply { putClientProperty("html.disable", true) }
            }
            val pane = JScrollPane(list).apply { preferredSize = Dimension(820, 440) }
            when (JOptionPane.showOptionDialog(this, pane, title, 0, -1, null, arrayOf(cancel, history, open), cancel)) {
                1 -> {
                    val data = withContext(Dispatchers.IO) { if (log.exists()) log.readLines().takeLast(500).joinToString("\n") else "—" }
                    JOptionPane.showMessageDialog(this, reviewText(data), history, -1)
                }
                2 -> {
                    val selected = list.selectedIndices.map { apps[it] }
                    if (selected.isEmpty()) continue
                    Desktop.getDesktop().browse(URI("ms-settings:appsfeatures"))
                    val prompt = getString(Res.string.pc_check) + "\n\n" + list.selectedValuesList.joinToString("\n")
                    if (JOptionPane.showConfirmDialog(this, reviewText(prompt), title, JOptionPane.OK_CANCEL_OPTION) != 0) return
                    val result = withContext(Dispatchers.IO) {
                        val ids = WindowsInventory.scan().map { it.id }.toSet()
                        val time = Instant.now()
                        selected.map {
                            val present = it.id in ids
                            val status = getString(if (present) Res.string.pc_present else Res.string.pc_missing)
                            val left = if (!present && it.directory?.let { path -> File(path).isDirectory } == true) {
                                getString(Res.string.pc_left) + " " + it.directory
                            } else null
                            listOfNotNull(time, it.label, it.version, status, left).joinToString("  ·  ")
                        }.joinToString("\n").also { log.appendText(it + "\n") }
                    }
                    JOptionPane.showMessageDialog(this, reviewText(result), history, -1)
                }
                else -> return
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.pc_failed))
    }
}
