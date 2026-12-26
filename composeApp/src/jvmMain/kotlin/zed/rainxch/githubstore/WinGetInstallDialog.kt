package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.WinGetBatch
import zed.rainxch.core.data.services.external.WinGetInstall
import zed.rainxch.core.data.services.external.WinGetReview
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.core.domain.model.repository.SourceEvidence
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.source_evidence_title
import zed.rainxch.githubstore.core.presentation.res.source_origin_catalog
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.win_lookup_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_wg_local
import zed.rainxch.githubstore.core.presentation.res.zentra_wgb_consent
import zed.rainxch.githubstore.core.presentation.res.zentra_wgb_pending
import zed.rainxch.githubstore.core.presentation.res.zentra_wgb_skip
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_blocked
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_install
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_unverified
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_verified
import zed.rainxch.githubstore.core.presentation.res.zentra_wgi_warn
import java.awt.Window
import javax.swing.JDialog
import javax.swing.JOptionPane
import javax.swing.JProgressBar
import javax.swing.JScrollPane
import javax.swing.JTextArea

internal suspend fun Window.reviewWinGetBatch(
    sources: List<WindowsSource>,
    title: String,
) {
    var position = 0
    val items =
        WinGetBatch.process(sources, consent = { source ->
            val text = "${++position}/${sources.size}  ${source.key}\n" + getString(Res.string.zentra_wgb_consent)
            JOptionPane.showConfirmDialog(this, text, title, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION
        }) { source, report ->
            val installed = report.installed ?: getString(Res.string.zentra_runtime_unknown)
            val local = getString(Res.string.zentra_wg_local) + "  " + installed
            val evidence = SourceEvidence.catalog(source.key)
            val evidenceLine =
                evidence?.let {
                    getString(Res.string.source_evidence_title) + "  " +
                        getString(Res.string.source_origin_catalog) + " · " + it.host + " · " + it.publisher.orEmpty()
                }
            val output =
                JTextArea(
                    listOfNotNull("${report.id}  ${report.version}", local, evidenceLine, report.details).joinToString("\n\n"),
                    20,
                    74,
                ).apply {
                    isEditable = false
                    caretPosition = 0
                }
            reviewWinGetInstall(source, report, output, title)
        }
    val lines =
        items.map { item ->
            val status =
                when (item.state) {
                    WinGetBatch.State.NOT_STARTED -> getString(Res.string.zentra_wgb_pending)
                    WinGetBatch.State.CANCELLED -> getString(Res.string.win_cancel)
                    WinGetBatch.State.QUERY_FAILED -> getString(Res.string.win_lookup_failed)
                    WinGetBatch.State.PRESENT -> getString(Res.string.zentra_wg_local) + " " + item.report?.installed
                    WinGetBatch.State.SKIPPED -> getString(Res.string.zentra_wgb_skip)
                    WinGetBatch.State.ATTEMPTED -> installMessage(requireNotNull(item.result))
                }
            listOfNotNull(item.source.key, item.report?.version, status).joinToString("  ·  ")
        }
    val summary =
        JTextArea(lines.joinToString("\n"), lines.size.coerceIn(3, 16), 74).apply {
            isEditable = false
            caretPosition = 0
        }
    JOptionPane.showMessageDialog(this, JScrollPane(summary), title, JOptionPane.PLAIN_MESSAGE)
}

internal suspend fun Window.reviewWinGetInstall(
    source: WindowsSource,
    report: WinGetReview.Report,
    output: JTextArea,
    title: String,
): WinGetInstall.Result? {
    val scroll = JScrollPane(output)
    if (report.installed != null) {
        JOptionPane.showMessageDialog(this, scroll, title, JOptionPane.PLAIN_MESSAGE)
        return null
    }
    val actions = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_wgi_install))
    val choices = arrayOf(getString(Res.string.zentra_wgb_skip), actions.last())
    val choice =
        JOptionPane.showOptionDialog(
            this,
            scroll,
            title,
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            choices,
            choices.first(),
        )
    if (choice != 1) return null
    val busy =
        JDialog(this, getString(Res.string.zentra_wgi_busy)).apply {
            defaultCloseOperation = JDialog.DO_NOTHING_ON_CLOSE
            add(JProgressBar().apply { isIndeterminate = true })
            setSize(400, 90)
            setLocationRelativeTo(this@reviewWinGetInstall)
        }
    val result =
        try {
            WinGetInstall.install(source, report) {
                val prompt = "${report.id}  ${report.version}\n" + getString(Res.string.zentra_wgi_warn)
                val answer =
                    JOptionPane.showOptionDialog(
                        this,
                        prompt,
                        title,
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.WARNING_MESSAGE,
                        null,
                        actions,
                        actions.first(),
                    )
                busy.isVisible = answer == 1
                answer == 1
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            WinGetInstall.Result.UNVERIFIED
        } finally {
            busy.dispose()
        }
    return result
}

internal suspend fun installMessage(result: WinGetInstall.Result): String {
    val message =
        when (result) {
            WinGetInstall.Result.BLOCKED -> Res.string.zentra_wgi_blocked
            WinGetInstall.Result.BUSY -> Res.string.zentra_wgi_busy
            WinGetInstall.Result.FAILED -> Res.string.zentra_wgi_failed
            WinGetInstall.Result.UNVERIFIED -> Res.string.zentra_wgi_unverified
            WinGetInstall.Result.VERIFIED -> Res.string.zentra_wgi_verified
        }
    return getString(message)
}
