package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.domain.model.repository.FavoriteRepo
import java.net.URI
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

class FavoriteCollections(
    private val file: Path = DesktopAppDataPaths.appDataDir().toPath().resolve("collections-v1.tsv"),
) {
    companion object {
        fun members(projects: List<FederatedSearch.Project>, keys: Set<String>?) =
            projects.distinctBy { it.key }.filter { keys == null || it.key in keys }

        private val lock = Any()
        private const val MAX_BYTES = 1048576
        private const val HEADER = "Zentra-Collections/1"

        private const val MAX_NAME_LENGTH = 48

        private val hostedSources = listOf(FederatedSearch.Source.GITHUB, FederatedSearch.Source.CODEBERG)

        fun project(repo: FavoriteRepo): FederatedSearch.Project? {
            val host = runCatching { URI(repo.repoUrl) }.getOrNull()?.host?.lowercase()
            val path = repo.repoOwner + "/" + repo.repoName
            val candidate = hostedSources.firstOrNull { it.host == host }?.let { FederatedSearch.Project(it, path, "") }
            val matched =
                candidate != null &&
                    WindowsSource.parse(candidate.source.name + ":" + path)?.identifier == path &&
                    candidate.url.equals(repo.repoUrl.removeSuffix("/"), true)
            return candidate?.takeIf { matched }
        }

        private fun validate(name: String, key: String) {
            require(name.length in 1..MAX_NAME_LENGTH && name == name.trim() && name.none { it.isISOControl() || it.category == CharCategory.FORMAT })
            require(WindowsSource.parse(key)?.identity == key)
        }

        internal fun encode(groups: Map<String, Set<String>>): String {
            val text = groups.flatMap { (name, members) ->
                require(members.isNotEmpty())
                members.map { key ->
                    validate(name, key)
                    "$name\t$key"
                }
            }.joinToString("\n")
            require(text.toByteArray().size <= MAX_BYTES)
            return text
        }

        internal fun decode(lines: List<String>): Map<String, Set<String>> {
            val groups = linkedMapOf<String, MutableSet<String>>()
            for (line in lines) {
                val parts = line.split('\t')
                require(parts.size == 2)
                val (name, key) = parts
                validate(name, key)
                require(groups.getOrPut(name) { linkedSetOf() }.add(key))
            }
            return groups
        }

        fun exportTo(target: Path, groups: Map<String, Set<String>>) {
            require(groups.isNotEmpty() && groups.keys.none { it.startsWith("<html", true) })
            Files.writeString(target, HEADER + "\n" + encode(groups), java.nio.file.StandardOpenOption.CREATE_NEW)
        }

        fun importFrom(source: Path): Map<String, Set<String>> {
            require(Files.isRegularFile(source, NOFOLLOW_LINKS))
            val limit = MAX_BYTES + HEADER.length + 1
            val bytes = Files.newInputStream(source, NOFOLLOW_LINKS).use { it.readNBytes(limit + 1) }
            require(bytes.size <= limit)
            val lines = bytes.decodeToString(throwOnInvalidSequence = true).lineSequence().toList()
            require(lines.first() == HEADER && lines.size > 1)
            return decode(lines.drop(1)).also { groups ->
                require(groups.keys.none { it.startsWith("<html", true) })
            }
        }
    }

    fun read(): Map<String, Set<String>> {
        if (Files.notExists(file, NOFOLLOW_LINKS)) return emptyMap()
        require(Files.isRegularFile(file, NOFOLLOW_LINKS) && Files.size(file) <= MAX_BYTES)
        return decode(Files.readAllLines(file))
    }

    fun merge(original: Map<String, Set<String>>, incoming: Map<String, Set<String>>) {
        val next = original.toMutableMap()
        incoming.forEach { (name, members) -> next[name] = original[name].orEmpty() + members }
        save(original, next)
    }

    fun rename(original: Map<String, Set<String>>, from: String, to: String) {
        require(from in original && to !in original && !to.startsWith("<html", true))
        save(original, (original - from) + (to to original.getValue(from)))
    }

    fun change(original: Map<String, Set<String>>, name: String, projects: List<FederatedSearch.Project>, add: Boolean) {
        synchronized(lock) {
            require(projects.isNotEmpty() && (!add || !name.startsWith("<html", true)))
            val keys = projects.map { it.key }.toSet()
            keys.forEach { validate(name, it) }
            val current = original[name].orEmpty()
            val updated = if (add) current + keys else current - keys
            val next = if (updated.isEmpty()) original - name else original + (name to updated)
            save(original, next)
        }
    }

    private fun save(original: Map<String, Set<String>>, next: Map<String, Set<String>>) {
        synchronized(lock) {
            require(original == read())
            if (next == original) return
            val text = encode(next)
            val temp = Files.createTempFile(file.parent, "collections-", ".tmp")
            try {
                Files.writeString(temp, text)
                require(FavoriteCollections(temp).read() == next)
                Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temp)
            }
        }
    }
}
