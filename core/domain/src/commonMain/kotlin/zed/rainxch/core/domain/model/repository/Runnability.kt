package zed.rainxch.core.domain.model.repository

data class Runnability(
    val status: Status,
    val assetName: String?,
    val reason: Reason?,
) {
    enum class Status { READY, NO_MATCH, UNKNOWN }

    enum class Reason { PLATFORM, ARCHITECTURE }

    companion object {
        fun assess(
            hasRelease: Boolean,
            installableAssets: List<String>,
            assetCount: Int,
            supportsDevicePlatform: Boolean?,
            primaryAssetName: String?,
        ): Runnability {
            if (!hasRelease) return Runnability(Status.UNKNOWN, null, null)
            if (installableAssets.isNotEmpty()) {
                return Runnability(Status.READY, primaryAssetName ?: installableAssets.first(), null)
            }
            if (supportsDevicePlatform == false) return Runnability(Status.NO_MATCH, null, Reason.PLATFORM)
            if (assetCount > 0) return Runnability(Status.NO_MATCH, null, Reason.ARCHITECTURE)
            return Runnability(Status.UNKNOWN, null, null)
        }
    }
}
