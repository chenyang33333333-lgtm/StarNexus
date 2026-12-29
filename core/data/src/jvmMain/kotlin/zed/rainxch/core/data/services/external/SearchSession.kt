package zed.rainxch.core.data.services.external

private const val MAX_LIMIT = 600
private const val PAGE_SIZE = 30

class SearchSession(
    private val term: String,
    private val sources: List<FederatedSearch.Source>,
    private val lookup: suspend (FederatedSearch.Source, String, Int) -> Page,
) {
    data class Page(val hits: List<FederatedSearch.Hit>, val next: Int? = null)

    private class Cursor {
        var next: Int? = 1
        val items = linkedMapOf<String, FederatedSearch.Hit>()
    }

    private val cursors = sources.associateWith { Cursor() }
    private var limit = 0
    private val failures = linkedSetOf<FederatedSearch.Source>()

    val hasMore: Boolean get() = limit < MAX_LIMIT && cursors.any { (source, cursor) -> (source !in failures && cursor.next != null) || cursor.items.size > limit }

    suspend fun load(setup: SetupList): FederatedSearch.Results {
        require(hasMore)
        limit += PAGE_SIZE
        return fetch(setup, sources.toSet() - failures)
    }

    suspend fun retryFailed(setup: SetupList): FederatedSearch.Results {
        require(failures.isNotEmpty())
        return fetch(setup, failures.toSet())
    }

    private suspend fun fetch(setup: SetupList, requested: Set<FederatedSearch.Source>): FederatedSearch.Results {
        val response = FederatedSearch.search(term, sources, setup, limit) { source, query ->
            val cursor = cursors.getValue(source)
            val page = cursor.next
            if (source in requested && page != null && cursor.items.size < limit) {
                val result = lookup(source, query, page)
                require(result.next == null || result.next > page)
                result.hits.forEach { cursor.items.putIfAbsent(it.path.lowercase(), it) }
                cursor.next = result.next.takeIf { result.hits.isNotEmpty() }
            }
            cursor.items.values.toList()
        }
        failures.removeAll(requested)
        failures.addAll(response.failed)
        if (response.failed.isEmpty()) return response.copy(failed = failures.toList())
        val retained = FederatedSearch.search(term, sources, setup, limit) { source, _ ->
            cursors.getValue(source).items.values.toList()
        }
        return retained.copy(failed = failures.toList())
    }
}
