package zed.rainxch.core.domain.model.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SourceEvidenceTest {
    private val now = 1_800_000_000L

    @Test
    fun aReleaseByTheOwnerIsOfficialOnHostedForges() {
        val evidence = evidence(host = "github.com", publisher = "Owner", owner = "owner")
        assertEquals(SourceEvidence.Origin.OFFICIAL, evidence.origin)
        assertEquals(SourceEvidence.Origin.OFFICIAL, evidence(host = "codeberg.org", publisher = "o", owner = "o").origin)
        assertEquals(SourceEvidence.Origin.OFFICIAL, evidence(host = "gitlab.com", publisher = "o", owner = "o").origin)
    }

    @Test
    fun aMissingHostFallsBackToGithub() {
        assertEquals("github.com", evidence(host = null).host)
        assertEquals("github.com", evidence(host = "  ").host)
        assertEquals("git.example.com", evidence(host = "Git.Example.COM").host)
    }

    @Test
    fun thirdPartyAndUnknownAreSeparated() {
        assertEquals(
            SourceEvidence.Origin.THIRD_PARTY,
            evidence(host = "github.com", publisher = "someone", owner = "owner").origin,
        )
        assertEquals(SourceEvidence.Origin.UNKNOWN, evidence(host = "github.com", publisher = null, owner = "owner").origin)
        assertEquals(SourceEvidence.Origin.UNKNOWN, evidence(host = "github.com", publisher = "o", owner = null).origin)
    }

    @Test
    fun aSelfHostedForgeIsNotMarkedOfficial() {
        val evidence = evidence(host = "git.example.com", publisher = "owner", owner = "owner")
        assertEquals(SourceEvidence.Origin.SELF_HOSTED, evidence.origin)
    }

    @Test
    fun maintenanceUsesThePushAgeOnly() {
        assertEquals(SourceEvidence.Maintenance.ACTIVE, evidence(pushed = now - 10).maintenance)
        assertEquals(
            SourceEvidence.Maintenance.STALE,
            evidence(pushed = now - SourceEvidence.STALE_AFTER_SECONDS - 1).maintenance,
        )
        assertEquals(SourceEvidence.Maintenance.UNKNOWN, evidence(pushed = null).maintenance)
        assertEquals(SourceEvidence.Maintenance.UNKNOWN, evidence(pushed = now + 3600).maintenance)
    }

    @Test
    fun thePublisherIsTrimmedAndBlankValuesAreDropped() {
        assertEquals("owner", evidence(publisher = "  owner  ").publisher)
        assertNull(evidence(publisher = "   ").publisher)
    }

    @Test
    fun abnormalReleasesProduceNotices() {
        assertEquals(
            listOf(SourceEvidence.Notice.PUBLISHER_MISMATCH),
            evidence(publisher = "someone", owner = "owner").notices,
        )
        assertEquals(listOf(SourceEvidence.Notice.FUTURE_RELEASE), evidence(published = now + 3600).notices)
        assertEquals(listOf(SourceEvidence.Notice.DUPLICATE_TAG), evidence(tags = listOf("v1.0", "v1.0")).notices)
    }

    @Test
    fun aCleanReleaseHasNoNotices() {
        assertEquals(emptyList(), evidence().notices)
        assertEquals(emptyList(), evidence(tags = listOf("v1.0", "v2.0"), published = now - 10).notices)
        assertEquals(emptyList(), evidence(publisher = null, tags = listOf("v1.0")).notices)
    }

    @Test
    fun catalogSourcesAreMarkedAsCommunityCatalogs() {
        val winget = SourceEvidence.catalog("winget:Microsoft.VisualStudioCode")
        assertEquals(SourceEvidence.Origin.CATALOG, winget?.origin)
        assertEquals("winget", winget?.host)
        assertEquals("Microsoft.VisualStudioCode", winget?.publisher)
        assertEquals(SourceEvidence.Maintenance.UNKNOWN, winget?.maintenance)
        assertEquals("scoop", SourceEvidence.catalog("scoop:main/git")?.host)
    }

    @Test
    fun nonCatalogKeysAreRejected() {
        assertNull(SourceEvidence.catalog("github:owner/tool"))
        assertNull(SourceEvidence.catalog("winget:"))
        assertNull(SourceEvidence.catalog("unknown"))
    }

    private fun evidence(
        host: String? = "github.com",
        publisher: String? = "owner",
        owner: String? = "owner",
        pushed: Long? = now - 10,
        tags: List<String> = emptyList(),
        published: Long? = null,
    ) = SourceEvidence.of(host, publisher, owner, pushed, now, tags, published)
}
