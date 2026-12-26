package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.windowsQuery
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

private const val EXE_SUFFIX_LENGTH = 4

object PortableShortcut {
    fun destination(entry: PortableLibrary.Entry, folder: Path): Path {
        require(Files.isDirectory(folder, NOFOLLOW_LINKS))
        val root = folder.toRealPath()
        require(!root.toString().startsWith("\\\\"))
        return root.resolve(entry.program.fileName.toString().dropLast(EXE_SUFFIX_LENGTH) + ".lnk")
    }

    suspend fun create(library: PortableLibrary, entry: PortableLibrary.Entry, target: Path) =
        publish(library, entry, target) { program, file ->
            windowsQuery(
                """
                ${'$'}shell = New-Object -ComObject WScript.Shell
                ${'$'}link = ${'$'}shell.CreateShortcut(${'$'}env:ZENTRA_SHORTCUT)
                ${'$'}link.TargetPath = ${'$'}env:ZENTRA_FILE
                ${'$'}link.WorkingDirectory = [IO.Path]::GetDirectoryName(${'$'}env:ZENTRA_FILE)
                ${'$'}link.Save()
                ${'$'}check = ${'$'}shell.CreateShortcut(${'$'}env:ZENTRA_SHORTCUT)
                if (${'$'}check.TargetPath -ne ${'$'}env:ZENTRA_FILE -or ${'$'}check.Arguments) { throw 'Shortcut' }
                """.trimIndent(),
                program.toFile(),
                file.toFile(),
            )
        }

    internal suspend fun publish(
        library: PortableLibrary,
        entry: PortableLibrary.Entry,
        target: Path,
        write: (Path, Path) -> Unit,
    ) {
        require(target == destination(entry, target.parent) && Files.notExists(target, NOFOLLOW_LINKS))
        require(entry in library.entries() && library.preview(entry.program, entry.data) == entry)
        val stage = Files.createTempDirectory(target.parent, ".zentra-link-")
        val link = stage.resolve("app.lnk")
        try {
            write(entry.program, link)
            require(Files.isRegularFile(link, NOFOLLOW_LINKS) && Files.size(link) > 0)
            require(library.preview(entry.program, entry.data) == entry && entry in library.entries())
            Files.move(link, target)
        } finally {
            Files.deleteIfExists(link)
            Files.deleteIfExists(stage)
        }
    }
}
