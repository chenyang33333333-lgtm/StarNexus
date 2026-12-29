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
import zed.rainxch.core.domain.model.repository.Runnability
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.core.presentation.components.surfaces.LocalDesktopCommands
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.zentra_search_title
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_title
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_title
import zed.rainxch.githubstore.core.presentation.res.source_build_title
import zed.rainxch.githubstore.core.presentation.res.sandbox_title
import zed.rainxch.githubstore.core.presentation.res.sn_portable_candidate
import zed.rainxch.githubstore.core.presentation.res.sn_no_package_help
import zed.rainxch.githubstore.core.presentation.res.runnability_architecture
import zed.rainxch.githubstore.core.presentation.res.runnability_asset
import zed.rainxch.githubstore.core.presentation.res.runnability_no_match
import zed.rainxch.githubstore.core.presentation.res.runnability_platform
import zed.rainxch.githubstore.core.presentation.res.no_releases_published
import zed.rainxch.githubstore.core.presentation.res.runnability_ready
import zed.rainxch.githubstore.core.presentation.res.runnability_title
import zed.rainxch.githubstore.core.presentation.res.runnability_unknown

fun LazyListScope.runnability(verdict: Runnability, noRelease: Boolean = false) {
    item(key = "runnability") {
        val colors = LocalPersonality.current.colors
        Spacer(Modifier.height(20.dp))
        KomiText(
            text = stringResource(Res.string.runnability_title),
            role = KomiTextRole.SectionTitle,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            KomiText(
                text = stringResource(if (noRelease) Res.string.no_releases_published else verdict.status.text),
                role = KomiTextRole.Body,
                color = if (verdict.status == Runnability.Status.NO_MATCH) colors.error else colors.onBackground,
            )
            verdict.assetName?.let { asset ->
                KomiText(
                    text = stringResource(Res.string.runnability_asset) + ": " + asset,
                    role = KomiTextRole.Caption,
                    color = colors.outline,
                )
            }
            verdict.portableName?.let { name ->
                KomiText(stringResource(Res.string.sn_portable_candidate, name), role = KomiTextRole.Body)
            }
            verdict.reason?.let { reason ->
                KomiText(
                    text = stringResource(reason.text),
                    role = KomiTextRole.Caption,
                    color = colors.error,
                )
            }
            val tools = LocalDesktopCommands.current?.tools
            if (tools != null && verdict.status != Runnability.Status.READY) {
                KomiText(stringResource(Res.string.sn_no_package_help), role = KomiTextRole.Caption)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val options = buildList {
                        if (verdict.portableName != null) add(Res.string.zentra_zip_title)
                        add(Res.string.zentra_alt_title)
                        add(Res.string.zentra_search_title)
                        add(Res.string.source_build_title)
                        add(Res.string.sandbox_title)
                    }
                    for (label in options) {
                        val open = tools[label] ?: continue
                        androidx.compose.material3.OutlinedButton(onClick = open) {
                            androidx.compose.material3.Text(stringResource(label))
                        }
                    }
                }
            }
        }
    }
}

private val Runnability.Status.text: StringResource
    get() =
        when (this) {
            Runnability.Status.READY -> Res.string.runnability_ready
            Runnability.Status.NO_MATCH -> Res.string.runnability_no_match
            Runnability.Status.UNKNOWN -> Res.string.runnability_unknown
        }

private val Runnability.Reason.text: StringResource
    get() =
        when (this) {
            Runnability.Reason.PLATFORM -> Res.string.runnability_platform
            Runnability.Reason.ARCHITECTURE -> Res.string.runnability_architecture
        }
