package zed.rainxch.details.presentation.components.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.domain.model.repository.ProjectAnalysis
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.project_analysis_active_maintenance
import zed.rainxch.githubstore.core.presentation.res.project_analysis_attention
import zed.rainxch.githubstore.core.presentation.res.project_analysis_disclaimer
import zed.rainxch.githubstore.core.presentation.res.project_analysis_duplicate_tag
import zed.rainxch.githubstore.core.presentation.res.project_analysis_future_release
import zed.rainxch.githubstore.core.presentation.res.project_analysis_good
import zed.rainxch.githubstore.core.presentation.res.project_analysis_installable_asset
import zed.rainxch.githubstore.core.presentation.res.project_analysis_low_adoption
import zed.rainxch.githubstore.core.presentation.res.project_analysis_no_compatible_asset
import zed.rainxch.githubstore.core.presentation.res.project_analysis_official_source
import zed.rainxch.githubstore.core.presentation.res.project_analysis_publisher_mismatch
import zed.rainxch.githubstore.core.presentation.res.project_analysis_risk
import zed.rainxch.githubstore.core.presentation.res.project_analysis_stale_maintenance
import zed.rainxch.githubstore.core.presentation.res.project_analysis_title
import zed.rainxch.githubstore.core.presentation.res.project_analysis_unknown

fun LazyListScope.projectAnalysis(analysis: ProjectAnalysis) {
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
                    color = if (finding.isRisk) colors.onError else colors.outline,
                )
            }
            KomiText(
                text = stringResource(Res.string.project_analysis_disclaimer),
                role = KomiTextRole.Caption,
                color = colors.outline,
            )
        }
    }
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
        }

private val ProjectAnalysis.Finding.isRisk: Boolean
    get() =
        this == ProjectAnalysis.Finding.PUBLISHER_MISMATCH ||
            this == ProjectAnalysis.Finding.FUTURE_RELEASE ||
            this == ProjectAnalysis.Finding.DUPLICATE_TAG
