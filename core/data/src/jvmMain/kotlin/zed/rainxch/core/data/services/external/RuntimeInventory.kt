package zed.rainxch.core.data.services.external

object RuntimeInventory {
    enum class Family(
        val title: String,
        expression: String,
    ) {
        DOTNET(
            ".NET",
            """(?:Microsoft )?(?:\.NET(?: Core)? (?:Desktop )?Runtime|Windows Desktop Runtime|ASP\.NET Core (?:Shared Framework|Runtime))\b""",
        ),
        JAVA(
            "Java",
            """(?:Java(?:\(TM\))? (?:\d|SE\b|Runtime Environment\b)|(?:Eclipse (?:Temurin|Adoptium)|OpenJDK|Amazon Corretto|Microsoft Build of OpenJDK|Zulu)(?:\b|\d))""",
        ),
        PYTHON("Python", """Python \d+\.\d+(?:\.\d+)?(?: \((?:32-bit|64-bit|ARM64)\))?$"""),
        VC("Visual C++", """Microsoft Visual C\+\+ \d{4}(?:-\d{4})? Redistributable\b"""),
        WEBVIEW("WebView2", """Microsoft Edge WebView2 (?:Runtime|运行时|執行階段)(?:$| )"""),
        ;

        private val pattern = Regex(expression, RegexOption.IGNORE_CASE)

        fun matches(label: String): Boolean = pattern.matchesAt(label, 0)
    }

    fun classify(apps: List<WindowsInventory>): Map<Family, List<WindowsInventory>> =
        Family.entries.associateWith { family ->
            apps.filter { family.matches(it.label) }.distinctBy { it.id }
        }

    fun missing(apps: List<WindowsInventory>): Set<Family> = classify(apps).filterValues { it.isEmpty() }.keys
}
