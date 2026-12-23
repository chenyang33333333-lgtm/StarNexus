package zed.rainxch.core.data.services.external

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FavoriteCollectionsTest {
    @Test
    fun transfersMembershipWithoutOverwritingOrDroppingLocalGroups() {
        val root = createTempDirectory()
        try {
            val file = root.resolve("transfer.tsv")
            val store = FavoriteCollections(root.resolve("local.tsv"))
            val first = mapOf("工具" to setOf("github:org/tool"))
            val incoming = mapOf("工具" to setOf("github:org/tool", "codeberg:org/editor"))
            store.merge(emptyMap(), first)
            FavoriteCollections.exportTo(file, incoming)
            assertFailsWith<java.nio.file.FileAlreadyExistsException> { FavoriteCollections.exportTo(file, first) }
            store.merge(first, FavoriteCollections.importFrom(file))
            assertEquals(incoming, store.read())
            assertFailsWith<IllegalArgumentException> { store.rename(first, "工具", "A") }
            store.rename(incoming, "工具", "A")
            assertEquals(incoming.getValue("工具"), store.read()["A"])
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun refusesMalformedTransfers() {
        val root = createTempDirectory()
        try {
            val file = root.resolve("transfer.tsv")
            for (body in listOf("wrong", "Zentra-Collections/1\nA\tbad", "Zentra-Collections/1\n<html>\tgithub:a/b")) {
                java.nio.file.Files.writeString(file, body)
                assertFailsWith<IllegalArgumentException> { FavoriteCollections.importFrom(file) }
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun keepsMultipleGroupsAndRejectsStaleWrites() {
        val root = createTempDirectory()
        try {
            val file = root.resolve("test.tsv")
            val store = FavoriteCollections(file)
            val project = AlternativeCatalog.App.SHAREX.project
            store.change(emptyMap(), "A", listOf(project), true)
            val first = store.read()
            store.change(first, "B", listOf(project), true)
            assertFailsWith<IllegalArgumentException> { store.change(first, "A", listOf(project), false) }
            val reopened = FavoriteCollections(file)
            assertEquals(setOf("A", "B"), reopened.read().keys)
            reopened.change(reopened.read(), "A", listOf(project), false)
            assertEquals(setOf("B"), store.read().keys)
            assertEquals(listOf(project), FavoriteCollections.members(listOf(project, project), store.read()["B"]))
            assertTrue(FavoriteCollections.members(emptyList(), store.read()["B"]).isEmpty())
            assertFailsWith<IllegalArgumentException> { store.change(store.read(), "bad\nrow", listOf(project), true) }
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
