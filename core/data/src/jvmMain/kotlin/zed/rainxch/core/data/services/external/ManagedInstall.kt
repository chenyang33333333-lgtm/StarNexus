package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.services.DesktopInstaller
import java.io.File
import java.io.IOException

object ManagedInstall {
    enum class Outcome {
        SIGNATURE,
        REFERENCE,
        PRODUCT,
        PUBLISHER,
        CANCELLED,
        CHANGED,
        INSTALLED,
        REBIND,
        UNVERIFIED,
        USER_EXIT,
        RESTART_REQUIRED,
        RESTART_STARTED,
        BUSY,
        FAILED,
    }

    class Request(
        val plan: UpdatePreparation,
        val backup: File,
        val file: File,
        val installer: DesktopInstaller,
        val query: suspend (WindowsSource) -> SetupCheck,
    )

    internal class Hooks(
        val inspect: suspend () -> BackupSigner.Report,
        val approve: suspend (BackupSigner.Report) -> Boolean,
        val refresh: suspend () -> Unit,
        val launch: suspend (String) -> Int,
        val inventory: () -> List<WindowsInventory> = { emptyList() },
        val beforeLaunch: (String) -> Unit = {},
    )

    private const val EXIT_USER = 1602
    private const val EXIT_BUSY = 1618
    private const val EXIT_RESTART_STARTED = 1641
    private const val EXIT_RESTART_REQUIRED = 3010

    suspend fun review(
        request: Request,
        approve: suspend (BackupSigner.Report) -> Boolean,
    ): Outcome =
        withContext(Dispatchers.IO) {
            val plan = request.plan
            val backup = request.backup
            val file = request.file
            val row = plan.row
            require(ManagedDownload.supported(row))
            val asset = requireNotNull(row.check.asset)
            val digest = requireNotNull(asset.digest)
            require(asset.name.substringAfterLast('.').equals(file.extension, true))
            val entry = UpdateBackup.Entry(file.name, asset.size, digest)
            val reference =
                plan.snapshot.files
                    .singleOrNull { it.name.endsWith(".msi", true) }
                    ?.let { File(backup, it.name) }
            val pending = PendingUpdates()
            val ledger = PublisherLedger()
            val recorded = ledger.find(row.source.key)
            var verified: BackupSigner.Report? = null
            var task: PendingUpdates.Task? = null
            var result: Outcome? = null
            try {
                execute(
                    row.local,
                    file.extension.equals("msi", true),
                    Hooks(
                        inspect = {
                            require(backup.parentFile == plan.destination && UpdateBackup.verify(backup, plan.snapshot).intact)
                            BackupSigner.inspect(file.parentFile, entry, reference, row.local, row.check.version).also { verified = it }
                        },
                        approve = approve,
                        refresh = { plan.recheck(request.query) },
                        launch = { subject -> request.installer.handOffManagedMsi(file, digest, subject) },
                        inventory = { WindowsInventory.scan() },
                        beforeLaunch = { code -> task = pending.start(row, code, SetupList.current()) },
                    ),
                    recorded,
                ).also { result = it }
            } finally {
                task?.let { pending.end(it, result) }
            }
            if (result == Outcome.INSTALLED || result == Outcome.REBIND) {
                verified?.let { report ->
                    PublisherRecord.of(report.fingerprint, report.subject)?.let { ledger.remember(row.source.key, it) }
                }
            }
            requireNotNull(result)
        }

    internal suspend fun execute(
        local: WindowsInventory?,
        msi: Boolean,
        hooks: Hooks,
        expected: PublisherRecord? = null,
    ): Outcome {
        val report = hooks.inspect()
        val stopped =
            rejection(report, expected, local, msi) ?: if (!hooks.approve(report)) Outcome.CANCELLED else null
        return stopped ?: relaunch(report, local, hooks)
    }

    private suspend fun relaunch(
        report: BackupSigner.Report,
        local: WindowsInventory?,
        hooks: Hooks,
    ): Outcome {
        requireNotNull(local)
        hooks.refresh()
        if (hooks.inspect() != report) return Outcome.CHANGED
        currentCoroutineContext().ensureActive()
        val product = requireNotNull(report.product)
        hooks.beforeLaunch(requireNotNull(product.productCode))
        currentCoroutineContext().ensureActive()
        return finish(hooks.launch(requireNotNull(report.subject)), local, product, hooks.inventory)
    }

    private fun rejection(
        report: BackupSigner.Report,
        expected: PublisherRecord?,
        local: WindowsInventory?,
        msi: Boolean,
    ): Outcome? =
        when {
            report.status == BackupSigner.Status.VALID_ONLY || report.status == BackupSigner.Status.REFERENCE_INVALID ->
                Outcome.REFERENCE
            report.status != BackupSigner.Status.MATCH || report.subject.isNullOrBlank() || report.fingerprint.isNullOrBlank() ->
                Outcome.SIGNATURE
            PublisherTrust.blocks(PublisherTrust.judge(expected, "Valid", report.fingerprint, report.subject)) ->
                Outcome.PUBLISHER
            else -> productRejection(report, local, msi)
        }

    private fun productRejection(
        report: BackupSigner.Report,
        local: WindowsInventory?,
        msi: Boolean,
    ): Outcome? {
        val reference = report.referenceProduct ?: return Outcome.REFERENCE
        val code = reference.productCode
        val consistent =
            reference.status == BackupProduct.Status.CONSISTENT && code != null && code == local?.msiCode
        val identity = report.product?.identity(local, reference)
        val familiar = identity == BackupProduct.Identity.EXACT || identity == BackupProduct.Identity.FAMILY
        val accepted = msi && local != null && consistent && familiar
        return if (accepted) null else Outcome.PRODUCT
    }

    internal fun finish(
        exit: Int,
        local: WindowsInventory,
        expected: BackupProduct,
        inventory: () -> List<WindowsInventory>,
    ): Outcome {
        exitOutcome(exit)?.let { return it }
        val code = expected.productCode ?: return Outcome.UNVERIFIED
        val version = expected.version ?: return Outcome.UNVERIFIED
        return verified(inventory, code, version, local)
    }

    internal fun exitOutcome(exit: Int): Outcome? =
        when (exit) {
            0 -> null
            EXIT_USER -> Outcome.USER_EXIT
            EXIT_BUSY -> Outcome.BUSY
            EXIT_RESTART_STARTED -> Outcome.RESTART_STARTED
            EXIT_RESTART_REQUIRED -> Outcome.RESTART_REQUIRED
            else -> Outcome.FAILED
        }

    private fun verified(
        inventory: () -> List<WindowsInventory>,
        code: String,
        version: String,
        local: WindowsInventory,
    ): Outcome {
        val records =
            runCatching { inventory() }.getOrElse {
                if (it is IOException || it is SecurityException) return Outcome.UNVERIFIED
                throw it
            }
        val found = records.singleOrNull { it.msiCode == code }
        val actual = found?.let { BackupProduct.compare(listOf(it.label, it.version), local.label, version) }
        val consistent = actual?.status == BackupProduct.Status.CONSISTENT
        return when {
            !consistent -> Outcome.UNVERIFIED
            found.id != local.id && records.none { it.id == local.id } -> Outcome.REBIND
            found.id != local.id -> Outcome.UNVERIFIED
            else -> Outcome.INSTALLED
        }
    }
}
