package zed.rainxch.core.data.services.external

import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class WindowsSource private constructor(
    val provider: String,
    val identifier: String,
) {
    val key: String get() = "$provider:$identifier"
    val identity: String get() = key.lowercase()

    fun queryWinGet(): String = readWinGet(arguments())

    internal fun readWinGet(args: List<String>): String {
        require(provider == "winget")
        require(args.first() in setOf("show", "list"))
        val exe = PackageCatalogs.executable()
        if (!exe.isAbsolute || !exe.isFile) throw IOException("WinGet")
        val process = ProcessBuilder(listOf(exe.absolutePath) + args).redirectErrorStream(true).start()
        try {
            process.outputStream.close()
            val output =
                CompletableFuture.supplyAsync {
                    val bytes = process.inputStream.use { it.readNBytes(131073) }
                    if (bytes.size > 131072) throw IOException("WinGet")
                    bytes.decodeToString(throwOnInvalidSequence = true)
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
        private val forgeHost =
            Regex(
                "(?:[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+(?::\\d{1,5})?|localhost(?::\\d{1,5})?",
            )

        fun parse(raw: String): WindowsSource? {
            val text = raw.trim()
            if (text.length > 220 || ':' !in text) return null
            val provider = text.substringBefore(':').lowercase()
            val id = text.substringAfter(':')
            val valid =
                when (provider) {
                    "winget" -> {
                        winId.matches(id) || id in setOf(
                            "Microsoft.VCRedist.2015+.x86",
                            "Microsoft.VCRedist.2015+.x64",
                            "Microsoft.VCRedist.2015+.arm64",
                        )
                    }

                    "forgejo" -> {
                        val parts = id.split('/')
                        parts.size == 3 && forgeHost.matches(parts[0]) &&
                            parts.drop(1).all { segment.matches(it) && ".." !in it && !it.endsWith('.') }
                    }

                    "gitlab" -> {
                        val parts = id.split('/')
                        parts.size in 2..20 &&
                            parts.all {
                                it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9._-]{0,149}")) && ".." !in it && !it.endsWith('.')
                            }
                    }

                    "github", "codeberg", "scoop" -> {
                        val parts = id.split('/')
                        parts.size == 2 && parts.all { segment.matches(it) && ".." !in it && !it.endsWith('.') }
                    }

                    else -> {
                        false
                    }
                }
            return if (valid) WindowsSource(provider, id) else null
        }
    }
}
