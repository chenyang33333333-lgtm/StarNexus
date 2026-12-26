package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.data.network.DesktopDigestVerifier
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

class PortableLibrary(
    private val file: Path = DesktopAppDataPaths.appDataDir().toPath().resolve("portable-v1.tsv"),
) {
    data class Entry(val program: Path, val data: Path, val digest: String) {
        init {
            require(program.toString().endsWith(".exe", true))
            require(digest.matches(Regex("sha256:[a-f0-9]{64}")))
            for (path in listOf(program, data)) {
                require(path.isAbsolute && path == path.normalize() && !path.toString().startsWith("\\\\"))
                require(path.toString().none { it.isISOControl() || it.category == CharCategory.FORMAT })
            }
        }

        override fun toString(): String = program.toString()
    }

    suspend fun preview(program: Path, data: Path): Entry {
        require(Files.isRegularFile(program, NOFOLLOW_LINKS) && Files.isDirectory(data, NOFOLLOW_LINKS))
        val real = program.toRealPath()
        return Entry(real, data.toRealPath(), requireNotNull(DesktopDigestVerifier().computeSha256(real.toString())))
    }

    suspend fun extracted(root: Path, archive: PortableZip.Preview, name: String, data: Path): Entry {
        require(name in archive.programs && Files.isDirectory(root, NOFOLLOW_LINKS))
        val base = root.toRealPath()
        val target = base.resolve(name)
        require(target.normalize() == target && target.startsWith(base) && target.toRealPath() == target)
        return preview(target, data).also { require(it.program == target) }
    }

    fun entries(): List<Entry> {
        if (Files.notExists(file, NOFOLLOW_LINKS)) return emptyList()
        require(Files.isRegularFile(file, NOFOLLOW_LINKS) && Files.size(file) <= MAX_SIZE)
        return Files.readAllLines(file).map { row ->
            val parts = row.split('\t')
            require(parts.size == LINE_PARTS)
            Entry(Path.of(parts[0]), Path.of(parts[1]), parts[2])
        }.also { rows -> require(rows.distinctBy { it.program }.size == rows.size) }
    }

    suspend fun register(entry: Entry) {
        require(preview(entry.program, entry.data) == entry)
        change { current ->
            require(current.none { it.program == entry.program })
            current + entry
        }
    }

    fun forget(entry: Entry) = change { current ->
        require(entry in current)
        current - entry
    }

    private fun change(transform: (List<Entry>) -> List<Entry>) = synchronized(lock) {
        val rows = transform(entries())
        val content = rows.joinToString("\n") { "${it.program}\t${it.data}\t${it.digest}" }
        require(content.toByteArray().size <= MAX_SIZE)
        val temp = Files.createTempFile(file.parent, "portable-", ".tmp")
        try {
            Files.writeString(temp, content)
            Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
        Unit
    }

    private companion object {
        val lock = Any()
        const val MAX_SIZE = 1024 * 1024
        const val LINE_PARTS = 3
    }
}
