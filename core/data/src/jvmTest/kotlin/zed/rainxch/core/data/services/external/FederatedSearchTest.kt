package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.FederatedSearch.Hit
import zed.rainxch.core.data.services.external.FederatedSearch.Source
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FederatedSearchTest {
    private val empty = SetupList.parse("")

    @Test
    fun keepsSameNamesSeparateUnlessLinked() = runBlocking {
        suspend fun query(links: SetupList) = FederatedSearch.search("editor", Source.entries, links) { _, _ ->
            listOf(Hit("org/editor"), Hit("ORG/Editor"))
        }
        assertEquals(3, query(empty).groups.size)
        val linked = query(SetupList.parse("Tools | github:org/editor | codeberg:org/editor"))
        assertEquals(listOf(2, 1), linked.groups.map { it.size })
        assertEquals("https://gitlab.com/org/editor", linked.groups.last().single().url)
    }

    @Test
    fun isolatesFailedSourceAndRanksExactNamesFirst() = runBlocking {
        val results = FederatedSearch.search(" editor ", listOf(Source.GITHUB, Source.CODEBERG), empty) { source, term ->
            assertEquals("editor", term)
            if (source == Source.CODEBERG) error("offline")
            listOf(Hit("org/editor-plus"), Hit("org/editor"), Hit("org/../evil"), Hit("user/tool?url=bad"))
        }
        assertEquals(listOf(Source.CODEBERG), results.failed)
        assertEquals(listOf("org/editor", "org/editor-plus"), results.groups.flatten().map { it.path })
    }

    @Test
    fun gitlabAcceptsPublicSubgroupsAndEncodesSearchTerm() = runBlocking {
        val json = """[{"path_with_namespace":"team/sub/tool","visibility":"public","description":"ok"},
            {"path_with_namespace":"other/tool","visibility":"private"},{"visibility":"public"}]"""
        val result = FederatedSearch.search("a&b", listOf(Source.GITLAB), empty) { _, _ -> GitLabProjects.parse(json) }
        assertEquals("https://gitlab.com/team/sub/tool", result.groups.single().single().url)
        val url = GitLabProjects.url("搜索 &visibility=private")
        assertEquals("搜索 &visibility=private", url.queryParameter("search"))
        assertEquals(listOf("public"), url.queryParameterValues("visibility"))
        assertTrue(result.failed.isEmpty())
    }

    @Test
    fun propagatesCancellationAndRejectsEmptyRequests() = runBlocking {
        assertFailsWith<CancellationException> {
            FederatedSearch.search("tool", Source.entries, empty) { _, _ -> throw CancellationException() }
        }
        assertFailsWith<IllegalArgumentException> {
            FederatedSearch.search(" ", Source.entries, empty) { _, _ -> error("unexpected") }
        }
        Unit
    }
}
