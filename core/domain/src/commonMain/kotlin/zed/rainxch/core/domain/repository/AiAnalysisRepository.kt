package zed.rainxch.core.domain.repository

import zed.rainxch.core.domain.model.analysis.AiTask
import zed.rainxch.core.domain.model.analysis.AiAnalysisSettings
import zed.rainxch.core.domain.model.analysis.AiInterpretationResult
import zed.rainxch.core.domain.model.analysis.AiSettingsResult

// AI interpretation is opt-in: nothing leaves the device until the user confirms the outbound text.
data class AiProfile(val model: String, val hasKey: Boolean)
data class ModelList(val ids: List<String> = emptyList(), val status: Int = 0)

interface AiAnalysisRepository {
    suspend fun clearKey(url: String): AiSettingsResult
    suspend fun testInference(url: String, model: String, key: String): Int
    suspend fun profile(url: String): AiProfile
    suspend fun models(url: String, key: String): ModelList

    suspend fun settings(): AiAnalysisSettings

    suspend fun hasApiKey(): Boolean

    // A blank key keeps the stored one when keepApiKey is true, and removes it otherwise.
    suspend fun saveSettings(
        baseUrl: String,
        model: String,
        apiKey: String,
        keepApiKey: Boolean,
    ): AiSettingsResult

    suspend fun interpret(
        factSheet: String,
        languageTag: String,
        task: AiTask = AiTask.GENERAL,
        preview: AiAnalysisSettings? = null,
    ): AiInterpretationResult
}
