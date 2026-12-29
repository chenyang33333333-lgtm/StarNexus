package zed.rainxch.details.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import zed.rainxch.core.domain.model.settings.TranslationProvider
import zed.rainxch.details.data.translation.TranslationProviderNotConfiguredException
import zed.rainxch.details.domain.model.TranslationResult
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

internal class TranslationPipeline(
    private val directory: () -> String?,
    private val budgetMillis: Long = 20_000L,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val locks = Array(64) { Mutex() }
    private val failures = ConcurrentHashMap<TranslationProvider, Pair<Int, Long>>()
    private val writeLock = Mutex()

    private val successful = ConcurrentHashMap.newKeySet<TranslationProvider>()

    fun status(service: TranslationProvider): String {
        val failure = failures[service]
        return when {
            failure != null && failure.first >= 3 && now() - failure.second < 30_000 -> "paused"
            failure != null -> "failed"
            service in successful -> "ok"
            else -> "unknown"
        }
    }

    suspend fun cacheEntries(clear: Boolean) = withContext(Dispatchers.IO) {
        writeLock.withLock {
            runCatching {
                val dir = directory()?.let { File(it) } ?: return@runCatching -1
                if (!dir.exists()) return@runCatching 0
                val entries = dir.listFiles { item -> item.name.matches(cacheName) && item.isFile }
                    ?: return@runCatching -1
                if (clear) entries.count { !it.delete() } else entries.size
            }.getOrDefault(-1)
        }
    }

    suspend fun run(
        text: String,
        target: String,
        source: String,
        services: List<TranslationProvider>,
        retry: Boolean = false,
        request: suspend (TranslationProvider) -> TranslationResult,
    ): TranslationResult = withContext(Dispatchers.IO) {
        fun cacheKey(provider: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(listOf(provider, target, source, text).joinToString("\u0000").toByteArray())
                .joinToString("") { "%02x".format(it) }

        val key = cacheKey(services.joinToString())
        locks[(key.hashCode() and Int.MAX_VALUE) % locks.size].withLock {
            val dir = runCatching { directory() }.getOrNull()
            fun cachedFile(id: String): File? = dir?.let { File(it, "$id.txt") }

            // 兼容旧版整组缓存。调整备用顺序时，仍可复用已启用服务的单独译文。
            if (dir != null) {
                read(cachedFile(key))?.let { return@withLock it }
                if (services.size > 1) {
                    for (provider in services) {
                        read(cachedFile(cacheKey(provider.name)))?.let { return@withLock it }
                    }
                }
            }
            var last: Exception? = null
            val active = services.distinct().filter { retry || status(it) != "paused" }
            val perService = (budgetMillis / active.size.coerceAtLeast(1)).coerceAtLeast(1L)
            for (service in active) {
                val status = failures[service]
                if (!retry && status != null && status.first >= 3 && now() - status.second < 30_000) continue
                try {
                    // 同一服务的连接重试共用时间预算，给每个已授权的备用服务保留时间。
                    val result = kotlinx.coroutines.withTimeoutOrNull(perService) {
                        try {
                            kotlinx.coroutines.withTimeoutOrNull(12_000L) { request(service) }
                                ?: throw java.net.SocketTimeoutException()
                        } catch (e: java.io.IOException) {
                            delay(500)
                            request(service)
                        }
                    } ?: throw java.net.SocketTimeoutException()
                    check(valid(result.translatedText))
                    successful.add(service)
                    failures.remove(service)
                    cachedFile(cacheKey(service.name))?.let { save(it, result) }
                    return@withLock result
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (last == null || e !is TranslationProviderNotConfiguredException) last = e
                    if (e is TranslationProviderNotConfiguredException) {
                        failures[service] = 0 to now()
                    } else {
                        failures.compute(service) { _, previous ->
                            val count = previous?.takeIf { now() - it.second < 30_000 }?.first ?: 0
                            (count + 1) to now()
                        }
                    }
                }
            }
            throw last ?: IllegalStateException("翻译服务暂时不可用")
        }
    }

    private fun valid(text: String): Boolean {
        val value = text.trimStart { it.isWhitespace() || it == '\uFEFF' }
        return value.isNotEmpty() && !value.startsWith("<!doctype html", true) && !value.startsWith("<html", true)
    }

    private fun read(file: File?): TranslationResult? {
        if (file == null) return null
        return runCatching {
            if (file.length() !in 1..1_000_000) return null
            val value = file.readText()
            val translated = value.substringAfter('\n', "")
            if (!valid(translated)) return null
            TranslationResult(translated, value.substringBefore('\n').ifBlank { null })
        }.getOrNull()
    }

    private suspend fun save(file: File, result: TranslationResult) {
        writeLock.withLock {
            runCatching {
                val dir = requireNotNull(file.parentFile)
                dir.mkdirs()
                val temp = File.createTempFile("translation", ".tmp", dir)
                try {
                    temp.writeText(result.detectedSourceLanguage.orEmpty() + "\n" + result.translatedText)
                    java.nio.file.Files.move(temp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                } finally {
                    temp.delete()
                }
                val files = dir.listFiles { item -> item.name.matches(cacheName) } ?: return@runCatching
                if (files.size > 1024) files.sortedBy { it.lastModified() }.take(64).forEach { it.delete() }
            }
        }
    }

    private val cacheName = Regex("[a-f0-9]{64}\\.txt")
}
