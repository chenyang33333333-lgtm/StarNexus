package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.PendingUpdates
import zed.rainxch.core.data.services.external.UpdateBatch
import zed.rainxch.core.data.services.external.WindowsUpdates
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_again
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_backed_up
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_blocked
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_downloaded
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_hint
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_installed
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_next
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_restart
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_retry
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_skip
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_skipped
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_stop
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_title
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_verify
import zed.rainxch.githubstore.core.presentation.res.zentra_batch_waiting
import java.awt.Window
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane

internal suspend fun Window.runUpdateBatch(chosen: List<WindowsUpdates.Result>) {
    val batch = UpdateBatch(chosen)
    val title = getString(Res.string.zentra_batch_title)
    val choices = arrayOf(
        getString(Res.string.zentra_batch_stop),
        getString(Res.string.zentra_batch_skip),
        getString(Res.string.zentra_batch_next),
    )
    val actions = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_batch_again))
    val hint = getString(Res.string.zentra_batch_hint)
    val labels = chosen.map { listOfNotNull(it.source.key, it.local?.label, it.check.version).joinToString(" | ") }
    var indices = chosen.indices.toList()
    while (true) {
        batch.run(
            indices,
            allowed = { row ->
                withContext(Dispatchers.IO) {
                    !row.skipped(WindowsUpdates.skipped()) && PendingUpdates().list().none {
                        it.oldId == row.local?.id || it.source.equals(row.source.key, true)
                    }
                }
            },
            choose = { index ->
                val heading = title + "  " + (index + 1) + "/" + chosen.size
                when (JOptionPane.showOptionDialog(
                    this, labels[index], heading, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                    null, choices, choices.first(),
                )) {
                    2 -> UpdateBatch.Choice.CONTINUE
                    1 -> UpdateBatch.Choice.SKIP
                    else -> UpdateBatch.Choice.STOP
                }
            },
            process = { prepareUpdateBackup(it, true) },
        )
        val results = batch.results
        val summary = results.mapIndexed { index, state ->
            val text = when (state) {
                UpdateBatch.State.WAITING -> Res.string.zentra_batch_waiting
                UpdateBatch.State.BLOCKED -> Res.string.zentra_batch_blocked
                UpdateBatch.State.SKIPPED -> Res.string.zentra_batch_skipped
                UpdateBatch.State.RETRY -> Res.string.zentra_batch_retry
                UpdateBatch.State.BACKED_UP -> Res.string.zentra_batch_backed_up
                UpdateBatch.State.DOWNLOADED -> Res.string.zentra_batch_downloaded
                UpdateBatch.State.INSTALLED -> Res.string.zentra_batch_installed
                UpdateBatch.State.VERIFY -> Res.string.zentra_batch_verify
                UpdateBatch.State.RESTART -> Res.string.zentra_batch_restart
                UpdateBatch.State.BUSY -> Res.string.zentra_batch_busy
            }
            getString(text) + " | " + labels[index]
        }
        val list = JList(summary.toTypedArray())
        val retryable = results.indices.filter { results[it] in setOf(UpdateBatch.State.WAITING, UpdateBatch.State.RETRY) }
        if (retryable.isEmpty() || results.any { it == UpdateBatch.State.RESTART || it == UpdateBatch.State.BUSY }) {
            JOptionPane.showMessageDialog(this, JScrollPane(list), title, JOptionPane.PLAIN_MESSAGE)
            return
        }
        do {
            val action = JOptionPane.showOptionDialog(
                this, arrayOf(hint, JScrollPane(list)), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, actions, actions.first(),
            )
            if (action != 1) return
            indices = list.selectedIndices.toList()
            if (indices.isNotEmpty() && retryable.containsAll(indices)) break
            JOptionPane.showMessageDialog(this, hint)
        } while (true)
    }
}
