package zed.rainxch.core.data.services.external

import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BindingConflictTest {
    private val apps = listOf("a", "b", "c").map { WindowsInventory(it, it, "1.0", "Publisher") }
    private val saved = mapOf("a" to "github:org/tool", "b" to "winget:Vendor.Tool", "c" to "github:org/other")
    private val setup = SetupList.parse("Editor | github:ORG/Tool | winget:vendor.tool")

    private fun fixture(block: (File) -> Unit) {
        val root = createTempDirectory("binding-conflict").toFile()
        try {
            val path = root.resolve("sample.tsv")
            WindowsInventory.saveTo(path, apps, saved.keys, saved)
            block(path)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun identifiesOnlyConflictingRowsAndPreservesMissingRecords() = fixture { file ->
        val visible = apps.take(1)
        val error = assertFailsWith<WindowsInventory.BindingConflict> {
            WindowsInventory.saveTo(file, visible, setOf("a"), saved, saved, setup)
        }
        assertEquals(saved - "c", error.conflicts)
        assertEquals(saved, WindowsInventory.readBindings(file))
        WindowsInventory.saveTo(file, visible, setOf("a"), saved, saved, setup, setOf("b"))
        assertEquals(saved + ("b" to ""), WindowsInventory.readBindings(file))
        assertEquals(saved, WindowsInventory.readBindings(WindowsInventory.backup(file)))
    }

    @Test
    fun rejectsStaleOrUnreviewedClears() = fixture { file ->
        assertFailsWith<IOException> {
            WindowsInventory.saveTo(file, emptyList(), emptySet(), original = saved - "a", clearMissing = setOf("b"))
        }
        assertFailsWith<IllegalArgumentException> {
            WindowsInventory.saveTo(file, emptyList(), emptySet(), clearMissing = setOf("b"))
        }
        assertFailsWith<IllegalArgumentException> {
            WindowsInventory.saveTo(file, apps, saved.keys, saved, saved, setup, setOf("a"))
        }
        assertEquals(saved, WindowsInventory.readBindings(file))
    }

    @Test
    fun identifiesMalformedDraftWithoutWriting() = fixture { file ->
        val error = assertFailsWith<WindowsInventory.BindingConflict> {
            WindowsInventory.saveTo(file, apps, saved.keys, saved + ("c" to "bad"), saved)
        }
        assertEquals(mapOf("c" to "bad"), error.conflicts)
        assertEquals(saved, WindowsInventory.readBindings(file))
    }
}
