package zed.rainxch.core.domain.model.analysis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiTaskTest {
    private val facts = AiProjectFacts(
        project = "owner/editor",
        host = "github.com",
        description = "A text editor",
        license = "MIT",
        stars = 42,
        selectedTag = "v2",
        releaseNotes = "Added dark mode",
        runtimeRequirements = listOf("JAVA"),
        assets = listOf(AiProjectFacts.AiAssetFact("editor.jar", 4096)),
        localFindings = listOf("RUNTIME_MISSING"),
    )

    @Test
    fun summaryUsesSelectedNotesWithoutInventoryOrRatings() {
        val sheet = AiTask.RELEASE.sheet(facts)
        assertTrue("Added dark mode" in sheet && "v2" in sheet)
        assertFalse("stars:" in sheet || "RUNTIME_MISSING" in sheet || "editor.jar" in sheet)
    }

    @Test
    fun compareRequiresBaselineAndSeparatesBothSides() {
        assertFailsWith<IllegalArgumentException> { AiTask.COMPARE.sheet(facts) }
        val prior = AiTask.pin(facts.copy(project = "other/editor"))
        val text = AiTask.COMPARE.sheet(facts, prior)
        assertTrue(text.startsWith("A:\nproject: other/editor"))
        assertTrue("\nB:\nproject: owner/editor" in text)
        assertFalse("Added dark mode" in text || "RUNTIME_MISSING" in text)
    }

    @Test
    fun eachTaskKeepsOnlyItsOwnContext() {
        for (task in AiTask.entries.filterNot { it == AiTask.COMPARE || it == AiTask.RECOMMEND }) {
            assertFalse("other/editor" in task.sheet(facts, "other/editor"))
        }
        assertEquals(AiFactSheet.build(facts), AiTask.GENERAL.sheet(facts))
        assertTrue("A text editor" in AiTask.EXPLAIN.sheet(facts))
        assertTrue("stars: 42" in AiTask.HEALTH.sheet(facts))
        assertTrue("license: MIT" in AiTask.BUILD.sheet(facts))
        for (task in listOf(AiTask.RUNTIME, AiTask.TROUBLESHOOT)) {
            val sheet = task.sheet(facts)
            assertTrue("JAVA" in sheet && "editor.jar" in sheet)
            assertFalse("RUNTIME_MISSING" in sheet || "Added dark mode" in sheet)
        }
    }
}
