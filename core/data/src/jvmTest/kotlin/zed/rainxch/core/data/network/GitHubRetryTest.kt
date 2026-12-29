package zed.rainxch.core.data.network

import io.ktor.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GitHubRetryTest {
    @Test
    fun onlyReadsAreRetried() {
        assertTrue(retryableGitHubRequest(HttpMethod.Get))
        assertTrue(retryableGitHubRequest(HttpMethod.Head))
        for (method in listOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete)) {
            assertFalse(retryableGitHubRequest(method))
        }
    }
}
