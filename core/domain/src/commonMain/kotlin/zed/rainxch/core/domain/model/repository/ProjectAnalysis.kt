package zed.rainxch.core.domain.model.repository

data class ProjectAnalysis(
    val level: Level,
    val findings: List<Finding>,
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
    }

    companion object {
        const val LOW_ADOPTION_STARS = 10

        private val positiveFindings =
            setOf(
                Finding.OFFICIAL_SOURCE,
                Finding.ACTIVE_MAINTENANCE,
                Finding.INSTALLABLE_ASSET,
            )

        private val attentionFindings =
            setOf(
                Finding.LOW_ADOPTION,
                Finding.STALE_MAINTENANCE,
                Finding.NO_COMPATIBLE_ASSET,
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
        ): ProjectAnalysis {
            val findings =
                buildList {
                    if (evidence?.origin == SourceEvidence.Origin.OFFICIAL) add(Finding.OFFICIAL_SOURCE)
                    when (evidence?.maintenance) {
                        SourceEvidence.Maintenance.ACTIVE -> add(Finding.ACTIVE_MAINTENANCE)
                        SourceEvidence.Maintenance.STALE -> add(Finding.STALE_MAINTENANCE)
                        else -> Unit
                    }
                    when (runnability?.status) {
                        Runnability.Status.READY -> add(Finding.INSTALLABLE_ASSET)
                        Runnability.Status.NO_MATCH -> add(Finding.NO_COMPATIBLE_ASSET)
                        else -> Unit
                    }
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
            val level =
                when {
                    findings.any { it in riskFindings } -> Level.RISK
                    findings.any { it in attentionFindings } -> Level.ATTENTION
                    findings.count { it in positiveFindings } >= 2 -> Level.GOOD
                    else -> Level.UNKNOWN
                }
            return ProjectAnalysis(level, findings)
        }
    }
}
