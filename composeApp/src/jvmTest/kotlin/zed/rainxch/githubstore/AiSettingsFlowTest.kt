package zed.rainxch.githubstore

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlin.test.*
import zed.rainxch.core.domain.model.analysis.*
import zed.rainxch.core.domain.repository.AiAnalysisRepository
import zed.rainxch.core.domain.repository.AiProfile
import zed.rainxch.core.domain.repository.ModelList
import zed.rainxch.tweaks.presentation.aisettings.AiSettingsAction
import zed.rainxch.tweaks.presentation.aisettings.AiSettingsViewModel

class AiSettingsFlowTest {
    @Test
    fun delayedDiscoveryCannotReplaceCurrentListOrTriggerInference() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val returned = CompletableDeferred<Unit>()
        val calls = mutableListOf<Pair<String, String>>()
        var probes = 0
        val first = "https://api.openai.com/v1"
        val second = "http://localhost:11434/v1"
        val fake = object : AiAnalysisRepository {
            override suspend fun settings() = AiAnalysisSettings(first, "")
            override suspend fun profile(url: String) = AiProfile("", false)
            override suspend fun models(url: String, key: String): ModelList {
                calls += url to key
                if (url == first) {
                    started.complete(Unit)
                    withContext(NonCancellable) { release.await() }
                    returned.complete(Unit)
                    return ModelList(listOf("obsolete"), 200)
                }
                return ModelList(listOf("local"), 200)
            }
            override suspend fun testInference(url: String, model: String, key: String): Int {
                probes++
                return 200
            }
            override suspend fun clearKey(url: String) = error("不应清除")
            override suspend fun hasApiKey() = false
            override suspend fun saveSettings(baseUrl: String, model: String, apiKey: String, keepApiKey: Boolean) = error("不应保存")
            override suspend fun interpret(factSheet: String, languageTag: String, task: AiTask, preview: AiAnalysisSettings?) = error("不应发送项目")
        }
        val vm = AiSettingsViewModel(fake)
        withTimeout(8000) {
            vm.state.first { !it.isLoading }
            withContext(Dispatchers.Main) {
                vm.onAction(AiSettingsAction.OnApiKeyChanged("part"))
                vm.onAction(AiSettingsAction.OnApiKeyChanged("test-only"))
            }
            started.await()
            withContext(Dispatchers.Main) { vm.onAction(AiSettingsAction.Select("Ollama", second)) }
            vm.state.first { it.status == 200 }
            release.complete(Unit)
            returned.await()
            withContext(Dispatchers.Main) {
                assertEquals(listOf(first to "test-only", second to ""), calls)
                assertEquals("local", vm.state.value.model)
                assertEquals(listOf("local"), vm.state.value.models)
                assertEquals("", vm.state.value.apiKey)
                assertEquals(0, probes)
                vm.onAction(AiSettingsAction.TestInference)
            }
            vm.state.first { it.inference == 200 }
            withContext(Dispatchers.Main) {
                assertEquals(1, probes)
                vm.onAction(AiSettingsAction.OnModelChanged("changed"))
                assertEquals(0, vm.state.value.inference)
            }
        }
    }
}