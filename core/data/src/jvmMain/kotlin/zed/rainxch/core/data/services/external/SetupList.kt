package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.DesktopAppDataPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

class SetupList private constructor(val rows: List<String>) {
    val text: String get() = rows.joinToString("\n")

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

    fun save() = saveTo(localFile())

    internal fun saveTo(file: File) {
        if (file.exists()) replace(backup(file), read(file).encoded())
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
