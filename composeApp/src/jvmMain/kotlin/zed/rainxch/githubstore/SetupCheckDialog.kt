package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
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
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.data.services.external.WindowsSource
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
    val title = getString(Res.string.zentra_pre_check)
    val bindings = withContext(Dispatchers.IO) { WindowsInventory.bindings() }
    val rows = list.rows.flatMap { row ->
        row.split(" | ").drop(1).map { row to requireNotNull(WindowsSource.parse(it)) }
    }
    val picker = JList(rows.map { it.second.key }.toTypedArray())
    val scan = JCheckBox(getString(Res.string.zentra_bound_scan), false)
    val consent = arrayOf(getString(Res.string.zentra_pre_consent), JScrollPane(picker), scan)
    if (JOptionPane.showConfirmDialog(this, consent, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return null
    val selected = picker.selectedIndices.map { rows[it] }
    if (selected.size !in 1..20) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pre_consent))
        return null
    }
    val results = mutableListOf<String>()
    val candidates = mutableMapOf<Int, DownloadSpec>()
    val progress = JProgressBar(0, selected.size).apply { isStringPainted = true }
    val dialog = JDialog(this, getString(Res.string.zentra_pre_busy)).apply {
        defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
        add(progress)
        setSize(380, 90)
        setLocationRelativeTo(this@checkWindowsSources)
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
            val bound = BoundVersion.compare(row, source, bindings, inventory, check.version)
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
                    SetupCheck.State.CATALOG -> Res.string.zentra_pre_catalog
                    SetupCheck.State.UNSUPPORTED -> Res.string.zentra_pre_unsupported
                    SetupCheck.State.FAILED -> Res.string.zentra_pre_failed
                },
            )
            val hash = check.asset?.let {
                getString(if (it.hasPublishedSha256()) Res.string.asset_hash_provided else Res.string.asset_hash_unknown)
            }
            results += listOfNotNull(source.key, status, local, label, check.version, check.asset?.name, hash)
                .filter { it.isNotBlank() }.joinToString("   ·   ")
        }
    } finally {
        dialog.dispose()
    }
    val view = JList(results.toTypedArray())
    val scroll = JScrollPane(view).apply { preferredSize = Dimension(820, 300) }
    val options = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_pre_open), getString(Res.string.zentra_pre_queue))
    val action = JOptionPane.showOptionDialog(
        this, scroll, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options.first(),
    )
    if (action == 2) {
        val report = mutableListOf<String>()
        val handled = mutableSetOf<String>()
        for (index in view.selectedIndices) {
            val (row, source) = selected[index]
            val spec = candidates[index]
            val message = if (spec == null || row in handled) {
                getString(Res.string.zentra_pre_unavailable)
            } else {
                val confirmation = listOf(
                    getString(Res.string.zentra_pre_download), source.key, spec.releaseTag,
                    spec.asset.name, spec.asset.digest,
                ).joinToString("\n")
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
        if (report.isNotEmpty()) JOptionPane.showMessageDialog(this, JScrollPane(summary))
        return null
    }
    if (action != 1) return null
    val source = selected.getOrNull(view.selectedIndex)?.second ?: return null
    return if (source.provider == "github") "githubstore://repo/" + source.identifier else null
}

private suspend fun inspectSource(source: WindowsSource, ready: (DownloadSpec) -> Unit): SetupCheck {
    val failed = SetupCheck(SetupCheck.State.FAILED)
    return try {
        when (source.provider) {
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
                check.deferredDownload(source, project.id)?.let(ready)
                check
            } ?: failed
            else -> SetupCheck(SetupCheck.State.UNSUPPORTED)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        failed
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
