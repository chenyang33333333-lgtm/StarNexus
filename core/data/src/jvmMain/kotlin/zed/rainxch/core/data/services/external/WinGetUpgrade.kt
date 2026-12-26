package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import zed.rainxch.core.data.services.external.WinGetInstall.Hooks

object WinGetUpgrade {
    suspend fun review(
        plan: UpdatePreparation,
        folder: File,
        confirm: suspend (WinGetReview.Report) -> Boolean,
    ): WinGetInstall.Result {
        val row = plan.row
        val local = requireNotNull(row.local)
        require(row.source.provider == "winget" && row.check.state == SetupCheck.State.CATALOG && row.canSkip)
        val report = WinGetReview.review(row.source)
        require(report.version == row.check.version && report.installed == local.version)
        val ui = kotlinx.coroutines.currentCoroutineContext()
        return withContext(Dispatchers.IO) {
            tracked(plan, folder, report, PendingUpdates()) { withContext(ui.minusKey(kotlinx.coroutines.Job)) { confirm(report) } }
        }
    }

    private suspend fun tracked(
        plan: UpdatePreparation,
        folder: File,
        report: WinGetReview.Report,
        pending: PendingUpdates,
        confirm: suspend () -> Boolean,
    ): WinGetInstall.Result {
        val row = plan.row
        val local = requireNotNull(row.local)
        var task: PendingUpdates.Task? = null
        var verified = false
        try {
            val result =
                WinGetInstall.performPinned(
                    row.source,
                    report,
                    local.version,
                    Hooks(
                        confirm,
                        { source ->
                            require(UpdateBackup.verify(folder, plan.snapshot).intact)
                            plan.recheck { error("WinGet") }
                            WinGetReview.review(source)
                        },
                        { args ->
                            task = pending.start(row, "", SetupList.current())
                            WinGetInstall.execute(args)
                        },
                    ) {
                        val source = row.source
                        val lines = source.readWinGet(listOf("list") + source.arguments().drop(1))
                        val version = WinGetReview.installedVersion(source.identifier, lines)
                        verifiedVersion(row, WindowsInventory.bindings(), WindowsInventory.scan(), version)
                    },
                )
            verified = result == WinGetInstall.Result.VERIFIED
            return result
        } finally {
            task?.let { pending.finishUpgrade(it, verified) }
        }
    }

    internal fun verifiedVersion(
        row: WindowsUpdates.Result,
        bindings: Map<String, String>,
        apps: List<WindowsInventory>,
        version: String?,
    ): String? {
        val before = row.local ?: return null
        val current = apps.singleOrNull { it.id == before.id } ?: return null
        val bound = bindings.filterValues { it.equals(row.source.key, true) }.keys.singleOrNull() == before.id
        val matched = version != null && unchanged(current, before, version) && version == row.check.version
        return if (bound && matched) version else null
    }

    private fun unchanged(
        current: WindowsInventory,
        before: WindowsInventory,
        version: String,
    ): Boolean = current.label == before.label && current.publisher == before.publisher && current.version == version
}
