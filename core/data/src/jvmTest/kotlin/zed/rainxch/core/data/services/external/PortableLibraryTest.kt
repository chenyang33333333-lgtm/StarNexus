package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PortableLibraryTest {
    private fun fixture(block: suspend (Path, PortableLibrary, PortableLibrary.Entry) -> Unit) = runBlocking {
        val root = Files.createTempDirectory("portable")
        try {
            val library = PortableLibrary(root.resolve("test.tsv"))
            val program = Files.writeString(root.resolve("测试 app.exe"), "sample")
            val data = Files.createDirectory(root.resolve("data"))
            block(root, library, library.preview(program, data))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun onlyPreviewsArchiveProgramsInsideRoot() = fixture { root, library, entry ->
        val name = entry.program.fileName.toString()
        val archive = PortableZip.Preview("sample", 6, listOf(name, "../escape.exe"))
        assertEquals(entry, library.extracted(root, archive, name, entry.data))
        assertFailsWith<IllegalArgumentException> { library.extracted(root, archive, "other.exe", entry.data) }
        assertFailsWith<IllegalArgumentException> { library.extracted(root, archive, "../escape.exe", entry.data) }
    }

    @Test
    fun shortcutRequiresRegistrationAndNeverOverwrites() = fixture { root, library, entry ->
        val target = PortableShortcut.destination(entry, root)
        assertFailsWith<IllegalArgumentException> {
            PortableShortcut.publish(library, entry, target) { _, _ -> error("unexpected") }
        }
        library.register(entry)
        PortableShortcut.publish(library, entry, target) { exe, temp -> Files.writeString(temp, exe.toString()) }
        assertFailsWith<IllegalArgumentException> {
            PortableShortcut.publish(library, entry, target) { _, _ -> error("unexpected") }
        }
        assertEquals(entry.program.toString(), Files.readString(target))
    }

    @Test
    fun windowsShortcutRoundTripWithSyntheticFile() = fixture { root, library, entry ->
        if (!System.getProperty("os.name").startsWith("Windows")) return@fixture
        library.register(entry)
        val target = PortableShortcut.destination(entry, root)
        PortableShortcut.create(library, entry, target)
        assertTrue(Files.size(target) > 0)
        assertEquals("sample", Files.readString(entry.program))
    }

    @Test
    fun shortcutRejectsChangedProgram() = fixture { root, library, entry ->
        library.register(entry)
        val target = PortableShortcut.destination(entry, root)
        assertFailsWith<IllegalArgumentException> {
            PortableShortcut.publish(library, entry, target) { exe, temp ->
                Files.writeString(temp, "sample")
                Files.writeString(exe, "changed")
            }
        }
        assertTrue(Files.notExists(target))
    }

    @Test
    fun comparesAndRestoresOnlySelectedNestedFile() = fixture { root, library, entry ->
        library.register(entry)
        val sub = Files.createDirectory(entry.data.resolve("settings"))
        val file = Files.writeString(sub.resolve("app.ini"), "old")
        val sibling = Files.writeString(sub.resolve("other.ini"), "other")
        Files.writeString(entry.data.resolve("stable"), "same")
        val backup = PortableBackup.copy(library, PortableBackup.preview(entry), root)
        Files.writeString(file, "new")
        Files.delete(sibling)
        Files.writeString(entry.data.resolve("extra"), "local")
        val plan = PortableBackup.preview(entry, backup)
        val diff = PortableBackup.compare(plan)
        val name = entry.data.relativize(file).toString()
        assertEquals(PortableBackup.Difference.CHANGED, diff[name])
        assertEquals(PortableBackup.Difference.BACKUP_ONLY, diff[entry.data.relativize(sibling).toString()])
        assertEquals(PortableBackup.Difference.LOCAL_ONLY, diff["extra"])
        assertEquals(PortableBackup.Difference.SAME, diff["stable"])
        val copy = PortableBackup.copy(library, plan, root, setOf(name))
        assertEquals("old", Files.readString(copy.resolve(name)))
        assertTrue(Files.notExists(copy.resolve("settings/other.ini")))
        assertTrue(Files.notExists(copy.resolve("stable")))
        assertEquals("new", Files.readString(file))
    }

    @Test
    fun refusesUnknownOrEmptySelectionAndPartialBackups() = fixture { root, library, entry ->
        library.register(entry)
        val file = Files.writeString(entry.data.resolve("test"), "sample")
        val initial = PortableBackup.preview(entry)
        assertFailsWith<IllegalArgumentException> { PortableBackup.selected(initial, setOf("test")) }
        val backup = PortableBackup.copy(library, initial, root)
        val plan = PortableBackup.preview(entry, backup)
        Files.delete(file)
        assertEquals(PortableBackup.Difference.BACKUP_ONLY, PortableBackup.compare(plan)["test"])
        assertFailsWith<IllegalArgumentException> { PortableBackup.selected(plan, emptySet()) }
        assertFailsWith<IllegalArgumentException> { PortableBackup.selected(plan, setOf("../test")) }
    }

    @Test
    fun restoresNestedDataToSeparateDirectory() = fixture { root, library, entry ->
        library.register(entry)
        val config = Files.createDirectory(entry.data.resolve("设置")).resolve("test.ini")
        Files.writeString(config, "before")
        Files.createDirectory(entry.data.resolve("empty"))
        val backup = PortableBackup.copy(library, PortableBackup.preview(entry), root)
        Files.writeString(config, "after")
        val restored = PortableBackup.copy(library, PortableBackup.preview(entry, backup), root)
        assertEquals("before", Files.readString(restored.resolve("设置/test.ini")))
        assertTrue(Files.isDirectory(restored.resolve("empty")))
        assertEquals("after", Files.readString(config))
    }

    @Test
    fun rejectsChangedBackupAndWrongIdentity() = fixture { root, library, entry ->
        library.register(entry)
        Files.writeString(entry.data.resolve("test.ini"), "first")
        val backup = PortableBackup.copy(library, PortableBackup.preview(entry), root)
        val plan = PortableBackup.preview(entry, backup)
        val other = entry.copy(digest = "sha256:" + "0".repeat(64))
        assertFailsWith<IllegalArgumentException> { PortableBackup.preview(other, backup) }
        Files.writeString(backup.resolve("data/test.ini"), "other")
        assertFailsWith<IllegalArgumentException> { PortableBackup.copy(library, plan, root) }
    }

    @Test
    fun refusesRecursiveDestinationAndStalePreview() = fixture { root, library, entry ->
        library.register(entry)
        val config = Files.writeString(entry.data.resolve("test.ini"), "first")
        val plan = PortableBackup.preview(entry)
        assertFailsWith<IllegalArgumentException> { PortableBackup.copy(library, plan, entry.data) }
        Files.writeString(config, "other")
        assertFailsWith<IllegalArgumentException> { PortableBackup.copy(library, plan, root) }
    }

    @Test
    fun persistsAndForgetsWithoutDeletingFiles() = fixture { root, library, entry ->
        library.register(entry)
        val reopened = PortableLibrary(root.resolve("test.tsv"))
        assertEquals(listOf(entry), reopened.entries())
        assertFailsWith<IllegalArgumentException> { reopened.register(entry) }
        reopened.forget(entry)
        assertTrue(library.entries().isEmpty())
        assertEquals("sample", Files.readString(entry.program))
        assertTrue(Files.isDirectory(entry.data))
    }

    @Test
    fun rejectsChangesAfterPreview() = fixture { _, library, entry ->
        Files.writeString(entry.program, "changed")
        assertFailsWith<IllegalArgumentException> { library.register(entry) }
        assertTrue(library.entries().isEmpty())
    }

    @Test
    fun preservesMalformedRecords() = fixture { root, library, entry ->
        val file = Files.writeString(root.resolve("test.tsv"), "broken")
        assertFailsWith<IllegalArgumentException> { library.register(entry) }
        assertEquals("broken", Files.readString(file))
    }
}
