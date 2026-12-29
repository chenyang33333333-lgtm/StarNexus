package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import zed.rainxch.core.data.network.DesktopDigestVerifier
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.UUID

object UpdateBackup {
    private const val INDEX = "zentra-backup-v1.json"
    private const val LIMIT = 128
    private val reserved = Regex("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])(?:[.].*)?")
    private val verifier = DesktopDigestVerifier()

    @Serializable
    data class Entry(val name: String, val bytes: Long, val digest: String) {
        val isSettings: Boolean get() = name.substringAfterLast('.', "").lowercase() in settingsExtensions
    }

    private val settingsExtensions = setOf("ini", "json", "toml", "yaml", "yml", "xml", "cfg", "conf", "properties")

    @Serializable
    data class Snapshot(val source: String, val version: String, val files: List<Entry>)

    data class Report(val missing: List<String>, val changed: List<String>, val extra: List<String>) {
        val intact: Boolean get() = missing.isEmpty() && changed.isEmpty() && extra.isEmpty()

        fun recoverable(snapshot: Snapshot): List<Entry> {
            return snapshot.files.filter {
                it.name !in missing && it.name !in changed && it.isSettings
            }
        }
    }

    internal fun checkName(name: String) {
        require(name.isNotBlank() && name.length <= 220 && name == name.trim() && !name.endsWith('.'))
        require(!reserved.matches(name) && name.none { it.isISOControl() || it in "\\/:*?\"<>|" || it.category == CharCategory.FORMAT })
        require(!name.equals(INDEX, true))
    }

    private fun validate(snapshot: Snapshot) {
        require(WindowsSource.parse(snapshot.source)?.key == snapshot.source)
        require(snapshot.version.length in 1..96 && snapshot.version.isNotBlank())
        require(snapshot.version.none { it.isISOControl() || it.category == CharCategory.FORMAT })
        require(snapshot.files.size in 1..LIMIT)
        require(snapshot.files.distinctBy { it.name.lowercase() }.size == snapshot.files.size)
        for (entry in snapshot.files) {
            checkName(entry.name)
            require(entry.bytes >= 0 && Regex("sha256:[0-9a-f]{64}").matches(entry.digest))
        }
    }

    private fun regular(file: File): Boolean =
        Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)

    private suspend fun describe(file: File): Entry {
        require(regular(file))
        checkName(file.name)
        val hash = verifier.computeSha256(file.path) ?: throw IOException("SHA-256")
        return Entry(file.name, file.length(), hash)
    }

    suspend fun inspect(folder: File): Snapshot = withContext(Dispatchers.IO) {
        require(Files.isDirectory(folder.toPath(), LinkOption.NOFOLLOW_LINKS))
        val index = File(folder, INDEX)
        require(regular(index) && index.length() in 1L..262144L)
        val snapshot = Json.decodeFromString<Snapshot>(Files.readString(index.toPath()))
        validate(snapshot)
        snapshot
    }

    suspend fun preview(source: WindowsSource, version: String, files: List<File>): Snapshot =
        withContext(Dispatchers.IO) {
            require(files.size in 1..LIMIT)
            val snapshot = Snapshot(source.key, version.trim(), files.map { describe(it) })
            validate(snapshot)
            snapshot
        }

    suspend fun create(parent: File, source: WindowsSource, version: String, files: List<File>): File =
        createReviewed(parent, preview(source, version, files), files)

    suspend fun createReviewed(parent: File, reviewed: Snapshot, files: List<File>): File =
        withContext(Dispatchers.IO) {
            validate(reviewed)
            require(files.map { it.name } == reviewed.files.map { it.name })
            copyChecked(parent, reviewed, files, true)
        }

    suspend fun verify(folder: File, reviewed: Snapshot): Report = withContext(Dispatchers.IO) {
        require(inspect(folder) == reviewed)
        val missing = mutableListOf<String>()
        val changed = mutableListOf<String>()
        val names = reviewed.files.map { it.name }.toSet() + INDEX
        val extra = (folder.list() ?: throw IOException("Backup directory")).filterNot { it in names }
        for (entry in reviewed.files) {
            val file = File(folder, entry.name)
            when {
                !regular(file) -> missing.add(entry.name)
                file.length() != entry.bytes || verifier.verify(file.path, entry.digest) != null -> changed.add(entry.name)
            }
        }
        require(inspect(folder) == reviewed)
        Report(missing, changed, extra.sorted())
    }

    suspend fun restore(folder: File, parent: File, reviewed: Snapshot): File =
        withContext(Dispatchers.IO) {
            require(inspect(folder) == reviewed)
            copyChecked(parent, reviewed, reviewed.files.map { File(folder, it.name) }, false)
        }

    suspend fun recoverSettings(folder: File, parent: File, reviewed: Snapshot, approved: List<Entry>): File =
        withContext(Dispatchers.IO) {
            val checked = verify(folder, reviewed).recoverable(reviewed)
            require(approved.isNotEmpty() && approved == checked)
            copyChecked(parent, reviewed, checked.map { File(folder, it.name) }, false, checked)
        }

    private suspend fun copyChecked(
        parent: File,
        snapshot: Snapshot,
        files: List<File>,
        backup: Boolean,
        entries: List<Entry> = snapshot.files,
    ): File {
        require(Files.isDirectory(parent.toPath(), LinkOption.NOFOLLOW_LINKS))
        if (!backup) {
            val source = files.first().parentFile.toPath().toRealPath()
            require(!parent.toPath().toRealPath().startsWith(source))
        }
        val context = currentCoroutineContext()
        val buffer = ByteArray(64 * 1024)
        val prefix = if (backup) "StarNexus-backup-" else "StarNexus-restored-"
        val staging = Files.createTempDirectory(parent.toPath(), ".zentra-stage-").toFile()
        val created = mutableListOf<File>()
        try {
            entries.forEachIndexed { index, entry ->
                val input = files[index]
                require(regular(input) && input.length() == entry.bytes)
                val output = File(staging, entry.name)
                Files.createFile(output.toPath())
                created.add(output)
                Files.newInputStream(input.toPath(), LinkOption.NOFOLLOW_LINKS).use { src ->
                    Files.newOutputStream(output.toPath(), StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { dst ->
                        while (true) {
                            context.ensureActive()
                            val count = src.read(buffer)
                            if (count < 0) break
                            dst.write(buffer, 0, count)
                        }
                    }
                }
                require(describe(output) == entry)
            }
            if (backup) {
                val index = File(staging, INDEX)
                Files.createFile(index.toPath())
                created.add(index)
                Files.writeString(index.toPath(), Json.encodeToString(snapshot), StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)
                require(inspect(staging) == snapshot)
            }
            if (!backup) require(inspect(files.first().parentFile) == snapshot)
            val target = File(parent, prefix + UUID.randomUUID())
            context.ensureActive()
            Files.move(staging.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            return target
        } finally {
            if (staging.exists()) {
                created.forEach { it.delete() }
                staging.delete()
            }
        }
    }
}
