package zed.rainxch.core.data.services.external

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AlternativeCatalogTest {
    @Test
    fun searchesReferenceNameAndLocalizedPurposeWithoutDuplicates() {
        val recording = AlternativeCatalog.Purpose.RECORDING
        val labels = mapOf(recording to "录屏")
        fun find(term: String) = AlternativeCatalog.search(term, null, labels, emptyMap())
        assertEquals(AlternativeCatalog.forPurpose(recording), find("bandicam"))
        assertEquals(listOf(AlternativeCatalog.App.OBS), find("录屏  OBS"))
        assertEquals(1, find("ShareX").size)
        assertTrue(AlternativeCatalog.search("Snagit", recording, labels, emptyMap()).isEmpty())
    }

    @Test
    fun mapsEveryPurposeToValidDistinctRepositories() {
        for (purpose in AlternativeCatalog.Purpose.entries) {
            val apps = AlternativeCatalog.forPurpose(purpose)
            assertTrue(apps.isNotEmpty())
            val list = SetupList.parse("").addProjects("Tools", apps.map { it.project })
            assertEquals(apps.size, list.rows.size)
            apps.forEach { assertEquals("https://github.com/" + it.repository, it.project.url) }
        }
    }

    @Test
    fun doesNotReplaceAnExistingPreferredSource() {
        val original = SetupList.parse("Tools | winget:ShareX.ShareX | github:sharex/sharex")
        val apps = AlternativeCatalog.forPurpose(AlternativeCatalog.Purpose.SCREENSHOT)
        val merged = original.addProjects("Other", apps.map { it.project })
        assertEquals(original.text, merged.rows.first())
        assertEquals(listOf("Other | github:flameshot-org/flameshot"), merged.rows.drop(1))
    }
}
