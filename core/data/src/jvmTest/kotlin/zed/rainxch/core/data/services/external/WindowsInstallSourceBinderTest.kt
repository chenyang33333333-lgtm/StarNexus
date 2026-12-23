package zed.rainxch.core.data.services.external

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsInstallSourceBinderTest {
    @Test
    fun hostedForgesMapToTheirProvider() {
        assertEquals("github:owner/tool", WindowsInstallSourceBinder.sourceFor(null, "owner", "tool")?.key)
        assertEquals("github:owner/tool", WindowsInstallSourceBinder.sourceFor("GitHub.com", "owner", "tool")?.key)
        assertEquals("codeberg:owner/tool", WindowsInstallSourceBinder.sourceFor("codeberg.org", "owner", "tool")?.key)
        assertEquals("gitlab:owner/tool", WindowsInstallSourceBinder.sourceFor("gitlab.com", "owner", "tool")?.key)
    }

    @Test
    fun aSelfHostedForgeGetsAForgejoKeyAndInvalidNamesAreSkipped() {
        assertEquals(
            "forgejo:git.example.com/owner/tool",
            WindowsInstallSourceBinder.sourceFor("git.example.com", "owner", "tool")?.key,
        )
        assertEquals(
            "forgejo:git.example.com:8080/owner/tool",
            WindowsInstallSourceBinder.sourceFor("Git.Example.COM:8080", "owner", "tool")?.key,
        )
        assertNull(WindowsInstallSourceBinder.sourceFor("not a host", "owner", "tool"))
        assertNull(WindowsInstallSourceBinder.sourceFor(null, "owner", ".."))
        assertNull(WindowsInstallSourceBinder.sourceFor(null, "", ""))
    }

    @Test
    fun matchingRequiresExactlyOneNormalisedLabel() {
        val rustdesk = app("a", "RustDesk")
        val other = app("b", "Rust Desk")
        assertEquals(rustdesk, WindowsInstallSourceBinder.match(listOf(rustdesk), "rustdesk"))
        assertEquals(rustdesk, WindowsInstallSourceBinder.match(listOf(rustdesk), "Rust-Desk"))
        assertNull(WindowsInstallSourceBinder.match(listOf(rustdesk, other), "rustdesk"))
        assertNull(WindowsInstallSourceBinder.match(listOf(rustdesk), "unrelated"))
        assertNull(WindowsInstallSourceBinder.match(listOf(rustdesk), "  "))
    }

    @Test
    fun bindingPersistsWithoutDroppingExistingEntries() {
        withInventory { file ->
            val source = requireNotNull(WindowsSource.parse("github:owner/tool"))
            val existing = requireNotNull(WindowsSource.parse("github:other/app"))
            WindowsInventory.bindTo(file, "a", existing)
            WindowsInventory.bindTo(file, "b", source)
            assertEquals(mapOf("a" to existing.key, "b" to source.key), WindowsInventory.readBindings(file))

            WindowsInventory.bindTo(file, "b", source)
            assertEquals(mapOf("a" to existing.key, "b" to source.key), WindowsInventory.readBindings(file))
            assertTrue(WindowsInventory.backup(file).isFile)
        }
    }

    @Test
    fun theSameSourceCannotBeBoundTwice() {
        withInventory { file ->
            val source = requireNotNull(WindowsSource.parse("github:owner/tool"))
            WindowsInventory.bindTo(file, "a", source)
            assertFailsWith<WindowsInventory.BindingConflict> {
                WindowsInventory.bindTo(file, "b", source)
            }
            assertEquals(mapOf("a" to source.key), WindowsInventory.readBindings(file))
        }
    }

    private fun app(
        id: String,
        label: String,
    ) = WindowsInventory(id, label, "1.0", "Publisher", null)

    private fun withInventory(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("zentra-bind").toFile()
        val file = File(dir, "windows-selection.txt")
        try {
            block(file)
        } finally {
            dir.deleteRecursively()
        }
    }
}
