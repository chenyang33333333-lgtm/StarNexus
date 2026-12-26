package zed.rainxch.core.domain.model.repository

data class SourceEvidence(
    val host: String,
    val origin: Origin,
    val maintenance: Maintenance,
    val publisher: String?,
    val notices: List<Notice> = emptyList(),
) {
    enum class Origin { OFFICIAL, THIRD_PARTY, SELF_HOSTED, CATALOG, UNKNOWN }

    enum class Maintenance { ACTIVE, STALE, UNKNOWN }

    enum class Notice { PUBLISHER_MISMATCH, FUTURE_RELEASE, DUPLICATE_TAG }

    companion object {
        const val STALE_AFTER_SECONDS = 365L * 24 * 60 * 60

        private val HOSTED_HOSTS = setOf("github.com", "codeberg.org", "gitlab.com")

        private val CATALOG_PROVIDERS = setOf("winget", "scoop")

        fun catalog(sourceKey: String): SourceEvidence? {
            val key = sourceKey.trim()
            val provider = key.substringBefore(':').lowercase()
            val id = key.substringAfter(':', "").trim()
            if (provider !in CATALOG_PROVIDERS || id.isBlank()) return null
            return SourceEvidence(
                host = provider,
                origin = Origin.CATALOG,
                maintenance = Maintenance.UNKNOWN,
                publisher = id,
            )
        }

        fun of(
            sourceHost: String?,
            publisher: String?,
            owner: String?,
            pushedAtEpochSeconds: Long?,
            nowEpochSeconds: Long,
            releaseTags: List<String> = emptyList(),
            publishedAtEpochSeconds: Long? = null,
        ): SourceEvidence {
            val host = sourceHost?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: "github.com"
            val cleanPublisher = publisher?.trim()?.takeIf { it.isNotEmpty() }
            return SourceEvidence(
                host = host,
                origin = origin(host, publisher?.trim(), owner?.trim()),
                maintenance = maintenance(pushedAtEpochSeconds, nowEpochSeconds),
                publisher = cleanPublisher,
                notices = notices(cleanPublisher, owner?.trim(), releaseTags, publishedAtEpochSeconds, nowEpochSeconds),
            )
        }

        private fun notices(
            publisher: String?,
            owner: String?,
            releaseTags: List<String>,
            publishedAtEpochSeconds: Long?,
            nowEpochSeconds: Long,
        ): List<Notice> =
            buildList {
                if (!publisher.isNullOrEmpty() && !owner.isNullOrEmpty() && !publisher.equals(owner, ignoreCase = true)) {
                    add(Notice.PUBLISHER_MISMATCH)
                }
                if (publishedAtEpochSeconds != null && publishedAtEpochSeconds > nowEpochSeconds) {
                    add(Notice.FUTURE_RELEASE)
                }
                if (releaseTags.size > 1 && releaseTags.groupingBy { it }.eachCount().any { it.value > 1 }) {
                    add(Notice.DUPLICATE_TAG)
                }
            }

        private fun origin(
            host: String,
            publisher: String?,
            owner: String?,
        ): Origin {
            return when {
                host !in HOSTED_HOSTS -> Origin.SELF_HOSTED
                publisher.isNullOrEmpty() || owner.isNullOrEmpty() -> Origin.UNKNOWN
                publisher.equals(owner, ignoreCase = true) -> Origin.OFFICIAL
                else -> Origin.THIRD_PARTY
            }
        }

        private fun maintenance(
            pushedAtEpochSeconds: Long?,
            nowEpochSeconds: Long,
        ): Maintenance {
            val pushed = pushedAtEpochSeconds
            return when {
                pushed == null || pushed > nowEpochSeconds -> Maintenance.UNKNOWN
                nowEpochSeconds - pushed > STALE_AFTER_SECONDS -> Maintenance.STALE
                else -> Maintenance.ACTIVE
            }
        }
    }
}
