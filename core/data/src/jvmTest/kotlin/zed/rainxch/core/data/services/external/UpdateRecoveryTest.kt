package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateRecoveryTest {
    private val source = requireNotNull(WindowsSource.parse("github:owner/tool"))
    private val local = WindowsInventory("id", "Editor", "1.0", "Publisher", "{CODE}")
    private val digest = "sha256:" + "a".repeat(64)

    @Test
    fun recoveryIsOnlyOfferedForAFailedUpdateWithAnIntactInstaller() {
        val withMsi = snapshot("old.msi")
        assertEquals(
            UpdateRecovery.Availability.READY,
            UpdateRecovery.availability(ManagedInstall.Outcome.FAILED, withMsi, intact = true),
        )
        assertEquals(
            UpdateRecovery.Availability.NOT_FAILED,
            UpdateRecovery.availability(ManagedInstall.Outcome.INSTALLED, withMsi, intact = true),
        )
        assertEquals(
            UpdateRecovery.Availability.NOT_FAILED,
            UpdateRecovery.availability(ManagedInstall.Outcome.USER_EXIT, withMsi, intact = true),
        )
        assertEquals(
            UpdateRecovery.Availability.NO_INSTALLER,
            UpdateRecovery.availability(ManagedInstall.Outcome.FAILED, snapshot("settings.ini"), intact = true),
        )
        assertEquals(
            UpdateRecovery.Availability.BACKUP_DAMAGED,
            UpdateRecovery.availability(ManagedInstall.Outcome.FAILED, withMsi, intact = false),
        )
    }

    @Test
    fun theRecoveryInstallsQuietlyWithoutRestarting() {
        val arguments = UpdateRecovery.arguments(File("C:\\backup\\old.msi"))
        assertEquals(listOf("msiexec.exe", "/i", "C:\\backup\\old.msi", "/qn", "/norestart"), arguments)
    }

    @Test
    fun recoveryIsConfirmedAgainstTheSameRegistryEntry() {
        assertTrue(UpdateRecovery.recovered(listOf(local), local, "1.0"))
        assertFalse(UpdateRecovery.recovered(listOf(local.copy(version = "2.0")), local, "1.0"))
        assertFalse(UpdateRecovery.recovered(listOf(local.copy(id = "other")), local, "1.0"))
        assertFalse(UpdateRecovery.recovered(emptyList(), local, "1.0"))
    }

    @Test
    fun aSuccessfulRecoveryIsVerifiedAgainstTheOldVersion() =
        runBlocking {
            withBackup { snapshot, backup, _ ->
                val result =
                    simulate(
                        snapshot,
                        local,
                        backup,
                        launch = { 0 },
                        inventory = { listOf(local) },
                    )
                assertEquals(UpdateRecovery.Result.RECOVERED, result)

                val unverified =
                    simulate(
                        snapshot,
                        local,
                        backup,
                        launch = { 0 },
                        inventory = { listOf(local.copy(version = "2.0")) },
                    )
                assertEquals(UpdateRecovery.Result.UNVERIFIED, unverified)
            }
        }

    @Test
    fun aFailedInstallerOrDamagedBackupStopsRecovery() =
        runBlocking {
            withBackup { snapshot, backup, msi ->
                assertEquals(
                    UpdateRecovery.Result.FAILED,
                    simulate(snapshot, local, backup, launch = { 1603 }, inventory = { listOf(local) }),
                )

                File(backup, "old.msi").writeText("tampered")
                assertEquals(
                    UpdateRecovery.Result.UNAVAILABLE,
                    simulate(snapshot, local, backup, launch = { error("must not launch") }),
                )
                msi.delete()
            }
        }

    @Test
    fun aBackupWithoutAnInstallerCannotRecover() =
        runBlocking {
            withBackup(fileName = "settings.ini") { snapshot, backup, _ ->
                assertEquals(
                    UpdateRecovery.Result.UNAVAILABLE,
                    simulate(snapshot, local, backup, launch = { error("must not launch") }),
                )
            }
        }

    @Test
    fun ambiguousBackupsAndMismatchedVersionsCannotLaunch() {
        val one = snapshot("old.msi")
        val two = one.copy(files = one.files + one.files.single().copy(name = "second.MSI"))
        assertEquals(
            UpdateRecovery.Availability.NO_INSTALLER,
            UpdateRecovery.availability(ManagedInstall.Outcome.FAILED, two, true),
        )
        withBackup { snapshot, backup, _ ->
            for (candidate in listOf(local.copy(version = "2.0"), local.copy(msiCode = null))) {
                val result = simulate(snapshot, candidate, backup, launch = { error("unexpected") })
                assertEquals(UpdateRecovery.Result.UNAVAILABLE, result)
            }
        }
    }

    @Test
    fun onlyAnUnambiguousProductCanConfirmRecovery() {
        assertFalse(UpdateRecovery.recovered(listOf(local, local), local, "1.0"))
        assertFalse(UpdateRecovery.recovered(listOf(local.copy(msiCode = "other")), local, "1.0"))
        assertFalse(UpdateRecovery.recovered(listOf(local, local.copy(id = "duplicate")), local, "1.0"))
        assertTrue(UpdateRecovery.recovered(listOf(local.copy(msiCode = "{code}")), local, "1.0"))
    }

    @Test
    fun nonzeroExitsDoNotReadInventory() {
        val cases =
            mapOf(
                1602 to UpdateRecovery.Result.CANCELLED,
                1618 to UpdateRecovery.Result.BUSY,
                1641 to UpdateRecovery.Result.RESTART_STARTED,
                3010 to UpdateRecovery.Result.RESTART_REQUIRED,
                1603 to UpdateRecovery.Result.FAILED,
            )
        withBackup { snapshot, backup, _ ->
            for ((exit, expected) in cases) {
                val result = simulate(snapshot, local, backup, { exit }) { error("unexpected") }
                assertEquals(expected, result)
            }
        }
    }

    @Test
    fun launchAndInventoryFailuresHaveDifferentResults() {
        withBackup { snapshot, backup, _ ->
            assertEquals(
                UpdateRecovery.Result.LAUNCH_ERROR,
                simulate(snapshot, local, backup, { throw java.io.IOException() }) { error("unexpected") },
            )
            assertEquals(
                UpdateRecovery.Result.UNVERIFIED,
                simulate(snapshot, local, backup, { 0 }) { throw SecurityException() },
            )
            File(backup, "zentra-backup-v1.json").writeText("{")
            assertEquals(
                UpdateRecovery.Result.UNAVAILABLE,
                simulate(snapshot, local, backup, launch = { error("unexpected") }),
            )
        }
    }

    private val product = BackupProduct(BackupProduct.Status.CONSISTENT, local.label, local.version, local.msiCode)
    private val certificate = "A".repeat(64)
    private val approved = BackupSigner.Report(BackupSigner.Status.MATCH, "Publisher", certificate, referenceProduct = product)
    private val signed = BackupSigner.Report(BackupSigner.Status.VALID_ONLY, "Publisher", certificate, product)

    private suspend fun simulate(
        snapshot: UpdateBackup.Snapshot,
        local: WindowsInventory,
        backup: File,
        launch: suspend (File) -> Int,
        inventory: () -> List<WindowsInventory> = { error("unexpected") },
    ) = UpdateRecovery.execute(snapshot, local, backup, approved, { signed }, launch, inventory)

    @Test
    fun changedOrUnknownIdentityStopsBeforeLaunch() {
        withBackup { snapshot, backup, _ ->
            val reports =
                listOf(
                    signed.copy(status = BackupSigner.Status.UNSIGNED),
                    signed.copy(status = BackupSigner.Status.INVALID),
                    signed.copy(fingerprint = "B".repeat(64)),
                    signed.copy(product = product.copy(version = "3.0")),
                    signed.copy(product = product.copy(productCode = "{OTHER}")),
                    signed.copy(product = null),
                )
            for (report in reports) {
                val result = UpdateRecovery.execute(snapshot, local, backup, approved, { report }, { error("launch") }, { error("scan") })
                assertEquals(UpdateRecovery.Result.IDENTITY_MISMATCH, result)
            }
        }
    }

    @Test
    fun changedFileDuringSignatureReadIsBlocked() {
        withBackup { snapshot, backup, _ ->
            val result =
                UpdateRecovery.execute(
                    snapshot, local, backup, approved,
                    inspect = { entry ->
                        BackupSigner.check(backup, entry, null, { product }) { file ->
                            file.writeText("xyz")
                            listOf("Valid", "Publisher", certificate)
                        }
                    },
                    launch = { error("launch") },
                    inventory = { error("scan") },
                )
            assertEquals(UpdateRecovery.Result.UNAVAILABLE, result)
        }
    }

    @Test
    fun verificationFailureDoesNotLaunchOrScan() {
        withBackup { snapshot, backup, _ ->
            val result =
                UpdateRecovery.execute(
                    snapshot, local, backup, approved,
                    inspect = { throw java.io.IOException() },
                    launch = { error("launch") },
                    inventory = { error("scan") },
                )
            assertEquals(UpdateRecovery.Result.IDENTITY_MISMATCH, result)
        }
    }

    private fun snapshot(name: String) = UpdateBackup.Snapshot(source.key, "1.0", listOf(UpdateBackup.Entry(name, 3L, digest)))

    private fun withBackup(
        fileName: String = "old.msi",
        block: suspend (UpdateBackup.Snapshot, File, File) -> Unit,
    ) = runBlocking {
        val root = Files.createTempDirectory("zentra-recovery").toFile()
        val input = File(root, "input")
        val parent = File(root, "backups")
        input.mkdirs()
        parent.mkdirs()
        val msi = File(input, fileName)
        msi.writeText("abc")
        try {
            val snapshot = UpdateBackup.preview(source, "1.0", listOf(msi))
            val backup = UpdateBackup.create(parent, source, "1.0", listOf(msi))
            block(snapshot, backup, msi)
        } finally {
            root.deleteRecursively()
        }
    }
}
