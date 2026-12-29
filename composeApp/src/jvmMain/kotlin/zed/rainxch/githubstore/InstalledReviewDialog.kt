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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import zed.rainxch.githubstore.core.presentation.res.sn_recheck
import java.awt.Window
import java.io.File
import java.net.URI
import java.time.Instant

internal suspend fun Window.reviewInstalled(targetId: String? = null) {
    val title = getString(Res.string.pc_review)
    val history = getString(Res.string.pc_history)
    val cancel = getString(Res.string.win_cancel)
    val open = getString(Res.string.pc_open)
    try {
        val log = File(DesktopAppDataPaths.appDataDir(), "removal-checks.txt")
        while (true) {
            val (apps, commands) = withContext(Dispatchers.IO) {
                WindowsInventory.scan().filter { targetId == null || it.id == targetId } to ProcessHandle.allProcesses().use { stream ->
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
            var checked by mutableStateOf(emptySet<Int>())
            val action = ToolSheets.show(title, listOf(cancel, history, open), { it != 2 || checked.isNotEmpty() }) {
                ToolResults(labels, checked) { index ->
                    checked = if (index in checked) checked - index else checked + index
                }
            }
            when (action) {
                1 -> {
                    val data = withContext(Dispatchers.IO) { if (log.exists()) log.readLines().takeLast(500).joinToString("\n") else "—" }
                    ToolSheets.notice(data, history)
                }
                2 -> {
                    val selected = checked.sorted().map { apps[it] }
                    if (selected.isEmpty()) continue
                    Desktop.getDesktop().browse(URI("ms-settings:appsfeatures"))
                    val prompt = getString(Res.string.pc_check) + "\n\n" + checked.sorted().map(labels::get).joinToString("\n")
                    val options = listOf(cancel, getString(Res.string.sn_recheck))
                    if (ToolSheets.show(title, options) { ToolPreview(prompt) } != 1) return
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
                    ToolSheets.notice(result, history)
                }
                else -> return
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ToolSheets.notice(getString(Res.string.pc_failed))
    }
}
