package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateBackupTest {
    private val origin = requireNotNull(WindowsSource.parse("github:sample/tool"))

    private fun fixture(test: suspend (File, List<File>) -> Unit) {
        val root = createTempDirectory("zentra-backup-test").toFile()
        try {
            val config = root.resolve("设置.ini").apply { writeText("value=1") }
            val installer = root.resolve("tool.exe").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            runBlocking { test(root, listOf(config, installer)) }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun changedAfterPreviewDoesNotPublishBackup() = fixture { root, files ->
        val preview = UpdateBackup.preview(origin, "1.0", files)
        files.first().writeText("value=2")
        assertFailsWith<IllegalArgumentException> { UpdateBackup.createReviewed(root, preview, files) }
        assertEquals(files.toSet(), root.listFiles()!!.toSet())
    }

    @Test
    fun restoreCannotWriteInsideBackup() = fixture { root, files ->
        val folder = UpdateBackup.create(root, origin, "1.0", files)
        val preview = UpdateBackup.inspect(folder)
        assertFailsWith<IllegalArgumentException> { UpdateBackup.restore(folder, folder, preview) }
        assertTrue(UpdateBackup.verify(folder, preview).intact)
        val nested = folder.resolve("nested").apply { mkdir() }
        assertFailsWith<IllegalArgumentException> { UpdateBackup.restore(folder, nested, preview) }
        assertTrue(nested.listFiles()!!.isEmpty())
    }

    @Test
    fun restorationLeavesNewerSettingsAlone() = fixture { root, files ->
        val folder = UpdateBackup.create(root, origin, "1.0", files)
        files.first().writeText("value=2")
        val preview = UpdateBackup.inspect(folder)
        assertEquals("1.0", preview.version)
        assertEquals(origin.key, preview.source)
        val restored = UpdateBackup.restore(folder, root, preview)
        assertEquals("value=1", restored.resolve("设置.ini").readText())
        assertEquals("value=2", files.first().readText())
        assertTrue(restored.resolve("tool.exe").readBytes().contentEquals(files.last().readBytes()))
    }

    @Test
    fun sameSizeTamperingDoesNotLeavePartialRestore() = fixture { root, files ->
        val folder = UpdateBackup.create(root, origin, "1.0", files)
        val preview = UpdateBackup.inspect(folder)
        folder.resolve("tool.exe").writeBytes(byteArrayOf(3, 2, 1))
        val before = root.list()!!.toSet()
        assertFailsWith<IllegalArgumentException> { UpdateBackup.restore(folder, root, preview) }
        assertEquals(before, root.list()!!.toSet())
        assertEquals("value=1", files.first().readText())
    }

    @Test
    fun rejectsChangedManifestAndTraversal() = fixture { root, files ->
        val folder = UpdateBackup.create(root, origin, "1.0", files)
        val preview = UpdateBackup.inspect(folder)
        val index = folder.resolve("zentra-backup-v1.json")
        val saved = index.readText()
        index.writeText(saved.replace("1.0", "2.0"))
        assertFailsWith<IllegalArgumentException> { UpdateBackup.restore(folder, root, preview) }
        index.writeText(saved.replace("tool.exe", "../outside.exe"))
        assertFailsWith<IllegalArgumentException> { UpdateBackup.inspect(folder) }
        assertFalse(root.resolve("outside.exe").exists())
    }

    @Test
    fun readOnlyVerificationReportsMissingChangedAndUnexpectedFiles() = fixture { root, files ->
        val folder = UpdateBackup.create(root, origin, "1.0", files)
        val preview = UpdateBackup.inspect(folder)
        assertTrue(UpdateBackup.verify(folder, preview).intact)
        folder.resolve("设置.ini").delete()
        folder.resolve("tool.exe").writeBytes(byteArrayOf(9, 9, 9))
        folder.resolve("extra.txt").writeText("extra")
        val report = UpdateBackup.verify(folder, preview)
        assertEquals(listOf("设置.ini"), report.missing)
        assertEquals(listOf("tool.exe"), report.changed)
        assertEquals(listOf("extra.txt"), report.extra)
        assertFalse(report.intact)
        assertEquals("extra", folder.resolve("extra.txt").readText())
    }

    @Test
    fun recoversOnlyIntactSettingsFromDamagedBackup() = fixture { root, files ->
        val other = root.resolve("other.JSON").apply { writeText("{}") }
        val script = root.resolve("config.ini.cmd").apply { writeText("sample") }
        val folder = UpdateBackup.create(root, origin, "1.0", files + other + script)
        val snapshot = UpdateBackup.inspect(folder)
        folder.resolve("tool.exe").delete()
        folder.resolve(other.name).writeText("[]")
        folder.resolve("extra.ini").writeText("extra")
        val settings = UpdateBackup.verify(folder, snapshot).recoverable(snapshot)
        assertEquals(listOf("设置.ini"), settings.map { it.name })
        val copy = UpdateBackup.recoverSettings(folder, root, snapshot, settings)
        assertEquals(listOf("设置.ini"), copy.list()!!.toList())
        assertEquals("value=1", copy.resolve("设置.ini").readText())
        assertTrue(folder.resolve(script.name).exists())
    }

    @Test
    fun refusesChangedApprovalOrNestedDestination() = fixture { root, files ->
        val folder = UpdateBackup.create(root, origin, "1.0", files)
        val snapshot = UpdateBackup.inspect(folder)
        val settings = UpdateBackup.verify(folder, snapshot).recoverable(snapshot)
        assertFailsWith<IllegalArgumentException> { UpdateBackup.recoverSettings(folder, folder, snapshot, settings) }
        assertFailsWith<IllegalArgumentException> { UpdateBackup.recoverSettings(folder, root, snapshot, snapshot.files) }
        folder.resolve("设置.ini").writeText("value=2")
        assertFailsWith<IllegalArgumentException> { UpdateBackup.recoverSettings(folder, root, snapshot, settings) }
        assertFailsWith<IllegalArgumentException> { UpdateBackup.recoverSettings(folder, root, snapshot, emptyList()) }
        assertFalse(root.list()!!.any { it.startsWith("StarNexus-restored-") })
    }

    @Test
    fun rejectsDuplicateNamesAndFolders() = fixture { root, files ->
        assertFailsWith<IllegalArgumentException> { UpdateBackup.create(root, origin, "1", files + files.first()) }
        assertFailsWith<IllegalArgumentException> { UpdateBackup.create(root, origin, "1", listOf(root)) }
        assertEquals(2, root.list()!!.size)
    }
}
