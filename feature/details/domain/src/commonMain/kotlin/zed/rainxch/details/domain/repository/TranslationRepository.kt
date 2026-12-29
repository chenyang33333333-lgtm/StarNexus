package zed.rainxch.details.domain.repository

import zed.rainxch.details.domain.model.TranslationResult

interface TranslationRepository {
    suspend fun translate(
        text: String,
        targetLanguage: String,
        sourceLanguage: String = "auto",
        retry: Boolean = false,
    ): TranslationResult

    suspend fun cacheEntries(clear: Boolean = false): Int

    suspend fun serviceStatus(): Map<String, String>

    fun getDeviceLanguageCode(): String
}
