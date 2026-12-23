package zed.rainxch.details.presentation.components.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.domain.model.repository.SourceEvidence
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.source_evidence_host
import zed.rainxch.githubstore.core.presentation.res.source_evidence_maintenance
import zed.rainxch.githubstore.core.presentation.res.source_evidence_origin
import zed.rainxch.githubstore.core.presentation.res.source_evidence_publisher
import zed.rainxch.githubstore.core.presentation.res.source_evidence_title
import zed.rainxch.githubstore.core.presentation.res.source_maintenance_active
import zed.rainxch.githubstore.core.presentation.res.source_maintenance_stale
import zed.rainxch.githubstore.core.presentation.res.source_maintenance_unknown
import zed.rainxch.githubstore.core.presentation.res.source_notice_duplicate_tag
import zed.rainxch.githubstore.core.presentation.res.source_notice_future_release
import zed.rainxch.githubstore.core.presentation.res.source_notice_publisher_mismatch
import zed.rainxch.githubstore.core.presentation.res.source_origin_catalog
import zed.rainxch.githubstore.core.presentation.res.source_origin_official
import zed.rainxch.githubstore.core.presentation.res.source_origin_self_hosted
import zed.rainxch.githubstore.core.presentation.res.source_origin_third_party
import zed.rainxch.githubstore.core.presentation.res.source_origin_unknown

fun LazyListScope.sourceEvidence(evidence: SourceEvidence) {
    item(key = "source_evidence") {
        val colors = LocalPersonality.current.colors
        Spacer(Modifier.height(20.dp))
        KomiText(
            text = stringResource(Res.string.source_evidence_title),
            role = KomiTextRole.SectionTitle,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EvidenceRow(stringResource(Res.string.source_evidence_host), evidence.host)
            EvidenceRow(stringResource(Res.string.source_evidence_origin), stringResource(evidence.origin.text))
            EvidenceRow(stringResource(Res.string.source_evidence_maintenance), stringResource(evidence.maintenance.text))
            evidence.publisher?.let {
                EvidenceRow(stringResource(Res.string.source_evidence_publisher), it)
            }
            evidence.notices.forEach { notice ->
                KomiText(
                    text = stringResource(notice.text),
                    role = KomiTextRole.Caption,
                    color = colors.onError,
                )
            }
        }
    }
}

@Composable
private fun EvidenceRow(
    label: String,
    value: String,
) {
    val colors = LocalPersonality.current.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KomiText(text = label, role = KomiTextRole.Caption, color = colors.outline)
        KomiText(text = value, role = KomiTextRole.Body, color = colors.onBackground)
    }
}

private val SourceEvidence.Origin.text: StringResource
    get() =
        when (this) {
            SourceEvidence.Origin.OFFICIAL -> Res.string.source_origin_official
            SourceEvidence.Origin.THIRD_PARTY -> Res.string.source_origin_third_party
            SourceEvidence.Origin.SELF_HOSTED -> Res.string.source_origin_self_hosted
            SourceEvidence.Origin.CATALOG -> Res.string.source_origin_catalog
            SourceEvidence.Origin.UNKNOWN -> Res.string.source_origin_unknown
        }

private val SourceEvidence.Notice.text: StringResource
    get() =
        when (this) {
            SourceEvidence.Notice.PUBLISHER_MISMATCH -> Res.string.source_notice_publisher_mismatch
            SourceEvidence.Notice.FUTURE_RELEASE -> Res.string.source_notice_future_release
            SourceEvidence.Notice.DUPLICATE_TAG -> Res.string.source_notice_duplicate_tag
        }

private val SourceEvidence.Maintenance.text: StringResource
    get() =
        when (this) {
            SourceEvidence.Maintenance.ACTIVE -> Res.string.source_maintenance_active
            SourceEvidence.Maintenance.STALE -> Res.string.source_maintenance_stale
            SourceEvidence.Maintenance.UNKNOWN -> Res.string.source_maintenance_unknown
        }
