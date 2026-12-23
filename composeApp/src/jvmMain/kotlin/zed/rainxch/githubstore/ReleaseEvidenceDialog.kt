package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.services.external.ReleaseEvidence
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.details.domain.repository.DetailsRepository
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.license
import zed.rainxch.githubstore.core.presentation.res.zentra_notice_review
import zed.rainxch.githubstore.core.presentation.res.zentra_notice_changed
import zed.rainxch.githubstore.core.presentation.res.zentra_notice_duplicate
import zed.rainxch.githubstore.core.presentation.res.zentra_notice_future
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_archived
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_author
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_date
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_note
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_old
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_push
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_recent
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_title
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_unknown
import java.awt.Window
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea

internal suspend fun activityLabel(info: ReleaseEvidence): String = listOfNotNull(
    if (info.notices().isNotEmpty()) getString(Res.string.zentra_notice_review) else null,
    activityText(info),
).joinToString(" · ")

private suspend fun activityText(info: ReleaseEvidence): String = getString(
    when (info.activity()) {
        ReleaseEvidence.Activity.ARCHIVED -> Res.string.zentra_evidence_archived
        ReleaseEvidence.Activity.OLD_PUSH -> Res.string.zentra_evidence_old
        ReleaseEvidence.Activity.RECENT_PUSH -> Res.string.zentra_evidence_recent
        ReleaseEvidence.Activity.UNKNOWN -> Res.string.zentra_evidence_unknown
    },
)

internal suspend fun Window.showReleaseEvidence(source: WindowsSource, info: ReleaseEvidence) {
    require(source.provider in setOf("github", "codeberg"))
    val (owner, repo) = source.identifier.split('/')
    val host = if (source.provider == "codeberg") "codeberg.org" else null
    val license = try {
        withTimeoutOrNull(12000) {
            withContext(Dispatchers.IO) {
                val stats = GlobalContext.get().get<DetailsRepository>().getRepoStats(owner, repo, host)
                ReleaseEvidence.display(stats.license)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    val unknown = getString(Res.string.zentra_runtime_unknown)
    val lines = listOf(source.key, activityText(info)) + releaseNotices(info) + listOf(
        getString(Res.string.zentra_evidence_author) + "   " + (info.author ?: unknown),
        getString(Res.string.zentra_evidence_date) + "   " + (info.published ?: unknown),
        getString(Res.string.zentra_evidence_push) + "   " + (info.pushed ?: unknown),
        getString(Res.string.license) + "   " + (license ?: unknown),
        getString(Res.string.zentra_evidence_note),
    )
    val text = JTextArea(lines.joinToString("\n\n"), 17, 65).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        caretPosition = 0
    }
    JOptionPane.showMessageDialog(this, JScrollPane(text), getString(Res.string.zentra_evidence_title), JOptionPane.PLAIN_MESSAGE)
}

internal suspend fun releaseNotices(info: ReleaseEvidence?): List<String> {
    if (info == null) return emptyList()
    return info.notices().map {
        when (it) {
            ReleaseEvidence.Notice.AUTHOR_CHANGED -> getString(Res.string.zentra_notice_changed) +
                "   ${info.previousAuthor} → ${info.author}"
            ReleaseEvidence.Notice.DUPLICATE_TAG -> getString(Res.string.zentra_notice_duplicate)
            ReleaseEvidence.Notice.FUTURE_DATE -> getString(Res.string.zentra_notice_future)
        }
    }
}
