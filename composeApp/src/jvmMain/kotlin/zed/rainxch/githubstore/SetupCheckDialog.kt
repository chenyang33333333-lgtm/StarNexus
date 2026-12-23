package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.services.external.FederatedSearch
import zed.rainxch.core.data.services.external.GitLabProjects
import zed.rainxch.core.data.services.external.ReleaseEvidence
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_title
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_primary
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_primaries
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_alternate
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_switch
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_limit
import javax.swing.JButton
import zed.rainxch.core.data.services.external.PackageCatalogs
import zed.rainxch.githubstore.core.presentation.res.zentra_scoop_readonly
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_hint
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_none
import zed.rainxch.core.data.services.external.SetupCheck
import zed.rainxch.core.data.services.external.BoundVersion
import javax.swing.JCheckBox
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_scan
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_alternate
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_not_checked
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_current
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_newer_local
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_update
import zed.rainxch.core.data.services.external.SetupHistory
import zed.rainxch.githubstore.core.presentation.res.zentra_history_volatile
import zed.rainxch.core.data.services.external.SetupList
import zed.rainxch.core.data.services.external.SetupProgress
import zed.rainxch.githubstore.core.presentation.res.zentra_progress_checked
import zed.rainxch.githubstore.core.presentation.res.zentra_progress_continue
import zed.rainxch.githubstore.core.presentation.res.zentra_progress_retry
import zed.rainxch.githubstore.core.presentation.res.zentra_progress_next
import zed.rainxch.githubstore.core.presentation.res.zentra_progress_primary
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.core.data.services.external.WinGetBatch
import zed.rainxch.githubstore.core.presentation.res.zentra_wg_review
import zed.rainxch.githubstore.core.presentation.res.zentra_wgb_invalid
import zed.rainxch.core.domain.system.Installer
import zed.rainxch.core.domain.repository.InstalledAppsRepository
import zed.rainxch.core.domain.system.DownloadOrchestrator
import zed.rainxch.core.domain.system.DownloadSpec
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_queue
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_download
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_unavailable
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_queued
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_skip
import zed.rainxch.details.domain.repository.DetailsRepository
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.asset_hash_provided
import zed.rainxch.githubstore.core.presentation.res.asset_hash_unknown
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_check
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_consent
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_installer
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_portable
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_no_match
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_conflict
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_catalog
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_unsupported
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_open
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_busy
import java.awt.Dimension
import java.awt.Window
import javax.swing.JDialog
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JProgressBar
import javax.swing.JScrollPane
import javax.swing.JTextArea

internal suspend fun Window.checkWindowsSources(list: SetupList): String? {
    val session = SetupProgress(list)
    var choices = session.remaining()
    while (choices.isNotEmpty()) {
        var next = emptyList<Pair<String, WindowsSource>>()
        val link = checkSourceSelection(list, session, choices) { next = it }
        if (link != null) return link
        choices = next
    }
    return null
}

private suspend fun Window.checkSourceSelection(
    list: SetupList,
    session: SetupProgress,
    rows: List<Pair<String, WindowsSource>>,
    switch: (List<Pair<String, WindowsSource>>) -> Unit,
): String? {
    val title = getString(Res.string.zentra_pre_check)
    val bindings = withContext(Dispatchers.IO) { WindowsInventory.bindings() }
    val primary = getString(Res.string.zentra_pre_primary)
    val alternate = getString(Res.string.zentra_pre_alternate)
    val preferred = session.primaryIndices(rows)
    val picker = JList(rows.map { (row, source) ->
        val role = if (row.split(" | ")[1] == source.key) primary else alternate
        "$role  ·  ${row.substringBefore(" | ")}  ·  ${source.key}"
    }.toTypedArray())
    val limit = getString(Res.string.zentra_pre_limit)
    val many = rows.count { (row, source) -> row.split(" | ")[1] == source.key } > 20
    val selectPrimary = JButton(getString(if (many) Res.string.zentra_progress_primary else Res.string.zentra_pre_primaries)).apply {
        isEnabled = preferred.isNotEmpty()
        addActionListener {
            picker.selectedIndices = preferred.toIntArray()
        }
    }
    val scan = JCheckBox(getString(Res.string.zentra_bound_scan), false)
    val consent = arrayOf(getString(Res.string.zentra_pre_consent), selectPrimary, JScrollPane(picker), scan)
    while (true) {
        if (JOptionPane.showConfirmDialog(this, consent, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return null
        if (picker.selectedIndices.size in 1..20) break
        JOptionPane.showMessageDialog(this, limit)
    }
    val selected = picker.selectedIndices.map { rows[it] }
    val results = mutableListOf<String>()
    val candidates = mutableMapOf<Int, DownloadSpec>()
    val evidence = mutableMapOf<Int, ReleaseEvidence>()
    val catalog = mutableMapOf<Int, WindowsSource>()
    val progress = JProgressBar(0, selected.size).apply { isStringPainted = true }
    val dialog = JDialog(this, getString(Res.string.zentra_pre_busy)).apply {
        defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
        add(progress)
        setSize(380, 90)
        setLocationRelativeTo(this@checkSourceSelection)
        isVisible = true
    }
    try {
        val inventory = if (scan.isSelected) {
            withContext(Dispatchers.IO) { WindowsInventory.scan().associateBy { it.id } }
        } else {
            null
        }
        for ((row, source) in selected) {
            if (!dialog.isDisplayable) return null
            val check = if (SetupCheck.conflicts(row, bindings)) {
                SetupCheck(SetupCheck.State.CONFLICT)
            } else {
                withContext(Dispatchers.IO) {
                    inspectSource(source) { candidates[results.size] = it }
                }
            }
            if (!dialog.isDisplayable) return null
            session.record(source, check.state)
            val bound = BoundVersion.compare(row, source, bindings, inventory, check.version)
            check.evidence?.let { evidence[results.size] = it }
            if (source.provider == "winget" && check.state == SetupCheck.State.CATALOG && bound == BoundVersion.UNBOUND) {
                catalog[results.size] = source
            }
            if (check.state != SetupCheck.State.INSTALLER || bound != BoundVersion.UNBOUND) {
                candidates.remove(results.size)
            }
            val status = when (bound) {
                BoundVersion.UNBOUND -> null
                BoundVersion.ALTERNATE -> getString(Res.string.zentra_bound_alternate)
                BoundVersion.NOT_CHECKED -> getString(Res.string.zentra_bound_not_checked)
                BoundVersion.MISSING -> getString(Res.string.zentra_bound_missing)
                BoundVersion.UNKNOWN -> getString(Res.string.zentra_bound_unknown)
                BoundVersion.CURRENT -> getString(Res.string.zentra_bound_current)
                BoundVersion.NEWER_LOCAL -> getString(Res.string.zentra_bound_newer_local)
                BoundVersion.UPDATE -> getString(Res.string.zentra_bound_update)
            }
            val local = bindings.entries.singleOrNull { it.value.equals(source.key, true) }?.let {
                inventory?.get(it.key)?.version
            }
            progress.value++
            val label = getString(
                when (check.state) {
                    SetupCheck.State.INSTALLER -> Res.string.zentra_pre_installer
                    SetupCheck.State.PORTABLE -> Res.string.zentra_pre_portable
                    SetupCheck.State.NO_MATCH -> Res.string.zentra_pre_no_match
                    SetupCheck.State.UNKNOWN -> Res.string.zentra_pre_unknown
                    SetupCheck.State.CONFLICT -> Res.string.zentra_pre_conflict
                    SetupCheck.State.CATALOG -> if (source.provider == "scoop") Res.string.zentra_scoop_readonly else Res.string.zentra_pre_catalog
                    SetupCheck.State.RELEASE_LINKS -> when {
                        check.version.isBlank() -> Res.string.zentra_gitlab_none
                        check.candidates.isEmpty() -> Res.string.zentra_gitlab_empty
                        else -> Res.string.zentra_gitlab_hint
                    }
                    SetupCheck.State.UNSUPPORTED -> Res.string.zentra_pre_unsupported
                    SetupCheck.State.FAILED -> Res.string.zentra_pre_failed
                },
            )
            val hash = check.asset?.let {
                getString(if (it.hasPublishedSha256()) Res.string.asset_hash_provided else Res.string.asset_hash_unknown)
            }
            val activity = check.evidence?.let { activityLabel(it) }
            results += listOfNotNull(source.key, activity, status, local, label, check.version, check.asset?.name, hash, check.candidates.joinToString())
                .filter { it.isNotBlank() }.joinToString("   ·   ")
        }
    } finally {
        dialog.dispose()
    }
    val view = JList(results.toTypedArray())
    val scroll = JScrollPane(view).apply { preferredSize = Dimension(820, 300) }
    val options = mutableListOf(getString(Res.string.win_cancel), getString(Res.string.zentra_pre_open), getString(Res.string.zentra_pre_queue))
    val catalogAction = if (catalog.isNotEmpty()) options.size else -2
    if (catalog.isNotEmpty()) options.add(getString(Res.string.zentra_wg_review))
    val evidenceAction = if (evidence.isNotEmpty()) options.size else -2
    if (evidence.isNotEmpty()) options.add(getString(Res.string.zentra_evidence_title))
    val switchAction = if (selected.any { list.alternatives(it.second).isNotEmpty() }) options.size else -2
    if (switchAction >= 0) options.add(getString(Res.string.zentra_pre_switch))
    val remaining = session.remaining()
    val failed = session.retry()
    val followUp = mutableListOf(options.first())
    val nextAction = if (remaining.isNotEmpty()) followUp.size else -2
    if (nextAction >= 0) followUp.add(getString(Res.string.zentra_progress_next))
    val retryAction = if (failed.isNotEmpty()) followUp.size else -2
    if (retryAction >= 0) followUp.add(getString(Res.string.zentra_progress_retry) + " (${failed.size})")
    val status = getString(Res.string.zentra_progress_checked) + "  ${session.checkedCount}/${session.total}"
    val followAction = options.size
    if (followUp.size > 1) options.add(getString(Res.string.zentra_progress_continue))
    fun chooseNext(): Boolean {
        val choice = JOptionPane.showOptionDialog(
            this, status, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
            null, followUp.toTypedArray(), followUp.first(),
        )
        when (choice) {
            nextAction -> switch(remaining)
            retryAction -> switch(failed)
            else -> return false
        }
        return true
    }
    var action: Int
    do {
        action = JOptionPane.showOptionDialog(
            this, arrayOf(status, scroll), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options.toTypedArray(), options.first(),
        )
        if (action == followAction) {
            if (chooseNext()) return null
        } else if (action == switchAction) {
            val alternatives = view.selectedIndices.singleOrNull()?.let { list.alternatives(selected[it].second) }.orEmpty()
            if (alternatives.isEmpty()) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pre_unavailable))
            } else {
                switch(alternatives)
                return null
            }
        } else if (action == evidenceAction) {
            val index = view.selectedIndices.singleOrNull()
            val info = index?.let { evidence[it] }
            if (index == null || info == null) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pre_unavailable))
            } else {
                showReleaseEvidence(selected[index].second, info)
            }
        } else if (action == catalogAction) {
            val batch = WinGetBatch.selection(selected, view.selectedIndices, catalog)
            if (batch == null) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_wgb_invalid))
            } else {
                reviewWinGetBatch(batch, options[action])
            }
        }
    } while (action >= 3)
    if (action == 2) {
        val report = mutableListOf<String>()
        val handled = mutableSetOf<String>()
        for (index in view.selectedIndices) {
            val (row, source) = selected[index]
            val spec = candidates[index]
            val message = if (spec == null || row in handled) {
                getString(Res.string.zentra_pre_unavailable)
            } else {
                val confirmation = (releaseNotices(evidence[index]) + listOf(
                    getString(Res.string.zentra_pre_download), source.key, spec.releaseTag,
                    spec.asset.name, spec.asset.digest,
                )).joinToString("\n")
                val preview = JTextArea(confirmation, 8, 68).apply {
                    isEditable = false
                    lineWrap = true
                }
                val choices = arrayOf(
                    getString(Res.string.win_cancel),
                    getString(Res.string.zentra_pre_skip),
                    getString(Res.string.zentra_pre_queue),
                )
                val choice = JOptionPane.showOptionDialog(
                    this, JScrollPane(preview), title, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                    null, choices, choices.first(),
                )
                if (choice <= 0) break
                if (choice == 2) {
                    handled.add(row)
                    enqueueReviewed(spec, row)
                } else {
                    getString(Res.string.zentra_pre_skip)
                }
            }
            report.add(source.key + " · " + message)
        }
        val summary = JTextArea(report.joinToString("\n"), 12, 68).apply {
            isEditable = false
            lineWrap = true
        }
        if (report.isNotEmpty()) {
            JOptionPane.showMessageDialog(this, JScrollPane(summary))
            if (followUp.size > 1) chooseNext()
        }
        return null
    }
    if (action != 1) return null
    val source = selected.getOrNull(view.selectedIndex)?.second ?: return null
    return if (source.provider == "github") "githubstore://repo/" + source.identifier else null
}

internal suspend fun inspectSource(source: WindowsSource, ready: (DownloadSpec) -> Unit): SetupCheck {
    val failed = SetupCheck(SetupCheck.State.FAILED)
    return try {
        when (source.provider) {
            "scoop" -> if (source.identifier.startsWith("main/")) {
                SetupCheck(SetupCheck.State.CATALOG, PackageCatalogs.scoopVersion(source))
            } else {
                SetupCheck(SetupCheck.State.UNSUPPORTED)
            }
            "gitlab" -> {
                val project = FederatedSearch.Project(FederatedSearch.Source.GITLAB, source.identifier, "")
                val arch = GlobalContext.get().get<Installer>().detectSystemArchitecture()
                val release = GitLabProjects.latest(project, arch)
                SetupCheck(SetupCheck.State.RELEASE_LINKS, release?.tag.orEmpty(), candidates = release?.candidates.orEmpty())
            }
            "winget" -> {
                source.queryWinGet()
                SetupCheck(SetupCheck.State.CATALOG)
            }
            "github", "codeberg" -> withTimeoutOrNull(30000L) {
                val host = if (source.provider == "codeberg") "codeberg.org" else null
                val (owner, repo) = source.identifier.split('/')
                val koin = GlobalContext.get()
                val details = koin.get<DetailsRepository>()
                val project = details.getRepositoryByOwnerAndName(owner, repo, host)
                if (!project.fullName.equals(source.identifier, ignoreCase = true)) {
                    return@withTimeoutOrNull SetupCheck(SetupCheck.State.UNKNOWN)
                }
                val releases = details.getAllReleases(
                    owner, repo, project.defaultBranch, host, bypassCache = true, allowStale = false, preferDirectSource = true,
                )
                val check = SetupCheck.evaluate(releases, koin.get<Installer>().detectSystemArchitecture())
                    .copy(repositoryId = project.id, evidence = ReleaseEvidence.from(releases, project.pushedAt))
                check.deferredDownload(source, project.id)?.let(ready)
                check
            } ?: failed
            else -> SetupCheck(SetupCheck.State.UNSUPPORTED)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (e is zed.rainxch.core.data.network.RepoArchivedException ||
            (e is zed.rainxch.core.domain.model.error.RefreshException &&
                e.kind == zed.rainxch.core.domain.model.error.RefreshError.ARCHIVED)
        ) SetupCheck(SetupCheck.State.UNKNOWN, evidence = ReleaseEvidence(null, null, null, true)) else failed
    }
}

private suspend fun enqueueReviewed(spec: DownloadSpec, row: String): String {
    val result = try {
        withContext(Dispatchers.IO) {
            val koin = GlobalContext.get()
            val queue = koin.get<DownloadOrchestrator>()
            val existing = queue.downloads.value.values.any {
                it.packageName.equals(spec.packageName, true) && it.stage !in listOf(DownloadStage.Failed, DownloadStage.Cancelled)
            }
            if (existing || BoundVersion.alreadyBound(spec.packageName, row) ||
                koin.get<InstalledAppsRepository>().getAppsByRepoId(requireNotNull(spec.repoId)).isNotEmpty()
            ) {
                return@withContext Res.string.zentra_pre_unavailable
            }
            queue.enqueue(spec)
            try {
                SetupHistory().remember(spec)
                Res.string.zentra_pre_queued
            } catch (_: java.io.IOException) {
                Res.string.zentra_history_volatile
            } catch (_: IllegalArgumentException) {
                Res.string.zentra_history_volatile
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Res.string.zentra_pre_failed
    }
    return getString(result)
}
