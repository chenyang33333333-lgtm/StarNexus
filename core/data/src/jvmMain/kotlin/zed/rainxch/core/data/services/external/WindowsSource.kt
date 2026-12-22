package zed.rainxch.core.data.services.external

import java.io.File
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class WindowsSource private constructor(
    val provider: String,
    val identifier: String,
) {
    val key: String get() = "$provider:$identifier"
    val identity: String get() = key.lowercase()

    fun queryWinGet(): String {
        require(provider == "winget")
        val root = System.getenv("USERPROFILE") ?: throw IOException("WinGet")
        val exe = File(root, "AppData/Local/Microsoft/WindowsApps/winget.exe")
        val process = ProcessBuilder(listOf(exe.absolutePath) + arguments()).redirectErrorStream(true).start()
        try {
            process.outputStream.close()
            val output = CompletableFuture.supplyAsync {
                process.inputStream.bufferedReader().use { it.readText().take(32768) }
            }
            if (!process.waitFor(40, TimeUnit.SECONDS) || process.exitValue() != 0) throw IOException("WinGet")
            return output.get(5, TimeUnit.SECONDS).trim().ifBlank { throw IOException("WinGet") }
        } catch (e: java.util.concurrent.ExecutionException) {
            throw IOException(e)
        } catch (e: java.util.concurrent.TimeoutException) {
            throw IOException(e)
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    internal fun arguments(): List<String> {
        require(provider == "winget")
        return listOf("show", "--id", identifier, "--exact", "--source", "winget", "--disable-interactivity")
    }

    companion object {
        private val segment = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,99}")
        private val winId = Regex("[A-Za-z0-9][A-Za-z0-9_-]*(?:[.][A-Za-z0-9][A-Za-z0-9_-]*)+")

        fun parse(raw: String): WindowsSource? {
            val text = raw.trim()
            if (text.length > 220 || ':' !in text) return null
            val provider = text.substringBefore(':').lowercase()
            val id = text.substringAfter(':')
            val valid = when (provider) {
                "winget" -> winId.matches(id)
                "github", "codeberg", "scoop" -> {
                    val parts = id.split('/')
                    parts.size == 2 && parts.all { segment.matches(it) && ".." !in it && !it.endsWith('.') }
                }
                else -> false
            }
            return if (valid) WindowsSource(provider, id) else null
        }
    }
}
