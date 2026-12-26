package zed.rainxch.core.data.services

import zed.rainxch.core.data.network.DesktopDigestVerifier
import zed.rainxch.core.data.services.external.PublisherRecord
import zed.rainxch.core.data.services.external.PublisherTrust
import java.io.File
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

data class WindowsPackageReview(
    val file: File,
    val sha256: String,
    val matches: Boolean?,
    val status: String,
    val publisher: String?,
    val fingerprint: String? = null,
    val verdict: PublisherTrust.Verdict = PublisherTrust.Verdict.UNKNOWN,
) {
    val allowed: Boolean
        get() =
            matches != false && !PublisherTrust.blocks(verdict) &&
                (status == "NotSigned" || (status == "Valid" && !publisher.isNullOrBlank()))

    val firstSeen: Boolean get() = verdict == PublisherTrust.Verdict.FIRST_SEEN

    companion object {
        @Volatile
        var confirm: suspend (WindowsPackageReview) -> Boolean = { false }

        internal suspend fun check(
            file: File,
            expected: String?,
            signature: (File) -> List<String> = ::readSignature,
            recorded: PublisherRecord? = null,
            ask: suspend (WindowsPackageReview) -> Boolean = confirm,
        ): Boolean {
            val verifier = DesktopDigestVerifier()
            val hash = verifier.computeSha256(file.path) ?: throw IOException("SHA-256")
            val lines =
                try {
                    signature(file)
                } catch (_: IOException) {
                    emptyList()
                }
            val review =
                WindowsPackageReview(
                    file,
                    hash.removePrefix("sha256:"),
                    expected?.let { hash.removePrefix("sha256:").equals(it.removePrefix("sha256:"), true) },
                    lines.firstOrNull().orEmpty(),
                    lines.getOrNull(1)?.takeIf { lines.firstOrNull() == "Valid" },
                    PublisherRecord.of(lines.getOrNull(2), lines.getOrNull(1))?.fingerprint,
                    PublisherTrust.judge(recorded, lines.firstOrNull(), lines.getOrNull(2), lines.getOrNull(1)),
                )
            return ask(review) && review.allowed && verifier.verify(file.path, hash) == null
        }

        internal fun readSignature(file: File): List<String> =
            windowsQuery(
                "\$s=Get-AuthenticodeSignature -LiteralPath \$env:ZENTRA_FILE; " +
                    "\$s.Status.ToString(); if (\$s.SignerCertificate) { " +
                    "\$s.SignerCertificate.Subject -replace '[\r\n]', ' '; " +
                    "[BitConverter]::ToString([Security.Cryptography.SHA256]::Create()" +
                    ".ComputeHash(\$s.SignerCertificate.RawData)).Replace('-','') }",
                file,
            )
    }
}

internal fun windowsQuery(
    command: String,
    file: File? = null,
    shortcut: File? = null,
): List<String> {
    val shell = File(System.getenv("SystemRoot"), "System32/WindowsPowerShell/v1.0/powershell.exe")
    if (!shell.isFile) throw IOException("PowerShell")
    val builder =
        ProcessBuilder(
            shell.absolutePath,
            "-NoProfile",
            "-NonInteractive",
            "-Command",
            "[Console]::OutputEncoding=[Text.Encoding]::UTF8; \$ErrorActionPreference='Stop'; try { " +
                command + " } catch { Write-Output \$_.FullyQualifiedErrorId; exit 1 }",
        )
    builder.environment()["PSModulePath"] = File(shell.parentFile, "Modules").absolutePath
    if (file != null) builder.environment()["ZENTRA_FILE"] = file.absolutePath
    if (shortcut != null) builder.environment()["ZENTRA_SHORTCUT"] = shortcut.absolutePath
    val process = builder.redirectError(ProcessBuilder.Redirect.DISCARD).start()
    return try {
        io { readOutput(process) }
    } finally {
        if (process.isAlive) process.destroyForcibly()
    }
}

private fun readOutput(process: Process): List<String> {
    val output =
        CompletableFuture.supplyAsync {
            process.inputStream.bufferedReader().use { it.readLines() }
        }
    if (!process.waitFor(QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS)) throw IOException("Windows query timed out")
    val lines = output.get(OUTPUT_WAIT_SECONDS, TimeUnit.SECONDS).map { it.removePrefix("\uFEFF") }
    if (process.exitValue() != 0) throw IOException("Windows query failed")
    return lines
}

private fun <T> io(block: () -> T): T =
    try {
        block()
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException(e)
    }

private const val QUERY_TIMEOUT_SECONDS = 30L
private const val OUTPUT_WAIT_SECONDS = 5L
