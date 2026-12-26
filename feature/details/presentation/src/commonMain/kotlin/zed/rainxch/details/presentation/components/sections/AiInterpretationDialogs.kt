package zed.rainxch.details.presentation.components.sections

import zed.rainxch.core.domain.model.analysis.AiTask
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import zed.rainxch.githubstore.core.presentation.res.ai_task_recommend
import zed.rainxch.githubstore.core.presentation.res.ai_task_general
import zed.rainxch.githubstore.core.presentation.res.ai_task_explain
import zed.rainxch.githubstore.core.presentation.res.ai_task_release
import zed.rainxch.githubstore.core.presentation.res.ai_task_health
import zed.rainxch.githubstore.core.presentation.res.ai_task_runtime
import zed.rainxch.githubstore.core.presentation.res.ai_task_build
import zed.rainxch.githubstore.core.presentation.res.ai_task_troubleshoot
import zed.rainxch.githubstore.core.presentation.res.ai_task_compare
import zed.rainxch.githubstore.core.presentation.res.ai_task_pin
import zed.rainxch.githubstore.core.presentation.res.ai_task_clear
import zed.rainxch.githubstore.core.presentation.res.ai_task_help
import zed.rainxch.githubstore.core.presentation.res.ai_task_notes
import zed.rainxch.githubstore.core.presentation.res.ai_task_back
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.domain.model.analysis.AiAnalysisError
import zed.rainxch.core.presentation.components.inputs.KomiTextField
import zed.rainxch.core.presentation.components.overlays.KomiDialog
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.details.presentation.DetailsAction
import zed.rainxch.details.presentation.model.AiConfigError
import zed.rainxch.details.presentation.model.AiInterpretationDialog
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_clear_key
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_config_error_endpoint
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_config_intro
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_edit_settings
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_endpoint_label
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_model
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_storage
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_key_helper
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_key_label
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_loading
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_model_label
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_preview_intro
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_result_advice
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_result_disclaimer
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_result_positives
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_result_risks
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_result_summary
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_save
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_send
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_target
import zed.rainxch.githubstore.core.presentation.res.done
import zed.rainxch.githubstore.core.presentation.res.retry

@Composable
fun AiInterpretationDialogHost(
    dialog: AiInterpretationDialog?,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (dialog) {
        null -> Unit
        is AiInterpretationDialog.Tasks -> TaskDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Config -> ConfigDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Preview -> PreviewDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Loading -> NoticeDialog(dialog.target, dialog.model, null, onAction, modifier)
        is AiInterpretationDialog.Result -> ResultDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Failure -> NoticeDialog(dialog.target, dialog.model, dialog.error, onAction, modifier)
    }
}

private val AiTask.label
    get() = when (this) {
        AiTask.RECOMMEND -> Res.string.ai_task_recommend
        AiTask.GENERAL -> Res.string.ai_task_general
        AiTask.EXPLAIN -> Res.string.ai_task_explain
        AiTask.RELEASE -> Res.string.ai_task_release
        AiTask.HEALTH -> Res.string.ai_task_health
        AiTask.RUNTIME -> Res.string.ai_task_runtime
        AiTask.BUILD -> Res.string.ai_task_build
        AiTask.TROUBLESHOOT -> Res.string.ai_task_troubleshoot
        AiTask.COMPARE -> Res.string.ai_task_compare
    }

@Composable
private fun TaskDialog(
    dialog: AiInterpretationDialog.Tasks,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier,
) {
    KomiDialog(
        onDismissRequest = { onAction(DetailsAction.OnDismissAiDialog) },
        modifier = modifier,
        title = { DialogTitle() },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                CaptionText(stringResource(Res.string.ai_task_help))
                dialog.pinned?.let { CaptionText(it) }
                for (task in AiTask.entries) {
                    when {
                        task == AiTask.RECOMMEND -> Unit
                        task == AiTask.COMPARE && !dialog.canCompare -> Unit
                        task == AiTask.RELEASE && !dialog.hasNotes -> CaptionText(stringResource(Res.string.ai_task_notes))
                        else -> DialogTextButton(task.label) { onAction(DetailsAction.OnAiTask(task)) }
                    }
                }
                DialogTextButton(Res.string.ai_task_pin) { onAction(DetailsAction.OnPinAiProject) }
                if (dialog.pinned != null) {
                    DialogTextButton(Res.string.ai_task_clear) { onAction(DetailsAction.OnClearAiProject) }
                }
            }
        },
        confirmButton = { CancelButton(onAction) },
    )
}

@Composable
private fun ConfigDialog(
    dialog: AiInterpretationDialog.Config,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    KomiDialog(
        onDismissRequest = { onAction(DetailsAction.OnDismissAiDialog) },
        modifier = modifier,
        title = { DialogTitle() },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionText(stringResource(Res.string.ai_analysis_config_intro))
                KomiTextField(
                    value = dialog.baseUrl,
                    onValueChange = { onAction(DetailsAction.OnAiBaseUrlChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_endpoint_label),
                    placeholder = "https://api.example.com/v1",
                    error = dialog.error.text(AiConfigError.ENDPOINT, Res.string.ai_analysis_config_error_endpoint),
                )
                KomiTextField(
                    value = dialog.model,
                    onValueChange = { onAction(DetailsAction.OnAiModelChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_model_label),
                    error = dialog.error.text(AiConfigError.MODEL, Res.string.ai_analysis_error_model),
                )
                KomiTextField(
                    value = dialog.apiKey,
                    onValueChange = { onAction(DetailsAction.OnAiApiKeyChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_key_label),
                    helper = stringResource(Res.string.ai_analysis_key_helper),
                    password = true,
                    error = dialog.error.text(AiConfigError.STORAGE, Res.string.ai_analysis_error_storage),
                )
                if (dialog.hasStoredKey) {
                    DialogTextButton(Res.string.ai_analysis_clear_key) { onAction(DetailsAction.OnAiClearApiKey) }
                }
            }
        },
        confirmButton = {
            DialogTextButton(Res.string.ai_analysis_save) { onAction(DetailsAction.OnAiConfigSubmit) }
        },
        dismissButton = { CancelButton(onAction) },
    )
}

@Composable
private fun PreviewDialog(
    dialog: AiInterpretationDialog.Preview,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    KomiDialog(
        onDismissRequest = { onAction(DetailsAction.OnDismissAiDialog) },
        modifier = modifier,
        title = { DialogTitle() },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionText(stringResource(dialog.task.label))
                CaptionText(stringResource(Res.string.ai_analysis_preview_intro, dialog.target, dialog.model))
                OutboundText(dialog.outbound)
            }
        },
        confirmButton = {
            DialogTextButton(Res.string.ai_analysis_send) { onAction(DetailsAction.OnAiSend) }
        },
        dismissButton = {
            Column(horizontalAlignment = Alignment.End) {
                DialogTextButton(Res.string.ai_task_back) { onAction(DetailsAction.OnOpenAiInterpretation) }
                DialogTextButton(Res.string.ai_analysis_edit_settings) { onAction(DetailsAction.OnAiEditSettings) }
                CancelButton(onAction)
            }
        },
    )
}

@Composable
private fun NoticeDialog(
    target: String,
    model: String,
    error: AiAnalysisError?,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPersonality.current.colors
    val message =
        if (error == null) {
            stringResource(Res.string.ai_analysis_loading)
        } else {
            error.text()
        }
    val messageColor = if (error == null) colors.onBackground else colors.error
    KomiDialog(
        onDismissRequest = { onAction(DetailsAction.OnDismissAiDialog) },
        modifier = modifier,
        title = { DialogTitle() },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KomiText(message, role = KomiTextRole.Body, color = messageColor)
                KomiText(stringResource(Res.string.ai_analysis_target, target, model), role = KomiTextRole.Caption, color = colors.outline)
            }
        },
        confirmButton = {
            if (error == null) {
                CancelButton(onAction)
            } else {
                DialogTextButton(Res.string.retry) { onAction(DetailsAction.OnAiSend) }
            }
        },
        dismissButton = if (error == null) null else ({ CancelButton(onAction) }),
    )
}

@Composable
private fun ResultDialog(
    dialog: AiInterpretationDialog.Result,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = dialog.interpretation
    KomiDialog(
        onDismissRequest = { onAction(DetailsAction.OnDismissAiDialog) },
        modifier = modifier,
        title = { DialogTitle() },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CaptionText(stringResource(dialog.task.label))
                SectionText(Res.string.ai_analysis_result_summary, listOf(content.summary))
                SectionText(Res.string.ai_analysis_result_positives, content.positives.map(::bullet))
                SectionText(Res.string.ai_analysis_result_risks, content.risks.map(::bullet))
                SectionText(Res.string.ai_analysis_result_advice, listOf(content.advice))
                CaptionText(stringResource(Res.string.ai_analysis_result_disclaimer, dialog.model))
            }
        },
        confirmButton = {
            DialogTextButton(Res.string.done) { onAction(DetailsAction.OnDismissAiDialog) }
        },
        dismissButton = { DialogTextButton(Res.string.ai_task_back) { onAction(DetailsAction.OnOpenAiInterpretation) } },
    )
}
