package zed.rainxch.core.domain.model.system

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuntimeRequirementsTest {
    @Test
    fun assetNamesRevealTheRuntime() {
        assertEquals(RuntimeFamily.JAVA, single(assetNames = listOf("app-1.0.jar")))
        assertEquals(RuntimeFamily.DOTNET, single(assetNames = listOf("Tool-net8.0-win-x64.zip")))
        assertEquals(RuntimeFamily.PYTHON, single(assetNames = listOf("tool.pyz")))
        assertEquals(RuntimeFamily.VISUAL_CPP, single(assetNames = listOf("vc_redist.x64.exe")))
        assertEquals(RuntimeFamily.WEBVIEW2, single(assetNames = listOf("WebView2Bootstrapper.exe")))
    }

    @Test
    fun readmeStatementsRevealTheRuntime() {
        assertEquals(RuntimeFamily.DOTNET, single(readme = "Setup\n\n**Requires .NET Desktop Runtime 8.0**"))
        assertEquals(RuntimeFamily.JAVA, single(readme = "You need Java 21 or later to run it."))
        assertEquals(RuntimeFamily.PYTHON, single(readme = "Prerequisite: Python 3.11+ and pip"))
        assertEquals(
            RuntimeFamily.VISUAL_CPP,
            single(readme = "Install the Microsoft Visual C++ 2015-2022 Redistributable first"),
        )
        assertEquals(RuntimeFamily.WEBVIEW2, single(readme = "需要安装 Microsoft Edge WebView2 Runtime"))
        assertEquals(RuntimeFamily.DOTNET, single(readme = "本程序需要 .NET Framework 4.8"))
    }

    @Test
    fun unrelatedTextStaysSilent() {
        assertEquals(emptyList(), RuntimeRequirements.detect(listOf("app-windows-x64.zip"), "Written in Rust with no dependencies."))
        assertEquals(emptyList(), RuntimeRequirements.detect(listOf("internet2-monitor.zip"), null))
        assertEquals(emptyList(), RuntimeRequirements.detect(listOf("javascript-lint.zip"), "A linter for JavaScript."))
        assertEquals(emptyList(), RuntimeRequirements.detect(emptyList(), "Faster than the Java version."))
    }

    @Test
    fun assetEvidenceWinsOverTheReadme() {
        val requirement = RuntimeRequirements.detect(listOf("tool.jar"), "Requires Java 17").single()
        assertEquals("tool.jar", requirement.evidence)
    }

    @Test
    fun severalRuntimesAreReportedInFamilyOrder() {
        val families = RuntimeRequirements.detect(listOf("launcher.exe", "app.jar"), "Requires WebView2 Runtime").map { it.family }
        assertEquals(listOf(RuntimeFamily.JAVA, RuntimeFamily.WEBVIEW2), families)
    }

    @Test
    fun evidenceIsShortAndOnlyTheReadmePrefixIsSearched() {
        val longName = "a".repeat(200) + ".jar"
        assertEquals(
            60,
            RuntimeRequirements
                .detect(listOf(longName), null)
                .single()
                .evidence.length,
        )
        assertNull(
            RuntimeRequirements.detect(emptyList(), "x".repeat(RuntimeRequirements.MAX_README_LENGTH) + " requires Java").singleOrNull(),
        )
        assertTrue(RuntimeRequirements.detect(emptyList(), "x".repeat(RuntimeRequirements.MAX_README_LENGTH)).isEmpty())
    }

    @Test
    fun negativeAndBundledStatementsStaySilent() {
        listOf(
            "No Java 21 required.",
            "Does not require Python 3.11.",
            "WebView2 Runtime is optional.",
            "无需安装 .NET 8。",
            "自帶 Java 17。",
            "包含内置 Visual C++ Runtime。",
        ).forEach { check(RuntimeRequirements.detect(emptyList(), it).isEmpty()) { it } }
    }

    @Test
    fun positiveClausesSurviveOtherExclusions() {
        assertEquals(RuntimeFamily.JAVA, single(readme = "Includes Python and requires Java 21."))
        assertEquals(RuntimeFamily.DOTNET, single(readme = "Requires .NET 8 and no Java 17."))
        assertEquals(RuntimeFamily.JAVA, single(readme = "No .NET 8 needed. Requires Java 21."))
        assertEquals(RuntimeFamily.DOTNET, single(readme = "无需 Java 17，但需要 .NET 8。"))
        assertEquals(RuntimeFamily.PYTHON, single(readme = "Java 17 is optional; requires Python 3.11"))
        assertEquals(RuntimeFamily.JAVA, single(readme = "Java 17 is bundled. Requires Java 21."))
    }

    @Test
    fun auxiliaryFilesAndSelfContainedPackagesAreNotEvidence() {
        val files =
            listOf("app-net8.0.zip.sha256", "webview2.exe.sig", "app-with-jre.zip", "app-net8-self-contained.exe", "app.network.exe")
        assertTrue(RuntimeRequirements.detect(files, null).isEmpty())
        assertEquals(RuntimeFamily.JAVA, single(files + "app.jar"))
    }

    private fun single(
        assetNames: List<String> = emptyList(),
        readme: String? = null,
    ): RuntimeFamily? = RuntimeRequirements.detect(assetNames, readme).singleOrNull()?.family
}
