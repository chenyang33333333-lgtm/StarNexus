package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.BackupProduct
import zed.rainxch.githubstore.core.presentation.res.zentra_product_consistent
import zed.rainxch.githubstore.core.presentation.res.zentra_product_other_product
import zed.rainxch.githubstore.core.presentation.res.zentra_product_other_version
import zed.rainxch.githubstore.core.presentation.res.zentra_msi_exact
import zed.rainxch.githubstore.core.presentation.res.zentra_msi_family
import zed.rainxch.githubstore.core.presentation.res.zentra_msi_conflict
import zed.rainxch.githubstore.core.presentation.res.zentra_msi_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_product_unknown
import zed.rainxch.core.data.services.external.RollbackBlock
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_version
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_signature
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_product
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_reference
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_identity
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_support
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_recover
import zed.rainxch.githubstore.core.presentation.res.zentra_recovery_notice
import zed.rainxch.core.data.services.external.BackupSigner
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_changed
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_unsigned
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_invalid
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_unavailable
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_valid_only
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_match
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_different
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_reference_invalid
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_pick
import zed.rainxch.githubstore.core.presentation.res.zentra_signer_cert
import zed.rainxch.core.data.services.external.UpdateBackup
import zed.rainxch.core.data.services.external.BackupAssessment
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.domain.model.system.SystemArchitecture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_check
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_notice
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_damaged
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_unbound
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_backup_newer
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_no_package
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_ambiguous
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_incompatible
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_same_version
import zed.rainxch.githubstore.core.presentation.res.zentra_rollback_older_version
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_title
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_verify
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_intact
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_changed
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_extra
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_create
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_restore
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_help
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_source
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_version
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_select
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_destination
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_open
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_done
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_busy
import java.awt.Window
import java.io.File
import javax.swing.JDialog
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JProgressBar
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField

internal suspend fun Window.manageBackups() {
    val title = getString(Res.string.zentra_backup_title)
    val help = getString(Res.string.zentra_backup_help)
    val options = arrayOf(
        getString(Res.string.win_cancel),
        getString(Res.string.zentra_backup_create),
        getString(Res.string.zentra_backup_restore),
        getString(Res.string.zentra_backup_verify),
        getString(Res.string.zentra_rollback_check),
    )
    val action = JOptionPane.showOptionDialog(
        this, help, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options.first(),
    )
    if (action <= 0) return
    val busy = JDialog(this, getString(Res.string.zentra_backup_busy))
    busy.defaultCloseOperation = JDialog.DO_NOTHING_ON_CLOSE
    busy.add(JProgressBar().apply { isIndeterminate = true })
    busy.setSize(380, 90)
    busy.setLocationRelativeTo(this)
    try {
        val destination = getString(Res.string.zentra_backup_destination)
        val operation: suspend () -> File
        val preview: String
        if (action == 1) {
            val source = JTextField(36)
            val version = JTextField(36)
            val form = arrayOf(getString(Res.string.zentra_backup_source), source, getString(Res.string.zentra_backup_version), version)
            if (JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
            val origin = requireNotNull(WindowsSource.parse(source.text))
            val tag = version.text.trim()
            require(tag.isNotBlank())
            val picker = JFileChooser()
            picker.dialogTitle = getString(Res.string.zentra_backup_select)
            picker.isMultiSelectionEnabled = true
            if (picker.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
            val files = picker.selectedFiles.toList()
            val folder = chooseBackupFolder(destination) ?: return
            preview = listOf(origin.key, tag, folder.absolutePath, files.joinToString("\n") { it.absolutePath }).joinToString("\n")
            operation = { UpdateBackup.create(folder, origin, tag, files) }
        } else {
            val input = chooseBackupFolder(getString(Res.string.zentra_backup_open)) ?: return
            val snapshot = UpdateBackup.inspect(input)
            if (action == 4) {
                val notice = getString(Res.string.zentra_rollback_notice)
                if (JOptionPane.showConfirmDialog(this, notice, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
                busy.isVisible = true
                val result = withContext(Dispatchers.IO) {
                    val report = UpdateBackup.verify(input, snapshot)
                    val bindings = WindowsInventory.bindings()
                    val scan = report.intact && bindings.values.count { it.equals(snapshot.source, true) } == 1
                    BackupAssessment.evaluate(
                        snapshot, report, bindings, if (scan) WindowsInventory.scan() else emptyList(),
                        SystemArchitecture.fromString(System.getProperty("os.arch").orEmpty()),
                    )
                }
                busy.dispose()
                val state = when (result.status) {
                    BackupAssessment.Status.DAMAGED -> Res.string.zentra_rollback_damaged
                    BackupAssessment.Status.UNBOUND -> Res.string.zentra_rollback_unbound
                    BackupAssessment.Status.MISSING -> Res.string.zentra_rollback_missing
                    BackupAssessment.Status.UNKNOWN -> Res.string.zentra_rollback_unknown
                    BackupAssessment.Status.BACKUP_NEWER -> Res.string.zentra_rollback_backup_newer
                    BackupAssessment.Status.NO_PACKAGE -> Res.string.zentra_rollback_no_package
                    BackupAssessment.Status.AMBIGUOUS -> Res.string.zentra_rollback_ambiguous
                    BackupAssessment.Status.INCOMPATIBLE -> Res.string.zentra_rollback_incompatible
                    BackupAssessment.Status.SAME_VERSION -> Res.string.zentra_rollback_same_version
                    BackupAssessment.Status.OLDER_VERSION -> Res.string.zentra_rollback_older_version
                }
                val signing = result.installer?.let { entry ->
                    val picker = JFileChooser()
                    picker.dialogTitle = getString(Res.string.zentra_signer_pick)
                    picker.isAcceptAllFileFilterUsed = false
                    picker.fileFilter = javax.swing.filechooser.FileNameExtensionFilter("EXE / MSI", "exe", "msi")
                    val reference = if (picker.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) picker.selectedFile else null
                    busy.isVisible = true
                    val report = BackupSigner.inspect(input, entry, reference, result.installed, snapshot.version)
                    busy.dispose()
                    val message = when (report.status) {
                        BackupSigner.Status.CHANGED -> Res.string.zentra_signer_changed
                        BackupSigner.Status.UNSIGNED -> Res.string.zentra_signer_unsigned
                        BackupSigner.Status.INVALID -> Res.string.zentra_signer_invalid
                        BackupSigner.Status.UNAVAILABLE -> Res.string.zentra_signer_unavailable
                        BackupSigner.Status.VALID_ONLY -> Res.string.zentra_signer_valid_only
                        BackupSigner.Status.MATCH -> Res.string.zentra_signer_match
                        BackupSigner.Status.DIFFERENT -> Res.string.zentra_signer_different
                        BackupSigner.Status.REFERENCE_INVALID -> Res.string.zentra_signer_reference_invalid
                    }
                    val product = report.product
                    val comparison = when (product?.status) {
                        BackupProduct.Status.CONSISTENT -> Res.string.zentra_product_consistent
                        BackupProduct.Status.OTHER_PRODUCT -> Res.string.zentra_product_other_product
                        BackupProduct.Status.OTHER_VERSION -> Res.string.zentra_product_other_version
                        BackupProduct.Status.UNKNOWN -> Res.string.zentra_product_unknown
                        null -> Res.string.zentra_product_unknown
                    }
                    val identity = if (entry.name.endsWith(".msi", true)) {
                        val code = when (product?.identity(result.installed, report.referenceProduct)) {
                            BackupProduct.Identity.EXACT -> Res.string.zentra_msi_exact
                            BackupProduct.Identity.FAMILY -> Res.string.zentra_msi_family
                            BackupProduct.Identity.CONFLICT -> Res.string.zentra_msi_conflict
                            BackupProduct.Identity.UNKNOWN, null -> Res.string.zentra_msi_unknown
                        }
                        getString(code)
                    } else {
                        null
                    }
                    val reason = when (RollbackBlock.evaluate(result, report)) {
                        RollbackBlock.VERSION -> Res.string.zentra_recovery_version
                        RollbackBlock.SIGNATURE -> Res.string.zentra_recovery_signature
                        RollbackBlock.PRODUCT -> Res.string.zentra_recovery_product
                        RollbackBlock.REFERENCE -> Res.string.zentra_recovery_reference
                        RollbackBlock.IDENTITY -> Res.string.zentra_recovery_identity
                        RollbackBlock.SUPPORT -> Res.string.zentra_recovery_support
                    }
                    listOfNotNull(
                        getString(reason),
                        identity,
                        getString(comparison), product?.name, product?.version,
                        getString(message), report.subject,
                        report.fingerprint?.let { getString(Res.string.zentra_signer_cert) + "\n" + it },
                    ).joinToString("\n")
                }
                val lines = listOfNotNull(
                    getString(state), snapshot.source, snapshot.version, result.installed?.label,
                    result.installed?.version, result.installed?.publisher, result.installer?.name, result.installer?.digest,
                    signing,
                )
                val details = JTextArea(lines.joinToString("\n"), 12, 65).apply { isEditable = false }
                JOptionPane.showMessageDialog(this, JScrollPane(details), title, JOptionPane.PLAIN_MESSAGE)
                return
            }
            if (action == 3) {
                busy.isVisible = true
                val report = UpdateBackup.verify(input, snapshot)
                busy.dispose()
                val lines = mutableListOf(snapshot.source, snapshot.version)
                if (report.intact) lines.add(getString(Res.string.zentra_backup_intact))
                for ((label, names) in listOf(
                    Res.string.zentra_backup_missing to report.missing,
                    Res.string.zentra_backup_changed to report.changed,
                    Res.string.zentra_backup_extra to report.extra,
                )) {
                    if (names.isNotEmpty()) {
                        lines.add(getString(label))
                        lines.addAll(names)
                    }
                }
                val summary = JTextArea(lines.joinToString("\n"), 14, 64).apply { isEditable = false }
                val settings = report.recoverable(snapshot)
                if (settings.isEmpty()) {
                    JOptionPane.showMessageDialog(this, JScrollPane(summary), title, JOptionPane.PLAIN_MESSAGE)
                    return
                }
                val choices = arrayOf(options.first(), getString(Res.string.zentra_recovery_recover))
                val choice = JOptionPane.showOptionDialog(
                    this, JScrollPane(summary), title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                    null, choices, choices.first(),
                )
                if (choice != 1) return
                val folder = chooseBackupFolder(destination) ?: return
                preview = listOf(
                    getString(Res.string.zentra_recovery_notice), snapshot.source, snapshot.version,
                    input.absolutePath, folder.absolutePath, settings.joinToString("\n") { it.name + "   " + it.digest },
                ).joinToString("\n")
                operation = { UpdateBackup.recoverSettings(input, folder, snapshot, settings) }
            } else {
                val folder = chooseBackupFolder(destination) ?: return
                preview = listOf(
                    snapshot.source, snapshot.version, input.absolutePath, folder.absolutePath,
                    snapshot.files.joinToString("\n") { it.name + "   " + it.digest },
                ).joinToString("\n")
                operation = { UpdateBackup.restore(input, folder, snapshot) }
            }
        }
        val details = JTextArea(preview, 13, 65).apply { isEditable = false }
        val content = arrayOf(help, JScrollPane(details))
        if (JOptionPane.showConfirmDialog(this, content, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        busy.isVisible = true
        val result = operation()
        busy.dispose()
        val path = JTextField(result.absolutePath, 52).apply { isEditable = false }
        JOptionPane.showMessageDialog(this, arrayOf(getString(Res.string.zentra_backup_done), path), title, JOptionPane.INFORMATION_MESSAGE)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        busy.dispose()
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_backup_failed), title, JOptionPane.ERROR_MESSAGE)
    } finally {
        busy.dispose()
    }
}

internal fun Window.chooseBackupFolder(title: String): File? {
    val picker = JFileChooser()
    picker.dialogTitle = title
    picker.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    return if (picker.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) picker.selectedFile else null
}
