package zed.rainxch.core.domain.model.analysis

data class AiAnalysisSettings(
    val baseUrl: String = "",
    val model: String = "",
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && model.isNotBlank()
}

data class AiInterpretation(
    val summary: String,
    val positives: List<String> = emptyList(),
    val risks: List<String> = emptyList(),
    val advice: String = "",
)

sealed interface AiAnalysisError {
    data object NotConfigured : AiAnalysisError

    data object InvalidEndpoint : AiAnalysisError

    data object InvalidModel : AiAnalysisError

    data object StorageFailure : AiAnalysisError

    data object Unreachable : AiAnalysisError

    data object Unauthorized : AiAnalysisError

    data object RateLimited : AiAnalysisError

    data class Server(
        val statusCode: Int,
    ) : AiAnalysisError

    data object EmptyResponse : AiAnalysisError

    data object MalformedResponse : AiAnalysisError
}

sealed interface AiSettingsResult {
    data object Saved : AiSettingsResult

    data class Rejected(
        val error: AiAnalysisError,
    ) : AiSettingsResult
}

sealed interface AiInterpretationResult {
    data class Success(
        val interpretation: AiInterpretation,
        val model: String,
    ) : AiInterpretationResult

    data class Failure(
        val error: AiAnalysisError,
    ) : AiInterpretationResult
}
