package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import javax.swing.JTextArea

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
    val products = RuntimeCheck.Target.entries.map { it.title }
    val architectures = listOf(getString(Res.string.runtime_check_any)) + RuntimeCheck.Arch.entries.map { it.label }
    var product by mutableStateOf(0)
    var arch by mutableStateOf(0)
    var version by mutableStateOf("")
    val choices = listOf(
        getString(Res.string.win_cancel), getString(Res.string.runtime_check_check), getString(Res.string.zentra_dotnet_check),
        getString(Res.string.runtime_check_refresh),
    )
    val productLabel = getString(Res.string.runtime_check_product)
    val archLabel = getString(Res.string.runtime_check_arch)
    val versionLabel = getString(Res.string.runtime_check_version)
    val hint = getString(Res.string.runtime_check_hint)
    val note = getString(Res.string.zentra_runtime_note)
    var snapshot = initial
    while (true) {
        try {
            val apps = snapshot ?: scanRuntimes().also { snapshot = it }
            val inventory = inventoryText(apps)
            val action = ToolSheets.show(title, choices) {
                ToolNote(productLabel)
                ToolChoices(products, { it == product }) { product = it }
                ToolInput(versionLabel, version) { version = it }
                ToolNote(archLabel)
                ToolChoices(architectures, { it == arch }) { arch = it }
                ToolNote(hint)
                ToolPreview(inventory)
                ToolNote(note)
            }
            when (action) {
                1 -> {
                    val request = try {
                        RuntimeCheck.Request(
                            RuntimeCheck.Target.entries[product], version.trim(),
                            RuntimeCheck.Arch.entries.getOrNull(arch - 1),
                        )
                    } catch (_: IllegalArgumentException) {
                        ToolSheets.notice(getString(Res.string.runtime_check_invalid))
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
            DesktopForms.note(getString(Res.string.runtime_check_error), title)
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
    val choice = ToolSheets.show(title, options) { ToolPreview(prompt) }
    when (choice) {
        1 -> {
            val question = getString(Res.string.runtime_check_open) + "\n" + request.page
            if (DesktopForms.confirm(question, title) == DesktopForms.OK) {
                withContext(Dispatchers.IO) { Desktop.getDesktop().browse(URI(request.page)) }
            }
        }
        2 -> if (candidate != null) reviewRuntimePackage(request, candidate, title)
    }
}

private suspend fun Window.reviewRuntimePackage(request: RuntimeCheck.Request, source: WindowsSource, title: String) {
    val prompt = source.key + "\n" + getString(Res.string.zentra_wgb_consent)
    if (DesktopForms.confirm(prompt, title) != DesktopForms.OK) return
    val report = WinGetReview.review(source)
    if (!request.accepts(report) || request.evaluate(scanRuntimes()) !in setOf(RuntimeCheck.Status.ABSENT, RuntimeCheck.Status.DIFFERENT)) {
        DesktopForms.note(getString(Res.string.runtime_check_mismatch), title)
        return
    }
    val output = runtimeText(listOfNotNull(report.id, report.version, report.installed, report.details).joinToString("\n"), 20)
    val result = reviewWinGetInstall(source, report, output, title) ?: return
    val verified = request.verifyInstallation(result, ::scanRuntimes)
    DesktopForms.note(installMessage(verified), title)
}
