package zed.rainxch.core.data.repository

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import zed.rainxch.core.domain.model.analysis.AiTask
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.get
import zed.rainxch.core.domain.repository.AiProfile
import zed.rainxch.core.domain.repository.ModelList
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
import kotlinx.io.IOException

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
            val status: Int = -2,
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

    private fun slot(url: String) = "ai_profile_" + zed.rainxch.core.data.profileKeyDigest(url)

    override suspend fun profile(url: String): AiProfile = settingsLock.withLock {
        val endpoint = AiEndpoint.normalize(url) ?: return@withLock AiProfile("", false)
        val active = settings()
        if (active.baseUrl == endpoint) AiProfile(active.model, hasApiKey())
        else AiProfile(settingsStore.readString(slot(endpoint)), secretStore.readString(slot(endpoint) + "_key").isNotBlank())
    }

    override suspend fun clearKey(url: String): AiSettingsResult = settingsLock.withLock {
        val endpoint = AiEndpoint.normalize(url) ?: return AiSettingsResult.Rejected(AiAnalysisError.InvalidEndpoint)
        val backup = slot(endpoint) + "_key"
        val failure = AiSettingsResult.Rejected(AiAnalysisError.StorageFailure)
        if (secretStore.readString(backup).isNotEmpty() && !secretStore.remove(backup)) return failure
        if (settings().baseUrl == endpoint && !secretStore.remove(KEY_API_KEY)) return failure
        AiSettingsResult.Saved
    }

    override suspend fun testInference(url: String, model: String, key: String): Int {
        val endpoint = AiEndpoint.normalize(url) ?: return -1
        if (model.isBlank() || model.length > 256 || model.any(Char::isISOControl)) return -4
        val token = key.trim().ifBlank {
            settingsLock.withLock {
                secretStore.readString(if (settings().baseUrl == endpoint) KEY_API_KEY else slot(endpoint) + "_key")
            }
        }
        val payload = buildJsonObject {
            put("model", model.trim())
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "user"); put("content", "Reply with OK.") })
            })
        }
        return when (val result = post(Target(endpoint, model.trim(), token), payload.toString(), true)) {
            is Reply.Content -> if (result.text.isNullOrBlank()) -5 else 200
            is Reply.Failed -> when (val error = result.error) {
                AiAnalysisError.Unauthorized -> 401
                AiAnalysisError.RateLimited -> 429
                else -> result.status
            }
        }
    }

    override suspend fun models(url: String, key: String): ModelList {
        val endpoint = AiEndpoint.normalize(url) ?: return ModelList(status = -1)
        val token = key.trim().ifBlank {
            settingsLock.withLock {
                secretStore.readString(if (settings().baseUrl == endpoint) KEY_API_KEY else slot(endpoint) + "_key")
            }
        }
        return try {
            val client = clientProvider.client.config { followRedirects = false; expectSuccess = false }
            try {
                val response = client.get("$endpoint/models") {
                    timeout { requestTimeoutMillis = 12000 }
                    accept(ContentType.Application.Json)
                    if (endpoint == CLAUDE) {
                        header("anthropic-version", "2023-06-01")
                        header("x-api-key", token)
                    } else if (token.isNotEmpty()) header(HttpHeaders.Authorization, "Bearer $token")
                }
                if (!response.status.isSuccess()) return ModelList(status = response.status.value)
                val root = json.parseToJsonElement(response.bodyAsText()) as JsonObject
                val ids = (root["data"] as JsonArray).mapNotNull {
                    val id = (it as? JsonObject)?.get("id") as? JsonPrimitive
                    id?.content?.takeIf { value -> id.isString && value.isNotBlank() && value.length <= 256 && value.none(Char::isISOControl) }
                }.distinct().sorted()
                ModelList(ids, 200)
            } finally {
                client.close()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: io.ktor.client.plugins.HttpRequestTimeoutException) {
            ModelList(status = -3)
        } catch (_: IOException) {
            ModelList(status = -6)
        } catch (_: Exception) {
            ModelList(status = -2)
        }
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
        if (cleanModel.isEmpty() || cleanModel.length > 256 || cleanModel.any(Char::isISOControl)) return AiSettingsResult.Rejected(AiAnalysisError.InvalidModel)
        val previous = settings()
        val failure = AiSettingsResult.Rejected(AiAnalysisError.StorageFailure)
        val oldKey = secretStore.readString(KEY_API_KEY)
        val changed = previous.baseUrl != endpoint
        if (changed && previous.baseUrl.isNotEmpty()) {
            val old = slot(previous.baseUrl)
            if (!settingsStore.writeString(old, previous.model)) return failure
            if (oldKey.isNotEmpty() && !secretStore.writeString(old + "_key", oldKey)) return failure
        }
        val backup = slot(endpoint) + "_key"
        val savedKey = secretStore.readString(backup)
        val previousRaw = settingsStore.readString(KEY_SETTINGS)
        val next = when {
            apiKey.isNotBlank() -> apiKey.trim()
            !keepApiKey -> ""
            changed -> savedKey
            else -> oldKey
        }
        if (oldKey.isNotEmpty() && changed && !secretStore.remove(KEY_API_KEY)) return failure
        if (!settingsStore.writeString(KEY_SETTINGS, encoded)) {
            if (changed && oldKey.isNotEmpty()) secretStore.writeString(KEY_API_KEY, oldKey)
            return failure
        }
        if (saveKey(next, false) != AiSettingsResult.Saved ||
            (savedKey.isNotEmpty() && !secretStore.remove(backup))
        ) {
            if (secretStore.remove(KEY_API_KEY) && settingsStore.writeString(KEY_SETTINGS, previousRaw) && oldKey.isNotEmpty()) {
                secretStore.writeString(KEY_API_KEY, oldKey)
            }
            return failure
        }
        AiSettingsResult.Saved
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

    private suspend fun post(target: Target, payload: String, probe: Boolean = false): Reply {
        val claude = target.endpoint == CLAUDE
        val body = if (claude) {
            val messages = (json.parseToJsonElement(payload) as JsonObject).getValue("messages") as JsonArray
            buildJsonObject {
                put("model", target.model)
                put("max_tokens", if (probe) 32 else 2048)
                if (!probe) put("system", (messages.first() as JsonObject).getValue("content"))
                put("messages", buildJsonArray { add(messages.last()) })
            }.toString()
        } else payload
        val client = clientProvider.client.config { followRedirects = false; expectSuccess = false }
        return try {
            val route = if (claude) "messages" else "chat/completions"
            val response = client.post("${target.endpoint}/$route") {
                accept(ContentType.Application.Json)
                if (claude) {
                    header("anthropic-version", "2023-06-01")
                    header("x-api-key", target.apiKey)
                } else if (target.apiKey.isNotBlank()) header(HttpHeaders.Authorization, "Bearer ${target.apiKey}")
                header(HttpHeaders.UserAgent, USER_AGENT)
                timeout { requestTimeoutMillis = if (probe) 20000L else REQUEST_TIMEOUT_MILLIS }
                setBody(TextContent(body, ContentType.Application.Json))
            }
            if (response.status.isSuccess()) Reply.Content(response.contentOrNull(claude))
            else Reply.Failed(errorFor(response.status.value), response.status.value)
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            logger.warn("AI 请求失败 (${failure::class.simpleName})")
            Reply.Failed(AiAnalysisError.Unreachable, if (failure is io.ktor.client.plugins.HttpRequestTimeoutException) -3 else -2)
        } finally {
            client.close()
        }
    }

    private fun decodeSettings(raw: String): StoredSettings? =
        try {
            json.decodeFromString(StoredSettings.serializer(), raw)
        } catch (e: SerializationException) {
            logger.warn("Ignored malformed AI analysis settings (${e::class.simpleName})")
            null
        }

    private suspend fun HttpResponse.contentOrNull(claude: Boolean): String? {
        val text =
            try {
                bodyAsText()
            } catch (e: IOException) {
                logger.warn("AI interpretation body could not be read (${e::class.simpleName})")
                return null
            }
        return try {
            if (claude) {
                val blocks = (json.parseToJsonElement(text) as? JsonObject)?.get("content") as? JsonArray
                blocks?.mapNotNull { block ->
                    val item = block as? JsonObject ?: return@mapNotNull null
                    if (item["type"] != JsonPrimitive("text")) return@mapNotNull null
                    (item["text"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                }?.joinToString("\n")
            } else contentOf(text)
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
private const val CLAUDE = "https://api.anthropic.com/v1"
private const val USER_AGENT = "StarNexus-AiAnalysis/1.0"

private const val RATE_LIMITED_STATUS = 429
private val UNAUTHORIZED_STATUSES = setOf(401, 403)
