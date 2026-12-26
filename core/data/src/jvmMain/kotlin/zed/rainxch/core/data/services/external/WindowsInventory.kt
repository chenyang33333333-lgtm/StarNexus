package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.data.services.windowsQuery
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

data class WindowsInventory(
    val id: String,
    val label: String,
    val version: String,
    val publisher: String,
    val msiCode: String? = null,
    val directory: String? = null,
) {
    class BindingConflict(
        val conflicts: Map<String, String>,
    ) : IllegalArgumentException()

    companion object {
        private val selection get() = File(DesktopAppDataPaths.appDataDir(), "windows-selection.txt")

        fun scan(): List<WindowsInventory> =
            parse(
                windowsQuery(
                    """
                    ${'$'}roots = 'HKCU:\Software','HKLM:\Software','HKLM:\Software\WOW6432Node','HKCU:\Software\WOW6432Node'
                    foreach (${'$'}root in ${'$'}roots) {
                        ${'$'}path = ${'$'}root + '\Microsoft\Windows\CurrentVersion\Uninstall'
                        if (!(Test-Path -LiteralPath ${'$'}path)) { continue }
                        Get-ChildItem -LiteralPath ${'$'}path | ForEach-Object {
                            ${'$'}a = Get-ItemProperty -LiteralPath ${'$'}_.PSPath
                            if (${'$'}a.DisplayName -and ${'$'}a.SystemComponent -ne 1 -and !${'$'}a.ParentKeyName) {
                                (@(${'$'}_.Name,${'$'}a.DisplayName,${'$'}a.DisplayVersion,${'$'}a.Publisher,${'$'}a.WindowsInstaller,${'$'}a.InstallLocation) | ForEach-Object {
                                    ([string]${'$'}_) -replace '[\r\n\t]', ' '
                                }) -join [char]9
                            }
                        }
                    }
                    """.trimIndent(),
                ),
            )

        internal fun parse(rows: List<String>): List<WindowsInventory> =
            rows
                .mapNotNull { row ->
                    val fields = row.split('\t')
                    if (fields.size !in 4..6 || fields[0].isBlank() || fields[1].isBlank()) return@mapNotNull null
                    val id = MessageDigest.getInstance("SHA-256").digest(fields[0].lowercase().toByteArray()).toHexString()
                    val code = if (fields.getOrNull(4) == "1") BackupProduct.guid(fields[0].substringAfterLast('\\')) else null
                    WindowsInventory(id, fields[1].trim(), fields[2].trim(), fields[3].trim(), code, InstallReview.directory(fields.getOrNull(5)))
                }.distinctBy { it.id }
                .sortedBy { it.label.lowercase() }

        fun selected(): Set<String> = bindings().keys

        fun bindings(): Map<String, String> = readBindings(selection)

        internal fun readBindings(target: File): Map<String, String> {
            if (!target.exists()) return emptyMap()
            val result = mutableMapOf<String, String>()
            for (line in target.readLines().filter { it.isNotBlank() }) {
                val id = line.substringBefore('\t')
                val source = line.substringAfter('\t', "")
                if (id.isBlank() || id in result || (source.isNotEmpty() && WindowsSource.parse(source) == null)) {
                    throw java.io.IOException("Invalid inventory")
                }
                result[id] = source
            }
            return result
        }

        internal fun backup(target: File): File = File(target.parentFile, target.name + ".bak")

        fun previousBindings(): Map<String, String>? = backup(selection).takeIf { it.isFile }?.let(::readBindings)

        fun saveBindings(
            visible: List<WindowsInventory>,
            checked: Map<String, String>,
            original: Map<String, String>,
        ) = saveReviewed(visible, checked, original, emptySet())

        @Synchronized
        fun bind(
            id: String,
            source: WindowsSource,
        ) = bindTo(selection, id, source)

        @Synchronized
        internal fun bindTo(
            target: File,
            id: String,
            source: WindowsSource,
        ) {
            val previous = readBindings(target)
            if (previous[id] == source.key) return
            val conflict =
                previous.entries.firstOrNull {
                    it.key != id && it.value.equals(source.key, ignoreCase = true)
                }
            if (conflict != null) throw BindingConflict(mapOf(conflict.key to conflict.value, id to source.key))
            val next = previous + (id to source.key)
            if (target.exists()) replace(backup(target), previous)
            replace(target, next)
        }

        fun saveReviewed(
            visible: List<WindowsInventory>,
            checked: Map<String, String>,
            original: Map<String, String>,
            clearMissing: Set<String>,
        ) = saveTo(selection, visible, checked.keys, checked, original, SetupList.current(), clearMissing)

        fun save(
            visible: List<WindowsInventory>,
            checked: Set<String>,
        ) {
            saveTo(selection, visible, checked, setup = SetupList.current())
        }

        @Synchronized
        internal fun saveTo(
            target: File,
            visible: List<WindowsInventory>,
            checked: Set<String>,
            sources: Map<String, String> = emptyMap(),
            original: Map<String, String>? = null,
            setup: SetupList? = null,
            clearMissing: Set<String> = emptySet(),
        ) {
            val ids = visible.map { it.id }.toSet()
            require(ids.containsAll(checked))
            val previous = readBindings(target)
            if (original != null && previous != original) throw java.io.IOException("Inventory changed")
            require(clearMissing.all { original != null && it !in ids && !previous[it].isNullOrBlank() })
            val retained = (previous - ids).mapValues { (id, value) -> if (id in clearMissing) "" else value }
            val next =
                retained +
                    checked.associateWith { id ->
                        val raw = sources[id] ?: previous[id].orEmpty()
                        if (raw.isBlank()) "" else WindowsSource.parse(raw)?.key ?: throw BindingConflict(mapOf(id to raw))
                    }
            val groups =
                next.entries.filter { it.value.isNotEmpty() }.groupBy {
                    setup?.identityOf(it.value) ?: it.value.lowercase()
                }
            groups.values.firstOrNull { it.size > 1 }?.let { group ->
                throw BindingConflict(group.associate { it.key to it.value })
            }
            if (next == previous) return
            if (target.exists()) replace(backup(target), previous)
            replace(target, next)
        }

        private fun replace(
            target: File,
            values: Map<String, String>,
        ) {
            val tmp = File.createTempFile("inventory", ".tmp", target.parentFile)
            try {
                tmp.writeText(
                    values.toSortedMap().entries.joinToString("\n") { (id, source) ->
                        if (source.isEmpty()) id else id + "\t" + source
                    },
                )
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                tmp.delete()
            }
        }
    }
}
