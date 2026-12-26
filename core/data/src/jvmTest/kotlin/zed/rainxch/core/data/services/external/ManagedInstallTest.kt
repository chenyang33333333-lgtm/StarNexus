package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.ManagedInstall.Hooks
import zed.rainxch.core.data.services.external.ManagedInstall.Outcome
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ManagedInstallTest {
    private val code = "{12345678-ABCD-1234-5678-123456789ABC}"
    private val local = WindowsInventory("id", "Editor", "1.0", "Publisher", code)
    private val old = BackupProduct(BackupProduct.Status.CONSISTENT, "Editor", "1.0", code, "family")
    private val next = old.copy(version = "2.0", productCode = "new")
    private val valid = BackupSigner.Report(BackupSigner.Status.MATCH, "Publisher", "a".repeat(64), next, old)

    @Test
    fun onlyHandsOffOnceAfterApprovalAndRecheck() =
        runBlocking {
            val events = mutableListOf<String>()
            val outcome =
                ManagedInstall.execute(
                    local,
                    true,
                    Hooks(
                    inspect = {
                        events.add("inspect")
                        valid
                    },
                    approve = {
                        events.add("approve")
                        true
                    },
                    refresh = { events.add("refresh") },
                    launch = {
                        events.add(it)
                        0
                    },
                    inventory = { listOf(local.copy(version = "2.0", msiCode = "new")) },
                    ),
                )
            assertEquals(Outcome.INSTALLED, outcome)
            assertEquals(listOf("inspect", "approve", "refresh", "inspect", "Publisher"), events)
        }

    @Test
    fun nonzeroExitsNeverTriggerInventoryReads() {
        val cases =
            mapOf(
                1602 to Outcome.USER_EXIT,
                1618 to Outcome.BUSY,
                3010 to Outcome.RESTART_REQUIRED,
                1641 to Outcome.RESTART_STARTED,
                1603 to Outcome.FAILED,
                -1 to Outcome.FAILED,
            )
        for ((exit, expected) in cases) {
            assertEquals(expected, ManagedInstall.finish(exit, local, next) { error("unexpected") })
        }
    }

    @Test
    fun successfulExitNeedsUnambiguousInventoryEvidence() {
        val updated = local.copy(version = "2.0.0", msiCode = "new")

        fun result(vararg records: WindowsInventory) = ManagedInstall.finish(0, local, next) { records.toList() }
        assertEquals(Outcome.INSTALLED, result(updated))
        assertEquals(Outcome.REBIND, result(updated.copy(id = "replacement")))
        assertEquals(Outcome.UNVERIFIED, result(local, updated.copy(id = "replacement")))
        assertEquals(Outcome.UNVERIFIED, result(updated.copy(version = "1.0")))
        assertEquals(Outcome.UNVERIFIED, result(updated.copy(label = "Other")))
        assertEquals(Outcome.UNVERIFIED, result(updated, updated.copy(id = "duplicate")))
        assertEquals(Outcome.UNVERIFIED, result(local))
        assertEquals(Outcome.UNVERIFIED, result())
        assertEquals(Outcome.UNVERIFIED, ManagedInstall.finish(0, local, next) { throw IOException() })
    }

    @Test
    fun preventsApprovalForMissingOrConflictingEvidence() =
        runBlocking {
            suspend fun blocked(
                report: BackupSigner.Report,
                msi: Boolean = true,
            ) = ManagedInstall.execute(
                local,
                msi,
                Hooks({ report }, { error("approve") }, { error("refresh") }, { error("launch") }),
            )
            assertEquals(Outcome.REFERENCE, blocked(valid.copy(referenceProduct = null)))
            assertEquals(Outcome.REFERENCE, blocked(valid.copy(status = BackupSigner.Status.VALID_ONLY)))
            assertEquals(Outcome.SIGNATURE, blocked(valid.copy(status = BackupSigner.Status.DIFFERENT)))
            assertEquals(Outcome.SIGNATURE, blocked(valid.copy(status = BackupSigner.Status.UNSIGNED)))
            assertEquals(Outcome.PRODUCT, blocked(valid.copy(product = next.copy(upgradeCode = "other"))))
            assertEquals(Outcome.PRODUCT, blocked(valid.copy(referenceProduct = old.copy(productCode = "other"))))
            assertEquals(Outcome.PRODUCT, blocked(valid.copy(product = next.copy(status = BackupProduct.Status.OTHER_VERSION))))
            assertEquals(Outcome.PRODUCT, blocked(valid, false))
        }

    @Test
    fun aRecordedPublisherThatChangesIsRefusedBeforeApproval() =
        runBlocking {
            val changed =
                ManagedInstall.execute(
                    local,
                    true,
                    Hooks({ valid }, { error("approve") }, { error("refresh") }, { error("launch") }),
                    expected = PublisherRecord("B".repeat(64), "Publisher"),
                )
            assertEquals(Outcome.PUBLISHER, changed)

            val same =
                ManagedInstall.execute(
                    local,
                    true,
                    Hooks({ valid }, { true }, { }, { 0 }, inventory = {
                        listOf(local.copy(version = "2.0", msiCode = "new"))
                    }),
                    expected = PublisherRecord("A".repeat(64), "Publisher"),
                )
            assertEquals(Outcome.INSTALLED, same)
        }

    @Test
    fun cancellationAndEvidenceChangesPreventLaunch() =
        runBlocking {
            val cancelled =
                ManagedInstall.execute(
                    local,
                    true,
                    Hooks({ valid }, { false }, { error("refresh") }, { error("launch") }),
                )
            assertEquals(Outcome.CANCELLED, cancelled)
            var report = valid
            val changed =
                ManagedInstall.execute(
                    local,
                    true,
                    Hooks({ report }, { true }, { report = valid.copy(fingerprint = "b".repeat(64)) }, { error("launch") }),
                )
            assertEquals(Outcome.CHANGED, changed)
            assertFailsWith<IOException> {
                ManagedInstall.execute(
                    local,
                    true,
                    Hooks({ valid }, { true }, { throw IOException() }, { error("launch") }),
                )
            }
            Unit
        }
}
