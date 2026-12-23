package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.WindowsPackageReview
import zed.rainxch.core.data.services.external.PublisherTrust
import zed.rainxch.core.data.services.external.RuntimeInventory
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_binding
import zed.rainxch.githubstore.core.presentation.res.win_blocked
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.win_conflict
import zed.rainxch.githubstore.core.presentation.res.win_different
import zed.rainxch.githubstore.core.presentation.res.win_failed
import zed.rainxch.githubstore.core.presentation.res.win_input
import zed.rainxch.githubstore.core.presentation.res.win_inventory
import zed.rainxch.githubstore.core.presentation.res.win_lookup
import zed.rainxch.githubstore.core.presentation.res.win_lookup_failed
import zed.rainxch.githubstore.core.presentation.res.win_matched
import zed.rainxch.githubstore.core.presentation.res.win_notice
import zed.rainxch.githubstore.core.presentation.res.win_proceed
import zed.rainxch.githubstore.core.presentation.res.win_publisher_changed
import zed.rainxch.githubstore.core.presentation.res.win_publisher_match
import zed.rainxch.githubstore.core.presentation.res.win_publisher_new
import zed.rainxch.githubstore.core.presentation.res.win_publisher_unknown
import zed.rainxch.githubstore.core.presentation.res.win_review
import zed.rainxch.githubstore.core.presentation.res.win_saved
import zed.rainxch.githubstore.core.presentation.res.win_signed
import zed.rainxch.githubstore.core.presentation.res.win_unknown
import zed.rainxch.githubstore.core.presentation.res.win_unsigned
import zed.rainxch.githubstore.core.presentation.res.zentra_binding_clear
import zed.rainxch.githubstore.core.presentation.res.zentra_binding_confirm
import zed.rainxch.githubstore.core.presentation.res.zentra_binding_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_binding_pick
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_check
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_hint
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_title
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_previous
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_save
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Window
import java.io.IOException
import javax.swing.BoxLayout
import javax.swing.JCheckBox
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField

internal suspend fun Window.reviewInstaller(
    review: WindowsPackageReview,
    heading: String? = null,
    action: String? = null,
): Boolean =
    withContext(Dispatchers.Main) {
        val title = heading ?: getString(Res.string.win_review)
        val signature =
            when {
                review.status == "Valid" && !review.publisher.isNullOrBlank() -> {
                    getString(Res.string.win_signed) + "\n" + review.publisher
                }

                review.status == "NotSigned" -> {
                    getString(Res.string.win_unsigned)
                }

                else -> {
                    getString(Res.string.win_blocked)
                }
            }
        val digest =
            when (review.matches) {
                true -> getString(Res.string.win_matched)
                false -> getString(Res.string.win_different)
                null -> getString(Res.string.win_unknown)
            }
        val publisher =
            when (review.verdict) {
                PublisherTrust.Verdict.MATCH -> getString(Res.string.win_publisher_match)
                PublisherTrust.Verdict.FIRST_SEEN -> getString(Res.string.win_publisher_new)
                PublisherTrust.Verdict.CHANGED -> getString(Res.string.win_publisher_changed)
                PublisherTrust.Verdict.UNKNOWN -> getString(Res.string.win_publisher_unknown)
                PublisherTrust.Verdict.UNSIGNED, PublisherTrust.Verdict.INVALID -> null
            }
        val lines = listOfNotNull(review.file.absolutePath, signature, digest, publisher, review.sha256)
        val message = JTextArea(lines.joinToString("\n\n"), 12, 48)
        message.isEditable = false
        message.lineWrap = true
        message.wrapStyleWord = true
        if (!review.allowed) {
            JOptionPane.showMessageDialog(this@reviewInstaller, JScrollPane(message), title, JOptionPane.ERROR_MESSAGE)
            return@withContext false
        }
        val options = arrayOf(getString(Res.string.win_cancel), action ?: getString(Res.string.win_proceed))
        JOptionPane.showOptionDialog(
            this@reviewInstaller,
            JScrollPane(message),
            title,
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.WARNING_MESSAGE,
            null,
            options,
            options.first(),
        ) == 1
    }

internal suspend fun Window.lookupWinGet() {
    val title = getString(Res.string.win_lookup)
    val id = JOptionPane.showInputDialog(this, getString(Res.string.win_input)) ?: return
    val source = WindowsSource.parse("winget:" + id.trim())
    try {
        val result = withContext(Dispatchers.IO) { source?.queryWinGet() ?: throw IOException() }
        val output = JTextArea(result, 22, 70)
        output.isEditable = false
        output.caretPosition = 0
        JOptionPane.showMessageDialog(this, JScrollPane(output), title, JOptionPane.PLAIN_MESSAGE)
    } catch (_: IOException) {
        JOptionPane.showMessageDialog(this, getString(Res.string.win_lookup_failed), title, JOptionPane.ERROR_MESSAGE)
    }
}

internal suspend fun Window.chooseWindowsApps() {
    val title = getString(Res.string.win_inventory)
    if (JOptionPane.showConfirmDialog(this, getString(Res.string.win_notice), title, JOptionPane.OK_CANCEL_OPTION) !=
        JOptionPane.OK_OPTION
    ) {
        return
    }
    try {
        val (apps, saved) = withContext(Dispatchers.IO) { WindowsInventory.scan() to WindowsInventory.bindings() }
        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)
        val boxes =
            apps.associate { app ->
                val label = listOf(app.label, app.version, app.publisher).filter { it.isNotBlank() }.joinToString("    ·    ")
                val box = JCheckBox()
                box.putClientProperty("html.disable", true)
                box.text = label
                box.isSelected = app.id in saved
                val field = JTextField(saved[app.id].orEmpty(), 26)
                field.isEnabled = box.isSelected
                box.addItemListener { field.isEnabled = box.isSelected }
                val row = JPanel(BorderLayout())
                row.add(box, BorderLayout.CENTER)
                row.add(field, BorderLayout.EAST)
                row.maximumSize = Dimension(Int.MAX_VALUE, row.preferredSize.height)
                panel.add(row)
                app.id to (box to field)
            }
        val scroll = JScrollPane(panel)
        scroll.preferredSize = Dimension(820, 440)
        val content = arrayOf(getString(Res.string.win_binding), scroll)
        val previous = withContext(Dispatchers.IO) { WindowsInventory.previousBindings() }
        val options = mutableListOf(getString(Res.string.win_cancel), getString(Res.string.zentra_setup_save))
        if (previous != null) options.add(getString(Res.string.zentra_setup_previous))
        val runtimeAction = options.size
        options.add(getString(Res.string.zentra_runtime_title))
        val clearMissing = mutableSetOf<String>()
        while (true) {
            val action =
                JOptionPane.showOptionDialog(
                    this,
                    content,
                    title,
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.PLAIN_MESSAGE,
                    null,
                    options.toTypedArray(),
                    options.first(),
                )
            if (action <= 0) return
            if (action == runtimeAction) {
                val unknown = getString(Res.string.zentra_runtime_unknown)
                val report =
                    RuntimeInventory.classify(apps).entries.joinToString("\n\n") { (family, matches) ->
                        val details =
                            matches.joinToString("\n") { app ->
                                listOf(app.label, app.version, app.publisher).filter { it.isNotBlank() }.joinToString(" · ")
                            }
                        family.title + "\n" + details.ifEmpty { unknown }
                    }
                val output =
                    javax.swing.JTextArea(report, 18, 65).apply {
                        isEditable = false
                        caretPosition = 0
                    }
                val summary = arrayOf(getString(Res.string.zentra_runtime_hint), JScrollPane(output))
                val choices = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_dotnet_check))
                if (JOptionPane.showOptionDialog(
                        this,
                        summary,
                        options[action],
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.PLAIN_MESSAGE,
                        null,
                        choices,
                        choices.first(),
                    ) == 1
                ) {
                    compareDotNet(apps)
                }
                continue
            }
            if (action == 2 && previous != null) {
                clearMissing.clear()
                boxes.forEach { (id, pair) ->
                    pair.first.isSelected = id in previous
                    pair.second.text = previous[id].orEmpty()
                }
                continue
            }
            val checked =
                boxes.filterValues { it.first.isSelected }.mapValues {
                    it.value.second.text
                        .trim()
                }
            try {
                if (clearMissing.isNotEmpty()) {
                    val changes = clearMissing.joinToString("\n") { id -> "$id   ·   ${saved.getValue(id)}" }
                    val preview = javax.swing.JTextArea(changes, 6, 72).apply { isEditable = false }
                    val prompt = arrayOf(getString(Res.string.zentra_binding_confirm), JScrollPane(preview))
                    if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                        clearMissing.clear()
                        continue
                    }
                }
                withContext(Dispatchers.IO) { WindowsInventory.saveReviewed(apps, checked, saved, clearMissing.toSet()) }
                JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
                return
            } catch (e: WindowsInventory.BindingConflict) {
                val missing = getString(Res.string.zentra_binding_missing)
                val ids = e.conflicts.keys.toList()
                val labels =
                    ids.mapIndexed { index, id ->
                        val label = boxes[id]?.first?.text ?: missing
                        "${index + 1}. ${e.conflicts.getValue(id)}   ·   $label   ·   $id"
                    }
                val picker =
                    javax.swing.JList(labels.toTypedArray()).apply {
                        selectionMode = javax.swing.ListSelectionModel.SINGLE_SELECTION
                    }
                val choices = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_binding_clear))
                val rows = JScrollPane(picker).apply { preferredSize = Dimension(780, 145) }
                val prompt = arrayOf(getString(Res.string.win_conflict), getString(Res.string.zentra_binding_pick), rows)
                val answer =
                    JOptionPane.showOptionDialog(
                        this,
                        prompt,
                        title,
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.WARNING_MESSAGE,
                        null,
                        choices,
                        choices.first(),
                    )
                val id = ids.getOrNull(picker.selectedIndex) ?: continue
                val field = boxes[id]?.second
                if (answer == 1) {
                    if (field == null) clearMissing.add(id) else field.text = ""
                }
                if (field != null) panel.scrollRectToVisible(field.parent.bounds)
            } catch (_: IllegalArgumentException) {
                JOptionPane.showMessageDialog(this, getString(Res.string.win_conflict), title, JOptionPane.ERROR_MESSAGE)
            }
        }
    } catch (_: IOException) {
        JOptionPane.showMessageDialog(this, getString(Res.string.win_failed), title, JOptionPane.ERROR_MESSAGE)
    }
}
