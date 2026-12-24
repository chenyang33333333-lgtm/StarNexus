package zed.rainxch.tweaks.presentation.aisettings

enum class AiSettingsField {
    BASE_URL,
    MODEL,
    API_KEY,
}

data class AiSettingsState(
    val baseUrl: String = "",
    val model: String = "",
    val apiKey: String = "",
    val hasStoredKey: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: AiSettingsField? = null,
)
