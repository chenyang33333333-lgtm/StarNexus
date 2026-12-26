package zed.rainxch.core.domain.repository

import zed.rainxch.core.domain.model.analysis.AiTask
import zed.rainxch.core.domain.model.analysis.AiAnalysisSettings
import zed.rainxch.core.domain.model.analysis.AiInterpretationResult
import zed.rainxch.core.domain.model.analysis.AiSettingsResult

// AI interpretation is opt-in: nothing leaves the device until the user confirms the outbound text.
interface AiAnalysisRepository {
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
