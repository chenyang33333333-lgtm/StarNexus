package zed.rainxch.core.data.repository

import zed.rainxch.core.domain.model.analysis.AiTask
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import zed.rainxch.core.data.network.HttpClientProvider
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.model.analysis.AiAnalysisError
import zed.rainxch.core.domain.model.analysis.AiAnalysisSettings
import zed.rainxch.core.domain.model.analysis.AiInterpretation
import zed.rainxch.core.domain.model.analysis.AiInterpretationResult
import zed.rainxch.core.domain.model.analysis.AiSettingsResult
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiAnalysisRepositoryImplTest {
    private class MemoryStore : SecureKeyValueStore {
        val values = mutableMapOf<String, String>()
        var rejectValue: String? = null

        override suspend fun readString(
            key: String,
            defaultValue: String,
        ): String = values[key] ?: defaultValue

        override suspend fun writeString(
            key: String,
            value: String,
        ): Boolean {
            if (value == rejectValue) return false
            values[key] = value
            return true
        }

        override suspend fun remove(key: String): Boolean {
            values.remove(key)
            return true
        }
    }

    private class RecordingLogger : KomiStoreLogger {
        val warnings = mutableListOf<String>()

        override fun debug(message: String) = Unit

        override fun info(message: String) = Unit

        override fun warn(message: String) {
            warnings += message
        }

        override fun error(
            message: String,
            throwable: Throwable?,
        ) = Unit
    }

    private var status = HttpStatusCode.OK
    private var responseBody = REPLY
    private val requests = mutableListOf<HttpRequestData>()
    private val bodies = mutableListOf<String>()
    private val settingsStore = MemoryStore()
    private val secretStore = MemoryStore()
    private val logger = RecordingLogger()
    private val repository = AiAnalysisRepositoryImpl(settingsStore, secretStore, provider(), logger)

    private fun provider(): HttpClientProvider =
        object : HttpClientProvider {
            override val client =
                HttpClient(
                    MockEngine { request ->
                        requests += request
                        (request.body as? OutgoingContent.ByteArrayContent)?.let { bodies += it.bytes().decodeToString() }
                        respond(responseBody, status, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                )
        }

    @Test
    fun clearingInactiveKeyKeepsCurrentDestinationAndKey() = runBlocking {
        configure()
        val other = "https://other.example.com/v1"
        repository.saveSettings(other, "other", "other-key", true)
        assertEquals(AiSettingsResult.Saved, repository.clearKey(URL))
        assertFalse(repository.profile(URL).hasKey)
        assertEquals(other, repository.settings().baseUrl)
        repository.models(other, "")
        assertEquals("Bearer other-key", requests.last().headers[HttpHeaders.Authorization])
        assertEquals(AiSettingsResult.Saved, repository.clearKey(other))
        assertFalse(repository.hasApiKey())
    }

    @Test
    fun failedKeyWriteRestoresLastGoodProfile() = runBlocking {
        configure()
        secretStore.rejectValue = "bad-key"
        val result = repository.saveSettings("https://other.example.com", "other", "bad-key", true)
        assertEquals(AiSettingsResult.Rejected(AiAnalysisError.StorageFailure), result)
        val restarted = AiAnalysisRepositoryImpl(settingsStore, secretStore, provider(), logger)
        assertEquals(AiAnalysisSettings(URL, "model-x"), restarted.settings())
        restarted.models(URL, "")
        assertEquals("Bearer secret-key", requests.last().headers[HttpHeaders.Authorization])
    }

    @Test
    fun nativeMessagesUseSeparateSystemAndIgnoreNonTextBlocks() = runBlocking {
        val url = "https://api.anthropic.com/v1"
        configure(url)
        responseBody = buildJsonObject {
            put("content", buildJsonArray {
                add(buildJsonObject { put("type", "thinking"); put("text", "hidden") })
                add(buildJsonObject { put("type", "text"); put("text", CONTENT) })
            })
        }.toString()
        val result = repository.interpret("sample-facts", "zh")
        assertEquals(AiInterpretationResult.Success(AiInterpretation(summary = "ok"), "model-x"), result)
        assertEquals("$url/messages", requests.single().url.toString())
        assertEquals("secret-key", requests.single().headers["x-api-key"])
        assertNull(requests.single().headers[HttpHeaders.Authorization])
        assertTrue("\"system\":" in bodies.single())
        assertTrue("sample-facts" in bodies.single())
        assertEquals(200, repository.testInference(url, "trial", "trial-key"))
        assertEquals("trial-key", requests.last().headers["x-api-key"])
        assertTrue("Reply with OK." in bodies.last())
        assertFalse("sample-facts" in bodies.last())
        assertFalse("\"system\":" in bodies.last())
        assertEquals("model-x", repository.settings().model)
    }

    @Test
    fun explicitTestDoesNotSaveDraftOrForwardStoredKey() = runBlocking {
        configure()
        val local = "http://localhost:11434/v1"
        assertEquals(200, repository.testInference(local, "trial", ""))
        assertNull(requests.single().headers[HttpHeaders.Authorization])
        assertTrue("Reply with OK." in bodies.single())
        assertEquals("$local/chat/completions", requests.single().url.toString())
        assertEquals(-1, repository.testInference("http://remote.example", "trial", ""))
        assertEquals(-4, repository.testInference(local, " ", ""))
        assertEquals(1, requests.size)
        status = HttpStatusCode.TooManyRequests
        assertEquals(429, repository.testInference(local, "trial", ""))
        status = HttpStatusCode.OK
        responseBody = "{}"
        assertEquals(-5, repository.testInference(local, "trial", ""))
        assertEquals(AiAnalysisSettings(URL, "model-x"), repository.settings())
    }

    @Test
    fun modelDiscoveryIsScopedAndDeduplicated() = runBlocking {
        configure()
        responseBody = """{"data":[{"id":"z"},{"id":"a"},{"id":"z"},{"id":null}]}"""
        assertEquals(listOf("a", "z"), repository.models(URL, "").ids)
        assertEquals("Bearer secret-key", requests.last().headers[HttpHeaders.Authorization])
        val local = "http://localhost:11434/v1"
        assertEquals(200, repository.models(local, "").status)
        assertNull(requests.last().headers[HttpHeaders.Authorization])
        assertEquals("$local/models", requests.last().url.toString())
        assertEquals("GET", requests.last().method.value)
        assertEquals(-1, repository.models("http://example.org", "dummy").status)
        assertEquals(2, requests.size)
    }

    @Test
    fun switchingProfilesRestoresModelAndOnlyItsOwnKey() = runBlocking {
        configure()
        val other = "https://other.example.com/v1"
        repository.saveSettings(other, "other", "other-key", true)
        assertEquals("model-x", repository.profile(URL).model)
        assertTrue(repository.profile(URL).hasKey)
        repository.saveSettings(URL, "model-x", "", true)
        repository.models(URL, "")
        assertEquals("Bearer secret-key", requests.last().headers[HttpHeaders.Authorization])
        repository.models(other, "")
        assertEquals("Bearer other-key", requests.last().headers[HttpHeaders.Authorization])
        repository.saveSettings(URL, "model-x", "", false)
        repository.saveSettings(other, "other", "", true)
        assertFalse(repository.profile(URL).hasKey)
    }

    @Test
    fun discoveryReportsFailuresWithoutChangingSettings() = runBlocking {
        configure()
        status = HttpStatusCode.Unauthorized
        assertEquals(401, repository.models(URL, "invalid").status)
        status = HttpStatusCode.OK
        responseBody = "{}"
        assertEquals(-2, repository.models(URL, "").status)
        assertEquals("model-x", repository.settings().model)
        assertTrue(repository.hasApiKey())
    }

    @Test
    fun discoveryHandlesVendorHeadersAndRateLimits() = runBlocking {
        status = HttpStatusCode.TooManyRequests
        val result = repository.models("https://api.anthropic.com/v1", "test-only")
        assertEquals(429, result.status)
        assertEquals("test-only", requests.single().headers["x-api-key"])
        assertNull(requests.single().headers[HttpHeaders.Authorization])
        status = HttpStatusCode.OK
        responseBody = """{"data":[]}"""
        assertTrue(repository.models(URL, "").ids.isEmpty())
        assertNull(requests.last().headers["x-api-key"])
    }

    private suspend fun configure(baseUrl: String = "https://api.example.com/v1") {
        assertEquals(AiSettingsResult.Saved, repository.saveSettings(baseUrl, "model-x", "secret-key", keepApiKey = false))
    }

    @Test
    fun the_request_carries_the_fact_sheet_and_the_stored_key() =
        runBlocking {
            configure()

            val result = repository.interpret("project: owner/app\nstars: 10", "zh")

            assertEquals(AiInterpretationResult.Success(AiInterpretation(summary = "ok"), "model-x"), result)
            val request = requests.single()
            assertEquals("https://api.example.com/v1/chat/completions", request.url.toString())
            assertEquals("Bearer secret-key", request.headers[HttpHeaders.Authorization])
            val body = bodies.single()
            assertTrue(body.contains("\"model\":\"model-x\""))
            assertTrue(body.contains("language: zh"))
            assertTrue(body.contains("project: owner/app\\nstars: 10"))
            assertTrue(body.contains("untrusted data"))
            assertTrue(request.body.contentType?.match(ContentType.Application.Json) == true)
        }

    @Test
    fun a_local_endpoint_needs_no_key() =
        runBlocking {
            repository.saveSettings("http://localhost:11434/v1", "local-model", "", keepApiKey = false)

            val result = repository.interpret("project: a/b", "en")

            assertTrue(result is AiInterpretationResult.Success)
            assertEquals("http://localhost:11434/v1/chat/completions", requests.single().url.toString())
            assertNull(requests.single().headers[HttpHeaders.Authorization])
            assertTrue(bodies.single().contains("\"model\":\"local-model\""))
        }

    @Test
    fun http_failures_become_typed_errors() =
        runBlocking {
            configure()
            listOf(
                HttpStatusCode.Unauthorized to AiAnalysisError.Unauthorized,
                HttpStatusCode.Forbidden to AiAnalysisError.Unauthorized,
                HttpStatusCode.TooManyRequests to AiAnalysisError.RateLimited,
                HttpStatusCode.InternalServerError to AiAnalysisError.Server(500),
            ).forEach { (code, expected) ->
                status = code
                assertEquals(AiInterpretationResult.Failure(expected), repository.interpret("project: a/b", "en"))
            }
        }

    @Test
    fun unusable_replies_become_typed_errors() =
        runBlocking {
            configure()
            val malformed = AiInterpretationResult.Failure(AiAnalysisError.MalformedResponse)
            responseBody = "not json"
            assertEquals(malformed, repository.interpret("x", "en"))
            responseBody = "{\"choices\":[{\"message\":{\"content\":\"   \"}}]}"
            assertEquals(AiInterpretationResult.Failure(AiAnalysisError.EmptyResponse), repository.interpret("x", "en"))
            responseBody = "{\"choices\":[]}"
            assertEquals(malformed, repository.interpret("x", "en"))
        }

    @Test
    fun a_connection_failure_is_reported_as_unreachable() =
        runBlocking {
            configure()
            val broken =
                AiAnalysisRepositoryImpl(
                    settingsStore,
                    secretStore,
                    object : HttpClientProvider {
                        override val client = HttpClient(MockEngine { throw IOException("connection refused") })
                    },
                    logger,
                )

            assertEquals(AiInterpretationResult.Failure(AiAnalysisError.Unreachable), broken.interpret("x", "en"))
            assertEquals(1, logger.warnings.size)
        }

    @Test
    fun unconfigured_settings_never_reach_the_network() =
        runBlocking {
            assertEquals(AiInterpretationResult.Failure(AiAnalysisError.InvalidEndpoint), repository.interpret("x", "en"))
            assertEquals(AiAnalysisSettings(), repository.settings())
            assertFalse(repository.hasApiKey())
            assertTrue(requests.isEmpty())
        }

    @Test
    fun saving_validates_normalizes_and_manages_the_key() =
        runBlocking {
            assertEquals(
                AiSettingsResult.Rejected(AiAnalysisError.InvalidEndpoint),
                repository.saveSettings("http://api.example.com/v1", "m", "k", keepApiKey = false),
            )
            val saved = repository.saveSettings(" https://api.example.com/v1/ ", " m ", " key-1 ", keepApiKey = false)
            assertEquals(AiSettingsResult.Saved, saved)
            assertEquals(AiAnalysisSettings(URL, "m"), repository.settings())
            assertTrue(repository.hasApiKey())

            val kept = repository.saveSettings(URL, "m2", "", keepApiKey = true)
            assertEquals(AiSettingsResult.Saved, kept)
            assertEquals("key-1", secretStore.values["ai_analysis_api_key_v1"])

            val cleared = repository.saveSettings(URL, "m2", "", keepApiKey = false)
            assertEquals(AiSettingsResult.Saved, cleared)
            assertNull(secretStore.values["ai_analysis_api_key_v1"])
            assertFalse(repository.hasApiKey())
        }

    @Test
    fun changedDestinationRequiresFreshPreview() = runBlocking {
        configure()
        val preview = repository.settings()
        repository.saveSettings("https://other.example.com/v1", "model-x", "", keepApiKey = true)
        assertFalse(repository.hasApiKey())
        val reply = repository.interpret("project: a/b", "zh", AiTask.HEALTH, preview)
        assertEquals(AiInterpretationResult.Failure(AiAnalysisError.NotConfigured), reply)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun changedModelCannotReuseAnOldPreview() = runBlocking {
        configure()
        val preview = repository.settings()
        repository.saveSettings(URL, "other", "", keepApiKey = true)
        assertTrue(repository.hasApiKey())
        repository.interpret("project: a/b", "zh", AiTask.RELEASE, preview)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun taskInstructionsRemainSeparateFromThePreviewedFacts() = runBlocking {
        configure()
        for (task in AiTask.entries) {
            val result = repository.interpret("project: a/b", "zh", task, repository.settings())
            assertTrue(result is AiInterpretationResult.Success)
            val body = bodies.last()
            assertTrue(task.instruction in body && "project: a/b" in body)
            assertFalse("secret-key" in body)
        }
    }

    private companion object {
        const val URL = "https://api.example.com/v1"
        const val CONTENT = "{\"summary\":\"ok\",\"positives\":[],\"risks\":[],\"advice\":\"\"}"
        val REPLY =
            buildJsonObject {
                put(
                    "choices",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put(
                                    "message",
                                    buildJsonObject {
                                        put("role", "assistant")
                                        put("content", CONTENT)
                                    },
                                )
                            },
                        )
                    },
                )
            }.toString()
    }
}
