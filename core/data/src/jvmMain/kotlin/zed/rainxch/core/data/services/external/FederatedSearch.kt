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

            fun configured(hosts: Set<String>): List<Source> {
                val custom = hosts.map { it.trim().lowercase() }.distinct().sorted().filter { host ->
                    val parts = host.split('.')
                    host.length <= 253 && parts.size >= 2 && parts.last().any { it in 'a'..'z' } &&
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

    suspend fun search(
        query: String,
        sources: List<Source>,
        setup: SetupList,
        limit: Int = 30,
        lookup: suspend (Source, String) -> List<Hit>,
    ): Results = coroutineScope {
        val term = query.trim()
        require(limit in 1..600)
        require(term.length in 1..120 && term.none { it.isISOControl() })
        require(sources.size in 1..12 && sources.distinctBy { it.name }.size == sources.size)
        val responses = sources.map { source ->
            async {
                try {
                    withTimeoutOrNull(30000L) {
                        lookup(source, term).mapNotNull { hit ->
                            val parts = hit.path.split('/')
                            val valid = when (source) {
                                Source.WINGET -> WindowsSource.parse("winget:" + hit.path)?.identifier == hit.path
                                Source.SCOOP -> hit.path.startsWith("main/") &&
                                    WindowsSource.parse("scoop:" + hit.path)?.identifier == hit.path
                                else -> parts.size in 2..20 && (source == Source.GITLAB || parts.size == 2) &&
                                    parts.all { segment.matches(it) && ".." !in it && !it.endsWith('.') }
                            }
                            if (!valid) return@mapNotNull null
                            val description = hit.description.orEmpty().take(300)
                                .map { if (it.isISOControl() || it.category == CharCategory.FORMAT) ' ' else it }.joinToString("")
                            Project(source, hit.path, description)
                        }.distinctBy { it.key }.take(limit)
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
        val groups = ordered.groupBy { setup.identityOf(it.key) }.values.sortedBy { group ->
            group.minOf {
                val name = it.path.substringAfterLast('/')
                when {
                    name.equals(term, true) -> 0
                    name.startsWith(term, true) -> 1
                    else -> 2
                }
            }
        }
        Results(groups, failed)
    }
}
