package zed.rainxch.core.domain.model.account.github

import kotlinx.serialization.Serializable

@Serializable
data class GithubAsset(
    val id: Long,
    val name: String,
    val contentType: String,
    val size: Long,
    val downloadUrl: String,
    val uploader: GithubUser? = null,
    val downloadCount: Long = 0,
    val digest: String? = null,
) {
    fun hasPublishedSha256(): Boolean {
        val value = digest?.removePrefix("sha256:") ?: return false
        return value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }
}
