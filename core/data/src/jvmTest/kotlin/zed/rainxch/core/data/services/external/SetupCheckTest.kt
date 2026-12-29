package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.model.account.github.GithubAsset
import zed.rainxch.core.domain.model.account.github.GithubRelease
import zed.rainxch.core.domain.model.system.SystemArchitecture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull
import kotlin.test.assertFailsWith
import kotlin.io.path.createTempDirectory
import zed.rainxch.core.domain.system.InstallPolicy

class SetupCheckTest {
    private val arch = SystemArchitecture.X86_64

    @Test
    fun restoredInstallerMustMatchCurrentMachine() {
        assertTrue(SetupCheck.canRestoreInstaller(exe, arch))
        assertFalse(SetupCheck.canRestoreInstaller(exe, SystemArchitecture.UNKNOWN))
        assertFalse(SetupCheck.canRestoreInstaller(exe.copy(name = "tool-arm64.exe"), arch))
        assertFalse(SetupCheck.canRestoreInstaller(exe.copy(name = "tool-x64.zip"), arch))
    }

    @Test
    fun evidenceUsesStableAuthorAndIndependentPushDate() {
        val author = zed.rainxch.core.domain.model.account.github.GithubUser(1, "release-bot", "", "")
        val stable = release.copy(author = author, publishedAt = "2025-01-01T00:00:00Z")
        val beta = release.copy(isPrerelease = true, publishedAt = "2026-01-01T00:00:00Z")
        val info = ReleaseEvidence.from(listOf(stable, beta), "2024-01-01T00:00:00Z")
        val now = java.time.Instant.parse("2026-01-02T00:00:00Z")
        assertEquals("release-bot", info.author)
        assertEquals(ReleaseEvidence.Activity.OLD_PUSH, info.activity(now))
        assertEquals(ReleaseEvidence.Activity.RECENT_PUSH, info.copy(pushed = now).activity(now))
        assertEquals(ReleaseEvidence.Activity.UNKNOWN, info.copy(pushed = now.plusSeconds(1)).activity(now))
        assertEquals(ReleaseEvidence.Activity.ARCHIVED, info.copy(archived = true).activity(now))
    }

    @Test
    fun flagsOnlyDistinctStableReleasesAndAllowsClockSkew() {
        val now = java.time.Instant.parse("2026-01-01T00:00:00Z")
        val user = zed.rainxch.core.domain.model.account.github.GithubUser(1, "first", "", "")
        val old = release.copy(author = user, publishedAt = now.toString())
        val latest = old.copy(id = 2, tagName = "2.0", publishedAt = now.plusSeconds(300).toString())
        val beta = latest.copy(id = 3, author = user.copy(login = "beta"), isPrerelease = true)
        assertTrue(ReleaseEvidence.from(listOf(old, beta, latest, latest), null).notices(now).isEmpty())
        val changed = latest.copy(id = 4, author = user.copy(login = "second"), publishedAt = now.plusSeconds(301).toString())
        val info = ReleaseEvidence.from(listOf(old, latest, changed), null)
        assertEquals(ReleaseEvidence.Notice.entries.toList(), info.notices(now))
        assertEquals("first", info.previousAuthor)
    }

    @Test
    fun invalidEvidenceStaysUnknown() {
        assertNull(ReleaseEvidence.from(emptyList(), "invalid").pushed)
        assertNull(ReleaseEvidence.display("NOASSERTION"))
        assertNull(ReleaseEvidence.display("MIT\u202Etxt"))
        assertEquals("Apache-2.0", ReleaseEvidence.display(" Apache-2.0 "))
    }
    private val exe = GithubAsset(1L, "app-x64.exe", "", 123L, "https://example.org/app.exe")
    private val zip = exe.copy(name = "app-win-x64-portable.zip")
    private val release = GithubRelease(
        id = 1L, tagName = "1.0", name = null, publishedAt = "2026-01-01", description = null,
        assets = listOf(exe), tarballUrl = "", zipballUrl = "", htmlUrl = "",
    )

    @Test
    fun historyRejectsEditedUrlsAndDoesNotPersistFilePaths() {
        val dir = createTempDirectory("history").toFile()
        val path = dir.resolve("queue.json")
        try {
            val history = SetupHistory(path)
            val file = exe.copy(downloadUrl = "https://github.com/org/tool/releases/download/1.0/app-x64.exe", digest = "a".repeat(64))
            val check = SetupCheck.evaluate(listOf(release.copy(assets = listOf(file))), arch)
            val spec = requireNotNull(check.deferredDownload(requireNotNull(WindowsSource.parse("github:org/tool")), 9L))
            history.remember(spec)
            history.remember(spec)
            assertEquals(spec, history.read().single())
            val saved = path.readText()
            assertFalse(saved.contains("filePath"))
            path.writeText(saved.replace("github.com", "example.org"))
            assertFailsWith<IllegalArgumentException> { history.read() }
            path.writeText(saved)
            history.forget("Org/Tool")
            assertTrue(history.read().isEmpty())
        } finally {
            path.delete()
            dir.delete()
        }
    }

    @Test
    fun approvedSpecNeverInstallsAutomatically() {
        val file = exe.copy(downloadUrl = "https://github.com/org/tool/releases/download/1.0/app-x64.exe", digest = "a".repeat(64))
        val check = SetupCheck.evaluate(listOf(release.copy(assets = listOf(file))), arch)
        val spec = requireNotNull(check.deferredDownload(requireNotNull(WindowsSource.parse("github:org/tool")), 9L))
        assertEquals(InstallPolicy.DeferUntilUserAction, spec.installPolicy)
        assertEquals(file.digest, spec.asset.digest)
        assertEquals(9L, spec.repoId)
    }

    @Test
    fun rejectsMismatchedOriginReleaseNameAndMissingHash() {
        val url = "https://github.com/org/tool/releases/download/1.0/app-x64.exe"
        val file = exe.copy(downloadUrl = url, digest = "a".repeat(64))
        val source = requireNotNull(WindowsSource.parse("github:org/tool"))
        val bad = listOf(
            file.copy(downloadUrl = url.replace("github.com", "github.com.example.org")),
            file.copy(downloadUrl = url.replace("org/tool", "other/tool")),
            file.copy(downloadUrl = url.replace("1.0", "1.1")),
            file.copy(name = "different.exe"),
            file.copy(digest = null),
        )
        bad.forEach {
            val check = SetupCheck.evaluate(listOf(release.copy(assets = listOf(it))), arch)
            assertNull(check.deferredDownload(source, 9L))
        }
    }

    @Test
    fun prefersInstallerAndIgnoresPrerelease() {
        val beta = release.copy(isPrerelease = true, publishedAt = "2026-02-01", tagName = "2-beta")
        val result = SetupCheck.evaluate(listOf(beta, release.copy(assets = listOf(zip, exe))), arch)
        assertEquals(SetupCheck.State.INSTALLER, result.state)
        assertEquals(exe, result.asset)
        assertEquals("1.0", result.version)
    }

    @Test
    fun doesNotUseOlderInstallerForNewerPortableRelease() {
        val newer = release.copy(publishedAt = "2026-03-01", assets = listOf(zip, exe.copy(name = "win-arm64.msi")))
        assertEquals(SetupCheck.State.PORTABLE, SetupCheck.evaluate(listOf(release, newer), arch).state)
    }

    @Test
    fun rejectsNonHttpsEmptyAndWrongArchitectureFiles() {
        val files = listOf(exe.copy(downloadUrl = "http://example.org"), exe.copy(size = 0), zip.copy(name = "win-arm64-portable.zip"))
        assertEquals(SetupCheck.State.NO_MATCH, SetupCheck.evaluate(listOf(release.copy(assets = files)), arch).state)
    }

    @Test
    fun unknownIsNotEvidenceOfMissingPackages() {
        assertEquals(SetupCheck.State.UNKNOWN, SetupCheck.evaluate(emptyList(), arch).state)
        assertEquals(SetupCheck.State.UNKNOWN, SetupCheck.evaluate(listOf(release), SystemArchitecture.UNKNOWN).state)
    }

    @Test
    fun blocksAliasesOwnedByDifferentLocalEntries() {
        val row = "Dev | winget:Vendor.App | github:org/app"
        val one = mapOf("a" to "GitHub:Org/App")
        assertFalse(SetupCheck.conflicts(row, one))
        assertTrue(SetupCheck.conflicts(row, one + ("b" to "winget:vendor.app")))
    }
}
