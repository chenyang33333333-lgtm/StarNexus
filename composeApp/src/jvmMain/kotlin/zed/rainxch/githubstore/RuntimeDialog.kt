package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.RuntimeCheck
import zed.rainxch.core.data.services.external.RuntimeInventory
import zed.rainxch.core.data.services.external.WinGetReview
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.runtime_check_any
import zed.rainxch.githubstore.core.presentation.res.runtime_check_arch
import zed.rainxch.githubstore.core.presentation.res.runtime_check_back
import zed.rainxch.githubstore.core.presentation.res.runtime_check_check
import zed.rainxch.githubstore.core.presentation.res.runtime_check_different
import zed.rainxch.githubstore.core.presentation.res.runtime_check_error
import zed.rainxch.githubstore.core.presentation.res.runtime_check_hint
import zed.rainxch.githubstore.core.presentation.res.runtime_check_invalid
import zed.rainxch.githubstore.core.presentation.res.runtime_check_manual
import zed.rainxch.githubstore.core.presentation.res.runtime_check_match
import zed.rainxch.githubstore.core.presentation.res.runtime_check_mismatch
import zed.rainxch.githubstore.core.presentation.res.runtime_check_open
import zed.rainxch.githubstore.core.presentation.res.runtime_check_product
import zed.rainxch.githubstore.core.presentation.res.runtime_check_query
import zed.rainxch.githubstore.core.presentation.res.runtime_check_refresh
import zed.rainxch.githubstore.core.presentation.res.runtime_check_uncertain
import zed.rainxch.githubstore.core.presentation.res.runtime_check_vendor
import zed.rainxch.githubstore.core.presentation.res.runtime_check_version
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_check
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_note
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_title
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_wgb_consent
import java.awt.Desktop
import java.awt.Window
import java.net.URI
import javax.swing.JComboBox
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField

private fun runtimeText(value: String, rows: Int = 13) =
    JTextArea(value, rows, 66).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        caretPosition = 0
    }

private suspend fun inventoryText(apps: List<WindowsInventory>): String {
    val missing = getString(Res.string.zentra_runtime_missing)
    val unknown = getString(Res.string.zentra_runtime_unknown)
    return RuntimeInventory.classify(apps).entries.joinToString("\n\n") { (family, matches) ->
        val details = matches.joinToString("\n") { app ->
            val arch = RuntimeCheck.architecture(app.label)?.label ?: unknown
            listOf(app.label, RuntimeCheck.versionOf(family, app) ?: unknown, arch).joinToString(" · ")
        }
        family.title + "\n" + details.ifEmpty { missing }
    }
}

private suspend fun scanRuntimes() = withContext(Dispatchers.IO) { WindowsInventory.scan() }

internal suspend fun Window.showRuntimeInventory(initial: List<WindowsInventory>? = null) {
    val title = getString(Res.string.zentra_runtime_title)
    val product = JComboBox(RuntimeCheck.Target.entries.map { it.title }.toTypedArray())
    val any = getString(Res.string.runtime_check_any)
    val arch = JComboBox((listOf(any) + RuntimeCheck.Arch.entries.map { it.label }).toTypedArray())
    val version = JTextField(18)
    val cancel = getString(Res.string.win_cancel)
    val choices = arrayOf(
        cancel, getString(Res.string.runtime_check_check), getString(Res.string.zentra_dotnet_check),
        getString(Res.string.runtime_check_refresh),
    )
    var snapshot = initial
    while (true) {
        try {
            val apps = snapshot ?: scanRuntimes().also { snapshot = it }
            val content = arrayOf(
                JScrollPane(runtimeText(inventoryText(apps))),
                getString(Res.string.zentra_runtime_note),
                getString(Res.string.runtime_check_hint),
                getString(Res.string.runtime_check_product), product,
                getString(Res.string.runtime_check_version), version,
                getString(Res.string.runtime_check_arch), arch,
            )
            when (JOptionPane.showOptionDialog(this, content, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, choices, cancel)) {
                1 -> {
                    val request = try {
                        RuntimeCheck.Request(
                            RuntimeCheck.Target.entries[product.selectedIndex], version.text.trim(),
                            RuntimeCheck.Arch.entries.getOrNull(arch.selectedIndex - 1),
                        )
                    } catch (_: IllegalArgumentException) {
                        JOptionPane.showMessageDialog(this, getString(Res.string.runtime_check_invalid))
                        continue
                    }
                    reviewRuntime(request, apps, title)
                    snapshot = null
                }
                2 -> compareDotNet(apps)
                3 -> snapshot = null
                else -> return
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            JOptionPane.showMessageDialog(this, getString(Res.string.runtime_check_error), title, JOptionPane.ERROR_MESSAGE)
            if (snapshot == null) return
            snapshot = null
        }
    }
}

private suspend fun Window.reviewRuntime(request: RuntimeCheck.Request, apps: List<WindowsInventory>, title: String) {
    val status = request.evaluate(apps)
    val label = when (status) {
        RuntimeCheck.Status.MATCH -> Res.string.runtime_check_match
        RuntimeCheck.Status.UNKNOWN -> Res.string.runtime_check_uncertain
        RuntimeCheck.Status.DIFFERENT -> Res.string.runtime_check_different
        RuntimeCheck.Status.ABSENT -> Res.string.zentra_runtime_missing
    }
    val candidate = request.candidate()?.takeIf { status == RuntimeCheck.Status.ABSENT || status == RuntimeCheck.Status.DIFFERENT }
    val options = mutableListOf(getString(Res.string.runtime_check_back), getString(Res.string.runtime_check_vendor))
    if (candidate != null) options.add(getString(Res.string.runtime_check_query))
    val prompt = buildString {
        appendLine(listOfNotNull(request.target.title, request.version.ifBlank { null }, request.arch?.label).joinToString(" · "))
        appendLine(getString(label))
        appendLine(getString(Res.string.zentra_runtime_note))
        if (status != RuntimeCheck.Status.MATCH) appendLine(candidate?.key ?: getString(Res.string.runtime_check_manual))
        appendLine(request.page)
    }
    val choice = JOptionPane.showOptionDialog(
        this, JScrollPane(runtimeText(prompt, 8)), title, JOptionPane.DEFAULT_OPTION,
        JOptionPane.PLAIN_MESSAGE, null, options.toTypedArray(), options.first(),
    )
    when (choice) {
        1 -> {
            val question = getString(Res.string.runtime_check_open) + "\n" + request.page
            if (JOptionPane.showConfirmDialog(this, question, title, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                withContext(Dispatchers.IO) { Desktop.getDesktop().browse(URI(request.page)) }
            }
        }
        2 -> if (candidate != null) reviewRuntimePackage(request, candidate, title)
    }
}

private suspend fun Window.reviewRuntimePackage(request: RuntimeCheck.Request, source: WindowsSource, title: String) {
    val prompt = source.key + "\n" + getString(Res.string.zentra_wgb_consent)
    if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
    val report = WinGetReview.review(source)
    if (!request.accepts(report) || request.evaluate(scanRuntimes()) !in setOf(RuntimeCheck.Status.ABSENT, RuntimeCheck.Status.DIFFERENT)) {
        JOptionPane.showMessageDialog(this, getString(Res.string.runtime_check_mismatch), title, JOptionPane.WARNING_MESSAGE)
        return
    }
    val output = runtimeText(listOfNotNull(report.id, report.version, report.installed, report.details).joinToString("\n"), 20)
    val result = reviewWinGetInstall(source, report, output, title) ?: return
    val verified = request.verifyInstallation(result, ::scanRuntimes)
    JOptionPane.showMessageDialog(this, installMessage(verified), title, JOptionPane.INFORMATION_MESSAGE)
}
