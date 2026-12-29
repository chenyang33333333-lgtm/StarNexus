package zed.rainxch.core.data.local

import java.io.File
import java.nio.file.Files
import kotlin.test.*

class WindowsDataMigrationTest {
    private fun fixture(test: (File) -> Unit) {
        val parent = Files.createTempDirectory("sn-profile-").toFile()
        try {
            test(parent)
        } finally {
            parent.walkBottomUp().forEach { it.delete() }
        }
    }

    @Test
    fun profilePreservesOldFilesAndNeverCopiesSession() = fixture { root ->
        val old = File(root, "Komi-Store").apply { mkdir() }
        val names = listOf("window-state.json", "github_store.db", "github_store.db-wal", "收藏/样本", ".ksafe_migrated")
        for (name in names) File(old, name).apply { parentFile.mkdirs(); writeText(name) }
        File(old, "agent-session").writeText("test-only")
        File(old, "github_store.db-shm").writeText("transient")
        assertEquals(old, WindowsDataMigration.resolve(root, false, false))
        val result = WindowsDataMigration.resolve(root, false, true)
        assertEquals(File(root, "StarNexus/Profile"), result)
        for (name in names) {
            assertEquals(name, File(result, name).readText())
            assertEquals(name, File(old, name).readText())
        }
        assertFalse(File(result, "agent-session").exists())
        assertFalse(File(result, "github_store.db-shm").exists())
        File(result, names.first()).writeText("new")
        assertEquals("new", File(WindowsDataMigration.resolve(root, false, true), names.first()).readText())
    }

    @Test
    fun storageKeepsUserDownloadsInPlace() = fixture { root ->
        val old = File(root, "GithubStore").apply { mkdir() }
        File(old, "download-folders.properties").writeText("root=original")
        File(old, "translations-v1").mkdir()
        File(old, "translations-v1/item").writeText("译文")
        val download = File(old, "Downloads/keep.zip").apply { parentFile.mkdirs(); writeText("keep") }
        val target = WindowsDataMigration.resolve(root, true, true)
        assertEquals(File(root, "StarNexus/Storage"), target)
        assertEquals("root=original", File(target, "download-folders.properties").readText())
        assertEquals("译文", File(target, "translations-v1/item").readText())
        assertFalse(File(target, "Downloads").exists())
        assertEquals("keep", download.readText())
    }

    @Test
    fun lockedSourceFallsBackWithoutPublishingPartialProfile() = fixture { root ->
        if (!zed.rainxch.core.domain.system.DesktopOs.isWindows) return@fixture
        val old = File(root, "Komi-Store").apply { mkdir() }
        val db = File(old, "github_store.db").apply { writeText("locked") }
        java.io.RandomAccessFile(db, "rw").use { file ->
            file.channel.lock().use {
                assertEquals(old, WindowsDataMigration.resolve(root, false, true))
                assertFalse(File(root, "StarNexus/Profile").exists())
                assertTrue(File(root, "StarNexus").listFiles()!!.isEmpty())
            }
        }
        val target = WindowsDataMigration.resolve(root, false, true)
        assertEquals("locked", File(target, db.name).readText())
    }

    @Test
    fun freshAndExistingProfilesNeverMerge() = fixture { root ->
        val target = WindowsDataMigration.resolve(root, false, true)
        assertEquals(File(root, "StarNexus/Profile"), target)
        target.mkdirs()
        File(target, "setting").writeText("new")
        val old = File(root, "Komi-Store").apply { mkdir() }
        File(old, "setting").writeText("old")
        File(old, "other").writeText("old")
        assertEquals(target, WindowsDataMigration.resolve(root, false, true))
        assertFalse(File(target, "other").exists())
        assertEquals("new", File(target, "setting").readText())
    }
}
