package zed.rainxch.core.data.services.external

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class WindowsSourceTest {
    @Test
    fun queryIsExactAndReadOnly() {
        val source = requireNotNull(WindowsSource.parse("WinGet:Microsoft.PowerToys"))
        assertEquals(
            listOf("show", "--id", "Microsoft.PowerToys", "--exact", "--source", "winget", "--disable-interactivity"),
            source.arguments(),
        )
    }

    @Test
    fun rejectsOptionsPathsAndUnknownProviders() {
        for (bad in listOf("winget:--help", "winget:A.B --silent", "github:user/../x", "file:a/b", "scoop:../a", "github:a/b?token=x")) {
            assertNull(WindowsSource.parse(bad))
        }
    }

    @Test
    fun identityIncludesProvider() {
        val keys = listOf("github:A/B", "GitHub:a/b", "codeberg:a/b", "scoop:a/b")
        assertEquals(3, keys.map { requireNotNull(WindowsSource.parse(it)).identity }.distinct().size)
    }

    @Test
    fun backupRotatesOnlyOnChangesAndRejectsStaleEditors() {
        val dir = createTempDirectory("binding-backup").toFile()
        val file = dir.resolve("selection")
        val backup = WindowsInventory.backup(file)
        try {
            val apps = WindowsInventory.parse(listOf("a\tApp\t1\tVendor"))
            val id = apps.single().id
            val first = mapOf(id to "github:owner/tool")
            val second = mapOf(id to "winget:Vendor.Tool")
            WindowsInventory.saveTo(file, apps, first.keys, first, emptyMap())
            WindowsInventory.saveTo(file, apps, second.keys, second, first)
            WindowsInventory.saveTo(file, apps, second.keys, second, second)
            assertEquals(first, WindowsInventory.readBindings(backup))
            assertFailsWith<java.io.IOException> {
                WindowsInventory.saveTo(file, apps, emptySet(), original = first)
            }
            assertEquals(second, WindowsInventory.readBindings(file))
            WindowsInventory.saveTo(file, apps, first.keys, WindowsInventory.readBindings(backup), second)
            assertEquals(first, WindowsInventory.readBindings(file))
            assertEquals(second, WindowsInventory.readBindings(backup))
        } finally {
            backup.delete()
            file.delete()
            dir.delete()
        }
    }

    @Test
    fun upgradesLegacyListAndRejectsDuplicateBindingsAtomically() {
        val dir = createTempDirectory("bindings").toFile()
        val file = dir.resolve("selected")
        try {
            val apps = WindowsInventory.parse(listOf("a\tTool\t1\tA", "b\tTool\t2\tB"))
            val (first, second) = apps.map { it.id }
            file.writeText(first)
            assertEquals(mapOf(first to ""), WindowsInventory.readBindings(file))
            val saved = mapOf(first to "github:owner/tool", second to "winget:Vendor.Tool")
            WindowsInventory.saveTo(file, apps, saved.keys, saved)
            assertEquals(saved, WindowsInventory.readBindings(file))
            assertFailsWith<IllegalArgumentException> {
                WindowsInventory.saveTo(file, apps, saved.keys, saved + (second to "GitHub:OWNER/TOOL"))
            }
            assertEquals(saved, WindowsInventory.readBindings(file))
            WindowsInventory.saveTo(file, apps, setOf(first), mapOf(first to ""))
            assertEquals(mapOf(first to ""), WindowsInventory.readBindings(file))
        } finally {
            WindowsInventory.backup(file).delete()
            file.delete()
            dir.delete()
        }
    }
}
