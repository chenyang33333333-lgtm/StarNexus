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
        val uri = asset?.takeIf { eligible(it, source, repositoryId) }?.let { downloadUri(it, source) } ?: return null
        val file = requireNotNull(asset)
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

    private fun eligible(
        file: GithubAsset,
        source: WindowsSource,
        repositoryId: Long,
    ): Boolean {
        val hosted = state == State.INSTALLER && source.provider == "github" && file.hasPublishedSha256()
        val identified = repositoryId > 0 && file.id > 0 && releaseId != null && releaseId > 0
        return hosted && identified && version.isNotBlank()
    }

    private fun downloadUri(file: GithubAsset, source: WindowsSource): java.net.URI? {
        val uri =
            try {
                java.net.URI(file.downloadUrl)
            } catch (_: java.net.URISyntaxException) {
                null
            }
        val trusted = uri?.let { it.scheme == "https" && it.host == "github.com" && it.userInfo == null } == true
        val plain = uri?.let { it.port == -1 && it.query == null && it.fragment == null } == true
        val canonical = uri?.normalize() == uri
        val expected = "/" + source.identifier + "/releases/download/" + version + "/" + file.name
        val atRelease = uri?.path?.equals(expected, true) == true
        val clean = file.name.none { it.isISOControl() || it in "/\\:" } && version.split('/').none { it == ".." || it == "." }
        return uri.takeIf { trusted && plain && canonical && atRelease && clean }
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
            return when {
                latest == null -> SetupCheck(State.UNKNOWN)
                arch == SystemArchitecture.UNKNOWN -> SetupCheck(State.UNKNOWN, latest.tagName)
                else -> classify(latest, arch)
            }
        }

        private fun classify(
            latest: GithubRelease,
            arch: SystemArchitecture,
        ): SetupCheck {
            val files = latest.assets.filter { it.size > 0 && it.downloadUrl.startsWith("https://") }
            val installer = AssetSelector.chooseWindowsInstaller(files, arch)
            if (installer != null) return SetupCheck(State.INSTALLER, latest.tagName, installer, latest.id)
            val portable =
                files.filter {
                    isWindowsPortableArchive(it.name) && AssetArchitectureMatcher.isCompatible(it.name, arch)
                }
            val zip = AssetSelector.choose(portable, arch, listOf(".zip"))
            val state = if (zip != null) State.PORTABLE else State.NO_MATCH
            return SetupCheck(state, latest.tagName, zip)
        }
    }
}
