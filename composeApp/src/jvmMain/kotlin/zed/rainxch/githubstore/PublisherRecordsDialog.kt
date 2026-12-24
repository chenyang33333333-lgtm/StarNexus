package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.PublisherLedger
import zed.rainxch.core.data.services.external.PublisherRecord
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_clear
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_cleared
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_confirm
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_intro
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_path
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_pick
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_title
import java.awt.Dimension
import java.awt.Window
import java.io.IOException
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.ListSelectionModel

internal suspend fun Window.managePublisherRecords() {
    val title = getString(Res.string.zentra_publishers_title)
    val failed = getString(Res.string.zentra_publishers_failed)
    try {
        val ledger = PublisherLedger()
        var sources = withContext(Dispatchers.IO) { ledger.entries().keys.sorted() }
        while (sources.isNotEmpty()) {
            sources = reviewPublisherRecords(ledger, sources, title) ?: return
        }
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_publishers_empty), title, JOptionPane.PLAIN_MESSAGE)
    } catch (_: IOException) {
        showPublisherFailure(title, failed)
    } catch (_: IllegalArgumentException) {
        showPublisherFailure(title, failed)
    }
}

private suspend fun Window.reviewPublisherRecords(
    ledger: PublisherLedger,
    sources: List<String>,
    title: String,
): List<String>? {
    val records = withContext(Dispatchers.IO) { ledger.entries() }
    val list = publisherList(sources, records)
    val picker = JScrollPane(list).apply { preferredSize = Dimension(LIST_WIDTH, LIST_HEIGHT) }
    val content =
        arrayOf(
            getString(Res.string.zentra_publishers_intro),
            JLabel(getString(Res.string.zentra_publishers_path, ledger.file)),
            picker,
        )
    val options = arrayOf(getString(Res.string.cancel), getString(Res.string.zentra_publishers_clear))
    val answer =
        JOptionPane.showOptionDialog(
            this,
            content,
            title,
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            options,
            options.first(),
        )
    if (answer != CLEAR) return null
    return clearRecords(ledger, sources, list.selectedIndices.map(sources::get), title)
}

private suspend fun Window.clearRecords(
    ledger: PublisherLedger,
    sources: List<String>,
    selected: List<String>,
    title: String,
): List<String> {
    val pick = getString(Res.string.zentra_publishers_pick)
    val confirmText = getString(Res.string.zentra_publishers_confirm)
    val accepted =
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(this, pick, title, JOptionPane.WARNING_MESSAGE)
            false
        } else {
            confirmForgetting(selected, title, confirmText)
        }
    if (!accepted) return sources
    withContext(Dispatchers.IO) { selected.forEach(ledger::forget) }
    JOptionPane.showMessageDialog(this, getString(Res.string.zentra_publishers_cleared, selected.size), title, JOptionPane.PLAIN_MESSAGE)
    return withContext(Dispatchers.IO) { ledger.entries().keys.sorted() }
}

private fun Window.confirmForgetting(
    selected: List<String>,
    title: String,
    confirmText: String,
): Boolean {
    val preview = JTextArea(selected.joinToString("\n"), CONFIRM_ROWS, CONFIRM_COLUMNS).apply { isEditable = false }
    val message = arrayOf(confirmText, JScrollPane(preview))
    return JOptionPane.showConfirmDialog(this, message, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) ==
        JOptionPane.OK_OPTION
}

private fun Window.showPublisherFailure(
    title: String,
    failed: String,
) {
    JOptionPane.showMessageDialog(this, failed, title, JOptionPane.ERROR_MESSAGE)
}

private fun publisherList(
    sources: List<String>,
    records: Map<String, PublisherRecord>,
): JList<String> {
    val labels = sources.map { source -> "${records.getValue(source).label()}   ·   $source" }.toTypedArray()
    return JList(labels).apply {
        selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
        putClientProperty("html.disable", true)
    }
}

private fun PublisherRecord.label(): String = "$subject   ·   ${fingerprint.take(FINGERPRINT_PREVIEW)}…"

private const val CLEAR = 1
private const val LIST_WIDTH = 760
private const val LIST_HEIGHT = 360
private const val CONFIRM_ROWS = 8
private const val CONFIRM_COLUMNS = 60
private const val FINGERPRINT_PREVIEW = 16
