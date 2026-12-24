package zed.rainxch.details.presentation.components.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.domain.model.repository.ProjectAnalysis
import zed.rainxch.core.domain.model.system.RuntimeFamily
import zed.rainxch.core.presentation.components.buttons.KomiButton
import zed.rainxch.core.presentation.components.buttons.KomiButtonSize
import zed.rainxch.core.presentation.components.buttons.KomiButtonVariant
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_action
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_action_hint
import zed.rainxch.githubstore.core.presentation.res.project_analysis_active_maintenance
import zed.rainxch.githubstore.core.presentation.res.project_analysis_archived_repository
import zed.rainxch.githubstore.core.presentation.res.project_analysis_attention
import zed.rainxch.githubstore.core.presentation.res.project_analysis_checksum_available
import zed.rainxch.githubstore.core.presentation.res.project_analysis_disclaimer
import zed.rainxch.githubstore.core.presentation.res.project_analysis_duplicate_tag
import zed.rainxch.githubstore.core.presentation.res.project_analysis_empty_release
import zed.rainxch.githubstore.core.presentation.res.project_analysis_forked_repository
import zed.rainxch.githubstore.core.presentation.res.project_analysis_future_release
import zed.rainxch.githubstore.core.presentation.res.project_analysis_good
import zed.rainxch.githubstore.core.presentation.res.project_analysis_installable_asset
import zed.rainxch.githubstore.core.presentation.res.project_analysis_low_adoption
import zed.rainxch.githubstore.core.presentation.res.project_analysis_no_compatible_asset
import zed.rainxch.githubstore.core.presentation.res.project_analysis_no_license
import zed.rainxch.githubstore.core.presentation.res.project_analysis_official_source
import zed.rainxch.githubstore.core.presentation.res.project_analysis_prerelease_selected
import zed.rainxch.githubstore.core.presentation.res.project_analysis_publisher_mismatch
import zed.rainxch.githubstore.core.presentation.res.project_analysis_recent_release
import zed.rainxch.githubstore.core.presentation.res.project_analysis_risk
import zed.rainxch.githubstore.core.presentation.res.project_analysis_runtime_evidence
import zed.rainxch.githubstore.core.presentation.res.project_analysis_runtime_missing
import zed.rainxch.githubstore.core.presentation.res.project_analysis_stale_maintenance
import zed.rainxch.githubstore.core.presentation.res.project_analysis_title
import zed.rainxch.githubstore.core.presentation.res.project_analysis_unknown
import zed.rainxch.githubstore.core.presentation.res.project_analysis_unreleased_changes
import zed.rainxch.githubstore.core.presentation.res.runtime_family_dotnet
import zed.rainxch.githubstore.core.presentation.res.runtime_family_java
import zed.rainxch.githubstore.core.presentation.res.runtime_family_python
import zed.rainxch.githubstore.core.presentation.res.runtime_family_visual_cpp
import zed.rainxch.githubstore.core.presentation.res.runtime_family_webview2

fun LazyListScope.projectAnalysis(
    analysis: ProjectAnalysis,
    onAiInterpretation: () -> Unit,
) {
    item(key = "project_analysis") {
        val colors = LocalPersonality.current.colors
        Spacer(Modifier.height(20.dp))
        KomiText(
            text = stringResource(Res.string.project_analysis_title),
            role = KomiTextRole.SectionTitle,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            KomiText(
                text = stringResource(analysis.level.text),
                role = KomiTextRole.Body,
                color = if (analysis.level == ProjectAnalysis.Level.RISK) colors.onError else colors.onBackground,
            )
            analysis.findings.forEach { finding ->
                KomiText(
                    text = stringResource(finding.text),
                    role = KomiTextRole.Caption,
                    color =
                        when {
                            finding.isRisk -> colors.onError
                            finding.isPositive -> colors.primary
                            else -> colors.outline
                        },
                )
            }
            analysis.runtimeGaps.forEach { gap ->
                KomiText(
                    text =
                        stringResource(
                            Res.string.project_analysis_runtime_evidence,
                            stringResource(gap.family.text),
                            gap.evidence,
                        ),
                    role = KomiTextRole.Caption,
                    color = colors.outline,
                )
            }
            KomiText(
                text = stringResource(Res.string.project_analysis_disclaimer),
                role = KomiTextRole.Caption,
                color = colors.outline,
            )
        }
        Spacer(Modifier.height(12.dp))
        KomiText(
            text = stringResource(Res.string.ai_analysis_action_hint),
            role = KomiTextRole.Caption,
            color = colors.outline,
        )
        Spacer(Modifier.height(8.dp))
        AiInterpretationButton(onClick = onAiInterpretation)
    }
}

@Composable
private fun AiInterpretationButton(onClick: () -> Unit) {
    KomiButton(
        onClick = onClick,
        label = stringResource(Res.string.ai_analysis_action),
        variant = KomiButtonVariant.Tonal,
        size = KomiButtonSize.Sm,
    )
}

private val ProjectAnalysis.Level.text: StringResource
    get() =
        when (this) {
            ProjectAnalysis.Level.GOOD -> Res.string.project_analysis_good
            ProjectAnalysis.Level.ATTENTION -> Res.string.project_analysis_attention
            ProjectAnalysis.Level.RISK -> Res.string.project_analysis_risk
            ProjectAnalysis.Level.UNKNOWN -> Res.string.project_analysis_unknown
        }

private val ProjectAnalysis.Finding.text: StringResource
    get() =
        when (this) {
            ProjectAnalysis.Finding.OFFICIAL_SOURCE -> Res.string.project_analysis_official_source
            ProjectAnalysis.Finding.ACTIVE_MAINTENANCE -> Res.string.project_analysis_active_maintenance
            ProjectAnalysis.Finding.INSTALLABLE_ASSET -> Res.string.project_analysis_installable_asset
            ProjectAnalysis.Finding.LOW_ADOPTION -> Res.string.project_analysis_low_adoption
            ProjectAnalysis.Finding.STALE_MAINTENANCE -> Res.string.project_analysis_stale_maintenance
            ProjectAnalysis.Finding.NO_COMPATIBLE_ASSET -> Res.string.project_analysis_no_compatible_asset
            ProjectAnalysis.Finding.PUBLISHER_MISMATCH -> Res.string.project_analysis_publisher_mismatch
            ProjectAnalysis.Finding.FUTURE_RELEASE -> Res.string.project_analysis_future_release
            ProjectAnalysis.Finding.DUPLICATE_TAG -> Res.string.project_analysis_duplicate_tag
            ProjectAnalysis.Finding.ARCHIVED_REPOSITORY -> Res.string.project_analysis_archived_repository
            ProjectAnalysis.Finding.FORKED_REPOSITORY -> Res.string.project_analysis_forked_repository
            ProjectAnalysis.Finding.NO_LICENSE -> Res.string.project_analysis_no_license
            ProjectAnalysis.Finding.PRERELEASE_SELECTED -> Res.string.project_analysis_prerelease_selected
            ProjectAnalysis.Finding.EMPTY_RELEASE -> Res.string.project_analysis_empty_release
            ProjectAnalysis.Finding.UNRELEASED_CHANGES -> Res.string.project_analysis_unreleased_changes
            ProjectAnalysis.Finding.RECENT_RELEASE -> Res.string.project_analysis_recent_release
            ProjectAnalysis.Finding.CHECKSUM_AVAILABLE -> Res.string.project_analysis_checksum_available
            ProjectAnalysis.Finding.RUNTIME_MISSING -> Res.string.project_analysis_runtime_missing
        }

private val ProjectAnalysis.Finding.isRisk: Boolean
    get() =
        this == ProjectAnalysis.Finding.PUBLISHER_MISMATCH ||
            this == ProjectAnalysis.Finding.FUTURE_RELEASE ||
            this == ProjectAnalysis.Finding.DUPLICATE_TAG

private val RuntimeFamily.text: StringResource
    get() =
        when (this) {
            RuntimeFamily.DOTNET -> Res.string.runtime_family_dotnet
            RuntimeFamily.JAVA -> Res.string.runtime_family_java
            RuntimeFamily.PYTHON -> Res.string.runtime_family_python
            RuntimeFamily.VISUAL_CPP -> Res.string.runtime_family_visual_cpp
            RuntimeFamily.WEBVIEW2 -> Res.string.runtime_family_webview2
        }

private val ProjectAnalysis.Finding.isPositive: Boolean
    get() =
        this == ProjectAnalysis.Finding.OFFICIAL_SOURCE ||
            this == ProjectAnalysis.Finding.ACTIVE_MAINTENANCE ||
            this == ProjectAnalysis.Finding.INSTALLABLE_ASSET ||
            this == ProjectAnalysis.Finding.RECENT_RELEASE ||
            this == ProjectAnalysis.Finding.CHECKSUM_AVAILABLE
