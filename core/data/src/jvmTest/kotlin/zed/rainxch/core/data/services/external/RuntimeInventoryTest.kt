package zed.rainxch.core.data.services.external

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RuntimeInventoryTest {
    private fun app(label: String) = WindowsInventory(label, label, "1", "vendor")

    @Test
    fun groupsVersionsWithoutDroppingArchitectures() {
        val apps =
            listOf(
                "Microsoft Windows Desktop Runtime - 8.0.2 (x64)",
                "Microsoft .NET Runtime - 8.0.2 (x86)",
                "Eclipse Temurin JDK with Hotspot 21",
                "Python 3.12.4 (64-bit)",
                "Microsoft Visual C++ 2015-2022 Redistributable (x64)",
                "Microsoft Edge WebView2 Runtime",
            ).map(::app)
        val results = RuntimeInventory.classify(apps + apps)
        assertEquals(listOf(2, 1, 1, 1, 1), results.values.map { it.size })
    }

    @Test
    fun ignoresUnrelatedTools() {
        val apps = listOf("JavaScript", "Python Launcher", "Python 3.12.4 Documentation", "Microsoft .NET SDK", "WebView2 Tools")
        assertTrue(RuntimeInventory.classify(apps.map(::app)).values.all { it.isEmpty() })
    }

    @Test
    fun preservesAllUnknownFamilies() {
        assertEquals(5, RuntimeInventory.classify(emptyList()).size)
    }

    @Test
    fun missingFamiliesAreReportedWithoutDroppingDetectedOnes() {
        val apps = listOf("Microsoft .NET Runtime - 8.0.21 (x64)", "Microsoft Edge WebView2 Runtime").map(::app)
        val missing = RuntimeInventory.missing(apps)
        assertEquals(
            setOf(RuntimeInventory.Family.JAVA, RuntimeInventory.Family.PYTHON, RuntimeInventory.Family.VC),
            missing,
        )
        assertEquals(RuntimeInventory.Family.entries.toSet(), RuntimeInventory.missing(emptyList()))
        assertTrue(RuntimeInventory.missing(listOf(app("Python 3.12.4 (64-bit)"))).contains(RuntimeInventory.Family.DOTNET))
    }
}
