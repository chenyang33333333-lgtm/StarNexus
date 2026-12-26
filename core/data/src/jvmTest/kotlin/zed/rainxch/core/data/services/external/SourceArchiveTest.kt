package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourceArchiveTest {
    private val commit = "a".repeat(40)

    private fun archive(
        names: List<String>,
        comment: String = commit,
        verify: suspend (Path) -> Unit,
    ) = runBlocking {
        val root = Files.createTempDirectory("source-check")
        val path = root.resolve("source.zip")
        try {
            ZipOutputStream(Files.newOutputStream(path)).use { zip ->
                zip.setComment(comment)
                names.forEach { name ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write("fixture".encodeToByteArray())
                    zip.closeEntry()
                }
            }
            verify(path)
            assertEquals(listOf("source.zip"), root.toFile().list()?.toList())
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(root)
        }
    }

    @Test
    fun identifiesNestedModulesWithoutExtracting() =
        archive(listOf("project/LICENSE.md", "project/ui/package.json", "project/ui/yarn.lock", "project/.gitmodules", "project/README.md")) {
            val report = SourceArchive.inspect(it)
            assertEquals(commit, report.revision)
            assertTrue(report.submodules)
            assertEquals(setOf("LICENSE.md", "ui/package.json", "ui/yarn.lock"), report.hashes.keys)
            assertEquals(64, report.hashes.getValue("ui/yarn.lock").length)
            assertEquals(listOf("LICENSE.md"), report.licenses)
            assertEquals(listOf("ui/yarn.lock"), report.locks)
            assertEquals(listOf("ui/package.json"), report.tools["Node.js"])
            assertEquals(listOf("README.md"), report.instructions)
            assertTrue(report.digest.matches(Regex("sha256:[a-f0-9]{64}")))
        }

    @Test
    fun doesNotTreatVendorLicenseAsRootLicense() =
        archive(listOf("app.csproj", "vendor/LICENSE", "tools/Cargo.toml"), "main") {
            val report = SourceArchive.inspect(it)
            assertNull(report.revision)
            assertTrue(report.licenses.isEmpty())
            assertEquals(setOf(".NET", "Cargo"), report.tools.keys)
        }

    @Test
    fun unknownInputsRemainUnknown() =
        archive(listOf("demo.txt"), "0".repeat(40)) {
            val report = SourceArchive.inspect(it)
            assertNull(report.revision)
            assertTrue(report.tools.isEmpty() && report.locks.isEmpty())
        }

    @Test
    fun rejectsCorruptedLockMetadata() =
        archive(listOf("Cargo.lock")) { path ->
            val bytes = Files.readAllBytes(path)
            val central = bytes.indices.first { i ->
                bytes[i] == 80.toByte() && bytes[i + 1] == 75.toByte() &&
                    bytes[i + 2] == 1.toByte() && bytes[i + 3] == 2.toByte()
            }
            bytes[central + 16] = bytes[central + 16].inc()
            Files.write(path, bytes)
            assertFailsWith<IllegalArgumentException> { SourceArchive.inspect(path) }
        }

    @Test
    fun rejectsUnsafeOrAmbiguousPaths() {
        for (name in listOf("../file", "/absolute", "C:/file", "a\\b", "Aux.txt", "README.md", "a".repeat(241))) {
            archive(listOf("readme.md", name)) { path ->
                assertFailsWith<IllegalArgumentException> { SourceArchive.inspect(path) }
            }
        }
    }
}
