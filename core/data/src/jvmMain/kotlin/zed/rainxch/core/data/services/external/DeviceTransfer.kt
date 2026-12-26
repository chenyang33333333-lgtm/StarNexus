package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.local.db.entities.FavoriteRepoEntity
import zed.rainxch.core.data.mappers.toDomain
import zed.rainxch.core.domain.model.appearance.AppTheme
import zed.rainxch.core.domain.model.appearance.FontTheme
import zed.rainxch.core.domain.model.settings.AppLanguages
import zed.rainxch.core.domain.utils.RepoIdCodec
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.security.MessageDigest

object DeviceTransfer {
    private const val HEADER = "Zentra-Transfer/1"
    private const val MAX_BYTES = 4 * 1024 * 1024
    private const val MAX_ITEMS = 10_000

    data class Preferences(val theme: AppTheme, val font: FontTheme, val language: String?) {
        init {
            require(language == null || AppLanguages.ALL.any { it.tag == language })
        }

        fun fields() = listOf(theme.name, font.name, language.orEmpty()).joinToString("\t")
    }

    data class Favorite(val id: Long, val source: String) {
        val identity = source.lowercase()

        init {
            val parsed = requireNotNull(WindowsSource.parse(source))
            require(parsed.key == source)
            when (parsed.provider) {
                "github" -> require(id > 0)
                "codeberg" -> require(id < 0 && id != Long.MIN_VALUE && RepoIdCodec.encode("codeberg.org", -id) == id)
                else -> throw IllegalArgumentException()
            }
        }

        fun entity(now: Long): FavoriteRepoEntity {
            val path = source.substringAfter(':')
            val host = if (id > 0) "github.com" else "codeberg.org"
            return FavoriteRepoEntity(
                repoId = id, repoOwner = path.substringBefore('/'), repoName = path.substringAfter('/'),
                repoUrl = "https://$host/$path", repoOwnerAvatarUrl = "", repoDescription = null,
                primaryLanguage = null, latestVersion = null, latestReleaseUrl = null, addedAt = now, lastSyncedAt = 0,
            )
        }
    }

    fun favorite(row: FavoriteRepoEntity): Favorite? {
        val project = FavoriteCollections.project(row.toDomain()) ?: return null
        return try {
            Favorite(row.repoId, project.source.name.lowercase() + ":" + project.path)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    data class Snapshot(
        val setup: String = "",
        val groups: Map<String, Set<String>> = emptyMap(),
        val favorites: List<Favorite> = emptyList(),
        val preferences: Preferences? = null,
    )

    data class Delta(val additions: Snapshot, val conflicts: List<String>, val duplicates: Int)

    fun preview(local: Snapshot, incoming: Snapshot, occupied: Set<Long> = emptySet()): Delta {
        val existing = SetupList.parse(local.setup)
        val rows = existing.previewImport(SetupList.parse(incoming.setup))
        val conflicts = rows.conflicts.toMutableList()
        val differentGroups = rows.known.mapNotNull { row ->
            val primary = requireNotNull(WindowsSource.parse(row.split(" | ")[1]))
            val previous = existing.rowFor(primary)
            if (row.substringBefore(" | ") == previous.substringBefore(" | ")) null else "$row\n    ↔ $previous"
        }
        conflicts.addAll(differentGroups)
        val excludedKeys = mutableSetOf<String>()
        val ids = local.favorites.associateBy { it.id }
        val paths = local.favorites.associateBy { it.identity }
        val additions = incoming.favorites.filter { favorite ->
            val byId = ids[favorite.id]
            when {
                byId?.identity == favorite.identity -> false
                byId != null || favorite.identity in paths || favorite.id in occupied -> {
                    excludedKeys.add(favorite.identity)
                    conflicts.add(favorite.source)
                    false
                }
                else -> true
            }
        }
        val groups = incoming.groups.mapValues { (name, keys) -> keys - local.groups[name].orEmpty() - excludedKeys }.filterValues { it.isNotEmpty() }
        val skippedMembers = incoming.groups.values.sumOf { keys -> keys.count { it in excludedKeys } }
        val known = rows.known.size - differentGroups.size + incoming.favorites.size - additions.size - excludedKeys.size - skippedMembers +
            incoming.groups.values.sumOf { it.size } - groups.values.sumOf { it.size }
        val prefs = incoming.preferences?.takeUnless { it == local.preferences }
        return Delta(Snapshot(rows.additions.text, groups, additions, prefs), conflicts, known)
    }

    private fun checksum(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()

    private fun encode(value: Snapshot): String {
        require(SetupList.parse(value.setup).text == value.setup)
        require(value.setup.lineSequence().none { it.startsWith("<html", true) })
        require(value.groups.keys.none { it.startsWith("<html", true) })
        require(value.favorites.distinctBy { it.id }.size == value.favorites.size)
        require(value.favorites.distinctBy { it.identity }.size == value.favorites.size)
        val lines = buildList {
            value.preferences?.let { add("P\t" + it.fields()) }
            value.favorites.forEach { add("F\t${it.id}\t${it.source}") }
            FavoriteCollections.encode(value.groups).lineSequence().filter { it.isNotEmpty() }.forEach { add("C\t$it") }
            value.setup.lineSequence().filter { it.isNotEmpty() }.forEach { add("L\t$it") }
        }
        require(lines.size in 1..MAX_ITEMS)
        val body = lines.joinToString("\n")
        val result = "$HEADER\n${checksum(body.toByteArray())}\n$body"
        require(result.toByteArray().size <= MAX_BYTES)
        return result
    }

    fun write(path: Path, snapshot: Snapshot) {
        Files.writeString(path, encode(snapshot), CREATE_NEW)
    }

    fun read(path: Path): Snapshot {
        require(Files.isRegularFile(path, NOFOLLOW_LINKS))
        val bytes = Files.newInputStream(path, NOFOLLOW_LINKS).use { it.readNBytes(MAX_BYTES + 1) }
        require(bytes.size <= MAX_BYTES)
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        val parts = text.split('\n', limit = 3)
        require(parts.size == 3 && parts[0] == HEADER && parts[1] == checksum(parts[2].toByteArray()))
        require(parts[2].count { it == '\n' } < MAX_ITEMS)
        val lines = parts[2].lines()
        val favorites = mutableListOf<Favorite>()
        val groups = mutableListOf<String>()
        val setup = mutableListOf<String>()
        var prefs: Preferences? = null
        for (line in lines) {
            val data = line.drop(2)
            when (line.take(2)) {
                "F\t" -> favorites.add(Favorite(data.substringBefore('\t').toLong(), data.substringAfter('\t')))
                "C\t" -> groups.add(data)
                "L\t" -> setup.add(data)
                "P\t" -> {
                    val fields = data.split('\t', limit = 4)
                    require(prefs == null && fields.size == 3)
                    prefs = Preferences(AppTheme.valueOf(fields[0]), FontTheme.valueOf(fields[1]), fields[2].ifEmpty { null })
                }
                else -> throw IllegalArgumentException()
            }
        }
        val result = Snapshot(setup.joinToString("\n"), FavoriteCollections.decode(groups), favorites, prefs)
        require(encode(result) == text)
        return result
    }
}
