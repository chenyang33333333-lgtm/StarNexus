package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.DesktopAppDataPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

class SetupList private constructor(val rows: List<String>) {
    private val linkedRows by lazy {
        buildMap {
            for (row in rows) {
                row.split(" | ").drop(1).forEach { put(it.lowercase(), row) }
            }
        }
    }

    internal fun rowFor(source: WindowsSource): String = linkedRows[source.identity] ?: "update | " + source.key

    internal fun identityOf(key: String): String {
        val identity = key.lowercase()
        return linkedRows[identity]?.split(" | ")?.get(1)?.lowercase() ?: identity
    }

    val text: String get() = rows.joinToString("\n")

    val categories: Map<String, Int> get() = rows.groupingBy { it.substringBefore(" | ") }.eachCount()

    fun sourceChoices(): List<Pair<String, WindowsSource>> = rows.flatMap { row ->
        row.split(" | ").drop(1).map { row to requireNotNull(WindowsSource.parse(it)) }
    }

    fun alternatives(source: WindowsSource): List<Pair<String, WindowsSource>> {
        val row = linkedRows[source.identity] ?: return emptyList()
        return SetupList(listOf(row)).sourceChoices().filterNot { it.second.identity == source.identity }
    }

    fun selectCategories(selected: Set<String>): SetupList {
        require(selected.isNotEmpty() && categories.keys.containsAll(selected))
        return SetupList(rows.filter { it.substringBefore(" | ") in selected })
    }

    fun renameCategory(from: String, to: String): SetupList {
        val name = to.trim()
        require(from in categories && name.length in 1..48 && '|' !in to)
        require(to.none { it.isISOControl() || it.category == CharCategory.FORMAT })
        return parse(rows.joinToString("\n") {
            if (it.substringBefore(" | ") == from) name + " | " + it.substringAfter(" | ") else it
        })
    }

    data class ImportPreview(val additions: SetupList, val known: List<String>, val conflicts: List<String>)

    fun previewImport(incoming: SetupList): ImportPreview {
        val additions = mutableListOf<String>()
        val known = mutableListOf<String>()
        val conflicts = mutableListOf<String>()
        for (row in incoming.rows) {
            val keys = row.split(" | ").drop(1).map { it.lowercase() }
            val matches = keys.mapNotNull { linkedRows[it] }.distinct()
            when {
                matches.isEmpty() -> additions.add(row)
                keys.size == 1 || (matches.size == 1 && matches.single().split(" | ").drop(1).map { it.lowercase() } == keys) ->
                    known.add(row)
                else -> conflicts.add(row + "\n    ↔ " + matches.joinToString("\n    ↔ "))
            }
        }
        return ImportPreview(SetupList(additions), known, conflicts)
    }

    fun merge(incoming: SetupList): SetupList {
        val known = rows.flatMap { it.split(" | ").drop(1) }.map { it.lowercase() }.toSet()
        val additions = incoming.rows.filterNot { row ->
            val fields = row.split(" | ")
            fields.size == 2 && fields.last().lowercase() in known
        }
        return parse(text + "\n" + additions.joinToString("\n"))
    }

    fun export(file: File) {
        Files.writeString(file.toPath(), encoded(), StandardOpenOption.CREATE_NEW)
    }

    private fun encoded(): String = HEADER + "\n" + text + "\n"

    fun addProjects(category: String, projects: List<FederatedSearch.Project>): SetupList {
        val group = category.trim()
        require(group.length in 1..48 && '|' !in group && category.none { it.isISOControl() || it.category == CharCategory.FORMAT })
        require(projects.isNotEmpty())
        val additions = projects.map { project ->
            val raw = project.source.name + ":" + project.path
            val source = requireNotNull(WindowsSource.parse(raw))
            require(source.key == raw)
            group + " | " + source.key
        }
        return merge(parse(additions.joinToString("\n")))
    }

    fun save(original: String? = null) = saveTo(localFile(), original)

    internal fun saveTo(file: File, original: String? = null) = synchronized(writeLock) {
        val previous = if (file.exists()) read(file) else null
        if (original != null && previous?.text.orEmpty() != original) throw java.util.ConcurrentModificationException()
        if (previous?.text == text) return@synchronized
        if (previous != null) replace(backup(file), previous.encoded())
        replace(file, encoded())
    }

    private fun replace(file: File, content: String) {
        val tmp = File.createTempFile("zentra-list", ".tmp", file.parentFile)
        try {
            tmp.writeText(content)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }

    companion object {
        private val writeLock = Any()
        private const val HEADER = "Zentra-Setup-List/1"
        private const val MAX_BYTES = 1048576

        private fun localFile() = File(DesktopAppDataPaths.appDataDir(), "setup-list.zentra")

        private fun backup(file: File) = File(file.parentFile, file.name + ".bak")

        fun previous(): SetupList = read(backup(localFile()))

        fun current(): SetupList = localFile().let { if (it.exists()) read(it) else SetupList(emptyList()) }

        fun fromBindings(): SetupList =
            parse(WindowsInventory.bindings().values.filter { it.isNotBlank() }.joinToString("\n") { "Windows | " + it })

        fun read(file: File): SetupList {
            require(file.isFile && file.length() <= MAX_BYTES)
            val lines = Files.readString(file.toPath()).removePrefix("\uFEFF").lines()
            require(lines.first() == HEADER)
            return parse(lines.drop(1).joinToString("\n"))
        }

        fun parse(input: String): SetupList {
            require(input.length <= MAX_BYTES)
            val owners = mutableMapOf<String, String>()
            val rows = linkedMapOf<String, String>()
            input.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val fields = line.split('|', limit = 7).map { it.trim() }
                require(fields.size in 2..5)
                val group = fields.first()
                require(group.length in 1..48 && group.none { it.isISOControl() || it.category == CharCategory.FORMAT })
                val sources = fields.drop(1).map { requireNotNull(WindowsSource.parse(it)) }
                val primary = sources.first().identity
                require(sources.distinctBy { it.identity }.size == sources.size)
                val signature = sources.joinToString("|") { it.identity }
                sources.forEach { source ->
                    require(owners.getOrPut(source.identity) { signature } == signature)
                }
                rows.getOrPut(primary) { group + " | " + sources.joinToString(" | ") { it.key } }
                require(rows.size <= 1000)
            }
            val list = SetupList(rows.values.toList())
            require(list.encoded().toByteArray().size <= MAX_BYTES)
            return list
        }
    }
}
