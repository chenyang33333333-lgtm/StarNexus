package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.model.account.github.GithubAsset
import zed.rainxch.core.domain.model.account.github.GithubRelease
import zed.rainxch.core.domain.model.system.SystemArchitecture
import zed.rainxch.core.domain.system.DownloadSpec
import zed.rainxch.core.domain.system.InstallPolicy
import zed.rainxch.core.domain.utils.AssetArchitectureMatcher
import zed.rainxch.core.domain.utils.AssetSelector
import zed.rainxch.core.domain.utils.isWindowsPortableArchive

data class SetupCheck(
    val state: State,
    val version: String = "",
    val asset: GithubAsset? = null,
    val releaseId: Long? = null,
    val repositoryId: Long? = null,
    val candidates: List<String> = emptyList(),
    val evidence: ReleaseEvidence? = null,
) {
    fun deferredDownload(source: WindowsSource, repositoryId: Long): DownloadSpec? {
        val file = asset ?: return null
        if (state != State.INSTALLER || source.provider != "github" || !file.hasPublishedSha256()) return null
        if (repositoryId <= 0 || file.id <= 0 || releaseId == null || releaseId <= 0 || version.isBlank()) return null
        val uri = try {
            java.net.URI(file.downloadUrl)
        } catch (_: java.net.URISyntaxException) {
            return null
        }
        if (uri.scheme != "https" || uri.host != "github.com" || uri.userInfo != null || uri.port != -1) return null
        if (uri.query != null || uri.fragment != null || uri.normalize() != uri) return null
        if (!uri.path.equals("/" + source.identifier + "/releases/download/" + version + "/" + file.name, true)) return null
        if (file.name.any { it.isISOControl() || it in "/\\:" } || version.split('/').any { it == ".." || it == "." }) return null
        val (owner, name) = source.identifier.split('/')
        return DownloadSpec(
            packageName = source.identifier,
            repoOwner = owner,
            repoName = name,
            repoId = repositoryId,
            asset = file,
            displayAppName = name,
            installPolicy = InstallPolicy.DeferUntilUserAction,
            requireReviewedAsset = true,
            releaseTag = version,
            releaseId = releaseId,
        )
    }

    enum class State {
        INSTALLER,
        PORTABLE,
        NO_MATCH,
        UNKNOWN,
        CONFLICT,
        CATALOG,
        RELEASE_LINKS,
        UNSUPPORTED,
        FAILED,
    }

    companion object {
        fun conflicts(
            row: String,
            bindings: Map<String, String>,
        ): Boolean {
            val identities = row.split(" | ").drop(1).map { it.lowercase() }.toSet()
            return bindings.values.count { it.lowercase() in identities } > 1
        }

        fun evaluate(
            releases: List<GithubRelease>,
            arch: SystemArchitecture,
        ): SetupCheck {
            val latest = releases.filterNot { it.isPrerelease }.maxByOrNull { it.publishedAt }
                ?: return SetupCheck(State.UNKNOWN)
            if (arch == SystemArchitecture.UNKNOWN) return SetupCheck(State.UNKNOWN, latest.tagName)
            val files = latest.assets.filter { it.size > 0 && it.downloadUrl.startsWith("https://") }
            val installer = AssetSelector.chooseWindowsInstaller(files, arch)
            if (installer != null) return SetupCheck(State.INSTALLER, latest.tagName, installer, latest.id)
            val portable = files.filter {
                isWindowsPortableArchive(it.name) && AssetArchitectureMatcher.isCompatible(it.name, arch)
            }
            val zip = AssetSelector.choose(portable, arch, listOf(".zip"))
            if (zip != null) return SetupCheck(State.PORTABLE, latest.tagName, zip)
            return SetupCheck(State.NO_MATCH, latest.tagName)
        }
    }
}
