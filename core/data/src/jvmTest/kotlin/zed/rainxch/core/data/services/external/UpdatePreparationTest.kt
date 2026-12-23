package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.domain.model.account.github.GithubAsset
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UpdatePreparationTest {
    private val source = requireNotNull(WindowsSource.parse("github:sample/tool"))
    private val local = WindowsInventory("a".repeat(64), "Tool", "1.0", "Publisher")
    private val asset = GithubAsset(1L, "tool.exe", "", 30, "https://example.org/tool.exe", digest = "a".repeat(64))
    private val check = SetupCheck(SetupCheck.State.INSTALLER, "2.0", asset, 3L)
    private val row = WindowsUpdates.Result(source, local, check, BoundVersion.UPDATE)

    private fun fixture(test: suspend (File, File, UpdatePreparation) -> Unit) {
        val root = createTempDirectory("prepare-update").toFile()
        try {
            val config = root.resolve("settings.ini").apply { writeText("one") }
            val old = root.resolve("old.exe").apply { writeText("sample") }
            runBlocking {
                test(root, old, UpdatePreparation.preview(row, root, listOf(config, old)))
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun backsUpLocalVersionAndIgnoresDownloadCounterChanges() = fixture { _, _, plan ->
        val updated = row.copy(check = check.copy(asset = asset.copy(downloadCount = 9)))
        val saved = plan.commit(updated, emptyMap())
        assertEquals("1.0", plan.snapshot.version)
        assertEquals(source.key, plan.snapshot.source)
        assertTrue(UpdateBackup.verify(saved, plan.snapshot).intact)
    }

    @Test
    fun changedSecondInputLeavesNoPartialBackupAndCanRetry() = fixture { root, old, plan ->
        old.writeText("edited")
        assertFailsWith<IllegalArgumentException> { plan.commit(row, emptyMap()) }
        assertEquals(2, root.list()!!.size)
        assertEquals("one", root.resolve("settings.ini").readText())
        old.writeText("sample")
        assertTrue(UpdateBackup.verify(plan.commit(row, emptyMap()), plan.snapshot).intact)
    }

    @Test
    fun rejectsNewBindingVersionReleaseAndIgnoredTag() = fixture { root, _, plan ->
        for (changed in listOf(
            row.copy(check = check.copy(evidence = ReleaseEvidence("other", null, null))),
            row.copy(source = requireNotNull(WindowsSource.parse("github:other/tool"))),
            row.copy(local = local.copy(id = "b".repeat(64))),
            row.copy(local = local.copy(version = "1.1")),
            row.copy(check = check.copy(releaseId = 9L)),
            row.copy(check = check.copy(version = "2.1")),
            row.copy(check = check.copy(asset = asset.copy(digest = "b".repeat(64)))),
            row.copy(check = check.copy(asset = asset.copy(downloadUrl = "https://example.org/new.exe"))),
            row.copy(check = SetupCheck(SetupCheck.State.FAILED)),
        )) {
            assertFailsWith<IllegalArgumentException> { plan.commit(changed, emptyMap()) }
        }
        assertFailsWith<IllegalArgumentException> { plan.commit(row, mapOf(row.key to check.version)) }
        assertEquals(2, root.list()!!.size)
    }
}
