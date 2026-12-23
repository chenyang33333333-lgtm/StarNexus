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

    suspend fun review(
        plan: UpdatePreparation,
        backup: File,
        file: File,
        installer: DesktopInstaller,
        query: suspend (WindowsSource) -> SetupCheck,
        approve: suspend (BackupSigner.Report) -> Boolean,
    ): Outcome =
        withContext(Dispatchers.IO) {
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
                    inspect = {
                        require(backup.parentFile == plan.destination && UpdateBackup.verify(backup, plan.snapshot).intact)
                        BackupSigner.inspect(file.parentFile, entry, reference, row.local, row.check.version).also { verified = it }
                    },
                    approve = approve,
                    refresh = { plan.recheck(query) },
                    launch = { subject -> installer.handOffManagedMsi(file, digest, subject) },
                    inventory = { WindowsInventory.scan() },
                    beforeLaunch = { code -> task = pending.start(row, code, SetupList.current()) },
                    expected = recorded,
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
        inspect: suspend () -> BackupSigner.Report,
        approve: suspend (BackupSigner.Report) -> Boolean,
        refresh: suspend () -> Unit,
        launch: suspend (String) -> Int,
        inventory: () -> List<WindowsInventory> = { emptyList() },
        beforeLaunch: (String) -> Unit = {},
        expected: PublisherRecord? = null,
    ): Outcome {
        val report = inspect()
        if (report.status == BackupSigner.Status.VALID_ONLY || report.status == BackupSigner.Status.REFERENCE_INVALID) {
            return Outcome.REFERENCE
        }
        if (report.status != BackupSigner.Status.MATCH || report.subject.isNullOrBlank() || report.fingerprint.isNullOrBlank()) {
            return Outcome.SIGNATURE
        }
        if (PublisherTrust.blocks(PublisherTrust.judge(expected, "Valid", report.fingerprint, report.subject))) {
            return Outcome.PUBLISHER
        }
        val reference = report.referenceProduct ?: return Outcome.REFERENCE
        if (!msi || local == null || reference.status != BackupProduct.Status.CONSISTENT ||
            reference.productCode == null || reference.productCode != local.msiCode
        ) {
            return Outcome.PRODUCT
        }
        when (report.product?.identity(local, reference)) {
            BackupProduct.Identity.EXACT, BackupProduct.Identity.FAMILY -> Unit
            else -> return Outcome.PRODUCT
        }
        if (!approve(report)) return Outcome.CANCELLED
        refresh()
        if (inspect() != report) return Outcome.CHANGED
        currentCoroutineContext().ensureActive()
        val product = requireNotNull(report.product)
        beforeLaunch(requireNotNull(product.productCode))
        currentCoroutineContext().ensureActive()
        val exit = launch(report.subject)
        return finish(exit, local, product, inventory)
    }

    internal fun finish(
        exit: Int,
        local: WindowsInventory,
        expected: BackupProduct,
        inventory: () -> List<WindowsInventory>,
    ): Outcome {
        when (exit) {
            0 -> Unit
            1602 -> return Outcome.USER_EXIT
            1618 -> return Outcome.BUSY
            1641 -> return Outcome.RESTART_STARTED
            3010 -> return Outcome.RESTART_REQUIRED
            else -> return Outcome.FAILED
        }
        val code = expected.productCode ?: return Outcome.UNVERIFIED
        val version = expected.version ?: return Outcome.UNVERIFIED
        val records =
            try {
                inventory()
            } catch (_: IOException) {
                return Outcome.UNVERIFIED
            } catch (_: SecurityException) {
                return Outcome.UNVERIFIED
            }
        val found = records.singleOrNull { it.msiCode == code } ?: return Outcome.UNVERIFIED
        val actual = BackupProduct.compare(listOf(found.label, found.version), local.label, version)
        if (actual.status != BackupProduct.Status.CONSISTENT) return Outcome.UNVERIFIED
        if (found.id != local.id) {
            return if (records.none { it.id == local.id }) Outcome.REBIND else Outcome.UNVERIFIED
        }
        return Outcome.INSTALLED
    }
}
