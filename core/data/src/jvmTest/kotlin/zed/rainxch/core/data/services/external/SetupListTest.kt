package zed.rainxch.core.data.services.external

import java.io.File
import java.nio.file.FileAlreadyExistsException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SetupListTest {
    private val tools = "工具 | winget:Vendor.Tool | github:Org/Tool"

    @Test
    fun mergesExistingAliasWithoutChangingPrimary() {
        val original = SetupList.parse(tools)
        val incoming = SetupList.parse("Windows | github:org/tool\n编辑 | codeberg:Org/Tool")
        assertEquals(listOf(tools, "编辑 | codeberg:Org/Tool"), original.merge(incoming).rows)
    }

    @Test
    fun rejectsConflictingOwnership() {
        assertFailsWith<IllegalArgumentException> {
            SetupList.parse(tools).merge(SetupList.parse("Other | scoop:bucket/other | github:ORG/tool"))
        }
    }

    @Test
    fun refusesCommandsAndDuplicateAliases() {
        listOf("A | winget:A.B --silent", "A | github:repo/thing | github:Repo/Thing", " | winget:A.B", "A | file:x").forEach {
            assertFailsWith<IllegalArgumentException> { SetupList.parse(it) }
        }
    }

    @Test
    fun savesPreviousSnapshotAndWillNotOverwriteExports() {
        val dir = createTempDirectory("setup-test").toFile()
        val target = File(dir, "setup")
        val backup = File(dir, "setup.bak")
        try {
            SetupList.parse(tools).export(target)
            assertFailsWith<FileAlreadyExistsException> { SetupList.parse("").export(target) }
            SetupList.parse("").saveTo(target)
            assertEquals(tools, SetupList.read(backup).text)
            assertEquals("", SetupList.read(target).text)
            target.writeText("Zentra-Setup-List/2\n" + tools)
            assertFailsWith<IllegalArgumentException> { SetupList.read(target) }
        } finally {
            target.delete()
            backup.delete()
            dir.delete()
        }
    }
}
