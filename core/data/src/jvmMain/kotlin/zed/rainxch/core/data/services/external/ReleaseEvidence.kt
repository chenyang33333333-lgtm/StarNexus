package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.model.account.github.GithubRelease
import java.time.Instant
import java.time.temporal.ChronoUnit

data class ReleaseEvidence(
    val author: String?,
    val published: Instant?,
    val pushed: Instant?,
    val archived: Boolean = false,
    val previousAuthor: String? = null,
    val duplicateTag: Boolean = false,
) {
    enum class Activity { ARCHIVED, OLD_PUSH, RECENT_PUSH, UNKNOWN }
    enum class Notice { AUTHOR_CHANGED, DUPLICATE_TAG, FUTURE_DATE }

    fun notices(now: Instant = Instant.now()): List<Notice> = buildList {
        if (author != null && previousAuthor != null && !author.equals(previousAuthor, true)) add(Notice.AUTHOR_CHANGED)
        if (duplicateTag) add(Notice.DUPLICATE_TAG)
        if (published != null && published > now.plusSeconds(FUTURE_TOLERANCE_SECONDS)) add(Notice.FUTURE_DATE)
    }

    fun activity(now: Instant = Instant.now()): Activity = when {
        archived -> Activity.ARCHIVED
        pushed == null || pushed > now -> Activity.UNKNOWN
        pushed < now.minus(STALE_AFTER_DAYS, ChronoUnit.DAYS) -> Activity.OLD_PUSH
        else -> Activity.RECENT_PUSH
    }

    companion object {
        private const val FUTURE_TOLERANCE_SECONDS = 300L
        private const val STALE_AFTER_DAYS = 365L
        private const val MAX_TEXT_LENGTH = 160

        fun display(value: String?): String? = value?.trim()?.takeIf {
            it.length in 1..MAX_TEXT_LENGTH && it !in setOf("NOASSERTION", "NONE") &&
                it.none { c -> c.isISOControl() || c.category == CharCategory.FORMAT }
        }

        private fun date(value: String?): Instant? = value?.let { runCatching { Instant.parse(it) }.getOrNull() }

        fun from(releases: List<GithubRelease>, pushedAt: String?): ReleaseEvidence {
            val stable = releases.filterNot { it.isPrerelease }.sortedByDescending { it.publishedAt }
            val release = stable.firstOrNull()
            val previous = stable.firstOrNull { it.id != release?.id && it.tagName != release?.tagName }
            return ReleaseEvidence(
                display(release?.author?.login), date(release?.publishedAt), date(pushedAt),
                previousAuthor = display(previous?.author?.login),
                duplicateTag = release != null && stable.any { it.tagName == release.tagName && it.id != release.id },
            )
        }
    }
}
