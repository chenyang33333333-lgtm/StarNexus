package zed.rainxch.core.data.services.external

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SetupProgressTest {
    private val list = SetupList.parse((1..43).joinToString("\n") { "Tools | github:a/app$it | winget:A.App$it" })

    @Test
    fun batchesKeepOriginalOrderAndCountAppsOnlyOnce() {
        val progress = SetupProgress(list)
        for (size in listOf(20, 20, 3)) {
            val rows = progress.remaining()
            val indices = progress.primaryIndices(rows)
            assertEquals(size, indices.size)
            assertEquals("a/app${progress.checkedCount + 1}", rows[indices.first()].second.identifier)
            indices.forEach { progress.record(rows[it].second, SetupCheck.State.NO_MATCH) }
        }
        assertEquals(43, progress.checkedCount)
        assertTrue(progress.remaining().isEmpty())
        assertTrue(progress.retry().isEmpty())
    }

    @Test
    fun retryTracksIndividualFailuresWithoutReplayingOtherSources() {
        val progress = SetupProgress(list)
        val rows = progress.remaining()
        progress.record(rows[0].second, SetupCheck.State.FAILED)
        progress.record(rows[1].second, SetupCheck.State.CATALOG)
        assertEquals(1, progress.checkedCount)
        assertEquals(listOf(rows[0]), progress.retry())
        assertEquals(rows.drop(2), progress.remaining())
        progress.record(rows[0].second, SetupCheck.State.INSTALLER)
        assertTrue(progress.retry().isEmpty())
        assertEquals(1, progress.checkedCount)
        assertFailsWith<IllegalArgumentException> {
            progress.record(requireNotNull(WindowsSource.parse("github:other/tool")), SetupCheck.State.UNKNOWN)
        }
    }
}
