package zed.rainxch.tweaks.presentation.aisettings

sealed interface AiSettingsEvent {
    data object Saved : AiSettingsEvent

    data object KeyCleared : AiSettingsEvent
}
