package zed.rainxch.core.presentation.model

import kotlin.test.*

class RepositoryShareTest {
    @Test
    fun keepsOriginalHostWithoutQueryOrCredentials() {
        for (host in listOf("github.com", "codeberg.org", "forge.example:8443")) {
            val page = "https://$host/owner/project"
            assertEquals(page, repositoryShareUrl("$page?ref=example#section"))
        }
        for (invalid in listOf("https://user@example.com/a/b", "https:///x", "file:///local", "")) {
            assertFailsWith<IllegalArgumentException> { repositoryShareUrl(invalid) }
        }
    }
}
