package zed.rainxch.details.presentation.components.sections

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
        is AiInterpretationDialog.Config -> ConfigDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Preview -> PreviewDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Loading -> NoticeDialog(dialog.target, dialog.model, null, onAction, modifier)
        is AiInterpretationDialog.Result -> ResultDialog(dialog, onAction, modifier)
        is AiInterpretationDialog.Failure -> NoticeDialog(dialog.target, dialog.model, dialog.error, onAction, modifier)
    }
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
                CaptionText(stringResource(Res.string.ai_analysis_preview_intro, dialog.target, dialog.model))
                OutboundText(dialog.outbound)
            }
        },
        confirmButton = {
            DialogTextButton(Res.string.ai_analysis_send) { onAction(DetailsAction.OnAiSend) }
        },
        dismissButton = {
            Column(horizontalAlignment = Alignment.End) {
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    )
}
