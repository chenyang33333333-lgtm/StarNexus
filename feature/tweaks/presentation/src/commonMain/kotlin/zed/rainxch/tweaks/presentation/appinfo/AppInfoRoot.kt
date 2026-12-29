package zed.rainxch.tweaks.presentation.appinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import zed.rainxch.core.presentation.components.icon.KomiIcon
import zed.rainxch.core.presentation.components.overlays.rememberKomiToastState
import zed.rainxch.core.presentation.components.surfaces.KomiSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import zed.rainxch.githubstore.core.presentation.res.starnexus
import zed.rainxch.githubstore.core.presentation.res.sn_link_failed
import zed.rainxch.tweaks.presentation.feedback.util.FeedbackComposer
import org.koin.compose.viewmodel.koinViewModel
import zed.rainxch.core.presentation.components.bars.KomiTopBar
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.sn_tagline
import zed.rainxch.githubstore.core.presentation.res.sn_project
import zed.rainxch.githubstore.core.presentation.res.sn_feedback
import zed.rainxch.githubstore.core.presentation.res.sn_feedback_hint
import zed.rainxch.githubstore.core.presentation.res.sn_privacy
import zed.rainxch.githubstore.core.presentation.res.sn_privacy_note
import zed.rainxch.githubstore.core.presentation.res.sn_upstream
import zed.rainxch.githubstore.core.presentation.res.sn_upstream_hint
import zed.rainxch.tweaks.presentation.utils.Constants.UPSTREAM_URL
import zed.rainxch.core.presentation.components.scaffold.KomiScaffold
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.utils.constrainedContentWidth
import zed.rainxch.githubstore.core.presentation.res.tweaks_app_info_app_name
import zed.rainxch.githubstore.core.presentation.res.tweaks_app_info_licenses_subtitle
import zed.rainxch.githubstore.core.presentation.res.tweaks_app_info_licenses_title
import zed.rainxch.githubstore.core.presentation.res.tweaks_app_info_source_code_subtitle
import zed.rainxch.githubstore.core.presentation.res.tweaks_app_info_source_code_title
import zed.rainxch.githubstore.core.presentation.res.tweaks_entry_app_info
import zed.rainxch.tweaks.presentation.utils.Constants.SOURCE_CODE_URL

@Composable
fun AppInfoRoot(
    onNavigateBack: () -> Unit,
    onNavigateToLicenses: () -> Unit,
    viewModel: AppInfoViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toastState = rememberKomiToastState()
    val uriHandler = LocalUriHandler.current
    val failedLink = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    fun openLink(url: String) {
        failedLink.value = try {
            uriHandler.openUri(url)
            null
        } catch (_: Exception) {
            url
        }
    }

    KomiScaffold(
        topBar = {
            KomiTopBar(
                title = stringResource(Res.string.tweaks_entry_app_info),
                onBack = onNavigateBack,
            )
        },
        grid = true,
        screentone = true,
        toastState = toastState
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column (
                modifier = Modifier
                    .constrainedContentWidth()
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 28.dp)
            ) {
                AppIdentityCard(versionName = state.versionName)
                failedLink.value?.let { url ->
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        KomiText(text = stringResource(Res.string.sn_link_failed) + "\n" + url, role = KomiTextRole.Body)
                    }
                }
                Spacer(Modifier.height(20.dp))

                KomiText(
                    text = stringResource(Res.string.sn_project),
                    role = KomiTextRole.SectionTitle
                )
                Spacer(Modifier.height(8.dp))

                ActionRow(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    title = stringResource(Res.string.sn_feedback),
                    subtitle = stringResource(Res.string.sn_feedback_hint),
                    onClick = { openLink(FeedbackComposer.ISSUES_URL) },
                )
                Spacer(Modifier.height(8.dp))
                ActionRow(
                    icon = Icons.Outlined.Code,
                    title = stringResource(Res.string.tweaks_app_info_licenses_title),
                    subtitle = stringResource(Res.string.tweaks_app_info_licenses_subtitle),
                    accent = LocalPersonality.current.colors.primary,
                    onClick = onNavigateToLicenses,
                )
                Spacer(Modifier.height(8.dp))

                ActionRow(
                    icon = Icons.Outlined.Description,
                    title = stringResource(Res.string.sn_upstream),
                    subtitle = stringResource(Res.string.sn_upstream_hint),
                    onClick = { openLink(UPSTREAM_URL) },
                )
                Spacer(Modifier.height(8.dp))
                ActionRow(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    title = stringResource(Res.string.tweaks_app_info_source_code_title),
                    subtitle = stringResource(Res.string.tweaks_app_info_source_code_subtitle),
                    accent = LocalPersonality.current.colors.primary,
                    onClick = {
                        openLink(SOURCE_CODE_URL)
                    },
                )
                Spacer(Modifier.height(20.dp))
                KomiText(text = stringResource(Res.string.sn_privacy), role = KomiTextRole.SectionTitle)
                Spacer(Modifier.height(8.dp))
                KomiText(text = stringResource(Res.string.sn_privacy_note), role = KomiTextRole.Body)
            }
        }
    }
}

@Composable
private fun AppIdentityCard(versionName: String) {
    val colors = LocalPersonality.current.colors
    KomiSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(Res.drawable.starnexus),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KomiText(
                    text = stringResource(Res.string.tweaks_app_info_app_name),
                    role = KomiTextRole.SectionTitle,
                    color = colors.onSurface,
                )
                KomiText(
                    text = versionName.ifBlank { "—" },
                    role = KomiTextRole.Mono,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                KomiText(
                    text = stringResource(Res.string.sn_tagline),
                    role = KomiTextRole.Body,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}


@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    accent: Color = Color.Unspecified,
) {
    val colors = LocalPersonality.current.colors
    val tileBg = if (accent == Color.Unspecified) {
        colors.surfaceContainerHigh
    } else {
        accent.copy(alpha = 0.14f)
    }
    val tint = if (accent == Color.Unspecified) {
        colors.onSurfaceVariant
    } else {
        accent
    }
    KomiSurface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(LocalPersonality.current.shape.cornerSmall))
                    .background(tileBg),
                contentAlignment = Alignment.Center,
            ) {
                KomiIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KomiText(
                    text = title,
                    role = KomiTextRole.ItemTitle,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                KomiText(
                    text = subtitle,
                    role = KomiTextRole.Body,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            KomiIcon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
