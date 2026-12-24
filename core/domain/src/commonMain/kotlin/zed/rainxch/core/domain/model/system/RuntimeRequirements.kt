package zed.rainxch.core.domain.model.system

enum class RuntimeFamily {
    DOTNET,
    JAVA,
    PYTHON,
    VISUAL_CPP,
    WEBVIEW2,
}

data class RuntimeRequirement(
    val family: RuntimeFamily,
    val evidence: String,
)

// Runtime needs are inferred from asset names and the README, so every hit is a hint to review and not a fact.
object RuntimeRequirements {
    const val MAX_README_LENGTH = 60_000
    const val MAX_EVIDENCE_LENGTH = 60

    private class Rule(
        val asset: Regex,
        val text: Regex,
    )

    private val rules =
        mapOf(
            RuntimeFamily.DOTNET to
                Rule(
                    asset = Regex("""(?:^|[^a-z])net\d|\.net|\bdotnet\b""", RegexOption.IGNORE_CASE),
                    text =
                        Regex(
                            """\.net (?:framework |core |desktop )?(?:\d|runtime)|\bnet\d+\.\d+""" +
                                """|requires? [^\n]{0,30}\.net|需要[^\n]{0,10}\.net""",
                            RegexOption.IGNORE_CASE,
                        ),
                ),
            RuntimeFamily.JAVA to
                Rule(
                    asset = Regex("""\.jar$|\bjre\b|\bjdk\d|\bjava\b""", RegexOption.IGNORE_CASE),
                    text =
                        Regex(
                            """(?:requires?|needs?|prerequisite|需要)[^\n]{0,30}\b(?:java|jdk|jre)\b""" +
                                """|\bjava (?:\d{1,2}|se\b|runtime)|\.jar\b""" +
                                """|\bj(?:ava|dk) ?\d{1,2}\b[^\n]{0,30}(?:later|higher|newer|以上)""",
                            RegexOption.IGNORE_CASE,
                        ),
                ),
            RuntimeFamily.PYTHON to
                Rule(
                    asset = Regex("""\.py[zc]$|\.whl$|\bpython""", RegexOption.IGNORE_CASE),
                    text =
                        Regex(
                            """(?:requires?|needs?|prerequisite|需要)[^\n]{0,30}\bpython\b|pip3? install""" +
                                """|\bpython ?3\.\d+\b[^\n]{0,30}(?:later|higher|newer|以上)""",
                            RegexOption.IGNORE_CASE,
                        ),
                ),
            RuntimeFamily.VISUAL_CPP to
                Rule(
                    asset = Regex("""vcredist|vc_redist|\.vcxproj$""", RegexOption.IGNORE_CASE),
                    text =
                        Regex(
                            """(?:visual c\+\+|vc\+\+|vcredist|vc_redist)[^\n]{0,40}(?:redistributable|runtime|可再发行|运行库)""",
                            RegexOption.IGNORE_CASE,
                        ),
                ),
            RuntimeFamily.WEBVIEW2 to
                Rule(
                    asset = Regex("""webview2""", RegexOption.IGNORE_CASE),
                    text =
                        Regex(
                            """webview2[^\n]{0,40}(?:runtime|运行时|运行环境)|(?:requires?|needs?|需要)[^\n]{0,30}webview2""",
                            RegexOption.IGNORE_CASE,
                        ),
                ),
        )

    fun detect(
        assetNames: List<String>,
        readme: String?,
    ): List<RuntimeRequirement> {
        val text = readme?.take(MAX_README_LENGTH).orEmpty()
        return RuntimeFamily.entries.mapNotNull { family ->
            val rule = rules.getValue(family)
            val evidence = assetNames.firstOrNull(rule.asset::containsMatchIn) ?: rule.text.find(text)?.value
            evidence?.let { RuntimeRequirement(family, it.trim().take(MAX_EVIDENCE_LENGTH)) }
        }
    }
}
