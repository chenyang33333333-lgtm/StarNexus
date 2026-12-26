package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import zed.rainxch.core.data.local.DesktopAppDataPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object WindowsUpdates {
    private val target get() = File(DesktopAppDataPaths.appDataDir(), "windows-skipped.tsv")

    data class Result(
        val source: WindowsSource,
        val local: WindowsInventory?,
        val check: SetupCheck,
        val comparison: BoundVersion,
    ) {
        val canSkip: Boolean
            get() = comparison == BoundVersion.UPDATE &&
                (check.state in setOf(SetupCheck.State.INSTALLER, SetupCheck.State.PORTABLE) ||
                    (source.provider in setOf("winget", "scoop") && check.state == SetupCheck.State.CATALOG) ||
                    (source.provider == "gitlab" && check.state == SetupCheck.State.RELEASE_LINKS))
        internal val key get() = requireNotNull(local).id + "\t" + source.identity
        fun locked(records: Map<String, String>) = local != null && records[key] == "LOCK"
        fun skipped(records: Map<String, String>) = locked(records) || (canSkip && records[key] == check.version)
    }

    suspend fun check(
        selected: List<WindowsSource>,
        bindings: Map<String, String>,
        inventory: List<WindowsInventory>,
        query: suspend (WindowsSource) -> SetupCheck,
    ): List<Result> = checkWithCatalog(selected, bindings, inventory, null, query = query)

    suspend fun checkWithCatalog(
        selected: List<WindowsSource>,
        bindings: Map<String, String>,
        inventory: List<WindowsInventory>,
        catalog: (suspend (WindowsSource) -> WinGetReview.Report)?,
        setup: SetupList? = null,
        query: suspend (WindowsSource) -> SetupCheck,
    ): List<Result> {
        require(selected.size in 1..20 && selected.distinctBy { it.identity }.size == selected.size)
        val byId = inventory.groupBy { it.id }.mapNotNull { (id, apps) -> apps.singleOrNull()?.let { id to it } }.toMap()
        return selected.map { source ->
            val row = setup?.rowFor(source) ?: "update | " + source.key
            val matches = bindings.filterValues { it.equals(source.key, true) }
            val local = matches.keys.singleOrNull()?.let { byId[it] }
            val check = when {
                matches.size != 1 || SetupCheck.conflicts(row, bindings) -> SetupCheck(SetupCheck.State.CONFLICT)
                local == null -> SetupCheck(SetupCheck.State.UNKNOWN)
                source.provider == "winget" && catalog != null -> try {
                    val report = catalog(source)
                    when {
                        report.id != source.identifier -> SetupCheck(SetupCheck.State.FAILED)
                        report.installed == null || report.installed != local.version -> SetupCheck(SetupCheck.State.UNKNOWN)
                        else -> SetupCheck(SetupCheck.State.CATALOG, report.version)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    SetupCheck(SetupCheck.State.FAILED)
                }
                source.provider == "scoop" && source.identifier.startsWith("main/") -> query(source)
                source.provider !in setOf("github", "codeberg", "gitlab") -> SetupCheck(SetupCheck.State.UNSUPPORTED)
                else -> query(source)
            }
            val comparison = BoundVersion.compare(row, source, bindings, byId, check.version)
            Result(source, local, check, comparison)
        }
    }

    fun skipped(): Map<String, String> = read(target)

    internal fun read(file: File): Map<String, String> {
        if (!file.exists()) return emptyMap()
        val records = mutableMapOf<String, String>()
        for (line in file.readLines()) {
            val parts = line.split('\t')
            require(parts.size == 3 && Regex("[a-f0-9]{64}").matches(parts[0]))
            require(WindowsSource.parse(parts[1])?.identity == parts[1])
            require(parts[2] == "LOCK" || Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}").matches(parts[2]))
            require(records.put(line.substringBeforeLast('\t'), parts[2]) == null)
        }
        return records
    }

    fun change(rows: List<Result>, skip: Boolean, previous: Map<String, String>, lock: Boolean = false): Map<String, String> =
        save(target, rows, skip, previous, WindowsInventory.bindings(), SetupList.current(), lock)

    @Synchronized
    internal fun save(
        file: File,
        rows: List<Result>,
        skip: Boolean,
        previous: Map<String, String>,
        bindings: Map<String, String>,
        setup: SetupList? = null,
        lock: Boolean = false,
    ): Map<String, String> {
        require(rows.isNotEmpty() && read(file) == previous)
        val next = previous.toMutableMap()
        for (row in rows) {
            require(if (lock) row.local != null && row.locked(previous) != skip else row.canSkip && !row.locked(previous) && row.skipped(previous) != skip)
            require(setup == null || !SetupCheck.conflicts(setup.rowFor(row.source), bindings))
            val linked = bindings.filterValues { it.equals(row.source.key, true) }
            require(linked.keys.singleOrNull() == requireNotNull(row.local).id)
            if (skip) next[row.key] = (if (lock) "LOCK" else row.check.version) else next.remove(row.key)
        }
        val tmp = File.createTempFile("skipped-", ".tmp", file.parentFile)
        try {
            tmp.writeText(next.toSortedMap().entries.joinToString("\n") { it.key + "\t" + it.value })
            require(read(tmp) == next)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
        return next
    }
}
