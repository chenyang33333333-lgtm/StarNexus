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
        private sealed interface Located {
            data class Blocked(
                val status: Status,
            ) : Located

            data class Found(
                val source: WindowsSource,
                val matches: Map<String, String>,
                val installed: WindowsInventory,
            ) : Located
        }

        fun evaluate(
            snapshot: UpdateBackup.Snapshot,
            report: UpdateBackup.Report,
            bindings: Map<String, String>,
            inventory: List<WindowsInventory>,
            arch: SystemArchitecture,
        ): BackupAssessment =
            when (val located = locate(snapshot, report, bindings, inventory)) {
                is Located.Blocked -> BackupAssessment(located.status)
                is Located.Found -> assess(located, snapshot, arch)
            }

        private fun locate(
            snapshot: UpdateBackup.Snapshot,
            report: UpdateBackup.Report,
            bindings: Map<String, String>,
            inventory: List<WindowsInventory>,
        ): Located {
            val source = WindowsSource.parse(snapshot.source)
            val matches = bindings.filterValues { it.equals(source?.key, true) }
            val id = matches.keys.singleOrNull()
            val installed = inventory.singleOrNull { it.id == id }
            return when {
                !report.intact -> Located.Blocked(Status.DAMAGED)
                source == null -> Located.Blocked(Status.UNBOUND)
                matches.isEmpty() -> Located.Blocked(Status.UNBOUND)
                id == null -> Located.Blocked(Status.AMBIGUOUS)
                installed == null -> Located.Blocked(Status.MISSING)
                else -> Located.Found(source, matches, installed)
            }
        }

        private fun assess(
            found: Located.Found,
            snapshot: UpdateBackup.Snapshot,
            arch: SystemArchitecture,
        ): BackupAssessment {
            val installed = found.installed
            val version =
                BoundVersion.compare(
                    "backup | " + found.source.key,
                    found.source,
                    found.matches,
                    mapOf(found.matches.keys.single() to installed),
                    snapshot.version,
                )
            val early =
                when (version) {
                    BoundVersion.CURRENT, BoundVersion.NEWER_LOCAL -> null
                    BoundVersion.UPDATE -> BackupAssessment(Status.BACKUP_NEWER, installed)
                    else -> BackupAssessment(Status.UNKNOWN, installed)
                }
            early?.let { return it }
            val versionStatus = if (version == BoundVersion.CURRENT) Status.SAME_VERSION else Status.OLDER_VERSION
            val packages =
                snapshot.files.filter {
                    it.name.endsWith(".msi", true) || it.name.endsWith(".exe", true)
                }
            val file = packages.singleOrNull()
            return when {
                packages.isEmpty() -> BackupAssessment(Status.NO_PACKAGE, installed)
                file == null -> BackupAssessment(Status.AMBIGUOUS, installed)
                arch == SystemArchitecture.UNKNOWN || file.bytes <= 0 || !AssetArchitectureMatcher.isCompatible(file.name, arch) ->
                    BackupAssessment(Status.INCOMPATIBLE, installed)
                else -> BackupAssessment(versionStatus, installed, file)
            }
        }
    }
}
