package zed.rainxch.core.data.services.external

import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PendingUpdatesTest {
    private val source = requireNotNull(WindowsSource.parse("github:sample/tool"))
    private val old = WindowsInventory("a".repeat(64), "Tool", "1.0", "Publisher")
    private val code = "{12345678-ABCD-1234-5678-123456789ABC}"
    private val updated = old.copy(id = "b".repeat(64), version = "2.0.0", msiCode = code)
    private val bindings = mapOf(old.id to source.key)
    private val row = WindowsUpdates.Result(source, old, SetupCheck(SetupCheck.State.INSTALLER, "v2.0"), BoundVersion.UPDATE)

    private fun fixture(block: (File, PendingUpdates) -> Unit) {
        val root = createTempDirectory("pending-msi").toFile()
        try {
            val path = root.resolve("pending.json")
            block(path, PendingUpdates(path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun unresolvedUpgradeBlocksLinkedAlternateWithDifferentLocalId() = fixture { path, store ->
        val setup = SetupList.parse("Tools | github:sample/tool | winget:Vendor.Tool")
        val task = store.start(row, code, setup)
        store.end(task, null)
        val alternate = row.copy(
            source = requireNotNull(WindowsSource.parse("winget:Vendor.Tool")),
            local = updated,
            check = SetupCheck(SetupCheck.State.CATALOG, "3.0"),
        )
        val reopened = PendingUpdates(path)
        assertFailsWith<IllegalArgumentException> { reopened.start(alternate, "", setup) }
        assertEquals(listOf(task), reopened.list())
    }

    @Test
    fun interruptedUpgradeBlocksReplayAndRequiresLocalAgreement() = fixture { path, store ->
        val catalog = requireNotNull(WindowsSource.parse("winget:Vendor.Tool"))
        val upgrade = row.copy(source = catalog, check = SetupCheck(SetupCheck.State.CATALOG, "2.0"))
        val task = store.start(upgrade, "")
        assertTrue(store.list().isEmpty())
        store.finishUpgrade(task, false)
        val reopened = PendingUpdates(path)
        assertEquals(listOf(task), reopened.list())
        assertFailsWith<IllegalArgumentException> { reopened.start(upgrade, "") }
        val bound = mapOf(old.id to catalog.key)
        val current = old.copy(version = "2.0")
        assertNull(task.match(bound, listOf(current)))
        assertNull(task.match(bound, listOf(current), "1.0"))
        assertNull(task.match(bound, listOf(current.copy(publisher = "Other")), "2.0"))
        assertNull(task.match(emptyMap(), listOf(current), "2.0"))
        assertEquals(current, task.match(bound, listOf(current), "2.0"))
        reopened.dismiss(task)
        val next = reopened.start(upgrade, "")
        reopened.finishUpgrade(next, true)
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun restartRetainsOnlyMetadataAndNeverReplays() = fixture { path, store ->
        val task = store.start(row, code)
        assertTrue(store.list().isEmpty())
        assertFailsWith<IllegalArgumentException> { store.start(row, code) }
        store.end(task, ManagedInstall.Outcome.RESTART_REQUIRED)
        val reopened = PendingUpdates(path)
        assertEquals(listOf(task), reopened.list())
        assertFalse(path.readText().contains(path.parent))
        assertEquals(updated, task.match(bindings, listOf(updated)))
        assertNull(task.match(bindings, listOf(old, updated)))
        assertNull(task.match(bindings + (updated.id to "github:other/tool"), listOf(updated)))
        assertNull(task.match(bindings, listOf(updated.copy(version = "1.0"))))
        reopened.dismiss(task)
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun rechecksBeforeSavingAndKeepsReminderOnConflict() = fixture { path, store ->
        val task = store.start(row, code)
        store.end(task, null)
        assertFailsWith<IllegalArgumentException> {
            store.confirmWith(task, updated, emptyMap(), listOf(updated)) { _, _, _ -> error("unexpected") }
        }
        val target = path.resolveSibling("selection.tsv")
        WindowsInventory.saveTo(target, listOf(old), bindings.keys, bindings)
        WindowsInventory.saveTo(target, listOf(old), setOf(old.id), mapOf(old.id to "github:other/tool"))
        fun confirm() = store.confirmWith(task, updated, bindings, listOf(updated)) { visible, checked, original ->
            WindowsInventory.saveTo(target, visible, checked.keys, checked, original)
        }
        assertFailsWith<IOException> { confirm() }
        assertEquals(listOf(task), store.list())
        WindowsInventory.saveTo(target, listOf(old), bindings.keys, bindings)
        confirm()
        assertEquals(mapOf(updated.id to source.key), WindowsInventory.readBindings(target))
        assertEquals(bindings, WindowsInventory.readBindings(WindowsInventory.backup(target)))
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun clearsConfirmedAndCancelledTasksAndRejectsInvalidData() = fixture { path, store ->
        for (status in listOf(ManagedInstall.Outcome.INSTALLED, ManagedInstall.Outcome.USER_EXIT, ManagedInstall.Outcome.BUSY)) {
            store.end(store.start(row, code), status)
            assertTrue(store.list().isEmpty())
        }
        val task = store.start(row, code)
        store.end(task, ManagedInstall.Outcome.UNVERIFIED)
        path.writeText(path.readText().replace(code, "invalid"))
        assertFailsWith<IllegalArgumentException> { store.list() }
    }
}
