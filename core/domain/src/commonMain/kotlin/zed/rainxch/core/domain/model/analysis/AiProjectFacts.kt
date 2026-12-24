package zed.rainxch.core.domain.model.analysis

// Only public repository facts go into an AI request: never account data, tokens or local paths.
data class AiProjectFacts(
    val project: String? = null,
    val host: String? = null,
    val description: String? = null,
    val language: String? = null,
    val topics: List<String> = emptyList(),
    val isFork: Boolean? = null,
    val isArchived: Boolean? = null,
    val license: String? = null,
    val stars: Int? = null,
    val forks: Int? = null,
    val openIssues: Int? = null,
    val ratingAverage: Double? = null,
    val ratingCount: Int? = null,
    val pushedAtEpochSeconds: Long? = null,
    val latestStablePublishedAtEpochSeconds: Long? = null,
    val stableReleaseCount: Int? = null,
    val selectedTag: String? = null,
    val selectedIsPrerelease: Boolean? = null,
    val selectedPublishedAtEpochSeconds: Long? = null,
    val selectedPublisher: String? = null,
    val assets: List<AiAssetFact> = emptyList(),
    val selectedHasChecksum: Boolean? = null,
    val localLevel: String? = null,
    val localFindings: List<String> = emptyList(),
    val releaseNotes: String? = null,
    val runtimeRequirements: List<String> = emptyList(),
) {
    data class AiAssetFact(
        val name: String,
        val sizeBytes: Long,
    )
}

object AiFactSheet {
    const val MAX_RELEASE_NOTES_LENGTH = 800
    const val MAX_DESCRIPTION_LENGTH = 400
    const val MAX_ASSETS = 20

    private const val MAX_TOPICS = 12
    private const val MAX_ASSET_NAME_LENGTH = 120
    private const val KIBIBYTE = 1024L
    private const val MEBIBYTE = KIBIBYTE * KIBIBYTE
    private const val GIBIBYTE = MEBIBYTE * KIBIBYTE
    private const val TENTHS = 10L

    // Constants of the proleptic Gregorian calendar, used by toDate below.
    private const val SECONDS_PER_DAY = 86_400L
    private const val DAYS_FROM_YEAR_ZERO_TO_UNIX_EPOCH = 719_468L
    private const val DAYS_PER_FOUR_HUNDRED_YEAR_ERA = 146_097L
    private const val NEGATIVE_ERA_ADJUSTMENT = 146_096L
    private const val DAYS_PER_FOUR_YEAR_CYCLE = 1_460L
    private const val DAYS_PER_HUNDRED_YEARS = 36_524L
    private const val DAYS_PER_COMMON_YEAR = 365L
    private const val YEARS_PER_ERA = 400L
    private const val YEARS_PER_CENTURY = 100L
    private const val YEARS_PER_LEAP_CYCLE = 4L
    private const val MARCH_DAY_WEIGHT = 5L
    private const val DAYS_PER_FIVE_MONTH_BLOCK = 153L
    private const val LAST_MONTH_OF_FIRST_BLOCK = 10L
    private const val MONTH_INDEX_OFFSET = 3L
    private const val MONTHS_PAST_FEBRUARY = 9L

    fun build(facts: AiProjectFacts): String =
        buildList {
            line("project", facts.project)
            line("host", facts.host)
            line("description", facts.description?.clip(MAX_DESCRIPTION_LENGTH))
            line("language", facts.language)
            line(
                "topics",
                facts.topics
                    .take(MAX_TOPICS)
                    .joinToString(", ")
                    .takeIf { it.isNotEmpty() },
            )
            line("is_fork", facts.isFork?.toString())
            line("is_archived", facts.isArchived?.toString())
            line("license", facts.license)
            line("stars", facts.stars?.toString())
            line("forks", facts.forks?.toString())
            line("open_issues", facts.openIssues?.toString())
            line("store_rating_average", facts.ratingAverage?.toString())
            line("store_rating_count", facts.ratingCount?.toString())
            line("last_push_date", facts.pushedAtEpochSeconds?.toDate())
            line("latest_stable_release_date", facts.latestStablePublishedAtEpochSeconds?.toDate())
            line("stable_release_count", facts.stableReleaseCount?.toString())
            line("selected_version", facts.selectedTag)
            line("selected_is_prerelease", facts.selectedIsPrerelease?.toString())
            line("selected_release_date", facts.selectedPublishedAtEpochSeconds?.toDate())
            line("release_publisher", facts.selectedPublisher)
            line("release_has_checksum", facts.selectedHasChecksum?.toString())
            facts.assets.take(MAX_ASSETS).forEach { asset ->
                line("asset", "${asset.name.clip(MAX_ASSET_NAME_LENGTH)} (${formatSize(asset.sizeBytes)})")
            }
            line("local_rule_level", facts.localLevel)
            line("local_rule_findings", facts.localFindings.joinToString(", ").takeIf { it.isNotEmpty() })
            line("release_notes_excerpt", facts.releaseNotes?.clip(MAX_RELEASE_NOTES_LENGTH))
            line("runtime_requirements", facts.runtimeRequirements.joinToString(", ").takeIf { it.isNotEmpty() })
        }.joinToString("\n")

    private fun MutableList<String>.line(
        key: String,
        value: String?,
    ) {
        if (!value.isNullOrBlank()) add("$key: $value")
    }

    fun formatSize(bytes: Long): String =
        when {
            bytes >= GIBIBYTE -> "${tenths(bytes, GIBIBYTE)} GB"
            bytes >= MEBIBYTE -> "${tenths(bytes, MEBIBYTE)} MB"
            bytes >= KIBIBYTE -> "${tenths(bytes, KIBIBYTE)} KB"
            else -> "$bytes B"
        }

    private fun tenths(
        value: Long,
        unit: Long,
    ): String {
        val whole = value / unit
        val fraction = (value % unit) * TENTHS / unit
        return if (fraction == 0L) "$whole" else "$whole.$fraction"
    }

    // Howard Hinnant's civil-from-days, so no datetime dependency is needed for a date label.
    fun Long.toDate(): String {
        val days = this / SECONDS_PER_DAY + DAYS_FROM_YEAR_ZERO_TO_UNIX_EPOCH
        val era = floorDiv(days, DAYS_PER_FOUR_HUNDRED_YEAR_ERA)
        val dayOfEra = days - era * DAYS_PER_FOUR_HUNDRED_YEAR_ERA
        val yearOfEra =
            (dayOfEra - dayOfEra / DAYS_PER_FOUR_YEAR_CYCLE + dayOfEra / DAYS_PER_HUNDRED_YEARS - dayOfEra / NEGATIVE_ERA_ADJUSTMENT) /
                DAYS_PER_COMMON_YEAR
        val dayOfYear =
            dayOfEra - (DAYS_PER_COMMON_YEAR * yearOfEra + yearOfEra / YEARS_PER_LEAP_CYCLE - yearOfEra / YEARS_PER_CENTURY)
        val monthProgress = (MARCH_DAY_WEIGHT * dayOfYear + 2L) / DAYS_PER_FIVE_MONTH_BLOCK
        val day = dayOfYear - (DAYS_PER_FIVE_MONTH_BLOCK * monthProgress + 2L) / MARCH_DAY_WEIGHT + 1L
        val month =
            if (monthProgress < LAST_MONTH_OF_FIRST_BLOCK) monthProgress + MONTH_INDEX_OFFSET else monthProgress - MONTHS_PAST_FEBRUARY
        val year = yearOfEra + era * YEARS_PER_ERA + if (month <= 2L) 1L else 0L

        fun pad(value: Long) = value.toString().padStart(2, '0')
        return "$year-${pad(month)}-${pad(day)}"
    }

    private fun floorDiv(
        value: Long,
        divisor: Long,
    ): Long = if (value >= 0L) value / divisor else (value - (divisor - 1L)) / divisor

    private fun String.clip(max: Int): String = trim().replace(Regex("\\s+"), " ").take(max)
}
