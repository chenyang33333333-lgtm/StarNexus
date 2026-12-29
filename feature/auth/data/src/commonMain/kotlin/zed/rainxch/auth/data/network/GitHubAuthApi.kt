package zed.rainxch.auth.data.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.json.Json
import zed.rainxch.auth.domain.repository.RejectedKind
import zed.rainxch.core.data.dto.GithubDeviceStartDto
import zed.rainxch.core.data.dto.GithubDeviceTokenErrorDto
import zed.rainxch.core.data.dto.GithubDeviceTokenSuccessDto
import zed.rainxch.core.data.network.createPlatformHttpClient
import zed.rainxch.core.domain.model.settings.ProxyConfig

private const val REQUEST_TIMEOUT_MS = 12_000L
private val authJson = Json { ignoreUnknownKeys = true }

// 只向上层传递已知的授权状态，不拼接服务端返回的描述、设备码或响应正文。
internal fun devicePollError(status: Int, body: String): Exception {
    if (status == 429) return IllegalStateException("slow_down")
    if (status in 500..599 || status == 408) return java.io.IOException("GitHub HTTP $status")
    val code = runCatching {
        authJson.decodeFromString(GithubDeviceTokenErrorDto.serializer(), body).error
    }.getOrNull()
    return when (code) {
        "authorization_pending", "slow_down", "access_denied" -> IllegalStateException(code)
        "expired_token", "expired_device_code", "token_expired", "bad_verification_code",
        "incorrect_device_code" -> IllegalStateException("expired_token")
        else -> IllegalStateException("GitHub device authorization HTTP $status")
    }
}

class GitHubAuthApi(
    proxyConfigFlow: StateFlow<ProxyConfig>,
    appScope: CoroutineScope,
) {
    private val json = authJson

    private val initialProxy = proxyConfigFlow.value

    @Volatile
    private var currentHttp: HttpClient = buildHttp(initialProxy)

    @Volatile
    private var currentValidationHttp: HttpClient = buildValidationHttp(initialProxy)

    init {
        proxyConfigFlow
            // 先对比创建客户端时的配置，避免漏掉协程订阅前的代理变化。
            .onStart { emit(initialProxy) }
            .distinctUntilChanged()
            .drop(1)
            .onEach { config ->
                val previousHttp = currentHttp
                val previousValidationHttp = currentValidationHttp
                currentHttp = buildHttp(config)
                currentValidationHttp = buildValidationHttp(config)
                previousHttp.close()
                previousValidationHttp.close()
            }.launchIn(appScope)
    }

    val http: HttpClient get() = currentHttp

    private val validationHttp: HttpClient get() = currentValidationHttp

    private fun buildHttp(proxyConfig: ProxyConfig): HttpClient =
        createPlatformHttpClient(proxyConfig).config {
            followRedirects = false
            install(ContentNegotiation) { json(json) }

            install(HttpTimeout) {
                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                connectTimeoutMillis = 30_000
                socketTimeoutMillis = 30_000
            }
        }

    private fun buildValidationHttp(proxyConfig: ProxyConfig): HttpClient =
        createPlatformHttpClient(proxyConfig).config {
            followRedirects = false
            install(ContentNegotiation) { json(json) }
            install(HttpTimeout) {
                requestTimeoutMillis = 10_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 10_000
            }
        }

    suspend fun startDeviceFlowDirect(clientId: String): GithubDeviceStartDto =
        run {
            val res =
                http.post("https://github.com/login/device/code") {
                    accept(ContentType.Application.Json)
                    headers.append(HttpHeaders.UserAgent, "GithubStore/1.0 (DeviceFlow)")
                    contentType(ContentType.Application.FormUrlEncoded)
                    setBody(
                        FormDataContent(
                            Parameters.build {
                                append("client_id", clientId)
                                append("scope", "repo")
                            },
                        ),
                    )
                }
            val status = res.status
            val text = res.bodyAsText()

            if (!status.isSuccessLike()) throw BackendHttpException(status.value, "GitHub device/code HTTP ${status.value}")
            decodeStart(text)
        }

    private fun decodeStart(text: String): GithubDeviceStartDto =
        try {
            json.decodeFromString(GithubDeviceStartDto.serializer(), text)
        } catch (_: kotlinx.serialization.SerializationException) {
            error("GitHub 授权响应格式异常")
        }

    suspend fun pollDeviceTokenDirect(
        clientId: String,
        deviceCode: String,
    ): Result<GithubDeviceTokenSuccessDto> {
        return try {
            val res =
                // 由授权流程控制间隔，避免 HTTP 层在同一轮重复提交。
                validationHttp.post("https://github.com/login/oauth/access_token") {
                    accept(ContentType.Application.Json)
                    headers.append(HttpHeaders.UserAgent, "GithubStore/1.0 (DeviceFlow)")
                    contentType(ContentType.Application.FormUrlEncoded)

                    timeout {
                        socketTimeoutMillis = 30_000
                    }

                    setBody(
                        FormDataContent(
                            Parameters.build {
                                append("client_id", clientId)
                                append("device_code", deviceCode)
                                append("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                            },
                        ),
                    )
                }
            val status = res.status
            val text = res.bodyAsText()

            parsePoll(status, text)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startDeviceFlowViaBackend(backendOrigin: String): GithubDeviceStartDto {
        val res =
            http.post("$backendOrigin/v1/auth/device/start") {
                accept(ContentType.Application.Json)
                headers.append(HttpHeaders.UserAgent, "GithubStore/1.0 (DeviceFlow)")
                timeout {
                    requestTimeoutMillis = 10_000
                    socketTimeoutMillis = 10_000
                }
            }
        val status = res.status
        if (!status.isSuccessLike()) throw BackendHttpException(status.value, "Backend device/start HTTP ${status.value}")
        return decodeStart(res.bodyAsText())
    }

    private fun parsePoll(status: HttpStatusCode, text: String): Result<GithubDeviceTokenSuccessDto> {
        if (status.isSuccessLike()) {
            try {
                val token = json.decodeFromString(GithubDeviceTokenSuccessDto.serializer(), text)
                if (token.accessToken.isNotBlank()) return Result.success(token)
            } catch (_: kotlinx.serialization.SerializationException) {
                // 授权尚未完成时也可能返回 HTTP 200。
            }
        }
        return Result.failure(devicePollError(status.value, text))
    }

    suspend fun pollDeviceTokenViaBackend(
        backendOrigin: String,
        deviceCode: String,
    ): Result<GithubDeviceTokenSuccessDto> {
        return try {
            val res =
                http.post("$backendOrigin/v1/auth/device/poll") {
                    accept(ContentType.Application.Json)
                    headers.append(HttpHeaders.UserAgent, "GithubStore/1.0 (DeviceFlow)")
                    contentType(ContentType.Application.FormUrlEncoded)
                    timeout {
                        socketTimeoutMillis = 30_000
                    }
                    setBody(
                        FormDataContent(
                            Parameters.build {
                                append("device_code", deviceCode)
                            },
                        ),
                    )
                }
            val status = res.status
            if (status.value in 500..599) {
                return Result.failure(BackendHttpException(status.value, "Backend device/poll HTTP ${status.value}"))
            }
            parsePoll(status, res.bodyAsText())
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun validatePersonalAccessToken(token: String): PatValidation =
        try {
            val res =
                validationHttp.get("https://api.github.com/user") {
                    accept(ContentType.Application.Json)
                    header(HttpHeaders.Authorization, "Bearer $token")
                    header(HttpHeaders.UserAgent, "GithubStore/1.0 (PAT-validate)")
                }
            val status = res.status
            when {
                status.isSuccessLike() -> {
                    PatValidation.Valid
                }

                status == HttpStatusCode.Unauthorized -> {
                    PatValidation.Rejected(RejectedKind.BadCredentials)
                }

                status == HttpStatusCode.Forbidden -> {
                    PatValidation.Rejected(RejectedKind.InsufficientScope)
                }

                status.value in 400..499 -> {
                    PatValidation.Rejected(RejectedKind.Other(status.value))
                }

                else -> {
                    PatValidation.Unreachable("HTTP ${status.value}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PatValidation.Unreachable("network error")
        }

    private fun HttpStatusCode.isSuccessLike(): Boolean = value in 200..299

}
