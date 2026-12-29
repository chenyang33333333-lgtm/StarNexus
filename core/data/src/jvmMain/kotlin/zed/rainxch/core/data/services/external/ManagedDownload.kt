package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.download.PartialIdentity
import zed.rainxch.core.data.download.PartialNaming
import zed.rainxch.core.data.network.DesktopDigestVerifier
import zed.rainxch.core.domain.network.AssetIdentity
import zed.rainxch.core.domain.network.Downloader
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.UUID

object ManagedDownload {
    private const val MAX_META_BYTES = 4096L
    private val PACKAGES = setOf("exe", "msi")
    fun pendingName(row: WindowsUpdates.Result): String {
        require(supported(row))
        val local = requireNotNull(row.local)
        val asset = requireNotNull(row.check.asset)
        val values = listOf(
            local.id, local.version, row.source.identity, row.check.repositoryId, row.check.releaseId,
            row.check.version, asset.id, asset.name, asset.size, asset.downloadUrl, asset.digest,
        )
        val key = values.joinToString("") { value -> value.toString().let { it.length.toString() + ":" + it } }
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).toHexString()
        return "Zentra-update-v1-" + hash + ".pending"
    }

    suspend fun resumeBytes(row: WindowsUpdates.Result, directory: File): Long = withContext(Dispatchers.IO) {
        val name = pendingName(row)
        val asset = requireNotNull(row.check.asset)
        val part = File(directory, PartialNaming.part(name))
        val meta = File(directory, PartialNaming.meta(name))
        val filesPresent =
            Files.isRegularFile(part.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                Files.isRegularFile(meta.toPath(), LinkOption.NOFOLLOW_LINKS)
        if (!filesPresent || meta.length() !in 1..MAX_META_BYTES || part.length() !in 1L until asset.size) {
            return@withContext 0L
        }
        val stored = PartialIdentity.parse(meta.readText())
        if (stored == PartialIdentity(asset.id, asset.digest, asset.size)) part.length() else 0L
    }

    fun supported(row: WindowsUpdates.Result): Boolean {
        val check = row.check
        val file = check.asset
        val repository = check.repositoryId
        if (file == null || repository == null) return false
        val installable = file.size > 0 && file.name.substringAfterLast('.').lowercase() in PACKAGES
        return row.canSkip && installable && check.deferredDownload(row.source, repository) != null
    }

    suspend fun download(
        plan: UpdatePreparation,
        backup: File,
        downloader: Downloader,
        query: suspend (WindowsSource) -> SetupCheck,
        progress: (Int?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        require(supported(plan.row))
        plan.recheck(query)
        val asset = requireNotNull(plan.row.check.asset)
        receive(plan, backup) { name ->
            check(downloader.prepareDestination(name, plan.row.source.identifier.substringAfterLast('/'))) { "已取消目录选择" }
            val identity = AssetIdentity(asset.id, asset.digest, asset.size)
            downloader.download(asset.downloadUrl, name, bypassMirror = true, identity = identity).collect {
                progress(it.percent)
            }
            File(requireNotNull(downloader.getDownloadedFilePath(name)))
        }
    }

    internal suspend fun receive(plan: UpdatePreparation, backup: File, fetch: suspend (String) -> File): File {
        require(supported(plan.row))
        require(backup.parentFile == plan.destination && UpdateBackup.verify(backup, plan.snapshot).intact)
        val asset = requireNotNull(plan.row.check.asset)
        val base = "StarNexus-update-" + UUID.randomUUID()
        val name = pendingName(plan.row)
        val pending = fetch(name)
        require(pending.name == name && Files.isRegularFile(pending.toPath(), LinkOption.NOFOLLOW_LINKS))
        require(pending.length() == asset.size)
        require(DesktopDigestVerifier().verify(pending.path, requireNotNull(asset.digest)) == null)
        require(UpdateBackup.verify(backup, plan.snapshot).intact)
        val result = File(pending.parentFile, base + "." + asset.name.substringAfterLast('.').lowercase())
        Files.move(pending.toPath(), result.toPath())
        return result
    }
}
