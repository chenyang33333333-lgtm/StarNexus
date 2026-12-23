package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class UpdatePreparation private constructor(
    internal val row: WindowsUpdates.Result,
    val destination: File,
    private val inputs: List<File>,
    val snapshot: UpdateBackup.Snapshot,
) {
    val paths get() = inputs.map { it.absolutePath }

    companion object {
        suspend fun preview(row: WindowsUpdates.Result, parent: File, selected: List<File>): UpdatePreparation {
            require(row.canSkip && (row.check.asset != null ||
                (row.source.provider == "winget" && row.check.state == SetupCheck.State.CATALOG)))
            val local = requireNotNull(row.local)
            val inputs = selected.map { it.absoluteFile }
            val snapshot = UpdateBackup.preview(row.source, local.version, inputs)
            return UpdatePreparation(row, parent.absoluteFile, inputs, snapshot)
        }
    }

    private suspend fun refresh(query: suspend (WindowsSource) -> SetupCheck): WindowsUpdates.Result {
        val bindings = WindowsInventory.bindings()
        val setup = SetupList.current()
        val latest = WindowsUpdates.checkWithCatalog(
            listOf(row.source), bindings, WindowsInventory.scan(), WinGetReview::review, setup, query,
        ).single()
        require(WindowsInventory.bindings() == bindings)
        require(SetupList.current().rowFor(row.source) == setup.rowFor(row.source))
        return latest
    }

    suspend fun save(query: suspend (WindowsSource) -> SetupCheck): File = withContext(Dispatchers.IO) {
        commit(refresh(query), WindowsUpdates.skipped())
    }

    internal suspend fun recheck(query: suspend (WindowsSource) -> SetupCheck) = withContext(Dispatchers.IO) {
        validate(refresh(query), WindowsUpdates.skipped())
    }

    internal suspend fun commit(latest: WindowsUpdates.Result, skipped: Map<String, String>): File {
        validate(latest, skipped)
        return UpdateBackup.createReviewed(destination, snapshot, inputs)
    }

    private fun validate(latest: WindowsUpdates.Result, skipped: Map<String, String>) {
        require(latest.canSkip && !latest.skipped(skipped))
        require(latest.source.identity == row.source.identity && latest.local == row.local)
        require(row.check.state == latest.check.state && row.check.version == latest.check.version)
        if (row.source.provider == "winget" && row.check.state == SetupCheck.State.CATALOG) return
        val before = requireNotNull(row.check.asset)
        val after = requireNotNull(latest.check.asset)
        require(row.check.releaseId == latest.check.releaseId)
        require(row.check.repositoryId == latest.check.repositoryId)
        require(row.check.evidence?.copy(pushed = null) == latest.check.evidence?.copy(pushed = null))
        require(before.id == after.id && before.name == after.name && before.size == after.size)
        require(before.downloadUrl == after.downloadUrl && before.digest == after.digest)
    }
}
