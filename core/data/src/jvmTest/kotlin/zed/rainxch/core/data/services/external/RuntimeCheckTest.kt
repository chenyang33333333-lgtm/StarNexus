package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.external.RuntimeCheck.Arch
import zed.rainxch.core.data.services.external.RuntimeCheck.Request
import zed.rainxch.core.data.services.external.RuntimeCheck.Status
import zed.rainxch.core.data.services.external.RuntimeCheck.Target
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuntimeCheckTest {
    private fun app(name: String, version: String = "") = WindowsInventory(name, name, version, "test")

    @Test
    fun dotNetFamiliesAndVersionsAreDistinct() {
        val records = listOf(app("Microsoft Windows Desktop Runtime - 8.0.12 (x64)", "64.12.3"))
        assertEquals(Status.MATCH, Request(Target.DESKTOP, "8.0", Arch.X64).evaluate(records))
        assertEquals(Status.DIFFERENT, Request(Target.DESKTOP, "8.0.1", null).evaluate(records))
        assertEquals(Status.ABSENT, Request(Target.CORE, "8", null).evaluate(records))
        assertEquals(Status.ABSENT, Request(Target.ASP, "8", null).evaluate(records))
    }

    @Test
    fun unknownArchitectureIsNotAssumedToBeX64() {
        val records = listOf(app("Python 3.12.4 (64-bit)", "3.12.4000.0"))
        assertEquals(Status.UNKNOWN, Request(Target.PYTHON, "3.12", Arch.X64).evaluate(records))
        assertEquals(Status.MATCH, Request(Target.PYTHON, "3.12.4", null).evaluate(records))
        assertNull(RuntimeCheck.architecture("x86 and ARM64"))
        assertEquals(Arch.ARM64, RuntimeCheck.architecture("aarch64"))
        assertEquals(Arch.X64, RuntimeCheck.architecture("x86_64"))
    }

    @Test
    fun versionAndArchitectureMustMatchTheSameInstallation() {
        val rows = listOf(app("OpenJDK x64", "17.0.1"), app("OpenJDK x86", "21.0.1"))
        val need = Request(Target.JAVA, "21", Arch.X64)
        assertEquals(Status.DIFFERENT, need.evaluate(rows))
        assertEquals(Status.MATCH, need.evaluate(rows + app("OpenJDK amd64", "21.0.4")))
        assertEquals(Status.UNKNOWN, need.evaluate(listOf(app("OpenJDK x64"))))
    }

    @Test
    fun explicitArchitectureOnlyMapsToArchitectureSpecificPackageIds() {
        for (arch in Arch.entries) {
            val vc = Request(Target.VC, "14", arch)
            assertEquals("Microsoft.VCRedist.2015+." + arch.label.lowercase(), vc.candidate()?.identifier)
            assertNull(Request(Target.JAVA, "21", arch).candidate())
        }
        assertNull(WindowsSource.parse("winget:Other.Vendor+.x64"))
        assertNull(WindowsSource.parse("winget:Microsoft.VCRedist.2015+.x64.extra"))
    }

    @Test
    fun rejectsAmbiguousOrUnsupportedVersions() {
        for (value in listOf("--source", "3.12.*", "03.1", "1..2", "8.0-beta", "1.2.3.4.5")) {
            assertFailsWith<IllegalArgumentException> { Request(Target.PYTHON, value, null) }
        }
        assertNull(Request(Target.PYTHON, "3", null).candidate())
        assertNull(Request(Target.DESKTOP, "8.0.2", null).candidate())
        assertNull(Request(Target.VC, "14", null).candidate())
    }

    @Test
    fun catalogIdentityAndVersionAreBothRequired() {
        val need = Request(Target.PYTHON, "3.12", null)
        val report = WinGetReview.Report("Python.Python.3.12", "3.12.9", "test", null)
        assertTrue(need.accepts(report))
        assertFalse(need.accepts(report.copy(id = report.id + ".Preview")))
        assertFalse(need.accepts(report.copy(version = "3.120.1")))
        assertFalse(need.accepts(report.copy(version = "3.12.1-beta")))
        assertEquals("Microsoft.DotNet.DesktopRuntime.8", Request(Target.DESKTOP, "8.0", null).candidate()?.identifier)
        assertEquals("Microsoft.EdgeWebView2Runtime", Request(Target.WEBVIEW, "", null).candidate()?.identifier)
    }

    @Test
    fun verifiedInstallNeedsMatchingInventory() = runBlocking {
        val need = Request(Target.VC, "14", Arch.X64)
        val success = WinGetInstall.Result.VERIFIED
        val uncertain = WinGetInstall.Result.UNVERIFIED
        val x64 = app("Microsoft Visual C++ 2015-2022 Redistributable (x64)", "14.38.33135.0")
        assertEquals(success, need.verifyInstallation(success) { listOf(x64) })
        assertEquals(uncertain, need.verifyInstallation(success) { listOf(x64.copy(version = "12.0")) })
        assertEquals(uncertain, need.verifyInstallation(success) { listOf(x64.copy(label = x64.label.replace("x64", "x86"))) })
        assertEquals(uncertain, need.verifyInstallation(success) { throw java.io.IOException() })
        for (result in WinGetInstall.Result.entries.filterNot { it == success }) {
            assertEquals(result, need.verifyInstallation(result) { error("unexpected scan") })
        }
    }

    @Test
    fun onlyApprovedVcIdsPassCatalogParsing() {
        val id = "Microsoft.VCRedist.2015+.x64"
        val body = "Name Id Version\n-----------------------\nVisual C++ $id 14.52.37029.0 winget"
        assertEquals(id, PackageCatalogs.parseWinGet(body, id).single().path)
    }

    @Test
    fun everyTargetHasAnOfficialFallback() {
        for (target in Target.entries) {
            val need = Request(target, "", null)
            assertEquals(Status.ABSENT, need.evaluate(emptyList()))
            assertTrue(need.page.startsWith("https://"))
        }
    }
}
