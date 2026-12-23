package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object UpdateRecovery {
    enum class Availability { NOT_FAILED, NO_INSTALLER, BACKUP_DAMAGED, READY }

    enum class Result { RECOVERED, FAILED, UNVERIFIED, UNAVAILABLE }

    fun availability(
        outcome: ManagedInstall.Outcome,
        snapshot: UpdateBackup.Snapshot,
        intact: Boolean,
    ): Availability {
        if (outcome != ManagedInstall.Outcome.FAILED) return Availability.NOT_FAILED
        if (snapshot.files.none { it.name.endsWith(".msi", ignoreCase = true) }) return Availability.NO_INSTALLER
        if (!intact) return Availability.BACKUP_DAMAGED
        return Availability.READY
    }

    fun arguments(file: File): List<String> = listOf("msiexec.exe", "/i", file.absolutePath, "/qn", "/norestart")

    fun recovered(
        records: List<WindowsInventory>,
        local: WindowsInventory,
        version: String,
    ): Boolean = records.firstOrNull { it.id == local.id }?.version == version

    suspend fun attempt(
        snapshot: UpdateBackup.Snapshot,
        local: WindowsInventory,
        backup: File,
        launch: suspend (File) -> Int = { file -> ProcessBuilder(arguments(file)).start().waitFor() },
        inventory: () -> List<WindowsInventory> = { WindowsInventory.scan() },
    ): Result =
        withContext(Dispatchers.IO) {
            val entry =
                snapshot.files.singleOrNull { it.name.endsWith(".msi", ignoreCase = true) }
                    ?: return@withContext Result.UNAVAILABLE
            if (!UpdateBackup.verify(backup, snapshot).intact) return@withContext Result.UNAVAILABLE
            if (launch(File(backup, entry.name)) != 0) return@withContext Result.FAILED
            if (recovered(inventory(), local, snapshot.version)) Result.RECOVERED else Result.UNVERIFIED
        }
}
