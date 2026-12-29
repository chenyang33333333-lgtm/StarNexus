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
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_title
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import java.awt.Window
import java.io.IOException

internal suspend fun Window.managePublisherRecords() {
    val title = getString(Res.string.zentra_publishers_title)
    val failed = getString(Res.string.zentra_publishers_failed)
    try {
        val ledger = PublisherLedger()
        var sources = withContext(Dispatchers.IO) { ledger.entries().keys.sorted() }
        while (sources.isNotEmpty()) {
            sources = reviewPublisherRecords(ledger, sources, title) ?: return
        }
        ToolSheets.notice(getString(Res.string.zentra_publishers_empty), title)
    } catch (_: IOException) {
        ToolSheets.notice(failed, title)
    } catch (_: IllegalArgumentException) {
        ToolSheets.notice(failed, title)
    }
}

private suspend fun Window.reviewPublisherRecords(
    ledger: PublisherLedger,
    sources: List<String>,
    title: String,
): List<String>? {
    val records = withContext(Dispatchers.IO) { ledger.entries() }
    val labels = sources.map { source -> "${records.getValue(source).label()}   ·   $source" }
    val intro = getString(Res.string.zentra_publishers_intro)
    val path = getString(Res.string.zentra_publishers_path, ledger.file)
    val options = listOf(getString(Res.string.cancel), getString(Res.string.zentra_publishers_clear))
    var chosen by mutableStateOf(emptySet<Int>())
    while (true) {
        val answer = ToolSheets.show(title, options, { it == 0 || chosen.isNotEmpty() }) {
            ToolNote(intro)
            ToolPreview(path)
            ToolResults(labels, chosen) { index ->
                chosen = if (index in chosen) chosen - index else chosen + index
            }
        }
        if (answer != 1 || chosen.isEmpty()) return null
        val selected = chosen.sorted().map(sources::get)
        val warning = getString(Res.string.zentra_publishers_confirm)
        if (ToolSheets.show(title, options) {
                ToolNote(warning)
                ToolPreview(selected.joinToString("\n"))
            } != 1
        ) continue
        withContext(Dispatchers.IO) {
            val latest = ledger.entries()
            require(selected.all { latest[it] == records[it] })
            selected.forEach(ledger::forget)
        }
        ToolSheets.notice(getString(Res.string.zentra_publishers_cleared, selected.size), title)
        return withContext(Dispatchers.IO) { ledger.entries().keys.sorted() }
    }
}

private fun PublisherRecord.label(): String = "$subject   ·   ${fingerprint.take(FINGERPRINT_PREVIEW)}…"

private const val FINGERPRINT_PREVIEW = 16
