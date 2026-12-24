package zed.rainxch.core.domain.model.repository

import zed.rainxch.core.domain.model.system.RuntimeFamily
import zed.rainxch.core.domain.model.system.RuntimeRequirement

data class ProjectAnalysis(
    val level: Level,
    val findings: List<Finding>,
    val runtimeGaps: List<RuntimeRequirement> = emptyList(),
) {
    enum class Level { GOOD, ATTENTION, RISK, UNKNOWN }

    enum class Finding {
        OFFICIAL_SOURCE,
        ACTIVE_MAINTENANCE,
        INSTALLABLE_ASSET,
        LOW_ADOPTION,
        STALE_MAINTENANCE,
        NO_COMPATIBLE_ASSET,
        PUBLISHER_MISMATCH,
        FUTURE_RELEASE,
        DUPLICATE_TAG,
        ARCHIVED_REPOSITORY,
        FORKED_REPOSITORY,
        NO_LICENSE,
        PRERELEASE_SELECTED,
        EMPTY_RELEASE,
        UNRELEASED_CHANGES,
        RECENT_RELEASE,
        CHECKSUM_AVAILABLE,
        RUNTIME_MISSING,
    }

    companion object {
        const val LOW_ADOPTION_STARS = 10

        private val positiveFindings =
            setOf(
                Finding.OFFICIAL_SOURCE,
                Finding.ACTIVE_MAINTENANCE,
                Finding.INSTALLABLE_ASSET,
                Finding.RECENT_RELEASE,
                Finding.CHECKSUM_AVAILABLE,
            )

        private val attentionFindings =
            setOf(
                Finding.LOW_ADOPTION,
                Finding.STALE_MAINTENANCE,
                Finding.NO_COMPATIBLE_ASSET,
                Finding.ARCHIVED_REPOSITORY,
                Finding.FORKED_REPOSITORY,
                Finding.NO_LICENSE,
                Finding.PRERELEASE_SELECTED,
                Finding.EMPTY_RELEASE,
                Finding.UNRELEASED_CHANGES,
                Finding.RUNTIME_MISSING,
            )

        private val riskFindings =
            setOf(
                Finding.PUBLISHER_MISMATCH,
                Finding.FUTURE_RELEASE,
                Finding.DUPLICATE_TAG,
            )

        fun assess(
            evidence: SourceEvidence?,
            runnability: Runnability?,
            stars: Int?,
            project: ProjectEvidence? = null,
            installedRuntimes: Set<RuntimeFamily>? = null,
        ): ProjectAnalysis {
            val runtimeGaps = project?.let { missingRuntimes(it, installedRuntimes) }.orEmpty()
            val findings =
                originFindings(evidence) +
                    runnabilityFindings(runnability) +
                    noticeFindings(evidence, stars) +
                    (project?.let { repositoryFindings(it) + releaseFindings(it) } ?: emptyList()) +
                    runtimeFindings(runtimeGaps)
            val level =
                when {
                    findings.any { it in riskFindings } -> Level.RISK
                    findings.any { it in attentionFindings } -> Level.ATTENTION
                    findings.count { it in positiveFindings } >= 2 -> Level.GOOD
                    else -> Level.UNKNOWN
                }
            return ProjectAnalysis(level, findings, runtimeGaps)
        }

        private fun originFindings(evidence: SourceEvidence?): List<Finding> =
            buildList {
                if (evidence?.origin == SourceEvidence.Origin.OFFICIAL) add(Finding.OFFICIAL_SOURCE)
                when (evidence?.maintenance) {
                    SourceEvidence.Maintenance.ACTIVE -> add(Finding.ACTIVE_MAINTENANCE)
                    SourceEvidence.Maintenance.STALE -> add(Finding.STALE_MAINTENANCE)
                    else -> Unit
                }
            }

        private fun runnabilityFindings(runnability: Runnability?): List<Finding> =
            buildList {
                when (runnability?.status) {
                    Runnability.Status.READY -> add(Finding.INSTALLABLE_ASSET)
                    Runnability.Status.NO_MATCH -> add(Finding.NO_COMPATIBLE_ASSET)
                    else -> Unit
                }
            }

        private fun noticeFindings(
            evidence: SourceEvidence?,
            stars: Int?,
        ): List<Finding> =
            buildList {
                if (stars != null && stars in 0 until LOW_ADOPTION_STARS) add(Finding.LOW_ADOPTION)
                if (evidence?.origin == SourceEvidence.Origin.THIRD_PARTY ||
                    evidence?.notices?.contains(SourceEvidence.Notice.PUBLISHER_MISMATCH) == true
                ) {
                    add(Finding.PUBLISHER_MISMATCH)
                }
                if (evidence?.notices?.contains(SourceEvidence.Notice.FUTURE_RELEASE) == true) {
                    add(Finding.FUTURE_RELEASE)
                }
                if (evidence?.notices?.contains(SourceEvidence.Notice.DUPLICATE_TAG) == true) {
                    add(Finding.DUPLICATE_TAG)
                }
            }

        private fun missingRuntimes(
            project: ProjectEvidence,
            installed: Set<RuntimeFamily>?,
        ): List<RuntimeRequirement> = if (installed == null) emptyList() else project.requiredRuntimes.filter { it.family !in installed }

        private fun runtimeFindings(runtimeGaps: List<RuntimeRequirement>): List<Finding> =
            buildList {
                if (runtimeGaps.isNotEmpty()) add(Finding.RUNTIME_MISSING)
            }

        private fun repositoryFindings(project: ProjectEvidence): List<Finding> =
            buildList {
                if (project.isArchived == true) add(Finding.ARCHIVED_REPOSITORY)
                if (project.isFork == true) add(Finding.FORKED_REPOSITORY)
                if (project.hasLicense == false) add(Finding.NO_LICENSE)
            }

        private fun releaseFindings(project: ProjectEvidence): List<Finding> =
            buildList {
                if (project.selectedIsPrerelease == true) add(Finding.PRERELEASE_SELECTED)
                if (project.selectedAssetCount == 0) add(Finding.EMPTY_RELEASE)
                if (project.selectedReleaseHasChecksum) add(Finding.CHECKSUM_AVAILABLE)

                val now = project.nowEpochSeconds
                val latestStable = project.latestStablePublishedAtEpochSeconds
                val isRecentRelease =
                    latestStable != null &&
                        latestStable <= now &&
                        now - latestStable <= SourceEvidence.STALE_AFTER_SECONDS
                if (isRecentRelease) add(Finding.RECENT_RELEASE)

                val pushed = project.pushedAtEpochSeconds
                val hasUnreleasedChanges =
                    latestStable != null &&
                        pushed != null &&
                        pushed <= now &&
                        now - pushed <= SourceEvidence.STALE_AFTER_SECONDS &&
                        latestStable < pushed &&
                        now - latestStable > SourceEvidence.STALE_AFTER_SECONDS
                if (hasUnreleasedChanges) add(Finding.UNRELEASED_CHANGES)
            }
    }
}
