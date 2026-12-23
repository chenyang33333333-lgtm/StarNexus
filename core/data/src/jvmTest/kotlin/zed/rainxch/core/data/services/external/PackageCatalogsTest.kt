package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.FederatedSearch.Hit
import zed.rainxch.core.data.services.external.FederatedSearch.Source
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PackageCatalogsTest {
    @Test
    fun onlyReadsVersionFromMainManifest() {
        val source = requireNotNull(WindowsSource.parse("scoop:main/editor"))
        assertEquals("https://raw.githubusercontent.com/ScoopInstaller/Main/master/bucket/editor.json", PackageCatalogs.manifestUrl(source))
        val other = requireNotNull(WindowsSource.parse("scoop:other/editor"))
        assertFailsWith<IllegalArgumentException> { PackageCatalogs.manifestUrl(other) }
        assertEquals("2.1", PackageCatalogs.manifestVersion("""{"version":"2.1","installer":{"script":"ignored"}}"""))
        for (body in listOf("{}", """{"version":3}""", """{"version":"bad\\nvalue"}""")) {
            assertFailsWith<IllegalArgumentException> { PackageCatalogs.manifestVersion(body) }
        }
    }

    @Test
    fun parsesWinGetIdentifiersWithoutExecutingShellCommands() {
        val output = "Name Id Version Source\n-----------------------\nPower Toys Microsoft.PowerToys 1.0 winget\nOther Other.Id 2.1"
        val result = PackageCatalogs.parseWinGet(output, "power")
        assertEquals("Microsoft.PowerToys", result.single().path)
        assertEquals("a & b", PackageCatalogs.arguments("a & b")[2])
        assertFailsWith<IllegalArgumentException> { PackageCatalogs.arguments("--source") }
        assertFailsWith<IllegalArgumentException> { PackageCatalogs.parseWinGet("bad output", "x") }
        assertFailsWith<IllegalArgumentException> { PackageCatalogs.parseWinGet("Name Id Version\n-----\nTool Org.To… 2.0", "Org") }
    }

    @Test
    fun scoopOnlyIncludesMatchingMainManifests() {
        val tree = """{"truncated":false,"tree":[
            {"type":"blob","path":"bucket/git-lfs.json"},{"type":"blob","path":"bucket/git.json"},
            {"type":"blob","path":"docs/git.json"},{"type":"blob","path":"bucket/../git.json"},
            {"type":"blob","path":"bucket/test.json"},{"type":"tree","path":"bucket/git-data.json"}]}"""
        assertEquals(listOf("main/git", "main/git-lfs"), PackageCatalogs.parseScoop(tree, "Git").map { it.path })
        assertFailsWith<IllegalArgumentException> { PackageCatalogs.parseScoop(tree.replace("false", "true"), "Git") }
    }

    @Test
    fun configuredHostsHaveSeparateIdentities() = runBlocking {
        val configured = Source.configured(setOf("CODEBERG.org", "one.example", "two.example", "https://bad", "bad/path", "a@b.example"))
        assertEquals(listOf("one.example", "two.example"), configured.takeLast(2).map { it.host })
        assertEquals(7, configured.size)
        val result = FederatedSearch.search("git", configured.takeLast(2), SetupList.parse("")) { _, _ ->
            listOf(Hit("org/git"))
        }
        assertEquals(2, result.groups.size)
        assertEquals("https://one.example/org/git", result.groups.first().single().url)
    }

    @Test
    fun groupsOnlyKnownPackageAliases() = runBlocking {
        val setup = SetupList.parse("Git | github:git/git | winget:Git.Git | scoop:main/git")
        val result = FederatedSearch.search("git", listOf(Source.GITHUB, Source.WINGET, Source.SCOOP), setup) { source, _ ->
            when (source) {
                Source.WINGET -> listOf(Hit("Git.Git"), Hit("../invalid"))
                Source.SCOOP -> listOf(Hit("main/git"), Hit("other/git"))
                else -> listOf(Hit("git/git"))
            }
        }
        val urls = result.groups.single().map { it.url }
        assertEquals(3, urls.size)
        assertTrue(urls[1].endsWith("/manifests/g/Git/Git"))
        assertTrue(urls[2].endsWith("/bucket/git.json"))
    }
}
