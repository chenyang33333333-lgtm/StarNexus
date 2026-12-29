package zed.rainxch.core.data.network

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import zed.rainxch.core.domain.model.settings.ProxyConfig

class TranslationClientProvider(
    proxyConfigFlow: StateFlow<ProxyConfig>,
) : HttpClientProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()

    private val initialProxy = proxyConfigFlow.value

    @Volatile
    private var currentClient: HttpClient = createPlatformHttpClient(initialProxy)

    init {
        proxyConfigFlow
            // 先对比创建客户端时的配置，避免漏掉协程订阅前的代理变化。
            .onStart { emit(initialProxy) }
            .distinctUntilChanged()
            .drop(1)
            .onEach { config ->
                mutex.withLock {

                    val replacement = createPlatformHttpClient(config)
                    val previous = currentClient
                    currentClient = replacement
                    previous.close()
                }
            }.launchIn(scope)
    }

    override val client: HttpClient get() = currentClient

    fun close() {
        currentClient.close()
        scope.cancel()
    }
}
