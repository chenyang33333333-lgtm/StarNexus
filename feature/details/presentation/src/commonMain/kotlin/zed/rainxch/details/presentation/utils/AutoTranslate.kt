package zed.rainxch.details.presentation.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import zed.rainxch.core.presentation.components.cards.LocalSummaryTranslator
import zed.rainxch.core.presentation.components.cards.summaryLanguage

@Composable
internal fun pageTranslationTarget(translating: Boolean): String? {
    val service = LocalSummaryTranslator.current
    DisposableEffect(service, translating) {
        val release = if (translating) service?.prioritizePage() else null
        onDispose { release?.invoke() }
    }
    return service?.target
}

internal fun pageTarget(explicit: String?, followed: String?, source: String? = null): String? {
    val target = explicit?.takeIf { it.isNotBlank() } ?: followed ?: return null
    val normalized = if (target.equals("zh", true)) followed?.takeIf { it.startsWith("zh-") } ?: "zh-CN" else target
    return normalized.takeUnless { !source.isNullOrBlank() && summaryLanguage(source) == normalized }
}

internal fun autoTranslateTargetLanguage(
    explicitTarget: String?,
    appLanguage: String?,
    deviceLanguage: String?,
): String? =
    sequenceOf(explicitTarget, appLanguage, deviceLanguage)
        .mapNotNull { it?.trim() }
        .firstOrNull { it.isNotEmpty() }

internal fun shouldAutoTranslate(
    text: String?,
    targetLanguage: String?,
    sourceLanguage: String?,
    alreadyTranslated: Boolean,
): Boolean {
    val target = targetLanguage?.trim().orEmpty()
    val source = sourceLanguage?.trim().orEmpty()
    val changesLanguage =
        target.isNotEmpty() && (source.isEmpty() || !source.equals(target, ignoreCase = true))
    return !alreadyTranslated && !text.isNullOrBlank() && changesLanguage
}
