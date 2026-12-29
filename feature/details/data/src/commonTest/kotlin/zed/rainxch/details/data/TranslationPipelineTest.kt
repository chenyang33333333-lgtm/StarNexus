package zed.rainxch.details.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import zed.rainxch.core.domain.model.settings.TranslationProvider
import zed.rainxch.details.data.repository.TranslationPipeline
import zed.rainxch.details.domain.model.TranslationResult
import zed.rainxch.details.data.translation.TranslationProviderNotConfiguredException
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TranslationPipelineTest {
    @Test
    fun retryOnlyFetchesMissingSectionsAndClearPreservesOtherFiles() = runBlocking {
        val dir = Files.createTempDirectory("sn-partial").toFile()
        try {
            val pipeline = TranslationPipeline(dir::getPath)
            val calls = mutableListOf<String>()
            val chunks = listOf("first" to "\n\n", "second" to "\n", "third" to "")
            suspend fun page() = zed.rainxch.details.data.repository.translateChunks(chunks) { part ->
                pipeline.run(part, "zh-CN", "auto", listOf(primary)) {
                    calls.add(part)
                    if (part == "second" && calls.size == 2) error("404")
                    translated
                }
            }
            assertEquals(TranslationResult("编辑器\n\nsecond\n编辑器", "en", 1), page())
            assertEquals(0, page().failedChunks)
            assertEquals(listOf("first", "second", "third", "second"), calls)
            val other = dir.resolve("notes.txt").apply { writeText("keep") }
            assertEquals(3, pipeline.cacheEntries(false))
            assertEquals(0, pipeline.cacheEntries(true))
            assertEquals("keep", other.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun stalledPrimaryLeavesTimeForBackup() = runBlocking {
        val pipeline = TranslationPipeline({ null }, budgetMillis = 600)
        val calls = mutableListOf<TranslationProvider>()
        val answer = pipeline.run("Editor", "zh-TW", "auto", chain) {
            calls.add(it)
            if (it == primary) kotlinx.coroutines.awaitCancellation()
            translated
        }
        assertEquals(chain, calls)
        assertEquals(translated, answer)
        assertEquals("failed", pipeline.status(primary))
    }

    @Test
    fun invalidCachedPageIsReplacedAndLanguageIsIsolated() = runBlocking {
        val dir = Files.createTempDirectory("sn-recover").toFile()
        try {
            val pipeline = TranslationPipeline(dir::getPath)
            suspend fun lookup(tag: String, value: String) = pipeline.run("Editor", tag, "auto", listOf(primary)) {
                TranslationResult(value, "en")
            }.translatedText
            assertEquals("编辑器", lookup("zh-CN", "编辑器"))
            dir.listFiles()!!.single().writeText("en\n\uFEFF <html>gateway</html>")
            assertEquals("修复", lookup("zh-CN", "修复"))
            assertEquals("編輯器", lookup("zh-TW", "編輯器"))
            assertEquals("修复", lookup("zh-CN", "未命中"))
        } finally {
            dir.listFiles()?.forEach { it.delete() }
            dir.delete()
        }
    }

    @Test
    fun rejectsChallengeAndReportsBackupStatus() = runBlocking {
        val pipeline = TranslationPipeline({ null })
        assertEquals("unknown", pipeline.status(primary))
        assertEquals(translated, pipeline.run("Hello", "zh-CN", "auto", chain) {
            if (it == primary) TranslationResult("  <!DOCTYPE html><html>", null) else translated
        })
        assertEquals("failed", pipeline.status(primary))
        assertEquals("ok", pipeline.status(chain.last()))
    }

    @Test
    fun cancelledPageNeverStartsNextSection() = runBlocking {
        var calls = 0
        assertFailsWith<CancellationException> {
            zed.rainxch.details.data.repository.translateChunks(listOf("a" to "", "b" to "")) {
                calls++
                throw CancellationException()
            }
        }
        assertEquals(1, calls)
    }

    private val primary = TranslationProvider.GOOGLE
    private val chain = listOf(primary, TranslationProvider.MICROSOFT)
    private val translated = TranslationResult("编辑器", "en")

    @Test
    fun cacheSurvivesRestartAndSeparatesInputs() = runBlocking {
        val dir = Files.createTempDirectory("sn-translations").toFile()
        try {
            val calls = AtomicInteger()
            suspend fun load(pipeline: TranslationPipeline, text: String, lang: String) =
                pipeline.run(text, lang, "auto", chain) {
                    calls.incrementAndGet()
                    translated
                }
            val pipeline = TranslationPipeline(dir::getPath)
            List(5) { async { load(pipeline, "Editor", "zh-CN") } }.awaitAll()
            assertEquals(translated, load(TranslationPipeline(dir::getPath), "Editor", "zh-CN"))
            assertEquals(1, calls.get())
            load(pipeline, "Editor", "zh-TW")
            load(pipeline, "New editor", "zh-CN")
            assertEquals(3, calls.get())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun changingBackupsReusesOnlyEnabledProviders() = runBlocking {
        val dir = Files.createTempDirectory("sn-provider-cache").toFile()
        try {
            suspend fun load(providers: List<TranslationProvider>, request: () -> TranslationResult) =
                TranslationPipeline(dir::getPath).run("Editor", "zh-CN", "auto", providers) { request() }
            load(listOf(primary)) { translated }
            assertEquals(translated, load(chain) { error("不应联网") })
            assertEquals(translated, load(chain.reversed()) { error("不应联网") })
            val other = TranslationResult("其他译文", "en")
            assertEquals(other, load(chain.drop(1)) { other })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun missingBackupKeyDoesNotMaskServiceFailure() = runBlocking {
        val error = assertFailsWith<IllegalStateException> {
            TranslationPipeline({ null }).run("Editor", "zh-CN", "auto", chain) {
                if (it == primary) error("HTTP 429")
                throw TranslationProviderNotConfiguredException("未配置")
            }
        }
        assertEquals("HTTP 429", error.message)
    }

    @Test
    fun retriesThenUsesOnlyEnabledServices() = runBlocking {
        val calls = mutableListOf<TranslationProvider>()
        val result = TranslationPipeline({ null }).run("Editor", "zh-CN", "auto", chain) {
            calls.add(it)
            if (it == primary) throw IOException()
            translated
        }
        assertEquals(translated, result)
        assertEquals(listOf(primary) + chain, calls)
    }

    @Test
    fun cancellationNeverForwardsText() = runBlocking {
        var calls = 0
        assertFailsWith<CancellationException> {
            TranslationPipeline({ null }).run("Editor", "zh-CN", "auto", chain) {
                calls++
                throw CancellationException()
            }
        }
        assertEquals(1, calls)
    }

    @Test
    fun explicitRetryCanRecoverDuringPause() = runBlocking {
        val pipeline = TranslationPipeline({ null })
        repeat(3) {
            assertFailsWith<IllegalStateException> {
                pipeline.run("a", "zh", "auto", listOf(primary)) { error("429") }
            }
        }
        assertEquals("paused", pipeline.status(primary))
        assertEquals(translated, pipeline.run("a", "zh", "auto", listOf(primary), retry = true) { translated })
        assertEquals("ok", pipeline.status(primary))
    }

    @Test
    fun pausesAndRecovers() = runBlocking {
        var time = 0L
        val pipeline = TranslationPipeline({ null }) { time }
        var attempts = 0
        suspend fun load() = pipeline.run("Editor", "zh-CN", "auto", chain) {
            if (it == primary) {
                attempts++
                check(time > 0)
            }
            translated
        }
        repeat(4) { load() }
        assertEquals(3, attempts)
        time = 31_000
        load()
        assertEquals(4, attempts)
    }
}
