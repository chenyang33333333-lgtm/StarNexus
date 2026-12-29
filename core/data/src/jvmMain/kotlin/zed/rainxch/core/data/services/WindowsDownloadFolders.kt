package zed.rainxch.core.data.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.download.PartialNaming
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.Properties
import javax.swing.JFileChooser

class WindowsDownloadFolders(
    private val config: File,
    downloads: File,
) {
    val defaultRoot = File(downloads, "StarNexus Downloads")
    private val legacy = File(downloads, "Komi Store Downloads")
    private val options = Properties().apply {
        if (config.isFile) config.inputStream().use { load(it) }
    }
    private val selection = Mutex()
    val root: File get() = options.getProperty("root")?.let(::File) ?: defaultRoot
    val ask: Boolean get() = options.getProperty("ask").toBoolean()

    @Synchronized
    private fun store(key: String, value: String) {
        val next = Properties().apply { putAll(options); setProperty(key, value) }
        val parent = config.absoluteFile.parentFile
        Files.createDirectories(parent.toPath())
        val temp = Files.createTempFile(parent.toPath(), "folders", ".tmp")
        try {
            Files.newOutputStream(temp).use { next.store(it, null) }
            Files.move(temp, config.toPath(), StandardCopyOption.REPLACE_EXISTING)
            options.setProperty(key, value)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    fun setRoot(folder: File) {
        require(folder.isAbsolute && (folder == defaultRoot || folder.isDirectory && folder.canWrite()))
        store("root", folder.absolutePath)
    }

    fun setAsk(enabled: Boolean) = store("ask", enabled.toString())

    fun openRoot() {
        val folder = root
        if (folder == defaultRoot) Files.createDirectories(folder.toPath())
        require(folder.isDirectory)
        java.awt.Desktop.getDesktop().open(folder)
    }

    suspend fun choose(project: String? = null): File? = withContext(Dispatchers.Main) {
        val picker = JFileChooser(root).apply {
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            isAcceptAllFileFilterUsed = false
            if (project != null) dialogTitle = "$dialogTitlePrefix · $project"
        }
        val owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
        if (picker.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) picker.selectedFile else null
    }

    private val dialogTitlePrefix: String get() = javax.swing.UIManager.getString("FileChooser.openDialogTitleText") ?: "StarNexus"

    private fun validate(name: String) {
        require(name.isNotBlank() && name == name.trim() && !name.endsWith('.'))
        require(name.none { it.isISOControl() || it in "<>:\"/\\|?*" })
        require(!reserved.matches(name.substringBefore('.').trimEnd()))
    }

    private fun paths(folder: File, name: String) =
        listOf(name, PartialNaming.part(name), PartialNaming.meta(name), PartialNaming.segment(name)).map { File(folder, it) }

    private fun known(name: String): File? {
        validate(name)
        val saved = options.getProperty("file.$name")?.let(::File)
        require(saved == null || saved.isAbsolute)
        return saved ?: legacy.takeIf { paths(it, name).any(File::isFile) }
    }

    fun hasLocation(name: String): Boolean = known(name) != null

    fun directory(name: String): File {
        val folder = known(name) ?: root
        check(!Files.isSymbolicLink(folder.toPath()))
        check(paths(folder, name).none { Files.isSymbolicLink(it.toPath()) })
        return folder
    }

    private fun checkDestination(folder: File, name: String) {
        require(folder.isDirectory && folder.canWrite()) { "下载目录不可写，请重新选择" }
        for (file in paths(folder, name)) {
            val path = file.toPath()
            require(Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ||
                (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && file.canWrite())) {
                "下载文件不可写或被其他目录占用"
            }
        }
    }

    suspend fun prepare(
        name: String,
        project: String,
        picker: suspend (String) -> File? = { choose(it) },
    ): Boolean = selection.withLock {
        withContext(Dispatchers.IO) {
            val previous = known(name)
            if (previous != null) {
                require(previous.toPath().root?.let { Files.isDirectory(it) } == true) { "请重新连接原下载磁盘" }
                require(previous.isDirectory || Files.notExists(previous.toPath(), LinkOption.NOFOLLOW_LINKS))
            }
            if (previous != null && File(previous, PartialNaming.part(name)).isFile) {
                checkDestination(directory(name), name)
                return@withContext true
            }
            val child = projectFolder(project)
            val base = if (ask) picker(child) ?: return@withContext false else root
            require(base.isAbsolute)
            if (base == defaultRoot) Files.createDirectories(base.toPath())
            require(base.isDirectory && base.canWrite()) { "下载目录不可用，请重新选择" }
            val parent = base.toPath().toRealPath()
            val folder = parent.resolve(child)
            val data = config.absoluteFile.parentFile.canonicalFile.toPath()
            require(listOf("Downloads", "translations-v1").none { folder.startsWith(data.resolve(it)) })
            require(folder.parent == parent)
            if (!Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(folder)
            require(Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS) && folder.toRealPath().parent == parent)
            val files = paths(folder.toFile(), name)
            checkDestination(folder.toFile(), name)
            if (previous != folder.toFile()) {
                require(files.none(File::exists)) { "目标文件已存在，请选择其他目录" }
                store("file.$name", folder.toString())
            }
            true
        }
    }

    companion object {
        private val reserved = Regex("(?i)CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]")

        internal fun projectFolder(name: String): String {
            val clean = name.trim().map { if (it.code < 32 || it in "<>:\"/\\|?*") '_' else it }
                .joinToString("").take(80).trimEnd('.', ' ').ifBlank { "Unknown" }
            return if (reserved.matches(clean.substringBefore('.'))) "_$clean" else clean
        }
    }
}
