package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RuntimeCatalogTest {
    private val desktop = DotNetRequirements.Match("Microsoft.WindowsDesktop.App", "8.0.1", emptyList())

    @Test
    fun routesOnlyKnownDeclarations() {
        assertEquals("Microsoft.DotNet.Runtime.9", RuntimeCatalog.suggestedId(desktop.copy(framework = "Microsoft.NETCore.App", version = "9.0.2")))
        assertEquals("Microsoft.DotNet.AspNetCore.8", RuntimeCatalog.suggestedId(desktop.copy(framework = "Microsoft.AspNetCore.App")))
        assertNull(RuntimeCatalog.suggestedId(desktop.copy(version = "3.1.0")))
        assertNull(RuntimeCatalog.suggestedId(desktop.copy(framework = "--source")))
    }

    @Test
    fun requiresUniqueExactId() = runBlocking {
        val id = "Microsoft.DotNet.DesktopRuntime.8"
        val hit = FederatedSearch.Hit(id)
        assertNull(RuntimeCatalog.resolve(desktop) { listOf(FederatedSearch.Hit("$id.preview")) })
        assertNull(RuntimeCatalog.resolve(desktop) { listOf(hit, hit) })
    }

    @Test
    fun addsOnlyResolvedCandidate() = runBlocking {
        val project = requireNotNull(RuntimeCatalog.resolve(desktop) { id ->
            assertEquals("Microsoft.DotNet.DesktopRuntime.8", id)
            listOf(FederatedSearch.Hit(id.lowercase(), "Desktop 8.0.3"))
        })
        val result = SetupList.parse("").addProjects("Runtime", listOf(project))
        assertEquals("Runtime | winget:Microsoft.DotNet.DesktopRuntime.8", result.text)
    }
}
