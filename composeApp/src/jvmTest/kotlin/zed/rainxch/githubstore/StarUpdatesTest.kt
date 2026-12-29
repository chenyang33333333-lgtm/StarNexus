package zed.rainxch.githubstore

import kotlin.test.*
import java.nio.file.Files

class StarUpdatesTest {
    private val releases = """[
        {"tag_name":"v2.5.9","draft":false,"prerelease":false},
        {"tag_name":"v2.6.0","draft":false,"prerelease":true},
        {"tag_name":"v3.0.0","draft":true,"prerelease":false},
        {"tag_name":"v2.5.10","draft":false,"prerelease":false}
    ]"""
    private val digest = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun selectChannel() {
        assertEquals("\"v2.5.10\"", StarUpdates.latest(releases, "2.5.1", false)?.get("tag_name").toString())
        assertEquals("\"v2.6.0\"", StarUpdates.latest(releases, "2.5.1", true)?.get("tag_name").toString())
        assertNull(StarUpdates.latest(releases, "2.6.0", true))
    }

    @Test fun preserveExisting() {
        val root = Files.createTempDirectory("sn-side").toFile()
        fun save() = StarUpdates.store("abc".byteInputStream(), root, "v2.6.0", 3L, digest)
        val target = save()
        assertEquals("abc", target.readText())
        assertEquals(target, save())
        target.writeText("xyz")
        assertFails { save() }
        assertEquals("xyz", target.readText())
        assertEquals(1, target.parentFile.listFiles()!!.size)
    }

    @Test fun rejectIncompleteAndUnsafe() {
        val root = Files.createTempDirectory("sn-invalid").toFile()
        for (data in listOf("ab", "abcd", "xyz")) {
            assertFails { StarUpdates.store(data.byteInputStream(), root, "v3.0.0", 3L, digest) }
        }
        assertFails { StarUpdates.store("abc".byteInputStream(), root, "../test", 3L, digest) }
        assertTrue(root.walk().none { it.isFile })
    }
}
