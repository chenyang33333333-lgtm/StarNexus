package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.network.DesktopDigestVerifier
import zed.rainxch.core.domain.model.account.github.GithubAsset
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ManagedDownloadTest {
    private val source = requireNotNull(WindowsSource.parse("github:sample/tool"))
    private val local = WindowsInventory("a".repeat(64), "Tool", "1.0", "Publisher")

    private fun fixture(block: suspend (File, UpdatePreparation, File) -> Unit) {
        val dir = createTempDirectory("managed-download").toFile()
        try {
            runBlocking {
                val config = dir.resolve("app.ini").apply { writeText("abc") }
                val digest = DesktopDigestVerifier().computeSha256(config.path)
                val asset = GithubAsset(1, "tool.exe", "", 3, "https://github.com/sample/tool/releases/download/2.0/tool.exe", digest = digest)
                val check = SetupCheck(SetupCheck.State.INSTALLER, "2.0", asset, 9, 10)
                val row = WindowsUpdates.Result(source, local, check, BoundVersion.UPDATE)
                val plan = UpdatePreparation.preview(row, dir, listOf(config))
                block(dir, plan, plan.commit(row, emptyMap()))
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun freshReviewReusesOnlyIdenticalTransfers() = fixture { dir, plan, saved ->
        var previous = ""
        assertFailsWith<IOException> {
            ManagedDownload.receive(plan, saved) {
                previous = it
                throw IOException()
            }
        }
        val retry = UpdatePreparation.preview(plan.row, dir, listOf(dir.resolve("app.ini")))
        val backup = retry.commit(plan.row, emptyMap())
        ManagedDownload.receive(retry, backup) {
            assertEquals(previous, it)
            dir.resolve(it).apply { writeText("abc") }
        }
        val fresh = UpdatePreparation.preview(plan.row.copy(), dir, listOf(dir.resolve("app.ini")))
        ManagedDownload.receive(fresh, backup) {
            assertEquals(previous, it)
            dir.resolve(it).apply { writeText("abc") }
        }
        val row = plan.row
        val check = row.check
        val asset = requireNotNull(check.asset)
        for (changed in listOf(
            row.copy(local = requireNotNull(row.local).copy(version = "1.1")),
            row.copy(check = check.copy(asset = asset.copy(digest = "b".repeat(64)))),
            row.copy(check = check.copy(repositoryId = 123)),
            row.copy(check = check.copy(releaseId = 456)),
            row.copy(check = check.copy(asset = asset.copy(id = 99))),
        )) {
            assertFalse(previous == ManagedDownload.pendingName(changed))
        }
    }

    @Test
    fun verifiesBeforeRenamingAndKeepsBackup() = fixture { dir, plan, saved ->
        val existing = dir.resolve("tool.exe").apply { writeText("existing") }
        val result = ManagedDownload.receive(plan, saved) { name ->
            assertTrue(name.endsWith(".pending"))
            dir.resolve(name).apply { writeText("abc") }
        }
        assertEquals("exe", result.extension)
        assertEquals("abc", result.readText())
        assertEquals("existing", existing.readText())
        assertTrue(UpdateBackup.verify(saved, plan.snapshot).intact)
    }

    @Test
    fun rejectsChangedRepositoryAndMissingDigest() = fixture { _, plan, _ ->
        val row = plan.row
        val asset = requireNotNull(row.check.asset)
        val changed = row.copy(check = row.check.copy(repositoryId = 11))
        assertFailsWith<IllegalArgumentException> { plan.commit(changed, emptyMap()) }
        assertFalse(ManagedDownload.supported(row.copy(check = row.check.copy(asset = asset.copy(digest = null)))))
        assertFalse(ManagedDownload.supported(row.copy(check = row.check.copy(repositoryId = null))))
    }

    @Test
    fun failedTransferOrBadDigestPreservesBackup() = fixture { dir, plan, saved ->
        assertFailsWith<IOException> { ManagedDownload.receive(plan, saved) { throw IOException() } }
        for (body in listOf("abcd", "xyz")) {
            assertFailsWith<IllegalArgumentException> {
                ManagedDownload.receive(plan, saved) { dir.resolve(it).apply { writeText(body) } }
            }
        }
        assertTrue(UpdateBackup.verify(saved, plan.snapshot).intact)
        assertFalse(dir.list()!!.any { it.endsWith(".exe") })
    }

    @Test
    fun refusesBackupSubstitutionBeforeAndDuringTransfer() = fixture { dir, plan, saved ->
        assertFailsWith<IllegalArgumentException> {
            ManagedDownload.receive(plan, saved) {
                saved.resolve("app.ini").writeText("xyz")
                dir.resolve(it).apply { writeText("abc") }
            }
        }
        assertFailsWith<IllegalArgumentException> { ManagedDownload.receive(plan, saved) { error("unexpected") } }
        assertFalse(dir.list()!!.any { it.endsWith(".exe") })
    }
}
