package zed.rainxch.tweaks.presentation.aisettings

enum class AiSettingsField {
    BASE_URL,
    MODEL,
    API_KEY,
}

data class AiSettingsState(
    val provider: String = "",
    val models: List<String> = emptyList(),
    val status: Int = 0,
    val elapsed: Long = 0,
    val inference: Int = 0,
    val testMillis: Long = 0,
    val baseUrl: String = "",
    val model: String = "",
    val apiKey: String = "",
    val hasStoredKey: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: AiSettingsField? = null,
) {
    override fun toString() = "AiSettingsState(provider=$provider, status=$status, inference=$inference)"
}

internal val presets = linkedMapOf(
    "OpenAI" to listOf("https://api.openai.com/v1"),
    "DeepSeek" to listOf("https://api.deepseek.com", "https://api.deepseek.com/v1"),
    "Claude" to listOf("https://api.anthropic.com/v1"),
    "Gemini" to listOf("https://generativelanguage.googleapis.com/v1beta/openai"),
    "Qwen" to listOf("https://dashscope.aliyuncs.com/compatible-mode/v1", "https://dashscope-intl.aliyuncs.com/compatible-mode/v1"),
    "GLM" to listOf("https://open.bigmodel.cn/api/paas/v4"),
    "Kimi" to listOf("https://api.moonshot.ai/v1", "https://api.moonshot.cn/v1"),
    "SiliconFlow" to listOf("https://api.siliconflow.cn/v1"),
    "OpenRouter" to listOf("https://openrouter.ai/api/v1"),
    "Ollama" to listOf("http://localhost:11434/v1"),
    "LM Studio" to listOf("http://localhost:1234/v1"),
)
