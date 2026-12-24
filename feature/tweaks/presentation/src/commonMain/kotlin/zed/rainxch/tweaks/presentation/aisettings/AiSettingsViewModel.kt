package zed.rainxch.tweaks.presentation.aisettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

    init {
        viewModelScope.launch {
            val settings = repository.settings()
            _state.update {
                it.copy(
                    baseUrl = settings.baseUrl,
                    model = settings.model,
                    hasStoredKey = repository.hasApiKey(),
                    isLoading = false,
                )
            }
        }
    }

    fun onAction(action: AiSettingsAction) {
        when (action) {
            AiSettingsAction.OnNavigateBack -> Unit
            is AiSettingsAction.OnBaseUrlChanged -> updateField { it.copy(baseUrl = action.value) }
            is AiSettingsAction.OnModelChanged -> updateField { it.copy(model = action.value) }
            is AiSettingsAction.OnApiKeyChanged -> updateField { it.copy(apiKey = action.value) }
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
        if (current.isSaving) return
        val apiKey = if (keepStoredKey) current.apiKey else ""
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = repository.saveSettings(current.baseUrl, current.model, apiKey, keepApiKey = keepStoredKey)
            _state.update { it.applyResult(result, apiKey, keepStoredKey) }
            if (result is AiSettingsResult.Saved) _events.send(success())
        }
    }

    private fun AiSettingsState.applyResult(
        result: AiSettingsResult,
        submittedKey: String,
        keepStoredKey: Boolean,
    ): AiSettingsState =
        when (result) {
            AiSettingsResult.Saved -> {
                val keyKept = keepStoredKey && (submittedKey.isNotBlank() || hasStoredKey)
                copy(isSaving = false, apiKey = "", hasStoredKey = keyKept)
            }

            is AiSettingsResult.Rejected -> {
                copy(isSaving = false, error = result.error.field())
            }
        }

    private fun AiAnalysisError.field(): AiSettingsField =
        when (this) {
            AiAnalysisError.InvalidEndpoint -> AiSettingsField.BASE_URL
            AiAnalysisError.InvalidModel -> AiSettingsField.MODEL
            else -> AiSettingsField.API_KEY
        }
}
