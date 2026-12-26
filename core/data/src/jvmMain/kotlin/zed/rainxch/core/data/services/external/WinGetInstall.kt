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

    internal class Hooks(
        val confirm: suspend () -> Boolean,
        val review: suspend (WindowsSource) -> WinGetReview.Report,
        val run: suspend (List<String>) -> Int?,
        val installed: suspend () -> String?,
    )

    private const val TIMEOUT_MINUTES = 15L

    private val running = AtomicBoolean()

    suspend fun install(
        source: WindowsSource,
        report: WinGetReview.Report,
        confirm: suspend () -> Boolean,
    ): Result =
        perform(
            source,
            report,
            Hooks(
                confirm = confirm,
                review = WinGetReview::review,
                run = ::execute,
                installed = {
                    withContext(Dispatchers.IO) {
                        val body = source.readWinGet(listOf("list") + source.arguments().drop(1))
                        WinGetReview.installedVersion(source.identifier, body)
                    }
                },
            ),
        )

    internal suspend fun perform(
        source: WindowsSource,
        report: WinGetReview.Report,
        hooks: Hooks,
    ): Result = performPinned(source, report, null, hooks)

    internal suspend fun performPinned(
        source: WindowsSource,
        report: WinGetReview.Report,
        upgradeFrom: String?,
        hooks: Hooks,
    ): Result {
        val eligible =
            source.provider == "winget" && report.id == source.identifier && report.installed == upgradeFrom
        if (!eligible || !hooks.confirm()) return Result.BLOCKED
        if (!running.compareAndSet(false, true)) return Result.BUSY
        return try {
            guarded(source, report, upgradeFrom, hooks)
        } finally {
            running.set(false)
        }
    }

    private suspend fun guarded(
        source: WindowsSource,
        report: WinGetReview.Report,
        upgradeFrom: String?,
        hooks: Hooks,
    ): Result {
        if (hooks.review(source) != report) return Result.BLOCKED
        currentCoroutineContext().ensureActive()
        val verb = if (upgradeFrom == null) "install" else "upgrade"
        val pinned = if (upgradeFrom == null) listOf("--version", report.version, "--no-upgrade") else listOf("--version", report.version)
        val exitCode = hooks.run(listOf(verb) + source.arguments().drop(1) + pinned)
        return when (exitCode) {
            null -> Result.UNVERIFIED
            0 -> verified(hooks, report.version)
            else -> Result.FAILED
        }
    }

    private suspend fun verified(
        hooks: Hooks,
        version: String,
    ): Result =
        try {
            if (hooks.installed() == version) Result.VERIFIED else Result.UNVERIFIED
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.UNVERIFIED
        }

    @Volatile private var active: Process? = null

    internal suspend fun execute(args: List<String>): Int? = withContext(Dispatchers.IO) {
        if (active?.isAlive == true) return@withContext null
        val exe = PackageCatalogs.executable()
        require(exe.isAbsolute && exe.isFile)
        val process =
            ProcessBuilder(listOf(exe.absolutePath) + args)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start()
        active = process
        process.outputStream.close()
        if (process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) process.exitValue() else null
    }
}
