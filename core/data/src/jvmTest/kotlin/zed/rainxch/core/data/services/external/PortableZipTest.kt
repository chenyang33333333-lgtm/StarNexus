package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PortableZipTest {
    private fun fixture(block: suspend (Path) -> Unit) = runBlocking {
        val root = Files.createTempDirectory("zentra-zip")
        try {
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun Path.archive(vararg names: String): Path {
        val file = resolve("tool.zip")
        ZipOutputStream(Files.newOutputStream(file)).use { zip ->
            for (name in names) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(42)
                zip.closeEntry()
            }
        }
        return file
    }

    @Test
    fun extractsOnce() = fixture { root ->
        val file = root.archive("bin/app.exe", "config.ini")
        val preview = PortableZip.inspect(file)
        assertEquals(2L, preview.bytes)
        val folder = PortableZip.unpack(file, root, preview)
        assertEquals(42, Files.readAllBytes(folder.resolve("bin/app.exe")).single().toInt())
        assertFailsWith<IllegalArgumentException> { PortableZip.unpack(file, root, preview) }
    }

    @Test
    fun blocksUnsafePathsAndAliases() = fixture { root ->
        for (bad in listOf("../x", "C:/a", "/a", "a:b", "NUL.txt", "a.", "APP.exe", "a\\b")) {
            assertFailsWith<IllegalArgumentException> { PortableZip.inspect(root.archive("app.exe", bad)) }
        }
        assertFailsWith<IllegalArgumentException> { PortableZip.inspect(root.archive("readme.txt")) }
    }

    @Test
    fun rejectsChangedArchiveAndCleansStage() = fixture { root ->
        val preview = PortableZip.inspect(root.archive("app.exe"))
        assertFailsWith<IllegalArgumentException> { PortableZip.unpack(root.archive("changed.exe"), root, preview) }
        assertTrue(Files.list(root).use { it.count() == 1L })
    }
}
