package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.FederatedSearch.Hit
import zed.rainxch.core.data.services.external.FederatedSearch.Source
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SearchSessionTest {
    private val setup = SetupList.parse("")

    @Test
    fun retriesOnlyTheFailedPage() = runBlocking {
        val calls = mutableListOf<Pair<Source, Int>>()
        val session = SearchSession("editor", listOf(Source.GITHUB, Source.CODEBERG)) { source, _, page ->
            calls.add(source to page)
            if (source == Source.CODEBERG && page == 2 && calls.count { it == (source to page) } == 1) error("offline")
            SearchSession.Page(listOf(Hit("org/editor-$page")), if (page == 1) 2 else null)
        }
        session.load(setup)
        assertEquals(3, session.load(setup).groups.size)
        assertFalse(session.hasMore)
        val result = session.retryFailed(setup)
        assertEquals(emptyList(), result.failed)
        assertEquals(4, result.groups.size)
        assertEquals(5, calls.size)
        assertEquals(Source.CODEBERG to 2, calls.last())
    }

    @Test
    fun retainsEarlierPagesAndFailures() = runBlocking {
        val session = SearchSession("editor", listOf(Source.GITHUB, Source.CODEBERG)) { source, _, page ->
            if (source == Source.CODEBERG && page > 1) error("offline")
            SearchSession.Page((1..30).map { Hit("org/editor-$page-$it") }, if (page < 3) page + 1 else null)
        }
        assertEquals(60, session.load(setup).groups.size)
        assertEquals(90, session.load(setup).groups.size)
        val last = session.load(setup)
        assertEquals(120, last.groups.size)
        assertEquals(listOf(Source.CODEBERG), last.failed)
        assertFalse(session.hasMore)
    }

    @Test
    fun followsCursorAndStopsOnEmptyPage() = runBlocking {
        val session = SearchSession("tool", listOf(Source.GITHUB)) { _, _, page ->
            if (page == 1) SearchSession.Page(listOf(Hit("org/tool")), 5)
            else SearchSession.Page(emptyList(), page + 1).also { assertEquals(5, page) }
        }
        session.load(setup)
        assertEquals(1, session.load(setup).groups.size)
        assertFalse(session.hasMore)
    }
}
