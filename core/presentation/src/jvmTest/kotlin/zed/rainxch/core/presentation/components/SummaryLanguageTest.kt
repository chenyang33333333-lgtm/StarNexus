package zed.rainxch.core.presentation.components

import zed.rainxch.core.presentation.components.cards.summaryLanguage
import kotlin.test.Test
import kotlinx.coroutines.async
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import zed.rainxch.core.presentation.components.cards.LocalSummaryTranslator
import zed.rainxch.core.presentation.components.cards.SummaryTranslator
import zed.rainxch.core.presentation.components.cards.translatedSummary
import kotlin.test.assertEquals

class SummaryLanguageTest {
    @Test
    fun queuedCardWaitsUntilBothPagesReleasePriority() = kotlinx.coroutines.runBlocking {
        val translator = SummaryTranslator("zh-CN") { _, _ -> "ok" }
        val first = translator.prioritizePage()
        val second = translator.prioritizePage()
        val card = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { translator.request("Editor") }
        first()
        kotlinx.coroutines.yield()
        kotlin.test.assertFalse(card.isCompleted)
        second()
        assertEquals("ok", kotlinx.coroutines.withTimeout(2000) { card.await() })
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun updatesVisibleSummaryWithoutStaleLanguage() {
        val translator = mutableStateOf<SummaryTranslator?>(null)
        var visible = ""
        val scene = ImageComposeScene(width = 200, height = 100) {
            CompositionLocalProvider(LocalSummaryTranslator provides translator.value) {
                visible = translatedSummary("Editor").text
            }
        }
        fun expect(value: String) {
            for (frame in 1..100) {
                scene.render().close()
                if (visible == value) return
                Thread.sleep(10)
            }
            assertEquals(value, visible)
        }
        try {
            expect("Editor")
            translator.value = SummaryTranslator("zh-CN") { _, target -> target }
            expect("zh-CN")
            translator.value = SummaryTranslator("zh-TW") { _, target -> target }
            scene.render().close()
            assertEquals("Editor", visible)
            expect("zh-TW")
            translator.value = null
            expect("Editor")
        } finally {
            scene.close()
        }
    }

    @Test
    fun normalizesAppAndSystemTags() {
        assertEquals("zh-CN", summaryLanguage("zh_Hans_CN"))
        assertEquals("zh-TW", summaryLanguage("zh-Hant"))
        assertEquals("zh-TW", summaryLanguage("zh-HK"))
        assertEquals("en", summaryLanguage("en-US"))
        assertEquals("ja", summaryLanguage("ja"))
    }
}
