package zed.rainxch.githubstore

import kotlin.test.Test
import kotlin.test.assertTrue
import zed.rainxch.githubstore.app.whatsnew.WhatsNewLoaderImpl
import zed.rainxch.githubstore.app.whatsnew.KnownWhatsNewVersionCodes
import zed.rainxch.tweaks.presentation.feedback.FeedbackState
import zed.rainxch.tweaks.presentation.feedback.model.FeedbackChannel
import zed.rainxch.tweaks.presentation.feedback.model.DiagnosticsInfo
import zed.rainxch.tweaks.presentation.feedback.util.FeedbackComposer
import kotlin.test.assertEquals
import zed.rainxch.core.domain.model.announcement.WhatsNewEntry
import zed.rainxch.core.domain.model.announcement.WhatsNewSection
import zed.rainxch.core.domain.model.announcement.WhatsNewSectionType
import zed.rainxch.profile.presentation.whatsnew.historyCards

class HistoryCardsTest {
    @Test
    fun feedbackTargetsProjectAndDoesNotAttachAccountByDefault() {
        val state = FeedbackState(title = "标题 & test", description = "描述 #1",
            diagnostics = DiagnosticsInfo("test", "test", "test", "zh", null, "sample-user", "test", "test"))
        val issue = FeedbackComposer.composeUrl(state, FeedbackChannel.GITHUB)
        assertTrue(issue.startsWith("https://github.com/chenyang33333333-lgtm/StarNexus/issues/new?"))
        assertTrue("sample-user" !in issue && "Diagnostics" !in issue)
        assertTrue("sample-user" in FeedbackComposer.composeUrl(state.copy(attachDiagnostics = true), FeedbackChannel.GITHUB))
        assertTrue(FeedbackComposer.composeUrl(state, FeedbackChannel.EMAIL).startsWith("mailto:?subject="))
    }

    @Test
    fun localizedHistoryLoadsAllIndexedVersions() = kotlinx.coroutines.runBlocking {
        val locales = object : zed.rainxch.core.data.services.LocalizationManager {
            override fun getCurrentLanguageCode() = "zh_Hant_TW"
            override fun getPrimaryLanguageCode() = "zh"
            override fun setActiveLanguageTag(tag: String?) = Unit
        }
        val logger = object : zed.rainxch.core.domain.logging.KomiStoreLogger {
            override fun debug(message: String) = Unit
            override fun info(message: String) = Unit
            override fun warn(message: String) = error(message)
            override fun error(message: String, throwable: Throwable?) = throw AssertionError(message)
        }
        val loader = WhatsNewLoaderImpl(locales, logger)
        val entries = listOf("en", "zh-CN", "zh-TW").map { tag ->
            loader.loadAll(tag).also { history ->
                assertEquals(KnownWhatsNewVersionCodes.ALL, history.map { it.versionCode })
                assertTrue(history.all { it.sections.isNotEmpty() })
            }
        }
        assertEquals(entries[2], loader.loadAll(null))
        assertEquals(entries[1], loader.loadAll("zh_Hans_CN"))
        assertEquals(3, entries.distinct().size)
    }

    @Test
    fun onlyHistoricalBatchesMerge() {
        val items = (79..82).map {
            WhatsNewEntry(it, "2.5." + (it - 79), "2026-12-28",
                listOf(WhatsNewSection(WhatsNewSectionType.FIXED, listOf("修复", it.toString()))))
        }
        val cards = historyCards(items)
        assertEquals(listOf("2.5.3", "2.5.2", "2.5.0 – 2.5.1"), cards.map { it.versionName })
        assertEquals(listOf("修复", "80", "79"), cards.last().sections.single().bullets)
        assertEquals("2.5.0", items.first().versionName)
        assertEquals(2, historyCards(listOf(items.first(), items[1].copy(releaseDate = "2026-12-29"))).size)
    }
}
