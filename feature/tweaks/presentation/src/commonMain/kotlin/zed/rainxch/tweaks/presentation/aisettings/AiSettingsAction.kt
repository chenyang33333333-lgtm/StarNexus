package zed.rainxch.tweaks.presentation.aisettings

sealed interface AiSettingsAction {
    data object OnNavigateBack : AiSettingsAction

    data class OnBaseUrlChanged(
        val value: String,
    ) : AiSettingsAction

    data class OnModelChanged(
        val value: String,
    ) : AiSettingsAction

    data class OnApiKeyChanged(
        val value: String,
    ) : AiSettingsAction

    data object OnClearApiKey : AiSettingsAction

    data object OnSave : AiSettingsAction
}
