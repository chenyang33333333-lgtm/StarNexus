package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object WinGetInstall {
    enum class Result { BLOCKED, BUSY, FAILED, UNVERIFIED, VERIFIED }

    private val running = AtomicBoolean()

    suspend fun install(
        source: WindowsSource,
        report: WinGetReview.Report,
        confirm: suspend () -> Boolean,
    ): Result = perform(source, report, confirm, WinGetReview::review, ::execute) {
        withContext(Dispatchers.IO) {
            val body = source.readWinGet(listOf("list") + source.arguments().drop(1))
            WinGetReview.installedVersion(source.identifier, body)
        }
    }

    internal suspend fun perform(
        source: WindowsSource,
        report: WinGetReview.Report,
        confirm: suspend () -> Boolean,
        review: suspend (WindowsSource) -> WinGetReview.Report,
        run: suspend (List<String>) -> Int?,
        installed: suspend () -> String?,
    ): Result = performPinned(source, report, confirm, review, run, null, installed)

    internal suspend fun performPinned(
        source: WindowsSource,
        report: WinGetReview.Report,
        confirm: suspend () -> Boolean,
        review: suspend (WindowsSource) -> WinGetReview.Report,
        run: suspend (List<String>) -> Int?,
        upgradeFrom: String?,
        installed: suspend () -> String?,
    ): Result {
        if (source.provider != "winget" || report.id != source.identifier || report.installed != upgradeFrom) return Result.BLOCKED
        if (!confirm()) return Result.BLOCKED
        if (!running.compareAndSet(false, true)) return Result.BUSY
        try {
            if (review(source) != report) return Result.BLOCKED
            currentCoroutineContext().ensureActive()
            val args = if (upgradeFrom == null) {
                listOf("install") + source.arguments().drop(1) + listOf("--version", report.version, "--no-upgrade")
            } else {
                listOf("upgrade") + source.arguments().drop(1) + listOf("--version", report.version)
            }
            val exitCode = run(args) ?: return Result.UNVERIFIED
            if (exitCode != 0) return Result.FAILED
            return try {
                if (installed() == report.version) Result.VERIFIED else Result.UNVERIFIED
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Result.UNVERIFIED
            }
        } finally {
            running.set(false)
        }
    }

    @Volatile private var active: Process? = null

    internal suspend fun execute(args: List<String>): Int? = withContext(Dispatchers.IO) {
        if (active?.isAlive == true) return@withContext null
        val exe = PackageCatalogs.executable()
        require(exe.isAbsolute && exe.isFile)
        val process = ProcessBuilder(listOf(exe.absolutePath) + args)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
        active = process
        process.outputStream.close()
        if (process.waitFor(15, TimeUnit.MINUTES)) process.exitValue() else null
    }
}
