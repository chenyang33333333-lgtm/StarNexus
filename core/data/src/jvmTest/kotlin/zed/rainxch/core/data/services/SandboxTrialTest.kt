package zed.rainxch.core.data.services

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test

class SandboxTrialTest {
    @Test
    fun changedConfigurationAndPackageAreRejected() =
        runBlocking {
            val source = Files.createTempFile("sample", ".exe")
            try {
                val accepted =
                    WindowsPackageReview.check(
                        source.toFile(),
                        null,
                        signature = { listOf("NotSigned") },
                        ask = {
                            Files.writeString(source, "changed")
                            true
                        },
                    )
                check(!accepted)
                var launched = false
                val rejected =
                    try {
                        SandboxTrial.prepare(source, {
                            Files.writeString(
                                it
                                    .toPath()
                                    .parent.parent
                                    .resolve("trial.wsb"),
                                "changed",
                            )
                            true
                        }) { launched = true }
                        false
                    } catch (_: IllegalStateException) {
                        true
                    }
                check(rejected && !launched)
            } finally {
                Files.deleteIfExists(source)
            }
        }

    @Test
    fun missingDuplicateAndFailedChecksBlock() {
        val lines =
            SandboxTrial.Check.entries
                .dropLast(1)
                .map { "$it=Pass" }
        check(SandboxTrial.parse(lines, true).values.all { it == true })
        check(SandboxTrial.parse(lines, false).values.contains(false))
        check(SandboxTrial.parse(lines.dropLast(1), true).values.contains(null))
        check(SandboxTrial.parse(lines + "Client=Fail", true).values.contains(null))
        check(SandboxTrial.parse(lines.dropLast(1) + "Feature=Fail", true).values.contains(false))
    }

    @Test
    fun isolatedCopyAndCleanup() =
        runBlocking {
            val original = Files.createTempFile("sample", ".exe")
            try {
                Files.writeString(original, "fixture")
                val root =
                    SandboxTrial.prepare(original, { it.readText() == "fixture" }) { path ->
                        val xml = Files.readString(path)
                        check("LogonCommand" !in xml && original.toString() !in xml)
                        check("<Networking>Disable" in xml && "<ClipboardRedirection>Disable" in xml)
                        check("<ReadOnly>true" in xml && "<ProtectedClient>Enable" in xml)
                        check("a&amp;b" in SandboxTrial.configuration(Path.of("a&b")))
                    }
                SandboxTrial.clean(checkNotNull(root))
                check(!Files.exists(root) && Files.readString(original) == "fixture")
            } finally {
                Files.deleteIfExists(original)
            }
        }

    @Test
    fun cancelAndLaunchFailureRemoveCopy() =
        runBlocking {
            val source = Files.createTempFile("sample", ".msi")
            try {
                lateinit var copy: Path
                val result =
                    SandboxTrial.prepare(source, {
                        copy = it.toPath()
                        false
                    }) { error("unexpected") }
                check(result == null && !Files.exists(copy.parent.parent))
                try {
                    SandboxTrial.prepare(source, {
                        copy = it.toPath()
                        true
                    }) { throw java.io.IOException() }
                    error("expected failure")
                } catch (_: java.io.IOException) {
                    check(!Files.exists(copy.parent.parent))
                }
            } finally {
                Files.deleteIfExists(source)
            }
        }
}
