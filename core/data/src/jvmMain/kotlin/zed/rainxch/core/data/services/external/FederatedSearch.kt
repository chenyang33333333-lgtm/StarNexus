package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

object FederatedSearch {
    class Source private constructor(val name: String, val host: String) {
        companion object {
            val GITHUB = Source("github", "github.com")
            val CODEBERG = Source("codeberg", "codeberg.org")
            val GITLAB = Source("gitlab", "gitlab.com")
            val WINGET = Source("winget", "WinGet")
            val SCOOP = Source("scoop", "Scoop")
            val entries = listOf(GITHUB, CODEBERG, GITLAB)
            private val label = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")

            private const val MAX_HOST_LENGTH = 253

            fun configured(hosts: Set<String>): List<Source> {
                val custom = hosts.map { it.trim().lowercase() }.distinct().sorted().filter { host ->
                    val parts = host.split('.')
                    host.length <= MAX_HOST_LENGTH && parts.size >= 2 && parts.last().any { it in 'a'..'z' } &&
                        parts.all { label.matches(it) } && entries.none { it.host == host }
                }
                return entries + listOf(WINGET, SCOOP) + custom.map { Source("forgejo@" + it, it) }
            }
        }
    }

    data class Hit(val path: String, val description: String? = null)

    data class Project(val source: Source, val path: String, val description: String) {
        val url get() = when (source) {
            Source.WINGET -> "https://github.com/microsoft/winget-pkgs/tree/master/manifests/" +
                path.first().lowercaseChar() + "/" + path.replace('.', '/')
            Source.SCOOP -> "https://github.com/ScoopInstaller/Main/blob/master/bucket/" + path.substringAfter('/') + ".json"
            else -> "https://" + source.host + "/" + path
        }
        internal val key get() = source.name.lowercase() + ":" + path.lowercase()
    }

    data class Results(val groups: List<List<Project>>, val failed: List<Source>)

    private val segment = Regex("[A-Za-z0-9_][A-Za-z0-9._-]{0,149}")

    private const val MAX_LIMIT = 600
    private const val MAX_TERM_LENGTH = 120
    private const val MAX_SOURCES = 12
    private const val MAX_PATH_SEGMENTS = 20
    private const val LOOKUP_TIMEOUT_MILLIS = 30000L
    private const val MAX_DESCRIPTION_LENGTH = 300

    suspend fun search(
        query: String,
        sources: List<Source>,
        setup: SetupList,
        limit: Int = 30,
        lookup: suspend (Source, String) -> List<Hit>,
    ): Results = coroutineScope {
        val term = query.trim()
        require(limit in 1..MAX_LIMIT)
        require(term.length in 1..MAX_TERM_LENGTH && term.none { it.isISOControl() })
        require(sources.size in 1..MAX_SOURCES && sources.distinctBy { it.name }.size == sources.size)
        val responses = sources.map { source ->
            async {
                try {
                    withTimeoutOrNull(LOOKUP_TIMEOUT_MILLIS) {
                        lookup(source, term).filter { acceptable(source, it.path) }.map { Project(source, it.path, descriptionOf(it)) }
                            .distinctBy { it.key }.take(limit)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll()
        val failed = sources.filterIndexed { index, _ -> responses[index] == null }
        val ordered = (0 until limit).flatMap { index -> responses.mapNotNull { it?.getOrNull(index) } }
        val groups = ordered.groupBy { setup.identityOf(it.key) }.values.sortedBy { group -> group.minOf { rank(it, term) } }
        Results(groups, failed)
    }

    private fun acceptable(
        source: Source,
        path: String,
    ): Boolean {
        val parts = path.split('/')
        return when (source) {
            Source.WINGET -> WindowsSource.parse("winget:" + path)?.identifier == path
            Source.SCOOP ->
                path.startsWith("main/") && WindowsSource.parse("scoop:" + path)?.identifier == path
            else ->
                parts.size in 2..MAX_PATH_SEGMENTS && (source == Source.GITLAB || parts.size == 2) &&
                    parts.all { segment.matches(it) && ".." !in it && !it.endsWith('.') }
        }
    }

    private fun descriptionOf(hit: Hit): String =
        hit.description.orEmpty().take(MAX_DESCRIPTION_LENGTH)
            .map { if (it.isISOControl() || it.category == CharCategory.FORMAT) ' ' else it }.joinToString("")

    private fun rank(
        project: Project,
        term: String,
    ): Int {
        val name = project.path.substringAfterLast('/')
        return when {
            name.equals(term, true) -> 0
            name.startsWith(term, true) -> 1
            else -> 2
        }
    }
}
