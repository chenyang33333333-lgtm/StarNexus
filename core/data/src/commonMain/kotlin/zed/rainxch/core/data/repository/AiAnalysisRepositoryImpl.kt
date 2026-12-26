package zed.rainxch.core.data.repository

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import zed.rainxch.core.domain.model.analysis.AiTask
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import zed.rainxch.core.data.network.HttpClientProvider
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.model.analysis.AiAnalysisError
import zed.rainxch.core.domain.model.analysis.AiAnalysisSettings
import zed.rainxch.core.domain.model.analysis.AiEndpoint
import zed.rainxch.core.domain.model.analysis.AiInterpretationCodec
import zed.rainxch.core.domain.model.analysis.AiInterpretationResult
import zed.rainxch.core.domain.model.analysis.AiSettingsResult
import zed.rainxch.core.domain.repository.AiAnalysisRepository
import java.io.IOException

class AiAnalysisRepositoryImpl(
    private val settingsStore: SecureKeyValueStore,
    private val secretStore: SecureKeyValueStore,
    private val clientProvider: HttpClientProvider,
    private val logger: KomiStoreLogger,
) : AiAnalysisRepository {
    private val settingsLock = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class StoredSettings(
        val baseUrl: String,
        val model: String,
    )

    private data class Target(
        val endpoint: String,
        val model: String,
        val apiKey: String,
    )

    private sealed interface Reply {
        data class Failed(
            val error: AiAnalysisError,
        ) : Reply

        data class Content(
            val text: String?,
        ) : Reply
    }

    override suspend fun settings(): AiAnalysisSettings {
        val raw = settingsStore.readString(KEY_SETTINGS)
        val stored = raw.takeIf { it.isNotBlank() }?.let(::decodeSettings)
        return AiAnalysisSettings(baseUrl = stored?.baseUrl.orEmpty(), model = stored?.model.orEmpty())
    }

    override suspend fun hasApiKey(): Boolean = secretStore.readString(KEY_API_KEY).isNotBlank()

    override suspend fun saveSettings(
        baseUrl: String,
        model: String,
        apiKey: String,
        keepApiKey: Boolean,
    ): AiSettingsResult = settingsLock.withLock {
        val endpoint = AiEndpoint.normalize(baseUrl) ?: return AiSettingsResult.Rejected(AiAnalysisError.InvalidEndpoint)
        val cleanModel = model.trim()
        val encoded = json.encodeToString(StoredSettings.serializer(), StoredSettings(endpoint, cleanModel))
        when {
            cleanModel.isEmpty() -> AiSettingsResult.Rejected(AiAnalysisError.InvalidModel)
            settings().baseUrl != endpoint && hasApiKey() && !secretStore.remove(KEY_API_KEY) ->
                AiSettingsResult.Rejected(AiAnalysisError.StorageFailure)
            !settingsStore.writeString(KEY_SETTINGS, encoded) -> AiSettingsResult.Rejected(AiAnalysisError.StorageFailure)
            else -> saveKey(apiKey, keepApiKey)
        }
    }

    override suspend fun interpret(
        factSheet: String,
        languageTag: String,
        task: AiTask,
        preview: AiAnalysisSettings?,
    ): AiInterpretationResult {
        val target = settingsLock.withLock {
            val settings = settings()
            if (preview != null && preview != settings) return AiInterpretationResult.Failure(AiAnalysisError.NotConfigured)
            val endpoint = AiEndpoint.normalize(settings.baseUrl)
                ?: return AiInterpretationResult.Failure(AiAnalysisError.InvalidEndpoint)
            if (settings.model.isBlank()) return AiInterpretationResult.Failure(AiAnalysisError.NotConfigured)
            Target(endpoint, settings.model, secretStore.readString(KEY_API_KEY))
        }
        val reply = post(target, requestPayload(target.model, languageTag, factSheet, task))
        return when (reply) {
            is Reply.Failed -> {
                AiInterpretationResult.Failure(reply.error)
            }

            is Reply.Content -> {
                when {
                    reply.text == null -> AiInterpretationResult.Failure(AiAnalysisError.MalformedResponse)
                    reply.text.isBlank() -> AiInterpretationResult.Failure(AiAnalysisError.EmptyResponse)
                    else -> AiInterpretationResult.Success(AiInterpretationCodec.parse(reply.text), target.model)
                }
            }
        }
    }

    private suspend fun saveKey(
        apiKey: String,
        keepApiKey: Boolean,
    ): AiSettingsResult {
        val stored =
            if (apiKey.isNotBlank()) {
                secretStore.writeString(KEY_API_KEY, apiKey.trim())
            } else {
                keepApiKey || secretStore.remove(KEY_API_KEY)
            }
        return if (stored) AiSettingsResult.Saved else AiSettingsResult.Rejected(AiAnalysisError.StorageFailure)
    }

    private suspend fun post(
        target: Target,
        payload: String,
    ): Reply {
        val response =
            try {
                clientProvider.client.post("${target.endpoint}/chat/completions") {
                    accept(ContentType.Application.Json)
                    if (target.apiKey.isNotBlank()) header(HttpHeaders.Authorization, "Bearer ${target.apiKey}")
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS }
                    setBody(TextContent(payload, ContentType.Application.Json))
                }
            } catch (e: IOException) {
                logger.warn("AI interpretation request failed (${e::class.simpleName})")
                null
            }
        return response?.let { replyOf(it) } ?: Reply.Failed(AiAnalysisError.Unreachable)
    }

    private suspend fun replyOf(response: HttpResponse): Reply =
        if (response.status.isSuccess()) {
            Reply.Content(response.contentOrNull())
        } else {
            Reply.Failed(errorFor(response.status.value))
        }

    private fun decodeSettings(raw: String): StoredSettings? =
        try {
            json.decodeFromString(StoredSettings.serializer(), raw)
        } catch (e: SerializationException) {
            logger.warn("Ignored malformed AI analysis settings (${e::class.simpleName})")
            null
        }

    private suspend fun HttpResponse.contentOrNull(): String? {
        val text =
            try {
                bodyAsText()
            } catch (e: IOException) {
                logger.warn("AI interpretation body could not be read (${e::class.simpleName})")
                return null
            }
        return try {
            contentOf(text)
        } catch (e: SerializationException) {
            logger.warn("AI interpretation body is not valid JSON (${e::class.simpleName})")
            null
        }
    }

    private fun contentOf(text: String): String? {
        val firstChoice = (json.parseToJsonElement(text) as? JsonObject)?.get("choices") as? JsonArray
        val message = (firstChoice?.firstOrNull() as? JsonObject)?.get("message") as? JsonObject
        return (message?.get("content") as? JsonPrimitive)?.takeIf { it.isString }?.content
    }
}

private fun errorFor(status: Int): AiAnalysisError =
    when (status) {
        in UNAUTHORIZED_STATUSES -> AiAnalysisError.Unauthorized
        RATE_LIMITED_STATUS -> AiAnalysisError.RateLimited
        else -> AiAnalysisError.Server(status)
    }

private fun requestPayload(
    model: String,
    languageTag: String,
    factSheet: String,
    task: AiTask,
): String =
    buildJsonObject {
        put("model", model)
        put("temperature", TEMPERATURE)
        put(
            "messages",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "system")
                        put("content", AiInterpretationCodec.systemPrompt + " " + task.instruction)
                    },
                )
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", AiInterpretationCodec.userMessage(languageTag, factSheet))
                    },
                )
            },
        )
    }.toString()

private const val KEY_SETTINGS = "ai_analysis_settings_v1"
private const val KEY_API_KEY = "ai_analysis_api_key_v1"
private const val REQUEST_TIMEOUT_MILLIS = 60_000L
private const val USER_AGENT = "Zentra-AiAnalysis/1.0"
private const val TEMPERATURE = 0.2
private const val RATE_LIMITED_STATUS = 429
private val UNAUTHORIZED_STATUSES = setOf(401, 403)
