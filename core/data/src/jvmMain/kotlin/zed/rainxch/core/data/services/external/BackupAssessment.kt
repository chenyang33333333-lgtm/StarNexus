package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.model.system.SystemArchitecture
import zed.rainxch.core.domain.utils.AssetArchitectureMatcher

data class BackupAssessment(
    val status: Status,
    val installed: WindowsInventory? = null,
    val installer: UpdateBackup.Entry? = null,
) {
    enum class Status {
        DAMAGED,
        UNBOUND,
        MISSING,
        UNKNOWN,
        BACKUP_NEWER,
        NO_PACKAGE,
        AMBIGUOUS,
        INCOMPATIBLE,
        SAME_VERSION,
        OLDER_VERSION,
    }

    companion object {
        fun evaluate(
            snapshot: UpdateBackup.Snapshot,
            report: UpdateBackup.Report,
            bindings: Map<String, String>,
            inventory: List<WindowsInventory>,
            arch: SystemArchitecture,
        ): BackupAssessment {
            if (!report.intact) return BackupAssessment(Status.DAMAGED)
            val source = WindowsSource.parse(snapshot.source) ?: return BackupAssessment(Status.UNBOUND)
            val matches = bindings.filterValues { it.equals(source.key, true) }
            if (matches.isEmpty()) return BackupAssessment(Status.UNBOUND)
            val id = matches.keys.singleOrNull() ?: return BackupAssessment(Status.AMBIGUOUS)
            val installed = inventory.singleOrNull { it.id == id } ?: return BackupAssessment(Status.MISSING)
            val version = BoundVersion.compare(
                "backup | " + source.key, source, matches, mapOf(id to installed), snapshot.version,
            )
            val status = when (version) {
                BoundVersion.CURRENT -> Status.SAME_VERSION
                BoundVersion.NEWER_LOCAL -> Status.OLDER_VERSION
                BoundVersion.UPDATE -> return BackupAssessment(Status.BACKUP_NEWER, installed)
                else -> return BackupAssessment(Status.UNKNOWN, installed)
            }
            val packages = snapshot.files.filter {
                it.name.endsWith(".msi", true) || it.name.endsWith(".exe", true)
            }
            if (packages.isEmpty()) return BackupAssessment(Status.NO_PACKAGE, installed)
            val file = packages.singleOrNull() ?: return BackupAssessment(Status.AMBIGUOUS, installed)
            if (arch == SystemArchitecture.UNKNOWN || file.bytes <= 0 || !AssetArchitectureMatcher.isCompatible(file.name, arch)) {
                return BackupAssessment(Status.INCOMPATIBLE, installed)
            }
            return BackupAssessment(status, installed, file)
        }
    }
}
