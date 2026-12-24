package zed.rainxch.core.domain.model.repository

import zed.rainxch.core.domain.model.system.RuntimeRequirement

data class ProjectEvidence(
    val nowEpochSeconds: Long,
    val isArchived: Boolean? = null,
    val isFork: Boolean? = null,
    val hasLicense: Boolean? = null,
    val pushedAtEpochSeconds: Long? = null,
    val latestStablePublishedAtEpochSeconds: Long? = null,
    val selectedIsPrerelease: Boolean? = null,
    val selectedAssetCount: Int? = null,
    val selectedAssetNames: List<String> = emptyList(),
    val selectedHasPublishedDigest: Boolean? = null,
    val requiredRuntimes: List<RuntimeRequirement> = emptyList(),
) {
    val hasSelectedRelease: Boolean
        get() = selectedAssetCount != null

    val selectedReleaseHasChecksum: Boolean
        get() =
            selectedAssetCount?.let { count ->
                count > 0 && (selectedHasPublishedDigest == true || selectedAssetNames.any(::isChecksumFile))
            } ?: false

    companion object {
        private val CHECKSUM_SUFFIXES = listOf(".sha256", ".sha512", ".sha1", ".md5", ".asc", ".sig")
        private val CHECKSUM_MARKERS = listOf("checksum", "sha256sums", "sha512sums", "hashes", "digests")

        fun isChecksumFile(name: String): Boolean {
            val lowered = name.lowercase().trim()
            return CHECKSUM_SUFFIXES.any { lowered.endsWith(it) } || CHECKSUM_MARKERS.any { it in lowered }
        }
    }
}
