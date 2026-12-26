package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MAX_BATCH = 20

object WinGetBatch {
    data class Item(
        val source: WindowsSource,
        val state: State,
        val report: WinGetReview.Report? = null,
        val result: WinGetInstall.Result? = null,
    )

    enum class State { NOT_STARTED, CANCELLED, QUERY_FAILED, PRESENT, SKIPPED, ATTEMPTED }

    fun selection(
        rows: List<Pair<String, WindowsSource>>,
        indices: IntArray,
        catalog: Map<Int, WindowsSource>,
    ): List<WindowsSource>? {
        if (indices.size !in 1..MAX_BATCH) return null
        val seen = mutableSetOf<String>()
        val ids = mutableSetOf<String>()
        val picked =
            indices.asIterable().mapNotNull { index ->
                val (row, source) = rows.getOrNull(index) ?: return@mapNotNull null
                val bound = source.provider == "winget" && catalog[index]?.identity == source.identity
                val fresh = seen.add(row) && ids.add(source.identity)
                source.takeIf { bound && fresh }
            }
        return picked.takeIf { it.size == indices.size }
    }

    suspend fun process(
        sources: List<WindowsSource>,
        consent: suspend (WindowsSource) -> Boolean,
        query: suspend (WindowsSource) -> WinGetReview.Report = WinGetReview::review,
        show: suspend (WindowsSource, WinGetReview.Report) -> WinGetInstall.Result?,
    ): List<Item> {
        require(sources.size in 1..MAX_BATCH && sources.all { it.provider == "winget" })
        require(sources.distinctBy { it.identity }.size == sources.size)
        var stop = false
        return sources.map { source ->
            currentCoroutineContext().ensureActive()
            if (stop) return@map Item(source, State.NOT_STARTED)
            if (!consent(source)) {
                stop = true
                return@map Item(source, State.CANCELLED)
            }
            val report = try {
                query(source).also { require(it.id == source.identifier) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@map Item(source, State.QUERY_FAILED)
            }
            val result = show(source, report)
            when {
                report.installed != null -> Item(source, State.PRESENT, report)
                result == null -> Item(source, State.SKIPPED, report)
                else -> {
                    stop = result != WinGetInstall.Result.VERIFIED
                    Item(source, State.ATTEMPTED, report, result)
                }
            }
        }
    }
}
