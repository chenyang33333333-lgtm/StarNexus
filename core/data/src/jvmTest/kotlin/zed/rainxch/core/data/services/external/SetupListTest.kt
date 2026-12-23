package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.external.FederatedSearch.Project
import zed.rainxch.core.data.services.external.FederatedSearch.Source
import java.io.File
import java.nio.file.FileAlreadyExistsException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SetupListTest {
    private val tools = "工具 | winget:Vendor.Tool | github:Org/Tool"

    @Test
    fun alternativesStayWithinSelectedCategoryAndPreserveOrder() {
        val row = tools + " | codeberg:team/Tool"
        val all = SetupList.parse(row + "\nOther | winget:Other.Tool")
        val selected = all.selectCategories(setOf("工具"))
        val choices = selected.sourceChoices()
        assertEquals(3, choices.size)
        assertEquals(listOf("github:Org/Tool", "codeberg:team/Tool"), selected.alternatives(choices.first().second).map { it.second.key })
        assertEquals(listOf("winget:Vendor.Tool", "codeberg:team/Tool"), selected.alternatives(choices[1].second).map { it.second.key })
        assertEquals(0, selected.alternatives(all.sourceChoices().last().second).size)
        assertEquals(row, selected.text)
    }

    @Test
    fun previewsConflictsAndPreservesLocalOwnership() {
        val current = SetupList.parse(tools + "\nOther | gitlab:org/project")
        val incoming = SetupList.parse("New | github:org/tool | winget:Vendor.Tool\nA | gitlab:org/PROJECT\nB | scoop:main/editor")
        val preview = current.previewImport(incoming)
        assertEquals(listOf("B | scoop:main/editor"), preview.additions.rows)
        assertEquals(listOf("A | gitlab:org/PROJECT"), preview.known)
        assertEquals("New | github:org/tool | winget:Vendor.Tool\n    ↔ $tools", preview.conflicts.single())
        assertEquals(current.rows + preview.additions.rows, current.merge(preview.additions).rows)
    }

    @Test
    fun filtersAndRenamesCategoriesWithoutSplittingSources() {
        val current = SetupList.parse(tools + "\nOther | gitlab:org/project\n工具 | scoop:main/editor")
        assertEquals(listOf(tools, "工具 | scoop:main/editor"), current.selectCategories(setOf("工具")).rows)
        val renamed = current.renameCategory("工具", "Other")
        assertEquals(mapOf("Other" to 3), renamed.categories)
        assertEquals("Other | winget:Vendor.Tool | github:Org/Tool", renamed.rows.first())
        assertFailsWith<IllegalArgumentException> { current.renameCategory("工具", "A\nB") }
        assertFailsWith<IllegalArgumentException> { current.renameCategory("工具", "A | B") }
        assertFailsWith<IllegalArgumentException> { current.selectCategories(setOf("missing")) }
        assertFailsWith<IllegalArgumentException> { current.selectCategories(emptySet()) }
    }

    @Test
    fun addsOnlyNewSourcesAndPreservesExistingAliases() {
        val projects = listOf(
            Project(Source.GITHUB, "org/tool", ""),
            Project(Source.CODEBERG, "Org/Tool", ""),
            Project(Source.WINGET, "Vendor.Other", ""),
            Project(Source.SCOOP, "main/editor", ""),
        )
        val added = SetupList.parse(tools).addProjects("编辑", projects)
        assertEquals(listOf(tools, "编辑 | codeberg:Org/Tool", "编辑 | winget:Vendor.Other", "编辑 | scoop:main/editor"), added.rows)
        assertEquals(added.text, added.addProjects("其他", projects).text)
    }

    @Test
    fun rejectsInjectedRowsAndUnsupportedSources() {
        val original = SetupList.parse(tools)
        val project = Project(Source.GITHUB, "org/editor", "")
        for (name in listOf("  ", "A | winget:Other.Id", "A\nB", "A".repeat(49))) {
            assertFailsWith<IllegalArgumentException> { original.addProjects(name, listOf(project)) }
        }
        assertFailsWith<IllegalArgumentException> { original.addProjects("Tools", listOf(project, Project(Source.GITLAB, "org/../git", ""))) }
        assertFailsWith<IllegalArgumentException> { original.addProjects("Tools", listOf(project.copy(path = "org/editor | winget:Other.Id"))) }
    }

    @Test
    fun preventsStaleSearchPreviewFromOverwritingNewChanges() {
        val dir = createTempDirectory("setup-search").toFile()
        val target = dir.resolve("test")
        try {
            val original = SetupList.parse(tools)
            original.saveTo(target, "")
            val updated = original.addProjects("Tools", listOf(Project(Source.GITHUB, "org/other", "")))
            updated.saveTo(target, original.text)
            assertFailsWith<java.util.ConcurrentModificationException> { original.saveTo(target, original.text) }
            updated.saveTo(target, updated.text)
            assertEquals(updated.text, SetupList.read(target).text)
            assertEquals(original.text, SetupList.read(dir.resolve("test.bak")).text)
        } finally {
            dir.deleteRecursively()
        }
    }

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
