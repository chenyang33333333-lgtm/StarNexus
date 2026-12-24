package zed.rainxch.details.presentation.components.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.domain.model.analysis.AiAnalysisError
import zed.rainxch.core.presentation.components.buttons.KomiButton
import zed.rainxch.core.presentation.components.buttons.KomiButtonSize
import zed.rainxch.core.presentation.components.buttons.KomiButtonVariant
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.details.presentation.DetailsAction
import zed.rainxch.details.presentation.model.AiConfigError
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_dialog_title
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_empty
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_endpoint
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_malformed
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_model
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_not_configured
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_rate_limited
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_server
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_storage
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_unauthorized
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_unreachable
import zed.rainxch.githubstore.core.presentation.res.cancel

internal fun bullet(item: String): String = "• ${item.trim()}"

@Composable
internal fun SectionText(
    label: StringResource,
    lines: List<String>,
) {
    val colors = LocalPersonality.current.colors
    KomiText(stringResource(label), role = KomiTextRole.Label, color = colors.primary)
    lines.ifEmpty { listOf("-") }.forEach { line ->
        KomiText(line, role = KomiTextRole.Body, color = colors.onBackground)
    }
}

@Composable
internal fun OutboundText(text: String) {
    val colors = LocalPersonality.current.colors
    Column(
        modifier =
            Modifier
                .heightIn(max = 220.dp)
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        text.lines().forEach { line ->
            KomiText(line, role = KomiTextRole.Mono, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun DialogTitle() {
    KomiText(stringResource(Res.string.ai_analysis_dialog_title), role = KomiTextRole.CardTitle)
}

@Composable
internal fun CaptionText(text: String) {
    KomiText(text, role = KomiTextRole.Caption, color = LocalPersonality.current.colors.outline)
}

@Composable
internal fun CancelButton(onAction: (DetailsAction) -> Unit) {
    DialogTextButton(Res.string.cancel) { onAction(DetailsAction.OnDismissAiDialog) }
}

@Composable
internal fun DialogTextButton(
    label: StringResource,
    onClick: () -> Unit,
) {
    KomiButton(
        onClick = onClick,
        label = stringResource(label),
        variant = KomiButtonVariant.Text,
        size = KomiButtonSize.Sm,
    )
}

@Composable
internal fun AiConfigError?.text(
    shownFor: AiConfigError,
    resource: StringResource,
): String? = if (this == shownFor) stringResource(resource) else null

@Composable
internal fun AiAnalysisError.text(): String =
    when (this) {
        AiAnalysisError.NotConfigured -> stringResource(Res.string.ai_analysis_error_not_configured)
        AiAnalysisError.InvalidEndpoint -> stringResource(Res.string.ai_analysis_error_endpoint)
        AiAnalysisError.InvalidModel -> stringResource(Res.string.ai_analysis_error_model)
        AiAnalysisError.StorageFailure -> stringResource(Res.string.ai_analysis_error_storage)
        AiAnalysisError.Unreachable -> stringResource(Res.string.ai_analysis_error_unreachable)
        AiAnalysisError.Unauthorized -> stringResource(Res.string.ai_analysis_error_unauthorized)
        AiAnalysisError.RateLimited -> stringResource(Res.string.ai_analysis_error_rate_limited)
        is AiAnalysisError.Server -> stringResource(Res.string.ai_analysis_error_server, statusCode)
        AiAnalysisError.EmptyResponse -> stringResource(Res.string.ai_analysis_error_empty)
        AiAnalysisError.MalformedResponse -> stringResource(Res.string.ai_analysis_error_malformed)
    }
