package zed.rainxch.core.domain.system

interface InstallSourceBinder {
    suspend fun bindInstalled(
        sourceHost: String?,
        owner: String,
        name: String,
    ): Boolean
}
