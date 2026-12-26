package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.external.WinGetInstall.Hooks
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WinGetUpgradeTest {
    private val source = requireNotNull(WindowsSource.parse("winget:Vendor.Tool"))
    private val local = WindowsInventory("a".repeat(64), "Tool", "1.0", "Vendor")
    private val row = WindowsUpdates.Result(source, local, SetupCheck(SetupCheck.State.CATALOG, "2.0"), BoundVersion.UPDATE)
    private val report = WinGetReview.Report(source.identifier, "2.0", "details", "1.0")

    @Test
    fun backsUpOnlyWithStableBindingAndVersion() = runBlocking {
        val root = createTempDirectory().toFile()
        try {
            val config = root.resolve("settings.ini").apply { writeText("sample") }
            val plan = UpdatePreparation.preview(row, root, listOf(config))
            assertFailsWith<IllegalArgumentException> { plan.commit(row.copy(local = local.copy(version = "1.1")), emptyMap()) }
            assertFailsWith<IllegalArgumentException> { plan.commit(row, mapOf(row.key to "2.0")) }
            val saved = plan.commit(row, emptyMap())
            assertTrue(UpdateBackup.verify(saved, plan.snapshot).intact)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun upgradeIsPinnedAndRequiresConsent() = runBlocking {
        for (consent in listOf(false, true)) {
            val result =
                WinGetInstall.performPinned(source, report, local.version, Hooks({ consent }, { report }, { args ->
                    assertTrue(consent)
                    assertEquals(listOf("upgrade", "--id", "Vendor.Tool", "--exact", "--source", "winget",
                        "--disable-interactivity", "--version", "2.0"), args)
                    0
                }, { "2.0" }))
            assertEquals(if (consent) WinGetInstall.Result.VERIFIED else WinGetInstall.Result.BLOCKED, result)
        }
    }

    @Test
    fun rejectsChangedBindingPublisherAndVersion() {
        val updated = local.copy(version = "2.0")
        val bindings = mapOf(local.id to source.key)
        assertEquals("2.0", WinGetUpgrade.verifiedVersion(row, bindings, listOf(updated), "2.0"))
        assertNull(WinGetUpgrade.verifiedVersion(row, emptyMap(), listOf(updated), "2.0"))
        assertNull(WinGetUpgrade.verifiedVersion(row, bindings, listOf(updated.copy(publisher = "Other")), "2.0"))
        assertNull(WinGetUpgrade.verifiedVersion(row, bindings, listOf(updated), "1.0"))
    }
}
