package zed.rainxch.githubstore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import zed.rainxch.auth.domain.repository.*
import zed.rainxch.auth.presentation.*
import zed.rainxch.auth.presentation.model.AuthError
import zed.rainxch.auth.presentation.model.AuthLoginState
import zed.rainxch.core.domain.helpers.*
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.model.account.github.GithubDeviceStart
import zed.rainxch.core.domain.model.account.github.GithubDeviceTokenSuccess
import kotlin.test.*

class DesktopLoginTest {
    private class Login(val result: DevicePollResult, val expiry: Int = 30) :
        AuthenticationRepository, BrowserHelper, ClipboardHelper, KomiStoreLogger {
        val opened = java.util.concurrent.CopyOnWriteArrayList<String>()
        override val accessTokenFlow = emptyFlow<String?>()
        override suspend fun startDeviceFlow() = DeviceFlowStart(
            GithubDeviceStart("sample-device", "TEST-CODE", "https://github.com/login/device",
                intervalSec = 1, expiresInSec = expiry), AuthPath.Direct,
        )
        override suspend fun pollDeviceTokenOnce(deviceCode: String, path: AuthPath) = PollOutcome(result, path)
        override suspend fun awaitDeviceToken(start: GithubDeviceStart): Nothing = kotlin.error("unexpected")
        override suspend fun signInWithPat(token: String): Nothing = kotlin.error("unexpected")
        override suspend fun registerWebAuth(): Nothing = kotlin.error("unexpected")
        override suspend fun exchangeWebAuthHandoff(handoffId: String): Nothing = kotlin.error("unexpected")
        override fun openUrl(url: String, onFailure: (String) -> Unit) {
            opened.add(url)
            onFailure("sample")
        }
        override fun copy(label: String, text: String) = Unit
        override fun getText(): String? = null
        override fun debug(message: String) {
            check(listOf("TEST-CODE", "sample-device", "sample-token").none { it in message })
        }
        override fun info(message: String) = debug(message)
        override fun warn(message: String) = debug(message)
        override fun error(message: String, throwable: Throwable?) = debug(message)
    }

    private fun exercise(login: Login, saved: SavedStateHandle? = null, test: suspend (AuthenticationViewModel) -> Unit) = runBlocking {
        withTimeout(12000) {
            withContext(Dispatchers.Main) {
                val model = AuthenticationViewModel(login, login, login, login, saved ?: SavedStateHandle())
                val observer = launch { model.state.collect() }
                try {
                    if (saved == null || saved.keys().isEmpty()) model.onAction(AuthenticationAction.StartWebAuth)
                    test(model)
                } finally {
                    observer.cancel()
                    model.viewModelScope.cancel()
                }
            }
        }
    }

    @Test
    fun cancelledPromptCannotReopenBrowser() {
        val login = Login(DevicePollResult.Pending)
        exercise(login) { model ->
            val state = model.state.first { it.info?.contains("github.com/login/device") == true }
            val prompt = assertIs<AuthLoginState.DevicePrompt>(state.loginState)
            model.onAction(AuthenticationAction.CancelLogin)
            model.state.first { it.loginState == AuthLoginState.LoggedOut }
            model.onAction(AuthenticationAction.OpenGitHub(prompt.start))
            delay(100)
            assertEquals(1, login.opened.size)
        }
    }

    @Test
    fun approvalAndDenialSettle() {
        val token = GithubDeviceTokenSuccess("sample-token", "bearer")
        exercise(Login(DevicePollResult.Success(token))) { model ->
            model.state.first { it.loginState == AuthLoginState.LoggedIn }
        }
        exercise(Login(DevicePollResult.Failed(AuthException.Denied()))) { model ->
            model.state.first { it.loginState == AuthLoginState.Error(AuthError.Denied) && !it.isPolling }
        }
    }

    @Test
    fun recreationResumesPromptWithoutReopeningBrowser() {
        val login = Login(DevicePollResult.Pending)
        val saved = SavedStateHandle()
        exercise(login, saved) { model ->
            model.state.first { it.info != null && it.loginState is AuthLoginState.DevicePrompt }
        }
        assertTrue(saved.keys().isNotEmpty())
        exercise(login, saved) { model ->
            model.state.first { it.loginState is AuthLoginState.DevicePrompt }
            model.onAction(AuthenticationAction.CancelLogin)
            assertTrue(saved.keys().isEmpty())
        }
        assertEquals(1, login.opened.size)
    }

    @Test
    fun expiresWithoutPolling() {
        exercise(Login(DevicePollResult.Pending, 1)) { model ->
            model.state.first { it.loginState == AuthLoginState.Error(AuthError.CodeExpired) && !it.isPolling }
        }
    }
}
