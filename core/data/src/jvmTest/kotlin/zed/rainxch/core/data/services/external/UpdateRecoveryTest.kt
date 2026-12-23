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
                    UpdateRecovery.attempt(
                        snapshot,
                        local,
                        backup,
                        launch = { 0 },
                        inventory = { listOf(local) },
                    )
                assertEquals(UpdateRecovery.Result.RECOVERED, result)

                val unverified =
                    UpdateRecovery.attempt(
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
                    UpdateRecovery.attempt(snapshot, local, backup, launch = { 1603 }, inventory = { listOf(local) }),
                )

                File(backup, "old.msi").writeText("tampered")
                assertEquals(
                    UpdateRecovery.Result.UNAVAILABLE,
                    UpdateRecovery.attempt(snapshot, local, backup, launch = { error("must not launch") }),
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
                    UpdateRecovery.attempt(snapshot, local, backup, launch = { error("must not launch") }),
                )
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
