package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.services.DesktopInstaller
import zed.rainxch.core.data.services.FileLocationsProvider
import zed.rainxch.core.data.services.external.BoundVersion
import zed.rainxch.core.data.services.external.ManagedDownload
import zed.rainxch.core.data.services.external.BackupSigner
import zed.rainxch.core.data.services.external.ManagedInstall
import zed.rainxch.core.data.services.external.SetupCheck
import zed.rainxch.core.data.services.external.SetupList
import zed.rainxch.core.data.services.external.UpdateBackup
import zed.rainxch.core.data.services.external.UpdateBatch
import zed.rainxch.core.data.services.external.UpdatePreparation
import zed.rainxch.core.data.services.external.UpdateRecovery
import zed.rainxch.core.data.services.external.WinGetInstall
import zed.rainxch.core.data.services.external.WinGetReview
import zed.rainxch.core.data.services.external.WinGetUpgrade
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.core.data.services.external.WindowsUpdates
import zed.rainxch.core.domain.network.Downloader
import zed.rainxch.core.domain.system.Installer
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.pc_lock
import zed.rainxch.githubstore.core.presentation.res.pc_unlock
import zed.rainxch.githubstore.core.presentation.res.pc_locked
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_destination
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_done
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_help
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_select
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_current
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_newer_local
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_bound_update
import zed.rainxch.githubstore.core.presentation.res.zentra_evidence_title
import zed.rainxch.githubstore.core.presentation.res.zentra_fetch_action
import zed.rainxch.githubstore.core.presentation.res.zentra_fetch_confirm
import zed.rainxch.githubstore.core.presentation.res.zentra_fetch_done
import zed.rainxch.githubstore.core.presentation.res.zentra_fetch_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_fetch_resume
import zed.rainxch.githubstore.core.presentation.res.zentra_fetch_unsupported
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_check
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_hint
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_none
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_readonly
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_select
import zed.rainxch.githubstore.core.presentation.res.zentra_install_confirm
import zed.rainxch.githubstore.core.presentation.res.zentra_install_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_install_launch
import zed.rainxch.githubstore.core.presentation.res.zentra_install_product
import zed.rainxch.githubstore.core.presentation.res.zentra_install_publisher
import zed.rainxch.githubstore.core.presentation.res.zentra_install_reference
import zed.rainxch.githubstore.core.presentation.res.zentra_install_review
import zed.rainxch.githubstore.core.presentation.res.zentra_install_signature
import zed.rainxch.githubstore.core.presentation.res.zentra_pending_record
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_conflict
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_no_match
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_portable
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_unavailable
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_unsupported
import zed.rainxch.githubstore.core.presentation.res.zentra_prepare_backup
import zed.rainxch.githubstore.core.presentation.res.zentra_prepare_one
import zed.rainxch.githubstore.core.presentation.res.zentra_prepare_retry
import zed.rainxch.githubstore.core.presentation.res.zentra_prepare_review
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_cancelled
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_restart_required
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_restart_started
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_launch_error
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_identity
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_done
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_offer
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_title
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_unavailable
import zed.rainxch.githubstore.core.presentation.res.zentra_recover_unverified
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_notice
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_recover
import zed.rainxch.githubstore.core.presentation.res.zentra_result_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_result_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_result_installed
import zed.rainxch.githubstore.core.presentation.res.zentra_result_rebind
import zed.rainxch.githubstore.core.presentation.res.zentra_result_restart_required
import zed.rainxch.githubstore.core.presentation.res.zentra_result_restart_started
import zed.rainxch.githubstore.core.presentation.res.zentra_result_scan
import zed.rainxch.githubstore.core.presentation.res.zentra_result_unverified
import zed.rainxch.githubstore.core.presentation.res.zentra_result_user_exit
import zed.rainxch.githubstore.core.presentation.res.zentra_result_waiting
import zed.rainxch.githubstore.core.presentation.res.zentra_scoop_readonly
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_choose
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_consent
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_error
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_ignored
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_skip
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_title
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_undo
import zed.rainxch.githubstore.core.presentation.res.zentra_wg_apply
import zed.rainxch.githubstore.core.presentation.res.zentra_wg_approve
import zed.rainxch.githubstore.core.presentation.res.zentra_wg_upgrade
import zed.rainxch.githubstore.core.presentation.res.zentra_wg_versions
import java.awt.Window
import java.io.File
import javax.swing.JDialog
import javax.swing.JFileChooser
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JProgressBar
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.SwingUtilities

internal suspend fun Window.checkManagedUpdates() {
    val title = getString(Res.string.zentra_updates_title)
    try {
        if (!reviewPendingUpdates()) return
        val bindings = withContext(Dispatchers.IO) { WindowsInventory.bindings() }
        val sources =
            bindings.values
                .mapNotNull { WindowsSource.parse(it) }
                .distinctBy { it.identity }
                .sortedBy { it.identity }
        if (sources.isEmpty()) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_updates_empty))
            return
        }
        val picker = JList(sources.map { it.key }.toTypedArray())
        val notice = getString(Res.string.zentra_updates_consent)
        val prompt = arrayOf(notice, JScrollPane(picker))
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        val selected = picker.selectedIndices.map { sources[it] }
        if (selected.size !in 1..20) {
            JOptionPane.showMessageDialog(this, notice)
            return
        }
        val progress = JProgressBar(0, selected.size).apply { isStringPainted = true }
        val busy =
            JDialog(this, getString(Res.string.zentra_pre_busy)).apply {
                defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
                add(progress)
                setSize(380, 90)
                setLocationRelativeTo(this@checkManagedUpdates)
                isVisible = true
            }
        val results =
            try {
                val setup = withContext(Dispatchers.IO) { SetupList.current() }
                val inventory =
                    withContext(Dispatchers.IO) {
                        require(WindowsInventory.bindings() == bindings)
                        WindowsInventory.scan()
                    }
                val rows = mutableListOf<WindowsUpdates.Result>()
                for (source in selected) {
                    if (!busy.isDisplayable) return
                    rows +=
                        withContext(Dispatchers.IO) {
                            WindowsUpdates.checkWithCatalog(
                                listOf(source),
                                bindings,
                                inventory,
                                WinGetReview::review,
                                setup,
                            ) { inspectSource(it) {} }
                        }
                    progress.value++
                }
                if (!busy.isDisplayable) return
                rows
            } finally {
                busy.dispose()
            }
        showUpdateResults(title, results)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_updates_error), title, JOptionPane.ERROR_MESSAGE)
    }
}

private suspend fun Window.showUpdateResults(
    title: String,
    rows: List<WindowsUpdates.Result>,
) {
    var records = withContext(Dispatchers.IO) { WindowsUpdates.skipped() }
    val actions =
        arrayOf(
            getString(Res.string.win_cancel),
            getString(Res.string.zentra_updates_skip),
            getString(Res.string.zentra_updates_undo),
            getString(Res.string.zentra_prepare_backup),
            getString(Res.string.zentra_fetch_action),
        ).toMutableList()
    val lockAction = actions.size
    actions.add(getString(Res.string.pc_lock))
    actions.add(getString(Res.string.pc_unlock))
    val gitLabAction = if (rows.any { it.source.provider == "gitlab" }) actions.size else -1
    if (gitLabAction >= 0) actions.add(getString(Res.string.zentra_gitlab_check))
    val evidenceAction = if (rows.any { it.check.evidence != null }) actions.size else -1
    if (evidenceAction >= 0) actions.add(getString(Res.string.zentra_evidence_title))
    while (true) {
        val labels =
            rows.map { row ->
                val status =
                    when {
                        row.locked(records) -> Res.string.pc_locked
                        row.check.state == SetupCheck.State.CONFLICT -> Res.string.zentra_pre_conflict
                        row.local == null -> Res.string.zentra_bound_missing
                        row.check.state == SetupCheck.State.UNSUPPORTED -> Res.string.zentra_pre_unsupported
                        row.check.state == SetupCheck.State.FAILED -> Res.string.zentra_pre_failed
                        row.comparison == BoundVersion.CURRENT -> Res.string.zentra_bound_current
                        row.comparison == BoundVersion.NEWER_LOCAL -> Res.string.zentra_bound_newer_local
                        row.check.state == SetupCheck.State.NO_MATCH -> Res.string.zentra_pre_no_match
                        row.skipped(records) -> Res.string.zentra_updates_ignored
                        row.canSkip -> Res.string.zentra_bound_update
                        else -> Res.string.zentra_bound_unknown
                    }
                val portable = if (row.check.state == SetupCheck.State.PORTABLE) getString(Res.string.zentra_pre_portable) else null
                listOfNotNull(
                    getString(status),
                    row.local?.label,
                    row.local?.version,
                    row.check.version.takeIf { it.isNotBlank() },
                    row.check.evidence?.let { activityLabel(it) },
                    row.source.key,
                    portable,
                    if (row.source.provider == "winget") getString(Res.string.zentra_wg_versions) else null,
                    if (row.source.provider == "gitlab") getString(Res.string.zentra_gitlab_readonly) else null,
                    if (row.source.provider == "scoop" &&
                        row.check.state == SetupCheck.State.CATALOG
                    ) {
                        getString(Res.string.zentra_scoop_readonly)
                    } else {
                        null
                    },
                ).joinToString("  |  ")
            }
        val list = JList(labels.toTypedArray())
        val action =
            JOptionPane.showOptionDialog(
                this,
                JScrollPane(list),
                title,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                actions.toTypedArray(),
                actions.first(),
            )
        if (action <= 0) return
        val chosen = list.selectedIndices.map { rows[it] }
        if (action == lockAction || action == lockAction + 1) {
            val lock = action == lockAction
            if (chosen.isEmpty() || chosen.any { it.local == null || it.locked(records) == lock || (lock && !it.canSkip && it.comparison != BoundVersion.CURRENT) }) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pre_unavailable))
            } else {
                records = withContext(Dispatchers.IO) { WindowsUpdates.change(chosen, lock, records, lock = true) }
            }
            continue
        }
        if (action == evidenceAction) {
            val row = chosen.singleOrNull()
            val info = row?.check?.evidence
            if (row == null || info == null) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pre_unavailable))
            } else {
                showReleaseEvidence(row.source, info)
            }
            continue
        }
        if (action == gitLabAction) {
            val row = chosen.singleOrNull()
            if (row == null || row.source.provider != "gitlab") {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_gitlab_select))
                continue
            }
            val check = row.check
            val hint =
                when {
                    check.state != SetupCheck.State.RELEASE_LINKS -> Res.string.zentra_pre_failed
                    check.version.isEmpty() -> Res.string.zentra_gitlab_none
                    check.candidates.isEmpty() -> Res.string.zentra_gitlab_empty
                    else -> Res.string.zentra_gitlab_hint
                }
            val text = (listOf(row.source.key, check.version, getString(hint)) + check.candidates).joinToString("\n")
            val details =
                JTextArea(text, 12, 72).apply {
                    isEditable = false
                    caretPosition = 0
                }
            JOptionPane.showMessageDialog(this, JScrollPane(details), actions[action], JOptionPane.PLAIN_MESSAGE)
            continue
        }
        if (action in 3..4 && chosen.any { it.source.provider == "scoop" }) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_scoop_readonly))
            continue
        }
        if (action in 3..4 && chosen.any { it.source.provider == "gitlab" }) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_gitlab_readonly))
            continue
        }
        if (action in 3..4 && chosen.any { it.skipped(records) }) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_pre_unavailable))
            continue
        }
        if (action == 4 && chosen.any { it.source.provider == "winget" }) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_wg_versions))
            continue
        }
        if (action == 4 && chosen.size > 1) {
            runUpdateBatch(chosen)
            return
        }
        if (action == 3 || action == 4) {
            val row = chosen.singleOrNull()
            if (row == null || !row.canSkip || row.skipped(records)) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_prepare_one))
            } else if (action == 4 && !ManagedDownload.supported(row)) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_fetch_unsupported))
            } else {
                val status = prepareUpdateBackup(row, action == 4)
                if (status !in
                    setOf(UpdateBatch.State.SKIPPED, UpdateBatch.State.DOWNLOADED, UpdateBatch.State.RETRY, UpdateBatch.State.BACKED_UP)
                ) {
                    return
                }
            }
            continue
        }
        val skip = action == 1
        if (chosen.isEmpty() || chosen.any { !it.canSkip || it.locked(records) || it.skipped(records) == skip }) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_updates_choose))
            continue
        }
        records = withContext(Dispatchers.IO) { WindowsUpdates.change(chosen, skip, records) }
    }
}

internal suspend fun Window.prepareUpdateBackup(
    row: WindowsUpdates.Result,
    download: Boolean,
): UpdateBatch.State {
    val title = getString(if (download) Res.string.zentra_fetch_action else Res.string.zentra_prepare_backup)
    val picker = JFileChooser().apply { isMultiSelectionEnabled = true }
    picker.dialogTitle = getString(Res.string.zentra_backup_select)
    if (picker.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return UpdateBatch.State.SKIPPED
    val folder = chooseBackupFolder(getString(Res.string.zentra_backup_destination)) ?: return UpdateBatch.State.SKIPPED
    val meter = JProgressBar(0, 100).apply { isIndeterminate = true }
    val busy =
        JDialog(this, getString(Res.string.zentra_backup_busy)).apply {
            defaultCloseOperation = JDialog.DO_NOTHING_ON_CLOSE
            add(meter)
            setSize(380, 90)
            setLocationRelativeTo(this@prepareUpdateBackup)
        }
    var downloaded = false
    try {
        busy.isVisible = true
        val plan = UpdatePreparation.preview(row, folder, picker.selectedFiles.toList())
        val resume =
            if (download) {
                val directory = withContext(Dispatchers.IO) { GlobalContext.get().get<FileLocationsProvider>().userDownloadsDir() }
                ManagedDownload.resumeBytes(row, File(directory))
            } else {
                0L
            }
        busy.isVisible = false
        val lines =
            releaseNotices(row.check.evidence) +
                listOfNotNull(
                    if (resume > 0) getString(Res.string.zentra_fetch_resume) + " " + resume else null,
                    row.local?.label,
                    plan.snapshot.source,
                    plan.snapshot.version + " → " + row.check.version,
                    row.check.asset?.name,
                    row.check.asset?.digest,
                    row.check.asset?.downloadUrl,
                    plan.destination.absolutePath,
                ) + plan.paths.zip(plan.snapshot.files) { path, entry -> path + "\n" + entry.digest }
        val details = JTextArea(lines.joinToString("\n"), 14, 70).apply { isEditable = false }
        val prompt =
            arrayOf(
                getString(Res.string.zentra_backup_help),
                JScrollPane(details),
                getString(if (download) Res.string.zentra_fetch_confirm else Res.string.zentra_prepare_review),
                if (download) getString(Res.string.zentra_install_reference) else "",
            )
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return UpdateBatch.State.SKIPPED
        }
        busy.isVisible = true
        val saved = plan.save { inspectSource(it) {} }
        val path = JTextField(saved.absolutePath, 52).apply { isEditable = false }
        if (row.source.provider == "winget") {
            busy.isVisible = false
            val next = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_wg_upgrade))
            val choice =
                JOptionPane.showOptionDialog(
                    this,
                    arrayOf(getString(Res.string.zentra_backup_done), path),
                    title,
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null,
                    next,
                    next.first(),
                )
            if (choice != 1) return UpdateBatch.State.BACKED_UP
            busy.title = next.last()
            busy.isVisible = true
            val outcome =
                try {
                    WinGetUpgrade.review(plan, saved) { report ->
                        busy.isVisible = false
                        val info =
                            JTextArea(report.details, 18, 72).apply {
                                isEditable = false
                                caretPosition = 0
                            }
                        val question =
                            arrayOf(
                                "${report.id}  ${report.installed} → ${report.version}",
                                JScrollPane(info),
                                getString(Res.string.zentra_wg_approve),
                                getString(Res.string.zentra_pending_record),
                            )
                        val buttons = arrayOf(next.first(), getString(Res.string.zentra_wg_apply))
                        val answer =
                            JOptionPane.showOptionDialog(
                                this,
                                question,
                                next.last(),
                                JOptionPane.DEFAULT_OPTION,
                                JOptionPane.WARNING_MESSAGE,
                                null,
                                buttons,
                                buttons.first(),
                            )
                        busy.isVisible = answer == 1
                        answer == 1
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    WinGetInstall.Result.UNVERIFIED
                } finally {
                    busy.isVisible = false
                }
            JOptionPane.showMessageDialog(this, arrayOf(installMessage(outcome), path))
            return UpdateBatch.State.VERIFY
        }
        if (download) {
            busy.title = title
            val file =
                try {
                    ManagedDownload.download(plan, saved, GlobalContext.get().get<Downloader>(), { inspectSource(it) {} }) { percent ->
                        SwingUtilities.invokeLater {
                            meter.isIndeterminate = percent == null
                            meter.isStringPainted = percent != null
                            meter.value = percent ?: 0
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    busy.isVisible = false
                    val failure = arrayOf(getString(Res.string.zentra_fetch_failed), path)
                    JOptionPane.showMessageDialog(this, failure, title, JOptionPane.ERROR_MESSAGE)
                    return UpdateBatch.State.RETRY
                }
            downloaded = true
            busy.isVisible = false
            val location = JTextField(file.absolutePath, 52).apply { isEditable = false }
            val done = arrayOf(getString(Res.string.zentra_backup_done), path, getString(Res.string.zentra_fetch_done), location)
            val choices = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_install_review))
            val choice =
                JOptionPane.showOptionDialog(
                    this,
                    done,
                    title,
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null,
                    choices,
                    choices.first(),
                )
            if (choice == 1) {
                meter.isStringPainted = false
                meter.isIndeterminate = true
                return reviewManagedUpdate(plan, saved, file, row, busy)
            }
            return UpdateBatch.State.DOWNLOADED
        }
        busy.isVisible = false
        JOptionPane.showMessageDialog(this, arrayOf(getString(Res.string.zentra_backup_done), path), title, JOptionPane.INFORMATION_MESSAGE)
        return UpdateBatch.State.BACKED_UP
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        busy.isVisible = false
        val error = if (downloaded) Res.string.zentra_install_failed else Res.string.zentra_prepare_retry
        JOptionPane.showMessageDialog(this, getString(error), title, JOptionPane.ERROR_MESSAGE)
        return if (downloaded) UpdateBatch.State.VERIFY else UpdateBatch.State.RETRY
    } finally {
        busy.dispose()
    }
}

private suspend fun Window.reviewManagedUpdate(
    plan: UpdatePreparation,
    saved: File,
    file: File,
    row: WindowsUpdates.Result,
    busy: JDialog,
): UpdateBatch.State {
    val title = getString(Res.string.zentra_install_review)
    busy.title = title
    busy.isVisible = true
    var state = UpdateBatch.State.VERIFY
    var outcomeSeen: ManagedInstall.Outcome? = null
    var approved: BackupSigner.Report? = null
    val message =
        try {
            val installer = GlobalContext.get().get<Installer>() as DesktopInstaller
            val outcome =
                ManagedInstall.review(ManagedInstall.Request(plan, saved, file, installer) { inspectSource(it) {} }) { report ->
                    withContext(Dispatchers.Main) {
                        busy.isVisible = false
                        val lines =
                            releaseNotices(row.check.evidence) +
                                listOfNotNull(
                                    row.local?.label,
                                    row.source.key,
                                    plan.snapshot.version + " → " + row.check.version,
                                    report.subject,
                                    report.fingerprint,
                                    report.referenceProduct?.productCode,
                                    report.product?.productCode,
                                    file.absolutePath,
                                    row.check.asset?.digest,
                                    saved.absolutePath,
                                )
                        val details = JTextArea(lines.joinToString("\n"), 13, 70).apply { isEditable = false }
                        val options = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_install_launch))
                        val prompt =
                            arrayOf(
                                getString(Res.string.zentra_install_confirm),
                                JScrollPane(details),
                                getString(Res.string.zentra_result_scan),
                                getString(Res.string.zentra_pending_record),
                            )
                        val accepted =
                            JOptionPane.showOptionDialog(
                                this@reviewManagedUpdate,
                                prompt,
                                title,
                                JOptionPane.DEFAULT_OPTION,
                                JOptionPane.WARNING_MESSAGE,
                                null,
                                options,
                                options.first(),
                            ) == 1
                        if (accepted) {
                            approved = report
                            busy.title = getString(Res.string.zentra_result_waiting)
                        }
                        busy.isVisible = accepted
                        accepted
                    }
                }
            state = UpdateBatch.installation(outcome)
            outcomeSeen = outcome
            when (outcome) {
                ManagedInstall.Outcome.CANCELLED -> return state
                ManagedInstall.Outcome.SIGNATURE -> Res.string.zentra_install_signature
                ManagedInstall.Outcome.REFERENCE -> Res.string.zentra_install_reference
                ManagedInstall.Outcome.PRODUCT -> Res.string.zentra_install_product
                ManagedInstall.Outcome.PUBLISHER -> Res.string.zentra_install_publisher
                ManagedInstall.Outcome.CHANGED -> Res.string.zentra_install_failed
                ManagedInstall.Outcome.INSTALLED -> Res.string.zentra_result_installed
                ManagedInstall.Outcome.REBIND -> Res.string.zentra_result_rebind
                ManagedInstall.Outcome.UNVERIFIED -> Res.string.zentra_result_unverified
                ManagedInstall.Outcome.USER_EXIT -> Res.string.zentra_result_user_exit
                ManagedInstall.Outcome.RESTART_REQUIRED -> Res.string.zentra_result_restart_required
                ManagedInstall.Outcome.RESTART_STARTED -> Res.string.zentra_result_restart_started
                ManagedInstall.Outcome.BUSY -> Res.string.zentra_result_busy
                ManagedInstall.Outcome.FAILED -> Res.string.zentra_result_failed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Res.string.zentra_install_failed
        } finally {
            busy.isVisible = false
        }
    val path = JTextField(saved.absolutePath, 52).apply { isEditable = false }
    val content = arrayOf(getString(message), path)
    val recovery = message == Res.string.zentra_result_failed || message == Res.string.zentra_result_unverified
    if (recovery && plan.snapshot.files.any { it.isSettings }) {
        val options = arrayOf(getString(Res.string.win_cancel), getString(Res.string.zentra_recovery_recover))
        val choice =
            JOptionPane.showOptionDialog(
                this,
                content,
                title,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options.first(),
            )
        if (choice == 1) recoverUpdateSettings(saved, plan, busy)
    } else {
        JOptionPane.showMessageDialog(this, content, title, JOptionPane.PLAIN_MESSAGE)
    }
    if (outcomeSeen == ManagedInstall.Outcome.FAILED) {
        approved?.let { offerMsiRecovery(plan, saved, busy, row.local, it) }
    }
    return state
}

private suspend fun Window.offerMsiRecovery(
    plan: UpdatePreparation,
    saved: File,
    busy: JDialog,
    local: WindowsInventory?,
    approved: BackupSigner.Report,
) {
    val title = getString(Res.string.zentra_recover_title)
    try {
        busy.title = title
        busy.isVisible = true
        val report = UpdateBackup.verify(saved, plan.snapshot)
        busy.isVisible = false
        val ready = UpdateRecovery.availability(ManagedInstall.Outcome.FAILED, plan.snapshot, report.intact)
        if (ready != UpdateRecovery.Availability.READY || local == null || !UpdateRecovery.canRestore(plan.snapshot, local)) return
        val prompt =
            arrayOf(
                getString(Res.string.zentra_recover_offer),
                JTextField(local.label + " · " + plan.snapshot.version, 52).apply { isEditable = false },
                JTextField(saved.absolutePath, 52).apply { isEditable = false },
            )
        val answer =
            JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE)
        if (answer != JOptionPane.OK_OPTION) return
        busy.isVisible = true
        val result = UpdateRecovery.attempt(plan.snapshot, local, saved, approved)
        busy.isVisible = false
        val message =
            when (result) {
                UpdateRecovery.Result.CANCELLED -> Res.string.zentra_recover_cancelled
                UpdateRecovery.Result.BUSY -> Res.string.zentra_recover_busy
                UpdateRecovery.Result.RESTART_REQUIRED -> Res.string.zentra_recover_restart_required
                UpdateRecovery.Result.RESTART_STARTED -> Res.string.zentra_recover_restart_started
                UpdateRecovery.Result.LAUNCH_ERROR -> Res.string.zentra_recover_launch_error
                UpdateRecovery.Result.IDENTITY_MISMATCH -> Res.string.zentra_recover_identity
                UpdateRecovery.Result.RECOVERED -> Res.string.zentra_recover_done
                UpdateRecovery.Result.FAILED -> Res.string.zentra_recover_failed
                UpdateRecovery.Result.UNVERIFIED -> Res.string.zentra_recover_unverified
                UpdateRecovery.Result.UNAVAILABLE -> Res.string.zentra_recover_unavailable
            }
        JOptionPane.showMessageDialog(this, getString(message), title, JOptionPane.INFORMATION_MESSAGE)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        busy.isVisible = false
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_recover_unavailable), title, JOptionPane.ERROR_MESSAGE)
    }
}

private suspend fun Window.recoverUpdateSettings(
    saved: File,
    plan: UpdatePreparation,
    busy: JDialog,
) {
    val title = getString(Res.string.zentra_recovery_recover)
    try {
        busy.title = title
        busy.isVisible = true
        val entries = UpdateBackup.verify(saved, plan.snapshot).recoverable(plan.snapshot)
        busy.isVisible = false
        require(entries.isNotEmpty())
        val folder = chooseBackupFolder(getString(Res.string.zentra_backup_destination)) ?: return
        val preview = entries.joinToString("\n") { it.name + "   " + it.digest }
        val details = JTextArea(preview, 10, 64).apply { isEditable = false }
        val destination = JTextField(folder.absolutePath, 52).apply { isEditable = false }
        val prompt = arrayOf(getString(Res.string.zentra_recovery_notice), JScrollPane(details), destination)
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        busy.isVisible = true
        val copied = UpdateBackup.recoverSettings(saved, folder, plan.snapshot, entries)
        busy.isVisible = false
        val path = JTextField(copied.absolutePath, 52).apply { isEditable = false }
        JOptionPane.showMessageDialog(this, arrayOf(getString(Res.string.zentra_backup_done), path), title, JOptionPane.INFORMATION_MESSAGE)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        busy.isVisible = false
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_backup_failed), title, JOptionPane.ERROR_MESSAGE)
    }
}
