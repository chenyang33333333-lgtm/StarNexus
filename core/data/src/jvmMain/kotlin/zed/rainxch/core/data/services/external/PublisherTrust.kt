package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.DesktopAppDataPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption

data class PublisherRecord(
    val fingerprint: String,
    val subject: String,
) {
    fun serialize(): String = "$fingerprint\t$subject"

    companion object {
        private val FINGERPRINT = Regex("[0-9A-Fa-f]{64}")

        fun of(
            fingerprint: String?,
            subject: String?,
        ): PublisherRecord? {
            val normalized = fingerprint?.trim()?.uppercase().orEmpty()
            val name = subject?.trim().orEmpty()
            if (!FINGERPRINT.matches(normalized)) return null
            if (name.isEmpty() || name.length > 512) return null
            if (name.any { it.isISOControl() || it == '\t' }) return null
            return PublisherRecord(normalized, name)
        }
    }
}

object PublisherTrust {
    enum class Verdict { MATCH, FIRST_SEEN, CHANGED, UNSIGNED, INVALID, UNKNOWN }

    fun judge(
        recorded: PublisherRecord?,
        status: String?,
        fingerprint: String?,
        subject: String?,
    ): Verdict {
        if (status == "NotSigned") return Verdict.UNSIGNED
        if (status != "Valid") return Verdict.INVALID
        val current = PublisherRecord.of(fingerprint, subject) ?: return Verdict.UNKNOWN
        if (recorded == null) return Verdict.FIRST_SEEN
        return if (recorded.fingerprint.equals(current.fingerprint, ignoreCase = true)) Verdict.MATCH else Verdict.CHANGED
    }

    fun blocks(verdict: Verdict): Boolean = verdict == Verdict.CHANGED
}

class PublisherLedger internal constructor(
    private val file: File,
) {
    constructor() : this(File(DesktopAppDataPaths.appDataDir(), FILE_NAME))

    fun find(source: String): PublisherRecord? = synchronized(lock) { read().second[keyOf(source)] }

    fun remember(
        source: String,
        record: PublisherRecord,
    ) = synchronized(lock) {
        val key = keyOf(source)
        val (text, entries) = read()
        entries[key]?.let { existing ->
            require(existing == record) { "The recorded publisher changed; the new certificate needs its own decision" }
        }
        write(text, entries + (key to record))
    }

    fun entries(): Map<String, PublisherRecord> = synchronized(lock) { read().second }

    fun forget(source: String) =
        synchronized(lock) {
            val key = keyOf(source)
            val (text, entries) = read()
            require(key in entries) { "No publisher is recorded for $key" }
            write(text, entries - key)
        }

    private fun keyOf(source: String): String = requireNotNull(WindowsSource.parse(source)) { "Unrecognised source: $source" }.identity

    private fun read(): Pair<List<String>, Map<String, PublisherRecord>> {
        if (Files.notExists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return emptyList<String>() to emptyMap()
        require(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) && file.length() in 1L..65536L) {
            "The publisher ledger is not a regular file of a plausible size"
        }
        val lines = Files.readAllLines(file.toPath())
        require(lines.firstOrNull() == HEADER) { "Unexpected publisher ledger header" }
        val entries = LinkedHashMap<String, PublisherRecord>()
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val parts = line.split('\t')
            require(parts.size == 3) { "Malformed publisher ledger line" }
            val key = requireNotNull(WindowsSource.parse(parts[0])) { "Malformed publisher ledger source" }.identity
            val record = requireNotNull(PublisherRecord.of(parts[1], parts[2])) { "Malformed publisher record" }
            require(entries.put(key, record) == null) { "Duplicate publisher ledger entry" }
        }
        require(entries.size <= MAX_ENTRIES) { "Too many publisher ledger entries" }
        return lines to entries
    }

    private fun write(
        previous: List<String>,
        entries: Map<String, PublisherRecord>,
    ) {
        require(entries.size <= MAX_ENTRIES) { "Too many publisher ledger entries" }
        file.parentFile?.mkdirs()
        val tmp = File.createTempFile("publishers-", ".tmp", file.parentFile)
        try {
            val lines =
                buildList {
                    add(HEADER)
                    entries.toSortedMap().forEach { (source, record) -> add("$source\t${record.serialize()}") }
                }
            tmp.writeText(lines.joinToString("\n", postfix = "\n"))
            require(parse(lines) == entries) { "The publisher ledger could not be read back" }
            if (previous != lines) {
                require(Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS).not() || Files.readAllLines(file.toPath()) == previous) {
                    "The publisher ledger changed during the write"
                }
            }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }

    private fun parse(lines: List<String>): Map<String, PublisherRecord> {
        val entries = LinkedHashMap<String, PublisherRecord>()
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val parts = line.split('\t')
            require(parts.size == 3) { "Malformed publisher ledger line" }
            val key = requireNotNull(WindowsSource.parse(parts[0])) { "Malformed publisher ledger source" }.identity
            require(entries.put(key, requireNotNull(PublisherRecord.of(parts[1], parts[2]))) == null) {
                "Duplicate publisher ledger entry"
            }
        }
        return entries
    }

    private companion object {
        const val FILE_NAME = "publishers-v1.tsv"
        const val HEADER = "Zentra-Publishers/1"
        const val MAX_ENTRIES = 512
        val lock = Any()
    }
}
