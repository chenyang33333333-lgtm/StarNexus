package zed.rainxch.auth.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.auth.domain.repository.AuthPath
import zed.rainxch.auth.domain.repository.AuthenticationRepository
import zed.rainxch.auth.domain.repository.DevicePollResult
import zed.rainxch.auth.presentation.mapper.toAuthError
import zed.rainxch.auth.presentation.mapper.toPatError
import zed.rainxch.auth.presentation.mapper.toUi
import zed.rainxch.auth.presentation.model.AuthError
import zed.rainxch.auth.presentation.model.AuthLoginState
import zed.rainxch.auth.presentation.model.GithubDeviceStartUi
import zed.rainxch.auth.presentation.model.PatError
import zed.rainxch.core.domain.helpers.BrowserHelper
import zed.rainxch.core.domain.helpers.ClipboardHelper
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.githubstore.core.presentation.res.*
import java.net.URLEncoder
import zed.rainxch.core.domain.isDesktop
import kotlin.time.Duration.Companion.milliseconds

class AuthenticationViewModel(
    private val authenticationRepository: AuthenticationRepository,
    private val browserHelper: BrowserHelper,
    private val clipboardHelper: ClipboardHelper,

    private val logger: KomiStoreLogger,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var hasLoadedInitialData = false
    private var startJob: Job? = null
    private var browserJob: Job? = null
    private var countdownJob: Job? = null
    private var pollingJob: Job? = null
    private var patSubmissionJob: Job? = null
    private var webAuthWatchdogJob: Job? = null
    private var pollingIntervalMs: Long = DEFAULT_POLL_INTERVAL_SEC * 1000L
    private var authPath: AuthPath = AuthPath.Backend

    private var networkFailures = 0
    private var lastPollStartedAtMs: Long = 0L

    private val _state: MutableStateFlow<AuthenticationState> =
        MutableStateFlow(AuthenticationState())

    private val _events = Channel<AuthenticationEvents>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val state =
        _state
            .onStart {
                if (!hasLoadedInitialData) {
                    restoreFromSavedState()
                    viewModelScope.launch {
                        authenticationRepository.accessTokenFlow.collect { token ->
                            if (token.isNullOrBlank()) {
                                if (_state.value.loginState == AuthLoginState.LoggedIn) resetLogin()
                            } else if (!_state.value.isPatSubmitting && _state.value.loginState == AuthLoginState.LoggedOut) {
                                finishLogin()
                            }
                        }
                    }

                    observeAuthDeepLinks()
                    hasLoadedInitialData = true
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = AuthenticationState(),
            )

    private fun resetLogin() {
        webAuthWatchdogJob?.cancel()
        patSubmissionJob?.cancel()
        startJob?.cancel()
        browserJob?.cancel()
        countdownJob?.cancel()
        pollingJob?.cancel()
        networkFailures = 0
        lastPollStartedAtMs = 0
        clearSavedState()
        _state.update { AuthenticationState() }
    }

    private fun finishLogin() {
        if (_state.value.loginState == AuthLoginState.LoggedIn) return
        resetLogin()
        _state.update { it.copy(loginState = AuthLoginState.LoggedIn) }
        _events.trySend(AuthenticationEvents.OnNavigateToMain)
    }

    fun onAction(action: AuthenticationAction) {
        when (action) {
            AuthenticationAction.CancelLogin -> resetLogin()
            is AuthenticationAction.StartLogin -> {
                startLogin()
            }

            is AuthenticationAction.CopyCode -> {
                copyCode(action.start)
            }

            is AuthenticationAction.OpenGitHub -> {
                openGitHub(action.start)
            }

            AuthenticationAction.MarkLoggedIn -> {
                _state.update { it.copy(loginState = AuthLoginState.LoggedIn) }
            }

            AuthenticationAction.MarkLoggedOut -> {
                _state.update { it.copy(loginState = AuthLoginState.LoggedOut) }
            }

            is AuthenticationAction.OnInfo -> {
                _state.update {
                    it.copy(
                        info = action.message,
                    )
                }
            }

            AuthenticationAction.SkipLogin -> {
                resetLogin()
                _events.trySend(AuthenticationEvents.OnNavigateToMain)
            }

            AuthenticationAction.PollNow -> {
                forcePollNow()
            }

            AuthenticationAction.OnResumed -> {
                tryPollIfReady()
            }

            AuthenticationAction.OpenPatSheet -> {
                _state.update {
                    it.copy(
                        isPatSheetVisible = true,
                        patInput = "",
                        patError = null,
                    )
                }
            }

            AuthenticationAction.DismissPatSheet -> {
                patSubmissionJob?.cancel()
                patSubmissionJob = null
                _state.update {
                    it.copy(
                        isPatSheetVisible = false,
                        patInput = "",
                        patError = null,
                        isPatSubmitting = false,
                    )
                }
            }

            is AuthenticationAction.OnPatInputChanged -> {
                _state.update {
                    it.copy(patInput = action.input, patError = null)
                }
            }

            AuthenticationAction.SubmitPat -> {
                submitPat()
            }

            AuthenticationAction.OpenPatSettingsPage -> {
                openPatSettingsPage()
            }

            AuthenticationAction.StartWebAuth -> {
                if (isDesktop()) startLogin(openBrowser = true) else startWebAuth()
            }

            is AuthenticationAction.ConsumeAuthHandoff -> {
                consumeAuthHandoff(action.handoffId, action.state)
            }

            is AuthenticationAction.ConsumeAuthError -> {
                consumeAuthError(action.reason, action.state)
            }

            AuthenticationAction.OpenAdvancedAuth -> {
                _state.update { it.copy(isAdvancedAuthVisible = true) }
            }

            AuthenticationAction.DismissAdvancedAuth -> {
                _state.update { it.copy(isAdvancedAuthVisible = false) }
            }
        }
    }

    private fun submitPat() {
        if (_state.value.isPatSubmitting) return
        val input = _state.value.patInput.trim()
        if (input.isEmpty()) {
            _state.update { it.copy(patError = PatError.Empty) }
            return
        }

        patSubmissionJob?.cancel()
        patSubmissionJob =
            viewModelScope
                .launch {
                    _state.update { it.copy(isPatSubmitting = true, patError = null) }
                    val result = authenticationRepository.signInWithPat(input)
                    ensureActive()
                    result
                        .onSuccess {
                            _state.update {
                                it.copy(
                                    isPatSheetVisible = false,
                                    patInput = "",
                                    patError = null,
                                    isPatSubmitting = false,
                                    loginState = AuthLoginState.LoggedIn,
                                )
                            }
                            _events.trySend(AuthenticationEvents.OnNavigateToMain)
                        }.onFailure { t ->
                            logger.debug("PAT sign-in failed: ${t::class.simpleName}")
                            _state.update {
                                it.copy(
                                    isPatSubmitting = false,
                                    patError = t.toPatError(),
                                )
                            }
                        }
                }
    }

    private fun observeAuthDeepLinks() {
        viewModelScope.launch {
            AuthDeepLinkBus.events.collect { event ->
                when (event) {
                    is AuthDeepLinkEvent.Handoff -> {
                        consumeAuthHandoff(event.handoffId, event.state)
                        AuthDeepLinkBus.resetReplay()
                    }

                    is AuthDeepLinkEvent.Error -> {
                        consumeAuthError(event.reason, event.state)
                        AuthDeepLinkBus.resetReplay()
                    }
                }
            }
        }
    }

    private fun startWebAuth() {
        if (_state.value.isWebAuthInFlight || _state.value.loginState == AuthLoginState.Pending) return
        resetLogin()
        startJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isWebAuthInFlight = true,
                    loginState = AuthLoginState.Pending,
                )
            }
            val result = authenticationRepository.registerWebAuth()
            ensureActive()
            result
                .onSuccess { registration ->
                    savedStateHandle[KEY_WEB_AUTH_STATE] = registration.state
                    browserHelper.openUrl(registration.authUrl) {
                        if (!isActive || savedStateHandle.get<String>(KEY_WEB_AUTH_STATE) != registration.state) return@openUrl
                        logger.warn("无法打开授权页")
                        webAuthWatchdogJob?.cancel()
                        savedStateHandle.remove<String>(KEY_WEB_AUTH_STATE)
                        _state.update {
                            it.copy(
                                isWebAuthInFlight = false,
                                loginState = AuthLoginState.Error(AuthError.BrowserUnavailable),
                            )
                        }
                    }
                    _state.update { it.copy(isWebAuthInFlight = false) }
                    if (savedStateHandle.get<String>(KEY_WEB_AUTH_STATE) == registration.state) startWebAuthWatchdog()
                }.onFailure { error ->
                    val rootClass = error::class.simpleName ?: "Throwable"

                    logger.error(
                        "registerWebAuth failed. class=$rootClass",
                    )
                    _state.update {
                        it.copy(
                            isWebAuthInFlight = false,
                            loginState = AuthLoginState.Error(error.toAuthError()),
                        )
                    }
                }
        }
    }

    private fun consumeAuthHandoff(
        handoffId: String,
        state: String,
    ) {
        val expected = savedStateHandle.get<String>(KEY_WEB_AUTH_STATE)

        if (expected == null) {
            logger.debug("Ignoring web-auth handoff with no pending session")
            return
        }
        if (expected != state) {
            logger.warn(
                "Web-auth handoff state mismatch. state 不匹配",
            )
            return
        }
        webAuthWatchdogJob?.cancel()
        savedStateHandle.remove<String>(KEY_WEB_AUTH_STATE)

        startJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isWebAuthInFlight = true,
                    loginState = AuthLoginState.Pending,
                )
            }
            val result = authenticationRepository.exchangeWebAuthHandoff(handoffId)
            ensureActive()
            result
                .onSuccess {
                    _state.update {
                        it.copy(
                            isWebAuthInFlight = false,
                            loginState = AuthLoginState.LoggedIn,
                        )
                    }
                    _events.trySend(AuthenticationEvents.OnNavigateToMain)
                }.onFailure { error ->
                    val rootClass = error::class.simpleName ?: "Throwable"

                    logger.error(
                        "exchangeWebAuthHandoff failed. class=$rootClass",
                    )
                    _state.update {
                        it.copy(
                            isWebAuthInFlight = false,
                            loginState = AuthLoginState.Error(error.toAuthError()),
                        )
                    }
                }
        }
    }

    private fun consumeAuthError(
        reason: String,
        state: String,
    ) {
        val expected = savedStateHandle.get<String>(KEY_WEB_AUTH_STATE)
        if (expected == null) {
            logger.debug("Ignoring web-auth error with no pending session")
            return
        }
        if (expected != state) {
            logger.warn(
                "Web-auth error state mismatch (ignored). " +
                    "state 不匹配",
            )
            return
        }
        webAuthWatchdogJob?.cancel()
        savedStateHandle.remove<String>(KEY_WEB_AUTH_STATE)
        logger.warn("网页授权返回错误")
        _state.update {
            it.copy(
                isWebAuthInFlight = false,
                loginState = AuthLoginState.Error(AuthError.Unknown),
            )
        }
    }

    private fun startWebAuthWatchdog() {
        webAuthWatchdogJob?.cancel()
        webAuthWatchdogJob =
            viewModelScope.launch {
                delay(WEB_AUTH_TIMEOUT_MS.milliseconds)
                if (savedStateHandle.get<String>(KEY_WEB_AUTH_STATE) == null) return@launch
                if (_state.value.loginState !is AuthLoginState.Pending) return@launch
                savedStateHandle.remove<String>(KEY_WEB_AUTH_STATE)
                logger.warn("Web-auth timed out waiting for callback")
                _state.update {
                    it.copy(
                        isWebAuthInFlight = false,
                        loginState = AuthLoginState.Error(AuthError.Unknown),
                    )
                }
            }
    }

    private fun openPatSettingsPage() {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            try {
                browserHelper.openUrl(PAT_SETTINGS_URL)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.debug("Failed to open PAT settings page: ${e::class.simpleName}")
            }
        }
    }

    private fun devicePrompt(
        start: GithubDeviceStartUi,
        remainingSeconds: Int,
    ): AuthLoginState.DevicePrompt {
        val total = start.expiresInSec.coerceAtLeast(1)
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        return AuthLoginState.DevicePrompt(
            start = start,
            remainingSeconds = remainingSeconds,
            progressFraction = (remainingSeconds.toFloat() / total).coerceIn(0f, 1f),
            formattedTimer = "%02d:%02d".format(minutes, seconds),
            isUrgent = remainingSeconds in 1 until 60,
        )
    }

    private fun startCountdown(remainingSeconds: Int) {
        countdownJob?.cancel()
        countdownJob =
            viewModelScope.launch {
                val started = kotlin.time.TimeSource.Monotonic.markNow()
                var remaining = remainingSeconds
                while (remaining > 0) {
                    _state.update { currentState ->
                        val loginState = currentState.loginState
                        if (loginState is AuthLoginState.DevicePrompt) {
                            currentState.copy(
                                loginState = devicePrompt(loginState.start, remaining),
                                pollIntervalSec = (currentState.pollIntervalSec - 1).coerceAtLeast(0),
                            )
                        } else {
                            return@launch
                        }
                    }
                    delay(1000L.milliseconds)
                    remaining = remainingSeconds - started.elapsedNow().inWholeSeconds.toInt()
                }

                pollingJob?.cancel()
                clearSavedState()
                browserJob?.cancel()
                _state.update { it.copy(loginState = AuthLoginState.Error(AuthError.CodeExpired), isPolling = false) }
            }
    }

    private fun tryPollIfReady() {
        val loginState = _state.value.loginState
        if (loginState !is AuthLoginState.DevicePrompt) return
        if (_state.value.isPolling) return

        if (pollingJob?.isActive == true) return

        logger.debug("Resume poll: background loop was dead, restarting")
        startPolling(loginState.start.deviceCode, resetInterval = false)
    }

    private fun forcePollNow() {
        val loginState = _state.value.loginState
        if (loginState !is AuthLoginState.DevicePrompt) return
        val deviceCode = loginState.start.deviceCode

        val sinceLast = System.currentTimeMillis() - lastPollStartedAtMs
        if (_state.value.isPolling || sinceLast < pollingIntervalMs) {
            if (!_state.value.isPolling) {
                val waitSeconds = ((pollingIntervalMs - sinceLast + 999) / 1000).coerceAtLeast(1).toInt()
                _state.update { it.copy(pollIntervalSec = waitSeconds) }
            }
            return
        }

        logger.debug("Manual poll requested (pollingJobActive=${pollingJob?.isActive})")

        startPolling(deviceCode, resetInterval = false, immediate = true)
    }

    private fun startLogin(openBrowser: Boolean = false) {
        if (_state.value.loginState is AuthLoginState.Pending || _state.value.loginState is AuthLoginState.DevicePrompt) return
        resetLogin()
        _state.update { it.copy(loginState = AuthLoginState.Pending) }
        startJob = viewModelScope.launch {
            try {
                val flowStart =
                    withContext(Dispatchers.IO) {
                        authenticationRepository.startDeviceFlow()
                    }

                ensureActive()
                val start = flowStart.start
                require(start.deviceCode.isNotBlank() && start.userCode.isNotBlank() && start.expiresInSec > 0)
                authPath = flowStart.path
                logger.debug("Device flow started via path=$authPath")

                val startUi = start.toUi()

                withContext(Dispatchers.Main.immediate) {
                    _state.update {
                        it.copy(
                            loginState = devicePrompt(startUi, start.expiresInSec),
                            copied = false,
                        )
                    }

                    saveToSavedState(start.deviceCode, startUi, authPath)
                    startCountdown(start.expiresInSec)
                    startPolling(start.deviceCode)
                    if (openBrowser) {
                        openGitHub(startUi)
                        return@withContext
                    }

                    try {
                        clipboardHelper.copy(
                            label = getString(Res.string.enter_code_on_github),
                            text = start.userCode.filter { it.isLetterOrDigit() },
                        )
                        _state.update { it.copy(copied = true) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logger.debug("Failed to copy to clipboard: ${e::class.simpleName}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                ensureActive()
                countdownJob?.cancel()
                pollingJob?.cancel()
                clearSavedState()
                logger.warn("Device authorization failed: ${t::class.simpleName}")
                withContext(Dispatchers.Main.immediate) {
                    _state.update { it.copy(loginState = AuthLoginState.Error(t.toAuthError())) }
                }
            }
        }
    }

    private fun startPolling(
        deviceCode: String,
        resetInterval: Boolean = true,
        immediate: Boolean = false,
    ) {
        pollingJob?.cancel()
        if (resetInterval) {
            val loginState = _state.value.loginState
            val intervalSec =
                (loginState as? AuthLoginState.DevicePrompt)?.start?.intervalSec
                    ?: DEFAULT_POLL_INTERVAL_SEC

            pollingIntervalMs = intervalSec.coerceAtLeast(1) * 1000L + 1000L
            lastPollStartedAtMs = System.currentTimeMillis()
        }
        pollingJob =
            viewModelScope.launch {
                if (immediate) doPoll(deviceCode)
                while (isActive) {
                    delay(pollingIntervalMs.milliseconds)
                    doPoll(deviceCode)
                }
            }
    }


    private suspend fun doPoll(deviceCode: String) {
        lastPollStartedAtMs = System.currentTimeMillis()
        _state.update { it.copy(isPolling = true, pollIntervalSec = 0) }
        try {
            logger.debug("Polling device token (interval=${pollingIntervalMs}ms, path=$authPath)")
            val outcome = withTimeoutOrNull(15_000L) {
                withContext(Dispatchers.IO) {
                    authenticationRepository.pollDeviceTokenOnce(deviceCode, authPath)
                }
            } ?: throw java.util.concurrent.TimeoutException()
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (outcome.path != authPath) {
                val isLegalEscalation =
                    authPath == AuthPath.Backend && outcome.path == AuthPath.Direct
                if (isLegalEscalation) {
                    logger.debug("Auth path escalated from $authPath to ${outcome.path}")
                    authPath = outcome.path
                    savedStateHandle[KEY_AUTH_PATH] = authPath.name
                } else {
                    logger.warn(
                        "Refusing invalid auth path transition $authPath → ${outcome.path}",
                    )
                }
            }

            when (val result = outcome.result) {
                is DevicePollResult.Success -> {
                    finishLogin()
                }

                is DevicePollResult.Pending -> {
                    networkFailures = 0
                    logger.debug("Poll result: still pending")
                    val networkHint = getString(Res.string.auth_error_unreachable)
                    _state.update { it.copy(isPolling = false, pollIntervalSec = 0, info = it.info?.takeUnless { msg -> msg == networkHint }) }
                }

                is DevicePollResult.SlowDown -> {
                    networkFailures = 0
                    pollingIntervalMs += 5000L
                    savedStateHandle[KEY_INTERVAL_SEC] = (pollingIntervalMs / 1000L - 1).toInt()
                    _state.update {
                        it.copy(
                            isPolling = false,
                            pollIntervalSec = (pollingIntervalMs / 1000).toInt(),
                        )
                    }
                }

                is DevicePollResult.Failed -> {
                    if (result.error is zed.rainxch.auth.domain.repository.AuthException.Unreachable) {
                        onPollNetworkFailure()
                        return
                    }
                    browserJob?.cancel()
                    logger.debug("授权未完成：${result.error::class.simpleName}")
                    pollingJob?.cancel()
                    countdownJob?.cancel()
                    clearSavedState()
                    _state.update {
                        it.copy(
                            loginState = AuthLoginState.Error(result.error.toAuthError()),
                            isPolling = false,
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            _state.update { it.copy(isPolling = false) }
            logger.debug("授权查询失败：${t::class.simpleName}")
            onPollNetworkFailure()
        }
    }

    private suspend fun onPollNetworkFailure() {
        networkFailures++
        if (networkFailures >= 3) {
            resetLogin()
            _state.update { it.copy(loginState = AuthLoginState.Error(AuthError.Unreachable)) }
        } else {
            val message = getString(Res.string.auth_error_unreachable)
            _state.update { it.copy(info = message, isPolling = false) }
        }
    }

    private fun saveToSavedState(
        deviceCode: String,
        startUi: GithubDeviceStartUi,
        path: AuthPath,
    ) {
        savedStateHandle[KEY_DEVICE_CODE] = deviceCode
        savedStateHandle[KEY_USER_CODE] = startUi.userCode
        savedStateHandle[KEY_VERIFICATION_URI] = startUi.verificationUri
        savedStateHandle[KEY_VERIFICATION_URI_COMPLETE] = startUi.verificationUriComplete
        savedStateHandle[KEY_INTERVAL_SEC] = startUi.intervalSec
        savedStateHandle[KEY_EXPIRES_IN_SEC] = startUi.expiresInSec
        savedStateHandle[KEY_START_TIME_MILLIS] = System.currentTimeMillis()
        savedStateHandle[KEY_AUTH_PATH] = path.name
    }

    private fun clearSavedState() {
        SAVED_STATE_KEYS.forEach { savedStateHandle.remove<Any>(it) }
    }

    private fun restoreFromSavedState() {
        val deviceCode = savedStateHandle.get<String>(KEY_DEVICE_CODE) ?: return
        val userCode = savedStateHandle.get<String>(KEY_USER_CODE) ?: return
        val verificationUri = savedStateHandle.get<String>(KEY_VERIFICATION_URI) ?: return
        val expiresInSec = savedStateHandle.get<Int>(KEY_EXPIRES_IN_SEC) ?: return
        val intervalSec = savedStateHandle.get<Int>(KEY_INTERVAL_SEC) ?: 5
        val startTimeMillis = savedStateHandle.get<Long>(KEY_START_TIME_MILLIS) ?: return
        val restoredPath =
            savedStateHandle.get<String>(KEY_AUTH_PATH)?.let {
                runCatching { AuthPath.valueOf(it) }.getOrNull()
            } ?: run {
                clearSavedState()
                return
            }

        val elapsedSec = ((System.currentTimeMillis() - startTimeMillis) / 1000).toInt()
        val remainingSec = expiresInSec - elapsedSec

        if (remainingSec <= 0 || elapsedSec < 0 || deviceCode.isBlank() || userCode.isBlank()) {
            clearSavedState()
            return
        }

        authPath = restoredPath
        logger.debug("Restored auth session on path=$authPath")

        val startUi =
            GithubDeviceStartUi(
                deviceCode = deviceCode,
                userCode = userCode,
                verificationUri = verificationUri,
                verificationUriComplete = savedStateHandle.get<String>(KEY_VERIFICATION_URI_COMPLETE),
                intervalSec = intervalSec,
                expiresInSec = expiresInSec,
            )

        _state.update {
            it.copy(loginState = devicePrompt(startUi, remainingSec))
        }

        startCountdown(remainingSec)
        startPolling(deviceCode)

    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        pollingJob?.cancel()
    }

    private fun openGitHub(start: GithubDeviceStartUi) {
        if ((_state.value.loginState as? AuthLoginState.DevicePrompt)?.start != start) return
        browserJob?.cancel()
        browserJob = viewModelScope.launch(if (isDesktop()) Dispatchers.IO else Dispatchers.Main.immediate) {
            try {
                val url = if (isDesktop()) {
                    buildPrefilledUrl("https://github.com/login/device", start.userCode)
                } else {
                    start.verificationUriComplete ?: buildPrefilledUrl(start.verificationUri, start.userCode)
                }
                val hint = getString(Res.string.auth_error_browser) + " · https://github.com/login/device"
                ensureActive()
                browserHelper.openUrl(url) {
                    if (isActive) _state.update { it.copy(info = hint) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) _state.update { it.copy(info = "https://github.com/login/device") }
            }
        }
    }

    private fun buildPrefilledUrl(
        verificationUri: String,
        userCode: String,
    ): String {
        val separator = if ('?' in verificationUri) "&" else "?"
        return verificationUri + separator + "user_code=" + URLEncoder.encode(userCode, "UTF-8")
    }

    private fun copyCode(start: GithubDeviceStartUi) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            try {
                clipboardHelper.copy(
                    label = "GitHub Code",
                    text = start.userCode.filter { it.isLetterOrDigit() },
                )

                _state.update {
                    val currentRemaining =
                        (it.loginState as? AuthLoginState.DevicePrompt)?.remainingSeconds ?: 0

                    it.copy(
                        loginState = devicePrompt(start, currentRemaining),
                        copied = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.debug("Failed to copy to clipboard: ${e::class.simpleName}")
                _state.update {
                    val currentRemaining =
                        (it.loginState as? AuthLoginState.DevicePrompt)?.remainingSeconds ?: 0

                    it.copy(
                        loginState = devicePrompt(start, currentRemaining),
                        copied = false,
                    )
                }
            }
        }
    }

    companion object {
        private const val KEY_DEVICE_CODE = "auth_device_code"
        private const val KEY_USER_CODE = "auth_user_code"
        private const val KEY_VERIFICATION_URI = "auth_verification_uri"
        private const val KEY_VERIFICATION_URI_COMPLETE = "auth_verification_uri_complete"
        private const val KEY_INTERVAL_SEC = "auth_interval_sec"
        private const val KEY_EXPIRES_IN_SEC = "auth_expires_in_sec"
        private const val KEY_START_TIME_MILLIS = "auth_start_time_millis"
        private const val KEY_AUTH_PATH = "auth_path"
        private const val KEY_WEB_AUTH_STATE = "auth_web_state"

        // 11 min. Sits 60s past the server-side OAuth ceiling (600s for both
        // the CF Worker's VERIFIER_TTL_SECONDS and the backend's STATE_TTL
        // on `oauth_ephemeral`). The watchdog must outlive the longest
        // legitimate slow sign-in the server will still accept; otherwise it
        // false-cuts a flow the server would have completed. Only after
        // both server ceilings have passed do we treat the absence of a
        // deep-link callback as a genuine delivery failure (the Windows
        // browser-handler case from GitHub-Store#730) and surface a retry.
        private const val WEB_AUTH_TIMEOUT_MS = 660_000L
        private const val DEFAULT_POLL_INTERVAL_SEC = 5





        private const val PAT_SETTINGS_URL = "https://github.com/settings/tokens/new"

        private val SAVED_STATE_KEYS =
            listOf(
                KEY_DEVICE_CODE,
                KEY_USER_CODE,
                KEY_VERIFICATION_URI,
                KEY_VERIFICATION_URI_COMPLETE,
                KEY_INTERVAL_SEC,
                KEY_EXPIRES_IN_SEC,
                KEY_START_TIME_MILLIS,
                KEY_AUTH_PATH,
                KEY_WEB_AUTH_STATE,
            )
    }
}
