package zed.rainxch.profile.presentation.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.presentation.components.bars.KomiTopBar
import zed.rainxch.core.presentation.components.bars.KomiTopBarSize
import zed.rainxch.core.presentation.components.scaffold.KomiScaffold
import zed.rainxch.core.presentation.components.surfaces.KomiSurface
import zed.rainxch.core.presentation.components.surfaces.KomiSurfaceElevation
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.core.domain.model.announcement.WhatsNewEntry
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.whats_new_history_empty
import zed.rainxch.githubstore.core.presentation.res.whats_new_title

@Composable
fun WhatsNewHistoryScreen(
    entries: List<WhatsNewEntry>,
    onNavigateBack: () -> Unit,
) {
    val colors = LocalPersonality.current.colors
    val cards = androidx.compose.runtime.remember(entries) { historyCards(entries) }
    KomiScaffold(
        topBar = {
            KomiTopBar(
                title = stringResource(Res.string.whats_new_title),
                size = KomiTopBarSize.Compact,
                onBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        if (entries.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                KomiText(
                    text = stringResource(Res.string.whats_new_history_empty),
                    role = KomiTextRole.Body,
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(cards) { entry ->
                    WhatsNewEntryCard(entry)
                }
            }
        }
    }
}

@Composable
fun WhatsNewEntryCard(entry: WhatsNewEntry) {
    val colors = LocalPersonality.current.colors
    KomiSurface(
        modifier = Modifier.fillMaxWidth(),
        elevation = KomiSurfaceElevation.Card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                KomiText(
                    text = entry.versionName,
                    role = KomiTextRole.CardTitle,
                    color = colors.onSurface,
                )
                KomiText(
                    text = entry.releaseDate,
                    role = KomiTextRole.Caption,
                    color = colors.onSurfaceVariant,
                )
            }

            entry.sections.forEach { section ->
                SectionBlock(section)
            }
        }
    }
}

// 仅汇总旧的开发批次，保留以后用户指定的每次发布。
fun historyCards(entries: List<WhatsNewEntry>): List<WhatsNewEntry> {
    val batches = listOf(53..58, 59..62, 63..65, 66..68, 69..70, 79..80)
    return entries.sortedByDescending { it.versionCode }
        .groupBy { item ->
            val batch = batches.firstOrNull { item.versionCode in it }
            (batch?.first ?: item.versionCode) to item.releaseDate
        }.values.map { group ->
            val latest = group.first()
            if (group.size == 1) return@map latest
            val versions = if (latest.versionCode - group.last().versionCode == group.size - 1) {
                group.last().versionName + " – " + latest.versionName
            } else {
                group.joinToString(" / ") { it.versionName }
            }
            val sections = group.flatMap { it.sections }.groupBy { it.type }.values.map { sameType ->
                sameType.first().copy(bullets = sameType.flatMap { it.bullets }.distinct())
            }.sortedBy { it.type.ordinal }
            latest.copy(versionName = versions, sections = sections)
        }
}
