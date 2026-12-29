package zed.rainxch.core.presentation.components.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class SummaryTranslator(
    val target: String,
    val retryRequest: (suspend (String, String) -> String)? = null,
    val translate: suspend (String, String) -> String,
) {
    private val slots = Semaphore(3)

    private val activePages = MutableStateFlow(0)

    fun prioritizePage(): () -> Unit {
        activePages.update { it + 1 }
        return { activePages.update { it - 1 } }
    }

    suspend fun request(text: String, retry: Boolean = false): String =
        slots.withPermit {
            activePages.first { it == 0 }
            if (retry && retryRequest != null) retryRequest.invoke(text, target) else translate(text, target)
        }
}

val LocalSummaryTranslator = compositionLocalOf<SummaryTranslator?> { null }

fun summaryLanguage(tag: String): String {
    val parts = tag.lowercase().replace('_', '-').split('-')
    return when (val language = parts.first()) {
        "zh" -> if ("hant" in parts || ("hans" !in parts && parts.any { it in setOf("tw", "hk", "mo") })) "zh-TW" else "zh-CN"
        "", "und" -> "en"
        else -> language
    }
}

data class SummaryText(val text: String, val failed: Boolean = false)

@Composable
fun translatedSummary(original: String, attempt: Int = 0): SummaryText {
    val service = LocalSummaryTranslator.current
    if (service == null || original.none { it.isLetter() }) return SummaryText(original)
    var result by remember(original, service, attempt) { mutableStateOf(SummaryText(original)) }
    LaunchedEffect(original, service, attempt) {
        delay(180)
        result = try {
            SummaryText(service.request(original, attempt > 0).ifBlank { original })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SummaryText(original, failed = true)
        }
    }
    return result
}
