package zed.rainxch.core.domain.model.analysis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiFactSheetTest {
    @Test
    fun datesFollowTheCivilCalendar() {
        with(AiFactSheet) {
            assertEquals("1970-01-01", 0L.toDate())
            assertEquals("2000-02-29", 951_782_400L.toDate())
            assertEquals("2025-01-01", 1_735_689_600L.toDate())
            assertEquals("2026-12-25", 1_798_156_800L.toDate())
        }
    }

    @Test
    fun sizesUseBinaryUnits() {
        with(AiFactSheet) {
            assertEquals("512 B", formatSize(512))
            assertEquals("1.5 KB", formatSize(1536))
            assertEquals("2 MB", formatSize(2L * 1024 * 1024))
            assertEquals("1.5 GB", formatSize(1_610_612_736L))
        }
    }

    @Test
    fun onlyKnownFactsAreWrittenAndLongTextIsBounded() {
        val sheet =
            AiFactSheet.build(
                AiProjectFacts(
                    project = "owner/app",
                    host = "github.com",
                    description = "  a   tool\nwith newlines ".repeat(60),
                    stars = 0,
                    license = null,
                    topics = emptyList(),
                    assets = (1..30).map { AiProjectFacts.AiAssetFact("a$it.zip", 10) },
                    releaseNotes = "n".repeat(2000),
                    localFindings = listOf("OFFICIAL_SOURCE"),
                    runtimeRequirements = listOf("JAVA", "WEBVIEW2"),
                ),
            )
        val lines = sheet.lines()
        assertTrue("stars: 0" in lines)
        assertFalse(lines.any { it.startsWith("license:") })
        assertFalse(lines.any { it.startsWith("topics:") })
        assertEquals(AiFactSheet.MAX_ASSETS, lines.count { it.startsWith("asset:") })
        assertEquals(AiFactSheet.MAX_DESCRIPTION_LENGTH, lines.first { it.startsWith("description:") }.removePrefix("description: ").length)
        assertEquals(
            AiFactSheet.MAX_RELEASE_NOTES_LENGTH,
            lines.first { it.startsWith("release_notes_excerpt:") }.length - "release_notes_excerpt: ".length,
        )
        assertTrue(lines.first { it.startsWith("description:") }.contains(" a tool"))
        assertTrue("local_rule_findings: OFFICIAL_SOURCE" in lines)
        assertTrue("runtime_requirements: JAVA, WEBVIEW2" in lines)
    }
}
