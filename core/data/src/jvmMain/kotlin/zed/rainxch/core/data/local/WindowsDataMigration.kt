package zed.rainxch.core.data.local

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/** 仅在主程序完成单实例检查后初始化。旧数据始终保留，不合并两个已有目录。 */
internal object WindowsDataMigration {
    private val excluded = setOf("agent-session", "github_store.db-shm")

    private fun realDirectory(path: Path) =
        Files.isDirectory(path, NOFOLLOW_LINKS) && path.toRealPath() == path.toAbsolutePath().normalize()

    private fun inventory(source: Path, local: Boolean): Map<Path, Pair<Long, Long>> {
        val entries = mutableMapOf<Path, Pair<Long, Long>>()
        fun scan(dir: Path) {
            check(realDirectory(dir))
            Files.newDirectoryStream(dir).use { children ->
                for (path in children) {
                    val relative = source.relativize(path)
                    val name = path.fileName.toString().lowercase()
                    if (name in excluded) continue
                    if (local && dir == source && name !in setOf("download-folders.properties", "translations-v1")) continue
                    val attr = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                    check(!attr.isSymbolicLink && !attr.isOther)
                    if (attr.isDirectory) {
                        entries[relative] = -1L to 0L
                        scan(path)
                    } else {
                        check(attr.isRegularFile)
                        entries[relative] = attr.size() to attr.lastModifiedTime().toMillis()
                    }
                }
            }
        }
        scan(source)
        return entries
    }

    fun resolve(parent: File, local: Boolean, migrate: Boolean): File {
        val legacy = File(parent, if (local) "GithubStore" else "Komi-Store")
        val base = File(parent, "StarNexus").toPath()
        val target = base.resolve(if (local) "Storage" else "Profile")
        val source = legacy.toPath()
        if (Files.exists(base, NOFOLLOW_LINKS)) check(realDirectory(base))
        if (Files.exists(target, NOFOLLOW_LINKS)) {
            check(realDirectory(target))
            return target.toFile()
        }
        if (Files.notExists(source, NOFOLLOW_LINKS)) return target.toFile()
        check(realDirectory(source))
        if (!migrate) return legacy
        return try {
            Files.createDirectories(base)
            check(realDirectory(base))
            val before = inventory(source, local)
            val stage = Files.createTempDirectory(base, ".import-")
            val created = mutableListOf(stage)
            try {
                for ((name, stamp) in before) {
                    val dest = stage.resolve(name)
                    if (stamp.first < 0) {
                        Files.createDirectory(dest)
                    } else {
                        Files.createFile(dest)
                    }
                    created.add(dest)
                    if (stamp.first >= 0) {
                        Files.newInputStream(source.resolve(name), NOFOLLOW_LINKS).use { input ->
                            Files.newOutputStream(dest, java.nio.file.StandardOpenOption.WRITE, NOFOLLOW_LINKS).use { input.copyTo(it) }
                        }
                    }
                }
                for ((name, stamp) in before) {
                    if (stamp.first >= 0) check(Files.mismatch(source.resolve(name), stage.resolve(name)) == -1L)
                }
                check(before == inventory(source, local))
                // 同一父目录内改名，目标在复制期间出现时也不能覆盖。
                Files.move(stage, target)
                created.clear()
                target.toFile()
            } finally {
                created.asReversed().forEach { path -> runCatching { Files.deleteIfExists(path) } }
            }
        } catch (e: Exception) {
            if (realDirectory(target)) return target.toFile()
            System.err.println("StarNexus 数据迁移未完成，继续使用原目录（${e.javaClass.simpleName}）")
            legacy
        }
    }
}
