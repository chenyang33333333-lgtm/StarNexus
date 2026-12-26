package zed.rainxch.core.data.services.external

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.domain.model.account.github.GithubAsset
import zed.rainxch.core.domain.system.DownloadSpec
import zed.rainxch.core.domain.system.InstallPolicy
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class SetupHistory internal constructor(private val path: File) {
    constructor() : this(File(DesktopAppDataPaths.appDataDir(), "setup-history-v1.json"))

    @Serializable
    private data class Record(
        val project: String,
        val projectId: Long,
        val tag: String,
        val releaseId: Long,
        val asset: GithubAsset,
    ) {
        fun checked(): DownloadSpec {
            val source = requireNotNull(WindowsSource.parse("github:" + project))
            require(asset.size > 0 && asset.name.length <= MAX_TEXT_LENGTH && tag.length in 1..MAX_TEXT_LENGTH)
            require(asset.name.endsWith(".exe", true) || asset.name.endsWith(".msi", true))
            require(tag.none { it.isISOControl() })
            return requireNotNull(SetupCheck(SetupCheck.State.INSTALLER, tag, asset, releaseId).deferredDownload(source, projectId))
        }
    }

    fun read(): List<DownloadSpec> {
        if (!path.exists()) return emptyList()
        require(path.isFile && path.length() <= MAX_SIZE)
        val items = Json.decodeFromString<List<Record>>(Files.readString(path.toPath()))
        require(items.size <= MAX_ITEMS && items.distinctBy { it.project.lowercase() }.size == items.size)
        return items.map { it.checked() }
    }

    fun remember(spec: DownloadSpec) {
        require(spec.requireReviewedAsset && spec.installPolicy == InstallPolicy.DeferUntilUserAction)
        synchronized(lock) {
            val next = read().filterNot { it.packageName.equals(spec.packageName, true) } + spec
            write(next.takeLast(MAX_ITEMS))
        }
    }

    fun forget(project: String) {
        synchronized(lock) {
            write(read().filterNot { it.packageName.equals(project, true) })
        }
    }

    private fun write(specs: List<DownloadSpec>) {
        val records = specs.map {
            Record(
                it.packageName, requireNotNull(it.repoId), it.releaseTag, requireNotNull(it.releaseId),
                it.asset.copy(uploader = null, contentType = ""),
            ).also { record -> record.checked() }
        }
        val encoded = Json.encodeToString(records)
        require(encoded.toByteArray().size <= MAX_SIZE)
        val tmp = File.createTempFile("setup-history", ".tmp", path.parentFile)
        try {
            tmp.writeText(encoded)
            Files.move(tmp.toPath(), path.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }

    private companion object {
        val lock = Any()
        const val MAX_SIZE = 1048576
        const val MAX_TEXT_LENGTH = 255
        const val MAX_ITEMS = 200
    }
}
