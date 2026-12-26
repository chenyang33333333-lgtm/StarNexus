package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

object UpdateRecovery {
    enum class Availability { NOT_FAILED, NO_INSTALLER, BACKUP_DAMAGED, READY }

    enum class Result { RECOVERED, FAILED, UNVERIFIED, UNAVAILABLE, CANCELLED, BUSY, RESTART_REQUIRED, RESTART_STARTED, LAUNCH_ERROR, IDENTITY_MISMATCH }

    fun availability(
        outcome: ManagedInstall.Outcome,
        snapshot: UpdateBackup.Snapshot,
        intact: Boolean,
    ): Availability {
        return when {
            outcome != ManagedInstall.Outcome.FAILED -> Availability.NOT_FAILED
            installer(snapshot) == null -> Availability.NO_INSTALLER
            !intact -> Availability.BACKUP_DAMAGED
            else -> Availability.READY
        }
    }

    private fun installer(snapshot: UpdateBackup.Snapshot) =
        snapshot.files.singleOrNull { it.name.endsWith(".msi", ignoreCase = true) }

    fun arguments(file: File): List<String> = listOf("msiexec.exe", "/i", file.absolutePath, "/qn", "/norestart")

    fun recovered(
        records: List<WindowsInventory>,
        local: WindowsInventory,
        version: String,
    ): Boolean {
        if (version.isBlank() || local.version != version || local.msiCode.isNullOrBlank()) return false
        val found = records.singleOrNull { it.id == local.id || it.msiCode.equals(local.msiCode, true) } ?: return false
        return found.id == local.id && found.msiCode.equals(local.msiCode, true) && found.version == version
    }

    fun canRestore(snapshot: UpdateBackup.Snapshot, local: WindowsInventory): Boolean =
        snapshot.version.isNotBlank() && snapshot.version == local.version && !local.msiCode.isNullOrBlank()

    suspend fun attempt(
        snapshot: UpdateBackup.Snapshot,
        local: WindowsInventory,
        backup: File,
        approved: BackupSigner.Report,
    ): Result =
        execute(
            snapshot, local, backup, approved,
            inspect = { BackupSigner.inspect(backup, it, null, local, snapshot.version) },
            launch = { ProcessBuilder(arguments(it)).start().waitFor() },
            inventory = WindowsInventory.Companion::scan,
        )

    private fun matchesApproval(
        report: BackupSigner.Report,
        approved: BackupSigner.Report,
        local: WindowsInventory,
    ): Boolean =
        approved.status == BackupSigner.Status.MATCH &&
            report.status == BackupSigner.Status.VALID_ONLY &&
            !approved.fingerprint.isNullOrBlank() && approved.fingerprint == report.fingerprint &&
            report.product != null && report.product == approved.referenceProduct &&
            report.product.identity(local, null) == BackupProduct.Identity.EXACT

    internal suspend fun execute(
        snapshot: UpdateBackup.Snapshot,
        local: WindowsInventory,
        backup: File,
        approved: BackupSigner.Report,
        inspect: suspend (UpdateBackup.Entry) -> BackupSigner.Report,
        launch: suspend (File) -> Int,
        inventory: () -> List<WindowsInventory>,
    ): Result =
        withContext(Dispatchers.IO) {
            if (!canRestore(snapshot, local)) return@withContext Result.UNAVAILABLE
            val entry = installer(snapshot) ?: return@withContext Result.UNAVAILABLE
            val intact =
                try {
                    UpdateBackup.verify(backup, snapshot).intact
                } catch (_: IllegalArgumentException) {
                    false
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            if (!intact) return@withContext Result.UNAVAILABLE
            val report =
                try {
                    inspect(entry)
                } catch (_: IOException) {
                    return@withContext Result.IDENTITY_MISMATCH
                } catch (_: SecurityException) {
                    return@withContext Result.IDENTITY_MISMATCH
                }
            if (report.status == BackupSigner.Status.CHANGED) return@withContext Result.UNAVAILABLE
            if (!matchesApproval(report, approved, local)) return@withContext Result.IDENTITY_MISMATCH
            val exit =
                try {
                    launch(File(backup, entry.name))
                } catch (_: IOException) {
                    return@withContext Result.LAUNCH_ERROR
                } catch (_: SecurityException) {
                    return@withContext Result.LAUNCH_ERROR
                }
            when (ManagedInstall.exitOutcome(exit)) {
                null -> verifyInstalled(inventory, local, snapshot.version)
                ManagedInstall.Outcome.USER_EXIT -> Result.CANCELLED
                ManagedInstall.Outcome.BUSY -> Result.BUSY
                ManagedInstall.Outcome.RESTART_REQUIRED -> Result.RESTART_REQUIRED
                ManagedInstall.Outcome.RESTART_STARTED -> Result.RESTART_STARTED
                else -> Result.FAILED
            }
        }

    private fun verifyInstalled(
        inventory: () -> List<WindowsInventory>,
        local: WindowsInventory,
        version: String,
    ): Result =
        try {
            if (recovered(inventory(), local, version)) Result.RECOVERED else Result.UNVERIFIED
        } catch (_: IOException) {
            Result.UNVERIFIED
        } catch (_: SecurityException) {
            Result.UNVERIFIED
        }
}
