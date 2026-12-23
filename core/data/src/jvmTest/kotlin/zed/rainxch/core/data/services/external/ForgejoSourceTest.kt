package zed.rainxch.core.data.services.external

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ForgejoSourceTest {
    @Test
    fun aSelfHostedForgejoSourceRoundTrips() {
        val source = requireNotNull(WindowsSource.parse("forgejo:git.example.com/owner/tool"))
        assertEquals("forgejo", source.provider)
        assertEquals("git.example.com/owner/tool", source.identifier)
        assertEquals("forgejo:git.example.com/owner/tool", source.key)
        assertEquals(source.key, WindowsSource.parse(source.key)?.key)
    }

    @Test
    fun portsAndLocalhostAreAccepted() {
        assertEquals(
            "forgejo:git.example.com:8080/owner/tool",
            WindowsSource.parse("forgejo:git.example.com:8080/owner/tool")?.key,
        )
        assertEquals("forgejo:localhost:3000/owner/tool", WindowsSource.parse("forgejo:localhost:3000/owner/tool")?.key)
    }

    @Test
    fun malformedForgejoKeysAreRejected() {
        assertNull(WindowsSource.parse("forgejo:owner/tool"))
        assertNull(WindowsSource.parse("forgejo:git.example.com/owner"))
        assertNull(WindowsSource.parse("forgejo:git.example.com/a/b/c"))
        assertNull(WindowsSource.parse("forgejo:-bad.example.com/owner/tool"))
        assertNull(WindowsSource.parse("forgejo:git.example.com/owner/tool.."))
        assertNull(WindowsSource.parse("forgejo:git.example.com/owner/"))
        assertNull(WindowsSource.parse("forgejo:git example.com/owner/tool"))
    }

    @Test
    fun existingProvidersAreUnaffected() {
        assertEquals("github:owner/tool", WindowsSource.parse("github:owner/tool")?.key)
        assertEquals("codeberg:owner/tool", WindowsSource.parse("codeberg:owner/tool")?.key)
        assertNull(WindowsSource.parse("example.com/owner/tool"))
    }
}
