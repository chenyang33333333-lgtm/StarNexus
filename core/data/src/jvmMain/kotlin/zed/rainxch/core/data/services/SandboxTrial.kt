package zed.rainxch.core.data.services

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption

object SandboxTrial {
    enum class Check { Client, Edition, Architecture, Memory, Disk, Cores, Virtualization, Feature, Launcher }

    private fun launcher() = File(System.getenv("SystemRoot") ?: throw IOException(), "System32/WindowsSandbox.exe")

    fun inspect(): Map<Check, Boolean?> {
        val script =
            javaClass.getResourceAsStream("/ZentraSandbox.ps1")?.bufferedReader()?.use { it.readText() }
                ?: throw IOException()
        val lines =
            windowsQuery(
                "\n$script\n" +
                    "(Get-ZentraSandboxReport (Read-ZentraSandboxFacts)).Checks.GetEnumerator() | " +
                    "ForEach-Object { Write-Output (\$_.Key + '=' + \$_.Value) }\n",
            )
        return parse(lines, launcher().isFile)
    }

    internal fun parse(
        lines: List<String>,
        installed: Boolean,
    ): Map<Check, Boolean?> =
        Check.entries.associateWith { check ->
            if (check == Check.Launcher) {
                installed
            } else {
                when (lines.singleOrNull { it.startsWith("$check=") }) {
                    "$check=Pass" -> true
                    "$check=Fail" -> false
                    else -> null
                }
            }
        }

    internal fun configuration(folder: Path): String {
        val path =
            folder
                .toAbsolutePath()
                .toString()
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
        return """
            <Configuration>
              <Networking>Disable</Networking>
              <VGpu>Disable</VGpu>
              <ClipboardRedirection>Disable</ClipboardRedirection>
              <AudioInput>Disable</AudioInput>
              <VideoInput>Disable</VideoInput>
              <PrinterRedirection>Disable</PrinterRedirection>
              <ProtectedClient>Enable</ProtectedClient>
              <MappedFolders><MappedFolder>
                <HostFolder>$path</HostFolder>
                <SandboxFolder>C:\Trial</SandboxFolder>
                <ReadOnly>true</ReadOnly>
              </MappedFolder></MappedFolders>
            </Configuration>
            """.trimIndent()
    }

    internal suspend fun prepare(
        source: Path,
        review: suspend (File) -> Boolean,
        start: (Path) -> Unit,
    ): Path? {
        val extension = source.toFile().extension.lowercase()
        require(extension in setOf("exe", "msi") && Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS))
        val root = Files.createTempDirectory("zentra-trial-")
        var started = false
        try {
            val folder = Files.createDirectory(root.resolve("input"))
            val copy = folder.resolve("package.$extension")
            Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS).use { Files.copy(it, copy) }
            val config = Files.writeString(root.resolve("trial.wsb"), configuration(folder), StandardOpenOption.CREATE_NEW)
            if (!review(copy.toFile())) return null
            check(Files.isRegularFile(copy, LinkOption.NOFOLLOW_LINKS))
            check(Files.isRegularFile(config, LinkOption.NOFOLLOW_LINKS))
            check(Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS))
            check(folder.toFile().list()?.singleOrNull() == copy.fileName.toString())
            check(Files.readString(config) == configuration(folder))
            start(config)
            started = true
            return root
        } finally {
            if (!started) clean(root)
        }
    }

    fun clean(root: Path) {
        require(
            root.parent == Path.of(System.getProperty("java.io.tmpdir")) && root.fileName.toString().matches(Regex("zentra-trial-[0-9]+")),
        )
        require(Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS))
        val folder = root.resolve("input")
        if (Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(folder.resolve("package.exe"))
            Files.deleteIfExists(folder.resolve("package.msi"))
            Files.delete(folder)
        }
        Files.deleteIfExists(root.resolve("trial.wsb"))
        Files.delete(root)
    }

    suspend fun launch(
        source: Path,
        confirm: suspend (WindowsPackageReview) -> Boolean,
    ): Path? =
        prepare(source, { file ->
            WindowsPackageReview.check(file, null, ask = { review ->
                if (!confirm(review)) return@check false
                check(inspect().values.all { it == true })
                true
            })
        }) { config ->
            val process = ProcessBuilder(launcher().absolutePath, config.toString()).start()
            if (process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() != 0) {
                throw IOException()
            }
        }
}
