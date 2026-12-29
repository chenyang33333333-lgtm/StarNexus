package zed.rainxch.githubstore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import zed.rainxch.auth.presentation.model.AuthError
import zed.rainxch.auth.presentation.model.AuthLoginState
import zed.rainxch.core.domain.model.account.github.GithubDeviceTokenSuccess
import kotlin.test.assertTrue
import zed.rainxch.auth.domain.repository.*
import zed.rainxch.auth.presentation.AuthenticationAction
import zed.rainxch.auth.presentation.AuthenticationViewModel
import zed.rainxch.core.domain.helpers.BrowserHelper
import zed.rainxch.core.domain.helpers.ClipboardHelper
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.model.account.github.GithubDeviceStart
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopBrowserLoginTest {
    private class Fixture {
        val saved = SavedStateHandle()
        var expiry = 60
        var failBrowser = false
        var blockStart = false
        var result: DevicePollResult = DevicePollResult.Pending
        val tokens = MutableStateFlow<String?>(null)
        val started = CompletableDeferred<Unit>()
        val logs = java.util.concurrent.CopyOnWriteArrayList<String>()
        val opened = CompletableDeferred<String>()
        val polled = CompletableDeferred<AuthPath>()
        var starts = 0
        val repository = object : AuthenticationRepository {
            override val accessTokenFlow = tokens
            override suspend fun startDeviceFlow(): DeviceFlowStart {
                starts++
                started.complete(Unit)
                if (blockStart) awaitCancellation()
                return DeviceFlowStart(
                    GithubDeviceStart("fake-device", "TEST-ONLY", "https://example.invalid", intervalSec = 1, expiresInSec = expiry),
                    AuthPath.Direct,
                )
            }
            override suspend fun pollDeviceTokenOnce(deviceCode: String, path: AuthPath): PollOutcome {
                polled.complete(path)
                return PollOutcome(result, path)
            }
            override suspend fun registerWebAuth() = error("不应调用中转服务")
            override suspend fun exchangeWebAuthHandoff(handoffId: String) = error("不应依赖回调")
            override suspend fun signInWithPat(token: String) = error("不应请求令牌输入")
            override suspend fun awaitDeviceToken(start: GithubDeviceStart) = error("应使用单次轮询")
        }
        val browser = object : BrowserHelper {
            override fun openUrl(url: String, onFailure: (String) -> Unit) {
                opened.complete(url)
                if (failBrowser) onFailure(url)
            }
        }
        val clipboard = object : ClipboardHelper {
            override fun copy(label: String, text: String) = error("不应覆盖剪贴板")
            override fun getText(): String? = null
        }
        val logger = object : KomiStoreLogger {
            override fun debug(message: String) { logs.add(message) }
            override fun info(message: String) { logs.add(message) }
            override fun warn(message: String) { logs.add(message) }
            override fun error(message: String, throwable: Throwable?) { logs.add(message) }
        }
        fun create() = AuthenticationViewModel(repository, browser, clipboard, logger, saved)
        var vm = create()
        suspend fun action(action: AuthenticationAction = AuthenticationAction.StartWebAuth) =
            withContext(Dispatchers.Main) { vm.onAction(action) }
        suspend fun waitFor(predicate: (AuthLoginState) -> Boolean) =
            vm.state.first { predicate(it.loginState) }
    }

    private fun scenario(block: suspend Fixture.() -> Unit) = runBlocking {
        val fixture = Fixture()
        try {
            withTimeout(10000) { fixture.block() }
            fixture.vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            assertTrue(fixture.logs.none { "TEST-ONLY" in it || "fake-device" in it || "sample-secret" in it })
        } finally {
            fixture.vm.viewModelScope.cancel()
        }
    }

    @Test
    fun cancelStartAndRetryWithBrowserFailure() = scenario {
        blockStart = true
        action()
        started.await()
        waitFor { it == AuthLoginState.Pending }
        action(AuthenticationAction.CancelLogin)
        waitFor { it == AuthLoginState.LoggedOut }
        blockStart = false
        failBrowser = true
        action()
        vm.state.first { it.info?.contains("https://github.com/login/device") == true }
        assertEquals(2, starts)
        action(AuthenticationAction.CancelLogin)
        waitFor { it == AuthLoginState.LoggedOut }
        assertTrue(saved.keys().isEmpty())
    }

    @Test
    fun denialCanRetryAndNavigateOnce() = scenario {
        result = DevicePollResult.Failed(AuthException.Denied())
        action()
        waitFor { it == AuthLoginState.Error(AuthError.Denied) }
        assertTrue(saved.keys().isEmpty())
        result = DevicePollResult.Success(GithubDeviceTokenSuccess("sample-secret", "bearer"))
        action()
        waitFor { it == AuthLoginState.LoggedIn }
        vm.events.first()
        tokens.value = "sample-secret"
        assertEquals(null, withTimeoutOrNull(250) { vm.events.first() })
    }

    @Test
    fun restoredPromptSurvivesInitialNullAndExpires() = scenario {
        expiry = 2
        action()
        opened.await()
        vm.viewModelScope.cancel()
        vm = create()
        waitFor { it is AuthLoginState.DevicePrompt }
        waitFor { it == AuthLoginState.Error(AuthError.CodeExpired) }
        assertTrue(saved.keys().isEmpty())
        assertEquals(1, starts)
    }

    @Test
    fun interruptedNetworkRetriesAndCancelStopsPolling() = scenario {
        result = DevicePollResult.Failed(AuthException.Unreachable(java.io.IOException("sample-secret")))
        action()
        opened.await()
        action(AuthenticationAction.PollNow)
        vm.state.first { it.pollIntervalSec > 0 }
        vm.state.first { it.info != null }
        result = DevicePollResult.Pending
        vm.state.first { it.info == null && !it.isPolling }
        action(AuthenticationAction.CancelLogin)
        waitFor { it == AuthLoginState.LoggedOut }
        assertTrue(saved.keys().isEmpty())
    }

    @Test
    fun repeatedNetworkFailuresEndWithRetry() = scenario {
        result = DevicePollResult.Failed(AuthException.Unreachable(java.io.IOException("sample-secret")))
        action()
        waitFor { it == AuthLoginState.Error(AuthError.Unreachable) }
        assertTrue(saved.keys().isEmpty())
    }

    @Test
    fun slowDownPersistsLongerIntervalAndBlocksEarlyChecks() = scenario {
        result = DevicePollResult.SlowDown
        action()
        vm.state.first { it.pollIntervalSec >= 6 }
        action(AuthenticationAction.PollNow)
        assertEquals(6, saved.get<Int>("auth_interval_sec"))
        action(AuthenticationAction.CancelLogin)
        assertTrue(saved.keys().isEmpty())
    }

    @Test
    fun storedSessionSkipsDeviceRequest() = scenario {
        tokens.value = "sample-secret"
        waitFor { it == AuthLoginState.LoggedIn }
        assertEquals(0, starts)
    }

    @Test
    fun opensOfficialPageOnceAndPollsWithoutCallback() = scenario {
        withContext(Dispatchers.Main) {
            repeat(2) { vm.onAction(AuthenticationAction.StartWebAuth) }
        }
        withTimeout(8000) {
            assertEquals("https://github.com/login/device?user_code=TEST-ONLY", opened.await())
            assertEquals(AuthPath.Direct, polled.await())
            assertEquals(1, starts)
        }
    }
}
