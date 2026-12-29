package zed.rainxch.tweaks.presentation.aisettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import zed.rainxch.core.domain.model.analysis.AiAnalysisError
import zed.rainxch.core.domain.model.analysis.AiSettingsResult
import zed.rainxch.core.domain.repository.AiAnalysisRepository

class AiSettingsViewModel(
    private val repository: AiAnalysisRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AiSettingsState())
    val state = _state.asStateFlow()

    private val _events = Channel<AiSettingsEvent>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var probe: kotlinx.coroutines.Job? = null
    private var lookup: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            val settings = try {
                repository.settings()
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, error = AiSettingsField.API_KEY) }
                return@launch
            }
            val url = settings.baseUrl.ifBlank { presets.values.first().first() }
            select(presets.keys.firstOrNull { url in presets.getValue(it) }.orEmpty(), url)
        }
    }

    private fun select(provider: String, url: String) {
        lookup?.cancel()
        _state.value = AiSettingsState(provider = provider, baseUrl = url, isLoading = false)
        refresh(true, restore = true)
    }

    private fun refresh(auto: Boolean, restore: Boolean = false) {
        lookup?.cancel()
        val input = _state.value
        _state.update { it.copy(models = if (auto) emptyList() else it.models, status = 1, elapsed = 0) }
        lookup = viewModelScope.launch {
            if (auto && input.provider.isEmpty()) kotlinx.coroutines.delay(500)
            if (restore) {
                val profile = try {
                    repository.profile(input.baseUrl)
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    if (isActive) _state.update { it.copy(status = 0, error = AiSettingsField.API_KEY) }
                    return@launch
                }
                if (!isActive) return@launch
                _state.update { it.copy(hasStoredKey = profile.hasKey, model = it.model.ifBlank { profile.model }) }
            }
            if (auto && input.apiKey.isBlank() && !_state.value.hasStoredKey &&
                input.provider != "OpenRouter" && !input.baseUrl.startsWith("http://localhost:") && !input.baseUrl.startsWith("http://127.0.0.1:")
            ) {
                _state.update { it.copy(status = 0) }
                return@launch
            }
            if (auto) kotlinx.coroutines.delay(650)
            _state.update { it.copy(status = 1) }
            val start = kotlin.time.TimeSource.Monotonic.markNow()
            val result = try {
                repository.models(input.baseUrl, input.apiKey)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                zed.rainxch.core.domain.repository.ModelList(status = -2)
            }
            if (!isActive) return@launch
            _state.update {
                it.copy(status = result.status, models = if (result.status == 200) result.ids else it.models, elapsed = start.elapsedNow().inWholeMilliseconds,
                    model = it.model.ifBlank { result.ids.singleOrNull().orEmpty() })
            }
        }
    }

    fun onAction(action: AiSettingsAction) {
        if (_state.value.isSaving) return
        if (action != AiSettingsAction.OnSave) {
            probe?.cancel()
            _state.update { it.copy(inference = 0, testMillis = 0) }
        }
        when (action) {
            AiSettingsAction.CancelTest -> Unit
            AiSettingsAction.TestInference -> {
                val input = _state.value
                if (input.model.isBlank() || input.status == 1) return
                _state.update { it.copy(inference = 1) }
                probe = viewModelScope.launch {
                    val start = kotlin.time.TimeSource.Monotonic.markNow()
                    val status = try {
                        repository.testInference(input.baseUrl, input.model, input.apiKey)
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        -2
                    }
                    if (isActive) _state.update { it.copy(inference = status, testMillis = start.elapsedNow().inWholeMilliseconds) }
                }
            }
            is AiSettingsAction.Select -> select(action.provider, action.url)
            AiSettingsAction.Refresh -> refresh(false)
            AiSettingsAction.OnNavigateBack -> Unit
            is AiSettingsAction.OnBaseUrlChanged -> select("", action.value)
            is AiSettingsAction.OnModelChanged -> updateField { it.copy(model = action.value) }
            is AiSettingsAction.OnApiKeyChanged -> {
                updateField { it.copy(apiKey = action.value) }
                refresh(true, restore = true)
            }
            AiSettingsAction.OnClearApiKey -> store(keepStoredKey = false) { AiSettingsEvent.KeyCleared }
            AiSettingsAction.OnSave -> store(keepStoredKey = true) { AiSettingsEvent.Saved }
        }
    }

    private fun updateField(change: (AiSettingsState) -> AiSettingsState) {
        _state.update { change(it.copy(error = null)) }
    }

    private fun store(
        keepStoredKey: Boolean,
        success: () -> AiSettingsEvent,
    ) {
        val current = _state.value
        if (current.isSaving || current.inference == 1 || (keepStoredKey &&
                (current.status == 1 || (current.status in listOf(401, 403) && current.inference != 200)))) return
        lookup?.cancel()
        val apiKey = if (keepStoredKey) current.apiKey else ""
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                val result = if (keepStoredKey) repository.saveSettings(current.baseUrl, current.model, apiKey, keepApiKey = true)
                    else repository.clearKey(current.baseUrl)
                val keyPresent = repository.profile(current.baseUrl).hasKey
                _state.update {
                    val saved = it.applyResult(result, keyPresent)
                    if (keepStoredKey) saved else saved.copy(status = 0, models = emptyList())
                }
                if (result is AiSettingsResult.Saved) _events.send(success())
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _state.update { it.copy(isSaving = false, status = 0, error = AiSettingsField.API_KEY) }
            }
        }
    }

    private fun AiSettingsState.applyResult(
        result: AiSettingsResult,
        keyPresent: Boolean,
    ): AiSettingsState =
        when (result) {
            AiSettingsResult.Saved -> {
                copy(isSaving = false, apiKey = "", hasStoredKey = keyPresent)
            }

            is AiSettingsResult.Rejected -> {
                copy(isSaving = false, hasStoredKey = keyPresent, error = result.error.field())
            }
        }

    private fun AiAnalysisError.field(): AiSettingsField =
        when (this) {
            AiAnalysisError.InvalidEndpoint -> AiSettingsField.BASE_URL
            AiAnalysisError.InvalidModel -> AiSettingsField.MODEL
            else -> AiSettingsField.API_KEY
        }
}
