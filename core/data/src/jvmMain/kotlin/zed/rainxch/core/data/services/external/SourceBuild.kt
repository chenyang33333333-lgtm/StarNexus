package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import zed.rainxch.core.domain.model.repository.Runnability
import java.io.IOException
import java.nio.file.Path
import java.security.MessageDigest

object SourceBuild {
    enum class Issue { OFFICIAL, UNKNOWN, REVISION, LICENSE, SUBMODULE, TARGET, LOCK }

    class Plan internal constructor(
        val archive: String,
        val revision: String?,
        val hashes: Map<String, String>,
        val issues: List<Issue>,
    )

    const val TEMPLATE = "gradle-jvm-single-v1 / JDK 21 / Gradle 9.8.1 / offline / app.jar / Main.class / 4 MiB / 60 s"
    private val revisionPattern = Regex("[0-9a-fA-F]{40}")

    fun plan(report: SourceArchive.Report, official: Runnability.Status): Plan {
        val issues = buildList {
            when (official) {
                Runnability.Status.READY -> add(Issue.OFFICIAL)
                Runnability.Status.UNKNOWN -> add(Issue.UNKNOWN)
                Runnability.Status.NO_MATCH -> Unit
            }
            if (report.revision == null) add(Issue.REVISION)
            if (report.licenses.isEmpty()) add(Issue.LICENSE)
            if (report.submodules) add(Issue.SUBMODULE)
            val file = report.tools["Gradle"]?.singleOrNull()
            if (report.tools.size != 1 || file !in listOf("build.gradle.kts", "build.gradle")) add(Issue.TARGET)
            if ("gradle.lockfile" !in report.locks) add(Issue.LOCK)
        }
        return Plan(report.digest, report.revision, report.hashes.toSortedMap(), issues)
    }

    internal data class Request(val repository: String, val zip: Path, val official: Runnability.Status)

    internal data class Approval(
        val repository: String,
        val commit: String,
        val archive: String,
        val lockHash: String,
        val licenseHash: String,
        val templateHash: String,
    )

    internal data class Output(val file: Path, val sha256: String)

    internal enum class Result { BLOCKED, ISOLATION_MISSING, TIMEOUT, BAD_OUTPUT, VERIFIED }

    val templateHash: String
        get() = MessageDigest.getInstance("SHA-256").digest(TEMPLATE.encodeToByteArray()).toHexString()

    // 审核记录由可信端提供，不能从 ZIP 声明或演练界面自动生成。
    private fun Approval.accepts(report: SourceArchive.Report): Boolean =
        repository.matches(Regex("[a-zA-Z0-9_-]+/[a-zA-Z0-9_-][a-zA-Z0-9_.-]*")) &&
            revisionPattern.matches(commit) && commit.equals(report.revision, true) &&
            archive == report.digest && lockHash == report.hashes["gradle.lockfile"] &&
            report.licenses.any { report.hashes[it] == licenseHash } && templateHash == SourceBuild.templateHash

    internal suspend fun simulate(
        request: Request,
        approval: Approval,
        isolatedWorker: (suspend (Plan) -> Output)?,
        timeoutMillis: Long = 60_000,
    ): Result = withContext(Dispatchers.IO) {
        if (request.official != Runnability.Status.NO_MATCH || request.repository != approval.repository) {
            return@withContext Result.BLOCKED
        }
        val report = SourceArchive.inspect(request.zip)
        val plan = plan(report, request.official)
        if (plan.issues.isNotEmpty() || !approval.accepts(report)) return@withContext Result.BLOCKED
        if (isolatedWorker == null) return@withContext Result.ISOLATION_MISSING
        try {
            withTimeoutOrNull(timeoutMillis) {
                val output = isolatedWorker(plan)
                when {
                    SourceArchive.inspect(request.zip).digest != approval.archive -> Result.BLOCKED
                    !SourceJar.verify(output) -> Result.BAD_OUTPUT
                    else -> Result.VERIFIED
                }
            } ?: Result.TIMEOUT
        } catch (_: IllegalArgumentException) {
            Result.BAD_OUTPUT
        } catch (_: IOException) {
            Result.BAD_OUTPUT
        }
    }
}
