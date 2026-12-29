package zed.rainxch.githubstore

import org.jetbrains.compose.resources.getString
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import zed.rainxch.githubstore.core.presentation.res.close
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
    val groups = listOf(getString(Res.string.zentra_collection_all)) + purposes
    val none = getString(Res.string.zentra_collection_none)
    val need = getString(Res.string.ai_task_need)
    val filter = getString(Res.string.zentra_collection_filter)
    val note = getString(Res.string.zentra_alt_note)
    var group by mutableStateOf(0)
    var query by mutableStateOf("")
    var index by mutableStateOf(0)
    fun selectedPurpose() = Purpose.entries.getOrNull(group - 1)
    fun candidates() = AlternativeCatalog.search(query, selectedPurpose(), labels, reasons)
        .ifEmpty { AlternativeCatalog.byNeed(query, selectedPurpose()) }
    val actions = listOf(getString(Res.string.win_cancel), getString(Res.string.zentra_pre_open), getString(Res.string.zentra_list_add), getString(Res.string.ai_task_recommend))
    while (true) {
        val action = ToolSheets.show(title, actions, { it !in 1..2 || candidates().isNotEmpty() }) {
            ToolNote(need)
            ToolChoices(groups, { it == group }) { group = it; index = 0 }
            ToolInput(filter, query) { query = it; index = 0 }
            val apps = candidates()
            ToolChoices(apps.map { it.title }, { it == index }) { index = it }
            val current = apps.getOrNull(index)
            if (current == null) {
                ToolNote(none)
            } else {
                ToolNote(reasons.getValue(current))
                ToolNote(current.project.url)
            }
            ToolNote(note)
        }
        if (action <= 0) return
        if (action == 3) {
            if (query.isBlank() && selectedPurpose() == null) {
                ToolSheets.notice(getString(Res.string.ai_task_need))
            } else {
                recommendAlternatives(AlternativeCatalog.recommendations(query, selectedPurpose(), reasons))
            }
            continue
        }
        val selected = candidates().getOrNull(index) ?: continue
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
        DesktopForms.note(getString(Res.string.ai_analysis_error_not_configured), title)
        return
    }
    val target = AiEndpoint.hostOf(settings.baseUrl) ?: return
    val preview = getString(Res.string.ai_task_confirm) + "\n" + target + " · " + settings.model + "\n\n" + facts
    val options = arrayOf(getString(Res.string.win_cancel), getString(Res.string.ai_analysis_send))
    val confirmed = ToolSheets.show(title, options.toList()) { ToolPreview(preview) }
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
    ToolSheets.show(title, listOf(getString(Res.string.close))) { ToolPreview(result) }
}
