package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.WinGetBatch.State
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WinGetBatchTest {
    private val sources = (1..3).map { requireNotNull(WindowsSource.parse("winget:Vendor.Tool$it")) }
    private fun report(source: WindowsSource) = WinGetReview.Report(source.identifier, "1.0", "details", null)

    @Test
    fun rejectsAlternatesDuplicatesAndUnavailableRows() {
        val rows = sources.map { it.key to it }
        val catalog = sources.withIndex().associate { it.index to it.value }
        val indices = intArrayOf(0, 1)
        assertEquals(sources.take(2), WinGetBatch.selection(rows, indices, catalog))
        assertNull(WinGetBatch.selection(rows, indices, catalog - 1))
        assertNull(WinGetBatch.selection(rows, intArrayOf(0, 0), catalog))
        assertNull(WinGetBatch.selection(sources.map { "same" to it }, indices, catalog))
    }

    @Test
    fun cancellationStopsRemainingQueries() = runBlocking {
        val items = WinGetBatch.process(sources, { it == sources.first() }, {
            check(it == sources.first())
            report(it)
        }) { _, _ -> null }
        assertEquals(listOf(State.SKIPPED, State.CANCELLED, State.NOT_STARTED), items.map { it.state })
    }

    @Test
    fun stopsOnEveryUnconfirmedOutcome() = runBlocking {
        for (result in WinGetInstall.Result.entries) {
            val items = WinGetBatch.process(sources, { true }, { report(it) }) { _, _ -> result }
            assertEquals(if (result == WinGetInstall.Result.VERIFIED) 3 else 1, items.count { it.result != null })
        }
    }

    @Test
    fun separatesQueryFailureFromInstalledAndSkipped() = runBlocking {
        val items = WinGetBatch.process(sources, { true }, {
            when (it) {
                sources.first() -> error("offline")
                sources.last() -> report(it)
                else -> report(it).copy(installed = "1.0")
            }
        }) { _, _ -> null }
        assertEquals(listOf(State.QUERY_FAILED, State.PRESENT, State.SKIPPED), items.map { it.state })
    }
}
