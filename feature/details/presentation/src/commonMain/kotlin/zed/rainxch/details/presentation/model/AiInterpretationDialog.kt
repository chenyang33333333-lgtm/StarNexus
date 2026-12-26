package zed.rainxch.details.presentation.model

import zed.rainxch.core.domain.model.analysis.AiTask
import androidx.compose.runtime.Immutable
import zed.rainxch.core.domain.model.analysis.AiAnalysisError
import zed.rainxch.core.domain.model.analysis.AiInterpretation

@Immutable
sealed interface AiInterpretationDialog {
    @Immutable
    data class Tasks(val pinned: String?, val canCompare: Boolean, val hasNotes: Boolean) : AiInterpretationDialog

    @Immutable
    data class Config(
        val baseUrl: String = "",
        val model: String = "",
        val apiKey: String = "",
        val hasStoredKey: Boolean = false,
        val error: AiConfigError? = null,
    ) : AiInterpretationDialog

    @Immutable
    data class Preview(
        val task: AiTask,
        val outbound: String,
        val target: String,
        val model: String,
    ) : AiInterpretationDialog

    @Immutable
    data class Loading(
        val target: String,
        val model: String,
    ) : AiInterpretationDialog

    @Immutable
    data class Result(
        val task: AiTask,
        val interpretation: AiInterpretation,
        val model: String,
    ) : AiInterpretationDialog

    @Immutable
    data class Failure(
        val error: AiAnalysisError,
        val target: String,
        val model: String,
    ) : AiInterpretationDialog
}

enum class AiConfigError {
    ENDPOINT,
    MODEL,
    STORAGE,
}
