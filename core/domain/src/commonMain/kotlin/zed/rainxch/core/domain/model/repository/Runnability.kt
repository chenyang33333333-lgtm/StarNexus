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
            val unknown = Runnability(Status.UNKNOWN, null, null)
            return when {
                !hasRelease -> unknown
                installableAssets.isNotEmpty() -> Runnability(Status.READY, primaryAssetName ?: installableAssets.first(), null)
                supportsDevicePlatform == false -> Runnability(Status.NO_MATCH, null, Reason.PLATFORM)
                assetCount > 0 -> Runnability(Status.NO_MATCH, null, Reason.ARCHITECTURE)
                else -> unknown
            }
        }
    }
}
