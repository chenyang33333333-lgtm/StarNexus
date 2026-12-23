package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.model.system.SystemArchitecture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GitLabReleaseTest {
    private val project = FederatedSearch.Project(FederatedSearch.Source.GITLAB, "team/sub/tool", "")
    private val release = """[{"tag_name":"v2.0","assets":{"links":[
        {"url":"https://example.org/tool-x64.msi?key=sample"},
        {"url":"https://example.org/tool-x64.msi"},
        {"url":"https://example.org/tool-arm64.exe"},
        {"url":"https://example.org/tool-win-x64-portable.zip"},
        {"url":"https://example.org/tool.zip"},
        {"url":"https://example.org/file%2Fbad.exe"},
        {"url":"https://user@example.org/tool.exe"},
        {"url":"http://example.org/setup.exe"}
    ]}}]"""

    @Test
    fun encodesSubgroupsAndRejectsOtherHosts() {
        assertEquals(
            "https://gitlab.com/api/v4/projects/team%2Fsub%2Ftool/releases?per_page=10",
            GitLabProjects.releaseUrl(project).toString(),
        )
        assertFailsWith<IllegalArgumentException> { GitLabProjects.releaseUrl(project.copy(path = "org/../tool")) }
        assertFailsWith<IllegalArgumentException> { GitLabProjects.releaseUrl(project.copy(source = FederatedSearch.Source.GITHUB)) }
    }

    @Test
    fun ignoresUpcomingReleases() {
        val future = """{"upcoming_release":true,"tag_name":"v9.0"}"""
        val combined = "[$future," + release.drop(1)
        assertEquals("v2.0", GitLabProjects.parseRelease(combined, SystemArchitecture.X86_64)?.tag)
        assertNull(GitLabProjects.parseRelease("[$future]", SystemArchitecture.X86_64))
    }

    @Test
    fun exposesOnlyMatchingFileNamesAndHosts() {
        val result = requireNotNull(GitLabProjects.parseRelease(release, SystemArchitecture.X86_64))
        assertEquals("v2.0", result.tag)
        assertEquals(listOf("example.org  |  tool-x64.msi", "example.org  |  tool-win-x64-portable.zip"), result.candidates)
    }

    @Test
    fun distinguishesMissingReleaseAndUnknownArchitecture() {
        assertNull(GitLabProjects.parseRelease("[]", SystemArchitecture.X86_64))
        assertTrue(requireNotNull(GitLabProjects.parseRelease(release, SystemArchitecture.UNKNOWN)).candidates.isEmpty())
    }
}
