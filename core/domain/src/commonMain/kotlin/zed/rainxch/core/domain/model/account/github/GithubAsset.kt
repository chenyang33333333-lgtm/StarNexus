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
        return value.length == SHA256_HEX_LENGTH && value.all { it in HEX_DIGITS }
    }

    private companion object {
        const val SHA256_HEX_LENGTH = 64

        val HEX_DIGITS = (('0'..'9') + ('a'..'f') + ('A'..'F')).toSet()
    }
}
