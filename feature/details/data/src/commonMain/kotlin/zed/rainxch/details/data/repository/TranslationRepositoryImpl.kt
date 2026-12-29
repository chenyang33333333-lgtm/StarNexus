package zed.rainxch.details.data.repository

import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.first
import zed.rainxch.core.data.services.FileLocationsProvider
import kotlinx.serialization.json.Json
import zed.rainxch.core.data.network.TranslationClientProvider
import zed.rainxch.core.data.services.LocalizationManager
import zed.rainxch.core.domain.model.settings.TranslationProvider
import zed.rainxch.core.domain.repository.TweaksRepository
import zed.rainxch.details.data.translation.DeeplTranslator
import zed.rainxch.details.data.translation.GoogleTranslator
import zed.rainxch.details.data.translation.LibreTranslator
import zed.rainxch.details.data.translation.MicrosoftTranslator
import zed.rainxch.details.data.translation.Translator
import zed.rainxch.details.data.translation.YoudaoTranslator
import zed.rainxch.details.domain.model.TranslationResult
import zed.rainxch.details.domain.repository.TranslationRepository


class TranslationRepositoryImpl(
    locations: FileLocationsProvider,
    private val localizationManager: LocalizationManager,
    private val clientProvider: TranslationClientProvider,
    private val tweaksRepository: TweaksRepository,
) : TranslationRepository {
    private val httpClient: HttpClient get() = clientProvider.client

    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val googleTranslator: GoogleTranslator =
        GoogleTranslator(httpClient = { httpClient }, json = json)

    private val pipeline = TranslationPipeline(locations::translationCacheDir)

    override suspend fun cacheEntries(clear: Boolean) = pipeline.cacheEntries(clear)

    override suspend fun serviceStatus() =
        (listOf(tweaksRepository.getTranslationProvider().first()) + tweaksRepository.translationBackups().first())
            .associate { it.name to pipeline.status(it) }

    override suspend fun translate(
        text: String,
        targetLanguage: String,
        sourceLanguage: String,
        retry: Boolean,
    ): TranslationResult {
        if (text.isBlank()) return TranslationResult(text, null)
        val services = (listOf(tweaksRepository.getTranslationProvider().first()) + tweaksRepository.translationBackups().first()).distinct()
        val protection = protectFromTranslation(text)
        val translators = services.associateWith { resolveTranslator(it) }
        val chunks = chunkText(protection.maskedText, translators.values.minOf { it.maxChunkSize })
        var probe = retry
        val result = translateChunks(chunks) { chunk ->
            pipeline.run(chunk, targetLanguage, sourceLanguage, services, probe) { service ->
                probe = false
                translators.getValue(service).translate(chunk, targetLanguage, sourceLanguage)
            }
        }
        return result.copy(translatedText = restoreProtectedSpans(result.translatedText, protection.spans))
    }

    private fun protectFromTranslation(text: String): TranslationProtection {
        val spans = mutableListOf<String>()
        var masked = text

        masked =
            Regex("```[\\s\\S]*?```", RegexOption.MULTILINE).replace(masked) { match ->
                replaceWithMarker(spans, match.value)
            }

        masked =
            Regex("<[^/!][a-zA-Z0-9]*[^>]*?/>").replace(masked) { match ->
                replaceWithMarker(spans, match.value)
            }
        masked =
            Regex(
                "<(a|img|picture|source|video|audio|svg)\\b[^>]*>[\\s\\S]*?</\\1>",
                RegexOption.IGNORE_CASE,
            ).replace(masked) { match ->
                replaceWithMarker(spans, match.value)
            }
        masked =
            Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE).replace(masked) { match ->
                replaceWithMarker(spans, match.value)
            }

        masked =
            Regex("\\]\\(([^)]+)\\)").replace(masked) { match ->
                val url = match.groupValues[1]
                "](" + replaceWithMarker(spans, url) + ")"
            }

        masked =
            Regex("https?://[^\\s<>\")]+").replace(masked) { match ->
                replaceWithMarker(spans, match.value)
            }

        masked =
            Regex(
                "\\[!(?:NOTE|TIP|IMPORTANT|WARNING|CAUTION)\\]",
                RegexOption.IGNORE_CASE,
            ).replace(masked) { match ->
                replaceWithMarker(spans, match.value)
            }

        return TranslationProtection(masked, spans)
    }

    private fun replaceWithMarker(
        spans: MutableList<String>,
        value: String,
    ): String {
        val idx = spans.size
        spans += value

        return "⟦TR_${idx}_END⟧"
    }

    private fun restoreProtectedSpans(
        translated: String,
        spans: List<String>,
    ): String {
        if (spans.isEmpty()) return translated
        var result = translated
        spans.forEachIndexed { i, original ->

            val pattern = Regex("⟦\\s*TR_\\s*${i}\\s*_END\\s*⟧")
            result = pattern.replaceFirst(result, Regex.escapeReplacement(original))
        }
        return result
    }

    private data class TranslationProtection(
        val maskedText: String,
        val spans: List<String>,
    )

    override fun getDeviceLanguageCode(): String {
        val primary = localizationManager.getPrimaryLanguageCode()
        if (primary != "zh") return primary
        return when (localizationManager.getCurrentLanguageCode().lowercase().replace('_', '-').substringAfterLast('-')) {
            "tw", "hk", "mo", "hant" -> "zh-TW"
            else -> "zh-CN"
        }
    }

    private suspend fun resolveTranslator(provider: TranslationProvider): Translator {
        return when (provider) {
            TranslationProvider.GOOGLE -> {
                googleTranslator
            }

            TranslationProvider.YOUDAO -> {
                val appKey = tweaksRepository.getYoudaoAppKey().first()
                val appSecret = tweaksRepository.getYoudaoAppSecret().first()
                YoudaoTranslator(
                    httpClient = { httpClient },
                    json = json,
                    appKey = appKey,
                    appSecret = appSecret,
                )
            }

            TranslationProvider.LIBRE_TRANSLATE -> {
                val configured = tweaksRepository.getLibreTranslateBaseUrl().first()
                val baseUrl = configured.takeIf { it.isNotBlank() } ?: LIBRE_TRANSLATE_DEFAULT_URL
                val apiKey = tweaksRepository.getLibreTranslateApiKey().first().takeIf { it.isNotBlank() }
                LibreTranslator(
                    httpClient = { httpClient },
                    json = json,
                    baseUrl = baseUrl,
                    apiKey = apiKey,
                )
            }

            TranslationProvider.DEEPL -> {
                val authKey = tweaksRepository.getDeeplAuthKey().first()
                DeeplTranslator(
                    httpClient = { httpClient },
                    json = json,
                    authKey = authKey,
                )
            }

            TranslationProvider.MICROSOFT -> {
                val key = tweaksRepository.getMicrosoftTranslatorKey().first()
                val region = tweaksRepository.getMicrosoftTranslatorRegion().first()
                MicrosoftTranslator(
                    httpClient = { httpClient },
                    json = json,
                    subscriptionKey = key,
                    subscriptionRegion = region,
                )
            }
        }
    }

    private fun chunkText(
        text: String,
        maxChunkSize: Int,
    ): List<Pair<String, String>> {
        val paragraphs = text.split("\n\n")
        val chunks = mutableListOf<Pair<String, String>>()
        val currentChunk = StringBuilder()

        for (paragraph in paragraphs) {
            if (paragraph.length > maxChunkSize) {
                if (currentChunk.isNotEmpty()) {
                    chunks.add(Pair(currentChunk.toString(), "\n\n"))
                    currentChunk.clear()
                }
                chunkLargeParagraph(paragraph, chunks, maxChunkSize)
            } else if (currentChunk.isNotEmpty() && currentChunk.length + paragraph.length + 2 > maxChunkSize) {
                chunks.add(Pair(currentChunk.toString(), "\n\n"))
                currentChunk.clear()
                currentChunk.append(paragraph)
            } else {
                if (currentChunk.isNotEmpty()) currentChunk.append("\n\n")
                currentChunk.append(paragraph)
            }
        }

        if (currentChunk.isNotEmpty()) {
            chunks.add(Pair(currentChunk.toString(), "\n\n"))
        }

        return chunks
    }

    private fun chunkLargeParagraph(
        paragraph: String,
        chunks: MutableList<Pair<String, String>>,
        maxChunkSize: Int,
    ) {
        val lines = paragraph.split("\n")
        val currentChunk = StringBuilder()

        for (line in lines) {
            if (line.length > maxChunkSize) {
                if (currentChunk.isNotEmpty()) {
                    chunks.add(Pair(currentChunk.toString(), "\n"))
                    currentChunk.clear()
                }
                var start = 0
                while (start < line.length) {
                    val end = minOf(start + maxChunkSize, line.length)
                    chunks.add(Pair(line.substring(start, end), ""))
                    start = end
                }
            } else if (currentChunk.isNotEmpty() && currentChunk.length + line.length + 1 > maxChunkSize) {
                chunks.add(Pair(currentChunk.toString(), "\n"))
                currentChunk.clear()
                currentChunk.append(line)
            } else {
                if (currentChunk.isNotEmpty()) currentChunk.append("\n")
                currentChunk.append(line)
            }
        }

        if (currentChunk.isNotEmpty()) {
            chunks.add(Pair(currentChunk.toString(), "\n"))
        }
    }

    companion object {
        private const val LIBRE_TRANSLATE_DEFAULT_URL = "https://translate.disroot.org"
    }
}

internal suspend fun translateChunks(
    chunks: List<Pair<String, String>>,
    request: suspend (String) -> TranslationResult,
): TranslationResult {
    val translatedParts = mutableListOf<Pair<String, String>>()
    var detectedLang: String? = null

    var failed = 0
    var lastFailure: Exception? = null
    for ((chunkText, delimiter) in chunks) {
        if (chunkText.isBlank()) {
            translatedParts.add(chunkText to delimiter)
            continue
        }
        try {
            val response = request(chunkText)
            translatedParts.add(response.translatedText to delimiter)
            if (detectedLang == null) {
                detectedLang = response.detectedSourceLanguage
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            if (chunks.size == 1) throw failure
            lastFailure = failure
            failed++
            translatedParts.add(chunkText to delimiter)
        }
    }
    if (failed > 0 && failed == chunks.count { it.first.isNotBlank() }) throw requireNotNull(lastFailure)

    val joined =
        translatedParts
            .dropLast(1)
            .joinToString("") { (text, delim) -> text + delim } +
            translatedParts.lastOrNull()?.first.orEmpty()

    return TranslationResult(
        translatedText = joined,
        detectedSourceLanguage = detectedLang,
        failedChunks = failed,
    )
}
