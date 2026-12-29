package zed.rainxch.feed.data.repository

import kotlinx.coroutines.*
import kotlin.test.*
import zed.rainxch.core.data.dto.BackendFeedResponse

class FeedFallbackTest {
    @Test
    fun slowBackendUsesLastGoodPageThenLiveRetryWins() = runBlocking {
        val saved = BackendFeedResponse(rotation = "previous")
        val live = BackendFeedResponse(rotation = "today")
        val offline = loadFeedWithFallback({ awaitCancellation() }, { saved }, 50)
        assertEquals(saved to true, offline.getOrThrow())
        val retry = loadFeedWithFallback({ Result.success(live) }, { error("无需回退") })
        assertEquals(live to false, retry.getOrThrow())
    }

    @Test
    fun emptyOrBrokenCachePreservesFailure() = runBlocking {
        val failure = IllegalStateException("offline")
        val error = loadFeedWithFallback({ throw failure }, { null }).exceptionOrNull()
        assertIs<IllegalStateException>(error)
        assertEquals(failure.message, error.message)
        assertSame(failure, loadFeedWithFallback({ Result.failure(failure) }, { error("损坏") }).exceptionOrNull())
    }

    @Test
    fun cancellationDoesNotStartFallback() = runBlocking {
        var read = false
        assertFailsWith<CancellationException> {
            loadFeedWithFallback({ throw CancellationException() }, { read = true; null })
        }
        assertFalse(read)
    }
}