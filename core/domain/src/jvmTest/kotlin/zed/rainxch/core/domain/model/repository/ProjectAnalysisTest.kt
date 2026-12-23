package zed.rainxch.core.domain.model.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ProjectAnalysisTest {
    @Test
    fun multiplePositiveSignalsProduceAGoodResult() {
        val analysis = ProjectAnalysis.assess(evidence(), ready(), stars = 100)
        assertEquals(ProjectAnalysis.Level.GOOD, analysis.level)
        assertEquals(
            listOf(
                ProjectAnalysis.Finding.OFFICIAL_SOURCE,
                ProjectAnalysis.Finding.ACTIVE_MAINTENANCE,
                ProjectAnalysis.Finding.INSTALLABLE_ASSET,
            ),
            analysis.findings,
        )
    }

    @Test
    fun missingOrIsolatedEvidenceStaysUnknown() {
        val missing = ProjectAnalysis.assess(null, null, null)
        assertEquals(ProjectAnalysis.Level.UNKNOWN, missing.level)
        assertEquals(emptyList(), missing.findings)

        val onlyReady = ProjectAnalysis.assess(null, ready(), stars = null)
        assertEquals(ProjectAnalysis.Level.UNKNOWN, onlyReady.level)
        assertEquals(listOf(ProjectAnalysis.Finding.INSTALLABLE_ASSET), onlyReady.findings)
    }

    @Test
    fun staleMaintenanceNeedsAttention() {
        val stale = evidence().copy(maintenance = SourceEvidence.Maintenance.STALE)
        val analysis = ProjectAnalysis.assess(stale, ready(), stars = 100)
        assertEquals(ProjectAnalysis.Level.ATTENTION, analysis.level)
        assertFalse(ProjectAnalysis.Finding.ACTIVE_MAINTENANCE in analysis.findings)
        assertEquals(true, ProjectAnalysis.Finding.STALE_MAINTENANCE in analysis.findings)
    }

    @Test
    fun onlyLowNonNegativeStarCountsAreFlagged() {
        val low = ProjectAnalysis.assess(evidence(), ready(), stars = 9)
        assertEquals(ProjectAnalysis.Level.ATTENTION, low.level)
        assertEquals(true, ProjectAnalysis.Finding.LOW_ADOPTION in low.findings)

        listOf(null, -1, 10, 100).forEach { stars ->
            val analysis = ProjectAnalysis.assess(evidence(), ready(), stars)
            assertFalse(ProjectAnalysis.Finding.LOW_ADOPTION in analysis.findings)
        }
    }

    @Test
    fun noCompatiblePackageNeedsAttention() {
        val noMatch = Runnability.assess(true, emptyList(), 2, true, null)
        val analysis = ProjectAnalysis.assess(evidence(), noMatch, stars = 100)
        assertEquals(ProjectAnalysis.Level.ATTENTION, analysis.level)
        assertEquals(true, ProjectAnalysis.Finding.NO_COMPATIBLE_ASSET in analysis.findings)
    }

    @Test
    fun abnormalReleaseEvidenceIsAlwaysRisk() {
        val expected =
            mapOf(
                SourceEvidence.Notice.PUBLISHER_MISMATCH to ProjectAnalysis.Finding.PUBLISHER_MISMATCH,
                SourceEvidence.Notice.FUTURE_RELEASE to ProjectAnalysis.Finding.FUTURE_RELEASE,
                SourceEvidence.Notice.DUPLICATE_TAG to ProjectAnalysis.Finding.DUPLICATE_TAG,
            )
        expected.forEach { (notice, finding) ->
            val analysis = ProjectAnalysis.assess(evidence().copy(notices = listOf(notice)), ready(), stars = 100)
            assertEquals(ProjectAnalysis.Level.RISK, analysis.level)
            assertEquals(true, finding in analysis.findings)
        }

        val thirdParty = evidence().copy(origin = SourceEvidence.Origin.THIRD_PARTY, notices = emptyList())
        assertEquals(ProjectAnalysis.Level.RISK, ProjectAnalysis.assess(thirdParty, ready(), 100).level)
    }

    @Test
    fun riskTakesPrecedenceOverAttentionAndPositiveSignals() {
        val evidence =
            evidence().copy(
                maintenance = SourceEvidence.Maintenance.STALE,
                notices = listOf(SourceEvidence.Notice.FUTURE_RELEASE),
            )
        val noMatch = Runnability.assess(true, emptyList(), 2, true, null)
        assertEquals(ProjectAnalysis.Level.RISK, ProjectAnalysis.assess(evidence, noMatch, stars = 0).level)
    }

    private fun evidence() =
        SourceEvidence.of(
            sourceHost = "github.com",
            publisher = "owner",
            owner = "owner",
            pushedAtEpochSeconds = 100,
            nowEpochSeconds = 110,
        )

    private fun ready() = Runnability.assess(true, listOf("app-x86_64.msi"), 1, true, "app-x86_64.msi")
}
