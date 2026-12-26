package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.services.external.SourceBuild
import zed.rainxch.core.domain.model.repository.Runnability
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import zed.rainxch.githubstore.core.presentation.res.source_build_status
import zed.rainxch.githubstore.core.presentation.res.source_build_official
import zed.rainxch.githubstore.core.presentation.res.source_build_unknown
import zed.rainxch.githubstore.core.presentation.res.source_build_absent
import zed.rainxch.githubstore.core.presentation.res.source_build_check
import zed.rainxch.githubstore.core.presentation.res.source_build_plan
import zed.rainxch.githubstore.core.presentation.res.source_build_revision_needed
import zed.rainxch.githubstore.core.presentation.res.source_build_license_needed
import zed.rainxch.githubstore.core.presentation.res.source_build_target
import zed.rainxch.githubstore.core.presentation.res.source_build_lock
import zed.rainxch.githubstore.core.presentation.res.source_build_review
import zed.rainxch.githubstore.core.presentation.res.source_build_export
import zed.rainxch.githubstore.core.presentation.res.source_build_save_error
import zed.rainxch.githubstore.core.presentation.res.source_build_saved
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.SourceArchive
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.source_build_blocked
import zed.rainxch.githubstore.core.presentation.res.source_build_close
import zed.rainxch.githubstore.core.presentation.res.source_build_instructions
import zed.rainxch.githubstore.core.presentation.res.source_build_licenses
import zed.rainxch.githubstore.core.presentation.res.source_build_locks
import zed.rainxch.githubstore.core.presentation.res.source_build_more
import zed.rainxch.githubstore.core.presentation.res.source_build_none
import zed.rainxch.githubstore.core.presentation.res.source_build_notice
import zed.rainxch.githubstore.core.presentation.res.source_build_retry
import zed.rainxch.githubstore.core.presentation.res.source_build_revision
import zed.rainxch.githubstore.core.presentation.res.source_build_submodules
import zed.rainxch.githubstore.core.presentation.res.source_build_title
import zed.rainxch.githubstore.core.presentation.res.source_build_tools
import zed.rainxch.githubstore.core.presentation.res.source_build_unsafe
import java.awt.Window
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.filechooser.FileNameExtensionFilter

private const val SECTION_LIMIT = 20

private suspend fun SourceArchive.Report.summary(status: Runnability.Status): String {
    val missing = getString(Res.string.source_build_none)
    val more = getString(Res.string.source_build_more)
    fun section(items: List<String>): String =
        items.take(SECTION_LIMIT).joinToString("\n").ifEmpty { missing } +
            if (items.size > SECTION_LIMIT) "\n$more" else ""
    fun evidence(name: String) = "$name · SHA-256 ${hashes.getValue(name)}"
    return buildString {
        val plan = SourceBuild.plan(this@summary, status)
        appendLine(getString(Res.string.source_build_plan))
        appendLine(getString(Res.string.source_build_blocked))
        appendLine(SourceBuild.TEMPLATE)
        appendLine("SHA-256 · " + SourceBuild.templateHash)
        for (issue in plan.issues) {
            val reason = when (issue) {
                SourceBuild.Issue.OFFICIAL -> Res.string.source_build_official
                SourceBuild.Issue.UNKNOWN -> Res.string.source_build_check
                SourceBuild.Issue.REVISION -> Res.string.source_build_revision_needed
                SourceBuild.Issue.LICENSE -> Res.string.source_build_license_needed
                SourceBuild.Issue.SUBMODULE -> Res.string.source_build_submodules
                SourceBuild.Issue.TARGET -> Res.string.source_build_target
                SourceBuild.Issue.LOCK -> Res.string.source_build_lock
            }
            appendLine("• " + getString(reason))
        }
        if (plan.issues.isEmpty()) appendLine(getString(Res.string.source_build_review))
        appendLine()
        appendLine(digest)
        appendLine(getString(Res.string.source_build_revision))
        appendLine(revision ?: missing)

        appendLine()
        appendLine(getString(Res.string.source_build_tools))
        appendLine(section(tools.flatMap { (tool, files) -> files.map { "$tool · ${evidence(it)}" } }))
        appendLine(getString(Res.string.source_build_licenses))
        appendLine(section(licenses.map(::evidence)))
        appendLine(getString(Res.string.source_build_locks))
        appendLine(section(locks.map(::evidence)))
        appendLine(getString(Res.string.source_build_instructions))
        appendLine(section(instructions))
    }
}

internal suspend fun Window.inspectSourceArchive() {
    val title = getString(Res.string.source_build_title)
    val choices = arrayOf(
        getString(Res.string.source_build_unknown),
        getString(Res.string.source_build_official),
        getString(Res.string.source_build_absent),
    )
    val choice = JOptionPane.showOptionDialog(
        this, getString(Res.string.source_build_status), title, JOptionPane.DEFAULT_OPTION,
        JOptionPane.QUESTION_MESSAGE, null, choices, choices.first(),
    )
    val status = when (choice) {
        0 -> Runnability.Status.UNKNOWN
        1 -> {
            JOptionPane.showMessageDialog(this, choices[1], title, JOptionPane.INFORMATION_MESSAGE)
            return
        }
        2 -> Runnability.Status.NO_MATCH
        else -> return
    }
    val options = arrayOf(
        getString(Res.string.source_build_close),
        getString(Res.string.source_build_retry),
        getString(Res.string.source_build_export),
    )
    val chooser = JFileChooser().apply {
        dialogTitle = title
        fileFilter = FileNameExtensionFilter("*.zip", "zip")
        isAcceptAllFileFilterUsed = false
    }
    JOptionPane.showMessageDialog(this, getString(Res.string.source_build_notice), title, JOptionPane.INFORMATION_MESSAGE)
    while (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
        val text = try {
            SourceArchive.inspect(chooser.selectedFile.toPath()).summary(status)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            JOptionPane.showMessageDialog(this, getString(Res.string.source_build_unsafe), title, JOptionPane.ERROR_MESSAGE)
            continue
        }
        val view = JTextArea(text, 20, 68).apply {
            isEditable = false
            lineWrap = true
            wrapStyleWord = true
            caretPosition = 0
        }
        while (true) {
            val action = JOptionPane.showOptionDialog(
                this, JScrollPane(view), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, options, options.first(),
            )
            when (action) {
                1 -> break
                2 -> saveSourceReport(text, title)
                else -> return
            }
        }
    }
}

private suspend fun Window.saveSourceReport(text: String, title: String) {
    val chooser = JFileChooser().apply {
        dialogTitle = getString(Res.string.source_build_export)
        selectedFile = java.io.File("zentra-preflight.txt")
    }
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return
    val path = chooser.selectedFile.toPath()
    val message = try {
        require(path.fileName.toString().endsWith(".txt", true))
        withContext(Dispatchers.IO) { Files.writeString(path, text, StandardOpenOption.CREATE_NEW) }
        Res.string.source_build_saved
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Res.string.source_build_save_error
    }
    JOptionPane.showMessageDialog(this, getString(message), title, JOptionPane.INFORMATION_MESSAGE)
}
