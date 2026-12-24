package zed.rainxch.core.domain.model.repository

import zed.rainxch.core.domain.model.system.RuntimeFamily
import zed.rainxch.core.domain.model.system.RuntimeRequirement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    @Test
    fun withoutProjectEvidenceTheExtendedFindingsStayAbsent() {
        val analysis = ProjectAnalysis.assess(evidence(), ready(), stars = 100)
        assertEquals(ProjectAnalysis.Level.GOOD, analysis.level)
        assertFalse(ProjectAnalysis.Finding.RECENT_RELEASE in analysis.findings)
        assertFalse(ProjectAnalysis.Finding.CHECKSUM_AVAILABLE in analysis.findings)
    }

    @Test
    fun archivedAndForkedRepositoriesNeedAttention() {
        val archived = project().copy(isArchived = true)
        assertEquals(ProjectAnalysis.Level.ATTENTION, ProjectAnalysis.assess(evidence(), ready(), 100, archived).level)
        assertEquals(
            true,
            ProjectAnalysis.Finding.ARCHIVED_REPOSITORY in ProjectAnalysis.assess(evidence(), ready(), 100, archived).findings,
        )

        val forked = project().copy(isFork = true)
        assertEquals(true, ProjectAnalysis.Finding.FORKED_REPOSITORY in ProjectAnalysis.assess(evidence(), ready(), 100, forked).findings)
    }

    @Test
    fun aMissingLicenseIsOnlyFlaggedWhenKnown() {
        fun findings(hasLicense: Boolean?) =
            ProjectAnalysis.assess(evidence(), ready(), 100, project().copy(hasLicense = hasLicense)).findings

        assertEquals(true, ProjectAnalysis.Finding.NO_LICENSE in findings(false))
        assertFalse(ProjectAnalysis.Finding.NO_LICENSE in findings(true))
        assertFalse(ProjectAnalysis.Finding.NO_LICENSE in findings(null))
    }

    @Test
    fun anEmptyOrPrereleaseSelectionNeedsAttention() {
        val empty = project().copy(selectedAssetCount = 0, selectedIsPrerelease = true)
        val analysis = ProjectAnalysis.assess(evidence(), ready(), 100, empty)
        assertEquals(true, ProjectAnalysis.Finding.EMPTY_RELEASE in analysis.findings)
        assertEquals(true, ProjectAnalysis.Finding.PRERELEASE_SELECTED in analysis.findings)
        assertEquals(false, ProjectAnalysis.Finding.CHECKSUM_AVAILABLE in analysis.findings)
    }

    @Test
    fun aChecksumComesFromThePublishedDigestOrASidecarFile() {
        fun checksum(
            count: Int,
            names: List<String>,
            digest: Boolean?,
        ): Boolean {
            val project = project().copy(selectedAssetCount = count, selectedAssetNames = names, selectedHasPublishedDigest = digest)
            return ProjectAnalysis.Finding.CHECKSUM_AVAILABLE in ProjectAnalysis.assess(evidence(), ready(), 100, project).findings
        }

        assertEquals(true, checksum(1, listOf("app.exe"), true))
        assertEquals(true, checksum(2, listOf("app.exe", "SHA256SUMS.txt"), false))
        assertEquals(true, checksum(2, listOf("app.exe", "app.exe.sha256"), null))
        assertEquals(false, checksum(1, listOf("app.exe"), false))
        assertEquals(false, checksum(0, emptyList(), true))
    }

    @Test
    fun releaseRecencySeparatesRecentReleasesFromUnreleasedChanges() {
        val now = 200L * 24 * 60 * 60
        val year = SourceEvidence.STALE_AFTER_SECONDS
        val recent = project().copy(nowEpochSeconds = now, latestStablePublishedAtEpochSeconds = now - year / 2)
        assertEquals(true, ProjectAnalysis.Finding.RECENT_RELEASE in ProjectAnalysis.assess(evidence(), ready(), 100, recent).findings)
        assertFalse(ProjectAnalysis.Finding.UNRELEASED_CHANGES in ProjectAnalysis.assess(evidence(), ready(), 100, recent).findings)

        val unreleased =
            project().copy(
                nowEpochSeconds = now,
                latestStablePublishedAtEpochSeconds = now - year - 10,
                pushedAtEpochSeconds = now - year / 2,
            )
        val analysis = ProjectAnalysis.assess(evidence(), ready(), 100, unreleased)
        assertEquals(ProjectAnalysis.Level.ATTENTION, analysis.level)
        assertEquals(true, ProjectAnalysis.Finding.UNRELEASED_CHANGES in analysis.findings)
        assertFalse(ProjectAnalysis.Finding.RECENT_RELEASE in analysis.findings)

        val staleBoth = unreleased.copy(pushedAtEpochSeconds = now - year - 10)
        assertFalse(ProjectAnalysis.Finding.UNRELEASED_CHANGES in ProjectAnalysis.assess(evidence(), ready(), 100, staleBoth).findings)

        val future = project().copy(nowEpochSeconds = now, latestStablePublishedAtEpochSeconds = now + 1)
        assertFalse(ProjectAnalysis.Finding.RECENT_RELEASE in ProjectAnalysis.assess(evidence(), ready(), 100, future).findings)
    }

    @Test
    fun missingRuntimeBecomesAReviewItemWithItsEvidence() {
        val requirement = RuntimeRequirement(RuntimeFamily.JAVA, "app.jar")
        val missing = ProjectAnalysis.assess(null, null, null, project().copy(requiredRuntimes = listOf(requirement)), emptySet())
        assertTrue(ProjectAnalysis.Finding.RUNTIME_MISSING in missing.findings)
        assertEquals(listOf(requirement), missing.runtimeGaps)
        assertEquals(ProjectAnalysis.Level.ATTENTION, missing.level)
    }

    @Test
    fun installedOrUnknownRuntimesAddNothing() {
        val project = project().copy(requiredRuntimes = listOf(RuntimeRequirement(RuntimeFamily.JAVA, "app.jar")))

        val installed = ProjectAnalysis.assess(null, null, null, project, setOf(RuntimeFamily.JAVA))
        assertFalse(ProjectAnalysis.Finding.RUNTIME_MISSING in installed.findings)
        assertEquals(emptyList(), installed.runtimeGaps)

        val unknown = ProjectAnalysis.assess(null, null, null, project, null)
        assertFalse(ProjectAnalysis.Finding.RUNTIME_MISSING in unknown.findings)
        assertEquals(emptyList(), unknown.runtimeGaps)
    }

    private fun project() =
        ProjectEvidence(
            nowEpochSeconds = 110,
            isArchived = false,
            isFork = false,
            hasLicense = true,
            selectedIsPrerelease = false,
            selectedAssetCount = 1,
            selectedAssetNames = listOf("app-x86_64.msi"),
        )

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
