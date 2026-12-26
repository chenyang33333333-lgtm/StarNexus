package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.network.DesktopDigestVerifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.io.InputStream
import java.nio.file.StandardOpenOption
import java.util.zip.CRC32
import java.util.zip.ZipFile

object PortableZip {
    data class Preview(val sha256: String, val bytes: Long, val programs: List<String>)

    private const val MAX_BYTES = 2L * 1024 * 1024 * 1024
    private const val MAX_ENTRIES = 10000
    private const val MAX_NAME_LENGTH = 240
    private const val BUFFER_BYTES = 64 * 1024
    private val device = Regex("CON|AUX|NUL|PRN|COM[0-9¹²³]|LPT[0-9¹²³]", RegexOption.IGNORE_CASE)
    private val verifier = DesktopDigestVerifier()

    internal fun valid(part: String): Boolean =
        part.isNotBlank() && !part.endsWith('.') && !part.endsWith(' ') &&
            !device.matches(part.substringBefore('.').trimEnd()) &&
            part.none { it.isISOControl() || it.category == CharCategory.FORMAT || it in "\\:*?\"<>|/" }

    suspend fun inspect(source: Path): Preview = withContext(Dispatchers.IO) {
        require(Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS) && Files.size(source) in 1..MAX_BYTES)
        val hash = requireNotNull(verifier.computeSha256(source.toString()))
        val programs = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        var total = 0L
        ZipFile(source.toFile()).use { zip ->
            require(zip.size() in 1..MAX_ENTRIES)
            for (entry in zip.entries()) {
                val name = entry.name.removeSuffix("/")
                require(name.length <= MAX_NAME_LENGTH && name.split('/').all(::valid) && seen.add(name.uppercase()))
                require(entry.size in 0..(MAX_BYTES - total))
                total += entry.size
                if (!entry.isDirectory && name.endsWith(".exe", true) && entry.size > 0) programs.add(name)
            }
        }
        require(programs.isNotEmpty())
        Preview(hash, total, programs)
    }

    suspend fun unpack(source: Path, parent: Path, expected: Preview): Path = withContext(Dispatchers.IO) {
        val name = source.fileName.toString().substringBeforeLast('.')
        require(valid(name))
        val root = parent.toRealPath()
        val target = root.resolve(name)
        require(Files.notExists(target, LinkOption.NOFOLLOW_LINKS))
        val stage = Files.createTempDirectory(root, ".zentra-")
        try {
            val snapshot = stage.resolve("source.zip")
            val output = Files.createDirectory(stage.resolve("files"))
            copySnapshot(source, snapshot)
            require(inspect(snapshot) == expected)
            ZipFile(snapshot.toFile()).use { zip -> zip.entries().asSequence().forEach { extract(zip, it, output) } }
            currentCoroutineContext().ensureActive()
            Files.move(output, target)
        } finally {
            Files.walk(stage).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists) }
        }
    }

    private suspend fun copyFile(
        input: InputStream,
        target: Path,
        limit: Long,
    ) {
        Files.newOutputStream(target, StandardOpenOption.CREATE_NEW).use { stream ->
            val buffer = ByteArray(BUFFER_BYTES)
            var remaining = limit
            while (true) {
                currentCoroutineContext().ensureActive()
                val length = input.read(buffer)
                if (length < 0) break
                remaining -= length
                require(remaining >= 0)
                stream.write(buffer, 0, length)
            }
        }
    }

    private suspend fun copySnapshot(
        source: Path,
        snapshot: Path,
    ) {
        Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS).use { input -> copyFile(input, snapshot, MAX_BYTES) }
    }

    private suspend fun extract(
        zip: ZipFile,
        entry: java.util.zip.ZipEntry,
        output: Path,
    ) {
        val path = output.resolve(entry.name).normalize()
        require(path.startsWith(output))
        if (entry.isDirectory) {
            Files.createDirectories(path)
            return
        }
        Files.createDirectories(path.parent)
        val crc = CRC32()
        val count = unzipEntry(zip, entry, path, crc)
        require(count == entry.size && crc.value == entry.crc)
    }

    private suspend fun unzipEntry(
        zip: ZipFile,
        entry: java.util.zip.ZipEntry,
        path: Path,
        crc: CRC32,
    ): Long {
        var count = 0L
        val buffer = ByteArray(BUFFER_BYTES)
        zip.getInputStream(entry).use { input ->
            Files.newOutputStream(path, StandardOpenOption.CREATE_NEW).use { stream ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    count += n
                    require(count <= entry.size)
                    crc.update(buffer, 0, n)
                    stream.write(buffer, 0, n)
                }
            }
        }
        return count
    }
}
