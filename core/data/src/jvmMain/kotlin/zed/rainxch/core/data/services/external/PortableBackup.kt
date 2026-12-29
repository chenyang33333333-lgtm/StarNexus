package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.network.DesktopDigestVerifier
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.util.UUID

object PortableBackup {
    private const val INDEX = "portable-data-v1.tsv"
    private const val LIMIT = 2L * 1024 * 1024 * 1024
    private const val MAX_DEPTH = 32
    private const val MAX_ENTRIES = 4096
    private const val MAX_NAME_LENGTH = 512
    private const val BUFFER_BYTES = 64 * 1024
    private val verifier = DesktopDigestVerifier()

    data class Plan(
        val entry: PortableLibrary.Entry,
        val backup: Path?,
        val files: List<UpdateBackup.Entry>,
    ) {
        internal fun manifest(): String = entry.digest + "\n" +
            files.joinToString("\n") { "${it.digest}\t${it.bytes}\t${it.name}" }
    }

    private suspend fun scan(root: Path): List<UpdateBackup.Entry> = withContext(Dispatchers.IO) {
        require(Files.isDirectory(root, NOFOLLOW_LINKS) && root.toRealPath() == root)
        val entries = mutableListOf<UpdateBackup.Entry>()
        var total = 0L
        Files.walk(root, MAX_DEPTH).use { paths ->
            for (path in paths.iterator()) {
                currentCoroutineContext().ensureActive()
                if (path == root) continue
                require(entries.size < MAX_ENTRIES && path.toRealPath() == path)
                UpdateBackup.checkName(path.fileName.toString())
                val name = root.relativize(path).toString()
                require(name.length <= MAX_NAME_LENGTH && root.relativize(path).nameCount < MAX_DEPTH)
                if (Files.isDirectory(path, NOFOLLOW_LINKS)) {
                    entries.add(UpdateBackup.Entry(name, 0, "dir"))
                } else {
                    require(Files.isRegularFile(path, NOFOLLOW_LINKS))
                    val size = Files.size(path)
                    require(size in 0..(LIMIT - total))
                    total += size
                    entries.add(UpdateBackup.Entry(name, size, requireNotNull(verifier.computeSha256(path.toString()))))
                }
            }
        }
        entries.sortedBy { it.name }
    }

    suspend fun preview(entry: PortableLibrary.Entry, backup: Path? = null): Plan = withContext(Dispatchers.IO) {
        val root = backup?.resolve("data") ?: entry.data
        val plan = Plan(entry, backup, scan(root))
        require(plan.files.isNotEmpty())
        if (backup != null) {
            val index = backup.resolve(INDEX)
            val expected = plan.manifest().toByteArray()
            require(Files.isRegularFile(index, NOFOLLOW_LINKS))
            Files.newInputStream(index, NOFOLLOW_LINKS).use {
                require(it.readNBytes(expected.size + 1).contentEquals(expected))
            }
        }
        plan
    }

    enum class Difference { SAME, CHANGED, BACKUP_ONLY, LOCAL_ONLY }

    suspend fun compare(plan: Plan): Map<String, Difference> {
        require(plan.backup != null)
        val local = scan(plan.entry.data).associateBy { it.name }.toMutableMap()
        return buildMap {
            for (item in plan.files) {
                val state = when (local.remove(item.name)) {
                    null -> Difference.BACKUP_ONLY
                    item -> Difference.SAME
                    else -> Difference.CHANGED
                }
                put(item.name, state)
            }
            local.keys.forEach { put(it, Difference.LOCAL_ONLY) }
        }
    }

    fun selected(plan: Plan, names: Set<String>?): List<UpdateBackup.Entry> {
        if (names == null) return plan.files
        require(plan.backup != null && names.isNotEmpty())
        val available = plan.files.associateBy { it.name }
        require(available.keys.containsAll(names))
        val included = names.toMutableSet()
        for (name in names) {
            var parent = Path.of(name).parent
            while (parent != null) {
                require(available[parent.toString()]?.digest == "dir")
                included.add(parent.toString())
                parent = parent.parent
            }
        }
        return plan.files.filter { it.name in included }
    }

    suspend fun copy(
        library: PortableLibrary,
        plan: Plan,
        parent: Path,
        names: Set<String>? = null,
    ): Path = withContext(Dispatchers.IO) {
        val entry = plan.entry
        require(entry in library.entries() && preview(entry, plan.backup) == plan)
        val approved = selected(plan, names)
        val root = plan.backup?.resolve("data") ?: entry.data
        val dest = parent.toRealPath()
        require(!dest.startsWith(entry.data) && !dest.startsWith(plan.backup ?: root))
        val prefix = if (plan.backup == null) "StarNexus-Backup-" else "StarNexus-Restore-"
        val stage = Files.createTempDirectory(dest, ".zentra-data-")
        try {
            val output = if (plan.backup == null) Files.createDirectory(stage.resolve("data")) else stage
            for (item in approved) {
                currentCoroutineContext().ensureActive()
                val source = root.resolve(item.name)
                val target = output.resolve(item.name)
                require(source.normalize() == source && source.startsWith(root) && source.toRealPath() == source)
                if (item.digest == "dir") {
                    Files.createDirectory(target)
                } else {
                    copyFile(source, target, item.bytes)
                }
            }
            require(scan(output) == approved && entry in library.entries())
            if (plan.backup == null) Files.writeString(stage.resolve(INDEX), plan.manifest(), CREATE_NEW)
            Files.move(stage, dest.resolve(prefix + UUID.randomUUID()))
        } finally {
            if (Files.exists(stage, NOFOLLOW_LINKS)) {
                Files.walk(stage).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists) }
            }
        }
    }

    private suspend fun copyFile(
        source: Path,
        target: Path,
        bytes: Long,
    ) {
        Files.newInputStream(source, NOFOLLOW_LINKS).use { input ->
            Files.newOutputStream(target, CREATE_NEW).use { stream ->
                val buffer = ByteArray(BUFFER_BYTES)
                var remaining = bytes
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    remaining -= count
                    require(remaining >= 0)
                    stream.write(buffer, 0, count)
                }
                require(remaining == 0L)
            }
        }
    }
}
