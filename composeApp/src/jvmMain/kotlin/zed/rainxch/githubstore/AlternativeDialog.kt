package zed.rainxch.githubstore

import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.domain.model.analysis.AiEndpoint
import zed.rainxch.core.domain.model.analysis.AiInterpretationResult
import zed.rainxch.core.domain.model.analysis.AiTask
import zed.rainxch.core.domain.repository.AiAnalysisRepository
import zed.rainxch.githubstore.core.presentation.res.ai_task_recommend
import zed.rainxch.githubstore.core.presentation.res.ai_task_need
import zed.rainxch.githubstore.core.presentation.res.ai_task_confirm
import zed.rainxch.githubstore.core.presentation.res.ai_task_failed
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_send
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_not_configured
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_result_disclaimer
import zed.rainxch.core.data.services.external.AlternativeCatalog
import zed.rainxch.core.data.services.external.AlternativeCatalog.App as Candidate
import zed.rainxch.core.data.services.external.AlternativeCatalog.Purpose
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_editing
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_flameshot
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_geany
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_keepass
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_note
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_notepad
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_obs
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_passwords
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_recording
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_screenshot
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_sharex
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_title
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_all
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_filter
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_none
import zed.rainxch.githubstore.core.presentation.res.zentra_list_add
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_open
import java.awt.Window
import javax.swing.JComboBox
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.ListSelectionModel

internal suspend fun Window.browseAlternatives(open: (String) -> Unit) {
    val title = getString(Res.string.zentra_alt_title)
    val purposes = Purpose.entries.map { purpose ->
        val name = when (purpose) {
            Purpose.SCREENSHOT -> Res.string.zentra_alt_screenshot
            Purpose.RECORDING -> Res.string.zentra_alt_recording
            Purpose.EDITING -> Res.string.zentra_alt_editing
            Purpose.PASSWORDS -> Res.string.zentra_alt_passwords
        }
        getString(name) + "   ·   " + purpose.reference
    }
    val reasons = Candidate.entries.associateWith { app ->
        val reason = when (app) {
            Candidate.SHAREX -> Res.string.zentra_alt_sharex
            Candidate.FLAMESHOT -> Res.string.zentra_alt_flameshot
            Candidate.OBS -> Res.string.zentra_alt_obs
            Candidate.NOTEPAD -> Res.string.zentra_alt_notepad
            Candidate.GEANY -> Res.string.zentra_alt_geany
            Candidate.KEEPASS -> Res.string.zentra_alt_keepass
        }
        getString(reason)
    }
    val labels = Purpose.entries.zip(purposes).toMap()
    val group = JComboBox((listOf(getString(Res.string.zentra_collection_all)) + purposes).toTypedArray())
    val query = javax.swing.JTextField(36)
    val none = getString(Res.string.zentra_collection_none)
    val list = JList<String>().apply {
        selectionMode = ListSelectionModel.SINGLE_SELECTION
        visibleRowCount = 3
    }
    val details = JTextArea(8, 62).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }
    fun selectedPurpose() = Purpose.entries.getOrNull(group.selectedIndex - 1)
    fun candidates() = AlternativeCatalog.search(query.text, selectedPurpose(), labels, reasons)
        .ifEmpty { AlternativeCatalog.byNeed(query.text, selectedPurpose()) }
    fun refresh() {
        val apps = candidates()
        list.setListData(apps.map { it.title }.toTypedArray())
        if (apps.isNotEmpty()) list.selectedIndex = 0
        details.text = apps.joinToString("\n\n") { app ->
            app.title + "   ·   " + reasons.getValue(app) + "\n" + app.project.url
        }
        if (apps.isEmpty()) details.text = none
        details.caretPosition = 0
    }
    group.addActionListener { refresh() }
    query.document.addDocumentListener(object : javax.swing.event.DocumentListener {
        override fun insertUpdate(e: javax.swing.event.DocumentEvent) = refresh()
        override fun removeUpdate(e: javax.swing.event.DocumentEvent) = refresh()
        override fun changedUpdate(e: javax.swing.event.DocumentEvent) = refresh()
    })
    refresh()
    val prompt = arrayOf(
        getString(Res.string.ai_task_need), group, getString(Res.string.zentra_collection_filter), query, JScrollPane(list), JScrollPane(details),
        getString(Res.string.zentra_alt_note),
    )
    val actions = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_pre_open), getString(Res.string.zentra_list_add), getString(Res.string.ai_task_recommend))
    while (true) {
        val action = JOptionPane.showOptionDialog(
            this, prompt, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, actions, actions.first(),
        )
        if (action <= 0) return
        if (action == 3) {
            if (query.text.isBlank() && selectedPurpose() == null) {
                JOptionPane.showMessageDialog(this, getString(Res.string.ai_task_need))
            } else {
                recommendAlternatives(AlternativeCatalog.recommendations(query.text, selectedPurpose(), reasons))
            }
            continue
        }
        val selected = candidates().getOrNull(list.selectedIndex) ?: continue
        if (action == 1) {
            open("githubstore://repo/" + selected.repository)
            return
        }
        addSearchProjects(listOf(selected.project))
    }
}

private suspend fun Window.recommendAlternatives(facts: String) {
    val repository = GlobalContext.get().get<AiAnalysisRepository>()
    val settings = repository.settings()
    val title = getString(Res.string.ai_task_recommend)
    if (!settings.isConfigured) {
        JOptionPane.showMessageDialog(this, getString(Res.string.ai_analysis_error_not_configured), title, JOptionPane.INFORMATION_MESSAGE)
        return
    }
    fun view(text: String) = JScrollPane(JTextArea(text, 16, 64).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        caretPosition = 0
    })
    val target = AiEndpoint.hostOf(settings.baseUrl) ?: return
    val preview = getString(Res.string.ai_task_confirm) + "\n" + target + " · " + settings.model + "\n\n" + facts
    val options = arrayOf(getString(Res.string.win_cancel), getString(Res.string.ai_analysis_send))
    val confirmed = JOptionPane.showOptionDialog(
        this, view(preview), title, JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
        null, options, options.first(),
    )
    if (confirmed != 1) return
    val response = repository.interpret(facts, java.util.Locale.getDefault().toLanguageTag(), AiTask.RECOMMEND, settings)
    val result = when (response) {
        is AiInterpretationResult.Failure -> getString(Res.string.ai_task_failed)
        is AiInterpretationResult.Success -> {
            val content = response.interpretation
            val disclaimer = getString(Res.string.ai_analysis_result_disclaimer, response.model)
            (listOf(content.summary) + content.positives + content.risks + content.advice + disclaimer)
                .filter { it.isNotBlank() }.joinToString("\n\n")
        }
    }
    JOptionPane.showMessageDialog(this, view(result), title, JOptionPane.INFORMATION_MESSAGE)
}
