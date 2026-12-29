package zed.rainxch.core.presentation.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.core.presentation.utils.ActivityHistory

class ActivityHistoryTest {
    @Test
    fun boundedHistoryAndReadState() {
        val history = ActivityHistory()
        repeat(105) { history.post("t", it.toString()) }
        assertEquals(100, history.unread)
        assertEquals("104", history.entries.first().message)
        history.read()
        assertEquals(0, history.unread)
        history.post("x", "y", true)
        assertEquals(1, history.unread)
        history.clear()
        assertEquals(0, history.entries.size)
        assertEquals(0, history.unread)
    }

    @Test
    fun skipsInitialAndRepeatedStagesButAllowsRetry() {
        val history = ActivityHistory()
        fun step(stage: DownloadStage) = history.changes(mapOf("a" to stage))
        assertEquals(emptySet(), step(DownloadStage.Completed))
        assertEquals(emptySet(), step(DownloadStage.Downloading))
        assertEquals(setOf("a"), step(DownloadStage.Failed))
        assertEquals(emptySet(), step(DownloadStage.Failed))
        assertEquals(emptySet(), step(DownloadStage.Queued))
        assertEquals(setOf("a"), step(DownloadStage.Failed))
        assertEquals(emptySet(), history.changes(emptyMap()))
        assertEquals(setOf("a"), step(DownloadStage.AwaitingInstall))
    }
}
