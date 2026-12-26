package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.external.RuntimeInventory.Family

object RuntimeCheck {
    enum class Target(val family: Family, val title: String) {
        DESKTOP(Family.DOTNET, ".NET Desktop Runtime"),
        CORE(Family.DOTNET, ".NET Runtime"),
        ASP(Family.DOTNET, "ASP.NET Core"),
        JAVA(Family.JAVA, "Java"),
        PYTHON(Family.PYTHON, "Python"),
        VC(Family.VC, "Visual C++ Redistributable"),
        WEBVIEW(Family.WEBVIEW, "WebView2"),
    }

    enum class Arch(val label: String) { X86("x86"), X64("x64"), ARM64("ARM64") }

    enum class Status { MATCH, UNKNOWN, DIFFERENT, ABSENT }

    data class Request(val target: Target, val version: String, val arch: Arch?) {
        init {
            require(version.isEmpty() || numeric.matches(version))
        }

        val page: String
            get() = when (target.family) {
                Family.DOTNET -> "https://dotnet.microsoft.com/en-us/download/dotnet"
                Family.JAVA -> "https://adoptium.net/temurin/releases/"
                Family.PYTHON -> "https://www.python.org/downloads/windows/"
                Family.VC -> "https://learn.microsoft.com/en-us/cpp/windows/latest-supported-vc-redist"
                Family.WEBVIEW -> "https://developer.microsoft.com/en-us/microsoft-edge/webview2/"
            }

        // WinGet 默认按系统选择架构，只有包标识本身指定架构时才接受显式架构请求。
        fun candidate(): WindowsSource? {
            if (arch != null && target != Target.VC) return null
            val id = when (target) {
                Target.VC -> if (version in setOf("", "14") && arch != null) {
                    "Microsoft.VCRedist.2015+." + arch.label.lowercase()
                } else null
                Target.JAVA -> if (version in setOf("17", "21")) "EclipseAdoptium.Temurin.$version.JRE" else null
                Target.PYTHON -> if (version in setOf("3.11", "3.12", "3.13", "3.14")) "Python.Python.$version" else null
                Target.WEBVIEW -> if (version.isEmpty()) "Microsoft.EdgeWebView2Runtime" else null
                Target.DESKTOP, Target.CORE, Target.ASP -> dotNetId()
            }
            return id?.let { WindowsSource.parse("winget:$it") }
        }

        private fun dotNetId(): String? {
            val framework = when (target) {
                Target.DESKTOP -> "Microsoft.WindowsDesktop.App"
                Target.CORE -> "Microsoft.NETCore.App"
                Target.ASP -> "Microsoft.AspNetCore.App"
                else -> return null
            }
            val major = version.substringBefore('.')
            if (major !in setOf("8", "10") || version !in setOf(major, "$major.0")) return null
            return RuntimeCatalog.suggestedId(DotNetRequirements.Match(framework, "$major.0.0", emptyList()))
        }

        fun accepts(report: WinGetReview.Report): Boolean =
            candidate()?.identifier == report.id && numeric.matches(report.version) && matchesVersion(report.version)

        suspend fun verifyInstallation(
            result: WinGetInstall.Result,
            scan: suspend () -> List<WindowsInventory>,
        ): WinGetInstall.Result {
            if (result != WinGetInstall.Result.VERIFIED) return result
            val confirmed = try {
                evaluate(scan()) == Status.MATCH
            } catch (_: java.io.IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
            return if (confirmed) result else WinGetInstall.Result.UNVERIFIED
        }

        private fun matchesVersion(value: String) = version.isEmpty() || value == version || value.startsWith("$version.")

        fun evaluate(apps: List<WindowsInventory>): Status {
            val candidates = apps.filter { target.family.matches(it.label) && sameProduct(target, it.label) }
            if (candidates.isEmpty()) return Status.ABSENT
            var uncertain = false
            for (app in candidates) {
                val actual = versionOf(target.family, app)
                val machine = architecture(app.label)
                if (actual != null && !matchesVersion(actual)) continue
                if (arch != null && machine != null && machine != arch) continue
                if ((version.isBlank() || actual != null) && (arch == null || machine != null)) return Status.MATCH
                uncertain = true
            }
            return if (uncertain) Status.UNKNOWN else Status.DIFFERENT
        }
    }

    private val numeric = Regex("""(?:0|[1-9]\d{0,8})(?:\.(?:0|[1-9]\d{0,8})){0,3}""")
    private val release = Regex("""(?<![\d.])\d+\.\d+(?:\.\d+){0,2}(?![\d.])""")
    private val cpu = Regex("""\b(x86_64|amd64|x64|x86|arm64|aarch64)\b""", RegexOption.IGNORE_CASE)

    fun architecture(label: String): Arch? =
        cpu.findAll(label).map {
            when (it.value.lowercase()) {
                "x86" -> Arch.X86
                "arm64", "aarch64" -> Arch.ARM64
                else -> Arch.X64
            }
        }.distinct().singleOrNull()

    fun versionOf(family: Family, app: WindowsInventory): String? {
        val displayed = release.find(app.label)?.value
        val stored = app.version.trim().takeIf(numeric::matches)
        return when (family) {
            Family.DOTNET, Family.PYTHON -> displayed ?: stored
            else -> stored ?: displayed
        }
    }

    private fun sameProduct(target: Target, label: String): Boolean =
        when (target) {
            Target.DESKTOP -> label.contains("Desktop Runtime", true)
            Target.ASP -> label.contains("ASP.NET", true)
            Target.CORE -> !label.contains("Desktop", true) && !label.contains("ASP.NET", true)
            else -> true
        }
}
