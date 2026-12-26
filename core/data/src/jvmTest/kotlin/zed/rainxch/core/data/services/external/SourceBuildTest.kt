package zed.rainxch.core.data.services.external

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.SourceBuild.Result
import zed.rainxch.core.domain.model.repository.Runnability.Status
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SourceBuildTest {
    private fun request(zip: Path, status: Status = Status.NO_MATCH) = SourceBuild.Request("test/sample", zip, status)

    private val commit = "a".repeat(40)

    private fun fixture(block: suspend (Path, SourceBuild.Approval) -> Unit) = runBlocking {
        val root = Files.createTempDirectory("zentra-build")
        try {
            val zip = root.resolve("sample.zip")
            ZipOutputStream(Files.newOutputStream(zip)).use { out ->
                out.setComment(commit)
                for (name in listOf("build.gradle.kts", "gradle.lockfile", "LICENSE")) {
                    out.putNextEntry(ZipEntry(name))
                    out.write("fixture: $name".encodeToByteArray())
                    out.closeEntry()
                }
            }
            val report = SourceArchive.inspect(zip)
            val approval = SourceBuild.Approval(
                "test/sample", commit, report.digest, report.hashes.getValue("gradle.lockfile"),
                report.hashes.getValue("LICENSE"), SourceBuild.templateHash,
            )
            block(zip, approval)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun officialAndUnknownNeverStart() = fixture { zip, approval ->
        for (state in listOf(Status.READY, Status.UNKNOWN)) {
            assertEquals(Result.BLOCKED, SourceBuild.simulate(request(zip, state), approval, { error("worker") }))
        }
        assertEquals(Result.ISOLATION_MISSING, SourceBuild.simulate(request(zip), approval, null))
    }

    @Test
    fun incompleteMetadataBlocksPlanning() = fixture { zip, _ ->
        val report = SourceArchive.inspect(zip).copy(
            revision = null, licenses = emptyList(), locks = emptyList(), submodules = true,
            tools = mapOf("Gradle" to listOf("client/build.gradle.kts")),
        )
        val issues = SourceBuild.plan(report, Status.NO_MATCH).issues
        assertEquals(5, issues.size)
        assertTrue(SourceBuild.Issue.TARGET in issues)
    }

    @Test
    fun rejectsWrongPins() = fixture { zip, approved ->
        for (bad in listOf(
            approved.copy(commit = "b".repeat(40)),
            approved.copy(archive = "other"),
            approved.copy(lockHash = "bad"),
            approved.copy(licenseHash = "bad"),
            approved.copy(templateHash = "bad"),
            approved.copy(repository = "test/other"),
            approved.copy(repository = "https://example.invalid"),
        )) {
            assertEquals(Result.BLOCKED, SourceBuild.simulate(request(zip), bad, { error("worker") }))
        }
    }

    @Test
    fun timeoutAndFailureDoNotProduceOutputs() = fixture { zip, approval ->
        val timed = SourceBuild.simulate(request(zip), approval, { delay(5000); error("late") }, 25)
        assertEquals(Result.TIMEOUT, timed)
        assertEquals(Result.BAD_OUTPUT, SourceBuild.simulate(request(zip), approval, { throw java.io.IOException() }))
    }

    // 仅编译测试内固定的空程序，不把 ZIP 中的任何内容交给编译器。
    private fun sample(root: Path, extra: Boolean = false): SourceBuild.Output {
        val source = root.resolve("Main.java")
        Files.writeString(source, "public class Main { public static void main(String[] args) {} }")
        val compiler = ToolProvider.getSystemJavaCompiler()
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "--release", "21", source.toString()))
        val file = root.resolve("app.jar")
        val manifest = Manifest().apply {
            mainAttributes.putValue("Manifest-Version", "1.0")
            mainAttributes.putValue("Main-Class", "Main")
        }
        JarOutputStream(Files.newOutputStream(file), manifest).use { jar ->
            jar.putNextEntry(JarEntry("Main.class"))
            Files.copy(root.resolve("Main.class"), jar)
            jar.closeEntry()
            if (extra) {
                jar.putNextEntry(JarEntry("extra.txt"))
                jar.closeEntry()
            }
        }
        val hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)).toHexString()
        return SourceBuild.Output(file, hash)
    }

    @Test
    fun checksRealSampleJarWithoutExecutingIt() = fixture { zip, approval ->
        val output = sample(zip.parent)
        assertEquals(Result.VERIFIED, SourceBuild.simulate(request(zip), approval, { output }))
        assertEquals(Result.BAD_OUTPUT, SourceBuild.simulate(request(zip), approval, { output.copy(sha256 = "bad") }))
        val extra = sample(zip.parent, extra = true)
        assertEquals(Result.BAD_OUTPUT, SourceBuild.simulate(request(zip), approval, { extra }))
    }
}
