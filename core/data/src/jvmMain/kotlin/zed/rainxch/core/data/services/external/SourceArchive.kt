package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.network.DesktopDigestVerifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipFile

object SourceArchive {
    data class Report(
        val digest: String,
        val revision: String?,
        val tools: Map<String, List<String>>,
        val locks: List<String>,
        val licenses: List<String>,
        val submodules: Boolean,
        val instructions: List<String>,
        val hashes: Map<String, String>,
    )

    private const val MAX_BYTES = 256L * 1024 * 1024
    private const val MAX_EXPANDED = 1024L * 1024 * 1024
    private const val MAX_ENTRIES = 20_000
    private const val MAX_PATH = 240
    private const val MAX_METADATA = 32L * 1024 * 1024
    private val revisionPattern = Regex("[a-fA-F0-9]{40}")
    private val locks = setOf(
        "cargo.lock", "package-lock.json", "pnpm-lock.yaml", "yarn.lock", "gradle.lockfile",
        "go.sum", "poetry.lock", "uv.lock", "packages.lock.json", "composer.lock",
    )
    private val license = Regex("(?:licen[cs]e|copying)(?:[.-].+)?")
    private val instructions = Regex("(?:readme|building|build|install)(?:\\.(?:md|rst|txt))?")
    private val verifier = DesktopDigestVerifier()

    private fun tool(name: String): String? =
        when (name) {
            "build.gradle", "build.gradle.kts" -> "Gradle"
            "pom.xml" -> "Maven"
            "cargo.toml" -> "Cargo"
            "go.mod" -> "Go"
            "pyproject.toml", "requirements.txt", "setup.py" -> "Python"
            "package.json" -> "Node.js"
            "cmakelists.txt" -> "CMake"
            "makefile" -> "Make"
            "composer.json" -> "Composer"
            else -> when (name.substringAfterLast('.', "")) {
                "csproj", "vbproj", "fsproj" -> ".NET"
                "vcxproj" -> "MSBuild"
                else -> null
            }
        }

    suspend fun inspect(path: Path): Report =
        withContext(Dispatchers.IO) {
            require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) in 1..MAX_BYTES)
            val digest = requireNotNull(verifier.computeSha256(path.toString()))
            val report = ZipFile(path.toFile()).use { zip ->
                val files = validatedFiles(zip)
                val revision = zip.comment?.trim()?.takeIf { revisionPattern.matches(it) && it.any { c -> c != '0' } }
                val root = files.map { it.substringBefore('/') }.distinct().singleOrNull()
                val names = files.map { if (root != null) it.removePrefix("$root/") else it }
                val hashes = metadataHashes(zip, files, names)
                Report(
                    digest, revision,
                    names.mapNotNull { file -> tool(base(file))?.let { it to file } }.groupBy({ it.first }, { it.second }),
                    names.filter { base(it) in locks },
                    names.filter { license.matches(it.lowercase()) },
                    names.any { base(it) == ".gitmodules" },
                    names.filter { instructions.matches(base(it)) },
                    hashes,
                )
            }
            require(verifier.verify(path.toString(), digest) == null)
            report
        }

    private suspend fun metadataHashes(
        zip: ZipFile,
        paths: List<String>,
        names: List<String>,
    ): Map<String, String> {
        val hashes = mutableMapOf<String, String>()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var remaining = MAX_METADATA
        for ((index, name) in names.withIndex()) {
            val key = base(name)
            if (key !in locks && tool(key) == null && !license.matches(name.lowercase())) continue
            val entry = requireNotNull(zip.getEntry(paths[index]))
            require(entry.size <= remaining)
            val digest = MessageDigest.getInstance("SHA-256")
            val crc = CRC32()
            var count = 0L
            zip.getInputStream(entry).use { stream ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val size = stream.read(buffer)
                    if (size < 0) break
                    count += size
                    require(count <= entry.size)
                    crc.update(buffer, 0, size)
                    digest.update(buffer, 0, size)
                }
            }
            require(count == entry.size && crc.value == entry.crc)
            remaining -= count
            hashes[name] = digest.digest().toHexString()
        }
        return hashes
    }

    private fun base(file: String) = file.substringAfterLast('/').lowercase()

    private suspend fun validatedFiles(zip: ZipFile): List<String> {
        require(zip.size() in 1..MAX_ENTRIES)
        val seen = mutableSetOf<String>()
        val files = mutableListOf<String>()
        var remaining = MAX_EXPANDED
        for (entry in zip.entries()) {
            currentCoroutineContext().ensureActive()
            val name = entry.name.removeSuffix("/")
            require(name.length <= MAX_PATH && name.split('/').all(PortableZip::valid) && seen.add(name.uppercase()))
            require(entry.size in 0..remaining)
            remaining -= entry.size
            if (!entry.isDirectory && entry.size > 0) files.add(name)
        }
        require(files.isNotEmpty())
        return files
    }
}
