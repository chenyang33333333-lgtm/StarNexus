package zed.rainxch.core.data.services.external

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DotNetRequirementsTest {
    private val core = """{"name":"Microsoft.NETCore.App","version":"8.0.1"}"""
    private val desktop = """{"name":"Microsoft.WindowsDesktop.App","version":"8.0.1"}"""

    private fun compare(options: String): List<DotNetRequirements.Match> {
        val file = Files.createTempFile("sample", ".runtimeconfig.json")
        try {
            Files.writeString(file, """{"runtimeOptions":{$options}}""")
            val apps = listOf(
                "Microsoft .NET Runtime - 8.0.1 (x64)",
                "Microsoft .NET Runtime - 8.0.10 (x86)",
                "Microsoft Windows Desktop Runtime - 8.0.2 (x64)",
            ).map { WindowsInventory(it, it, "", "") }
            return DotNetRequirements.compare(file, apps)
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun matchesExactVersionOnly() {
        val row = compare(""""framework":$core""").single()
        assertEquals("Microsoft .NET Runtime - 8.0.1 (x64)", row.candidates.single().label)
    }

    @Test
    fun separatesDesktopFromCore() {
        assertEquals(listOf(0, 1), compare(""""frameworks":[$desktop,$core]""").map { it.candidates.size })
    }

    @Test
    fun rejectsAmbiguousOrEmbeddedDeclarations() {
        for (options in listOf(
            """"framework":$core,"frameworks":[$core]""",
            """"includedFrameworks":[$core]""",
            """"framework":$core""".replace("8.0.1", "8.*"),
            """"framework":$core""".replace("Microsoft.NETCore.App", "other"),
            """"frameworks":[]""",
        )) {
            assertFailsWith<IllegalArgumentException> { compare(options) }
        }
    }
}
