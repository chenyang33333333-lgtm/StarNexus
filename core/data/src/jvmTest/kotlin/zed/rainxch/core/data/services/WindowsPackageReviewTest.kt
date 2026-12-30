package zed.rainxch.core.data.services

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.WindowsInventory
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowsPackageReviewTest {
    @Test
    fun unsupportedUriRetriesOnlyTheReviewedFile() = fixture { file ->
        val attempts = mutableListOf<File>()
        openReviewedExe(file, digest, { throw IOException("Failed to open. Error message: Unsupported URI content") }) {
            attempts.add(it)
        }
        assertEquals(listOf(file.absoluteFile), attempts)
        openReviewedExe(file, digest, {}, { error("已交给系统，不可重复打开") })
    }

    @Test
    fun accessDeniedAndChangedFilesNeverUseFallback() = fixture { file ->
        assertFailsWith<IOException> {
            openReviewedExe(file, digest, { throw IOException("Access denied") }, { error("拒绝访问") })
        }
        assertFailsWith<IllegalStateException> {
            openReviewedExe(file, digest, {
                it.writeText("changed")
                throw IOException("Unsupported URI content")
            }, { throw AssertionError("不应打开已替换的文件") })
        }
    }

    private val digest = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val valid = { _: File -> listOf("Valid", "CN=Example") }

    private fun fixture(test: suspend (File) -> Unit) {
        val dir = createTempDirectory("review").toFile()
        val file = File(dir, "sample [1] & 2.exe")
        try {
            file.writeText("abc")
            runBlocking { test(file) }
        } finally {
            WindowsInventory.backup(file).delete()
            file.delete()
            dir.delete()
        }
    }

    @Test
    fun confirmsMatchingDigestAndPublisher() = fixture { file ->
        assertTrue(WindowsPackageReview.check(file, digest, valid) { it.matches == true && it.publisher == "CN=Example" })
    }

    @Test
    fun deniesChangedBytesEvenAfterApproval() = fixture { file ->
        assertFalse(WindowsPackageReview.check(file, digest, valid) {
            file.writeText("changed")
            true
        })
    }

    @Test
    fun blocksMismatchInvalidAndUnavailable() = fixture { file ->
        assertFalse(WindowsPackageReview.check(file, "0".repeat(64), valid) { true })
        assertFalse(WindowsPackageReview.check(file, digest, { throw IOException() }) { true })
        listOf("HashMismatch", "UnknownError", "NotTrusted", "Valid").forEach { status ->
            assertFalse(WindowsPackageReview.check(file, digest, { listOf(status) }) { true })
        }
    }

    @Test
    fun unsignedRequiresExplicitApproval() = fixture { file ->
        val unsigned = { _: File -> listOf("NotSigned") }
        assertFalse(WindowsPackageReview.check(file, null, unsigned) { false })
        assertTrue(WindowsPackageReview.check(file, null, unsigned) { it.matches == null && it.publisher == null })
    }

    @Test
    fun windowsQueryHandlesLiteralPathsWithoutExecutingFile() = fixture { file ->
        if (System.getProperty("os.name").startsWith("Windows")) {
            val result = WindowsPackageReview.readSignature(file)
            var observed = ""
            assertFalse(WindowsPackageReview.check(file, digest, { result }) {
                observed = it.status
                false
            })
            assertTrue(observed.isNotBlank())
        }
    }

    @Test
    fun readsSystemSignatureWithoutLaunchingInstaller() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val shell = File(System.getenv("SystemRoot"), "System32/WindowsPowerShell/v1.0/powershell.exe")
        val lines = WindowsPackageReview.readSignature(shell)
        assertEquals("Valid", lines.first())
        assertTrue(lines[1].contains("Microsoft"))
        assertTrue(lines[2].matches(Regex("[A-F0-9]{64}")))
    }

    @Test
    fun inventoryDeduplicatesKeysAndPreservesDifferentPublishers() {
        val rows = listOf("KEY\tApp\t1\tA", "key\tApp\t1\tA", "other\tApp\t2\tB", "bad", "id\t\t\t")
        val apps = WindowsInventory.parse(rows)
        assertEquals(listOf("A", "B"), apps.map { it.publisher })
        assertTrue(apps.all { it.id.length == 64 })
    }

    @Test
    fun selectionOnlySavesCheckedIdsAndPreservesUnseenEntries() = fixture { target ->
        val apps = WindowsInventory.parse(listOf("KEY\tApp\t1\tA", "other\tApp\t2\tB"))
        WindowsInventory.saveTo(target, apps, setOf(apps.first().id))
        assertEquals(setOf("abc", apps.first().id), target.readLines().toSet())
        assertFailsWith<IllegalArgumentException> { WindowsInventory.saveTo(target, apps, setOf("unknown")) }
        WindowsInventory.saveTo(target, apps, emptySet())
        assertEquals("abc", target.readText())
    }
}
