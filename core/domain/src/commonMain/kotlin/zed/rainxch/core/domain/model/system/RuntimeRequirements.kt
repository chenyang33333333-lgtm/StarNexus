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
                    asset = Regex("""(?:^|[^a-z])net\d|\.net(?:\d|[^a-z]|$)|\bdotnet\b""", RegexOption.IGNORE_CASE),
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
                    asset = Regex("""\.py[zc]$|\.whl$|\bpython(?:\d|[^a-z]|$)""", RegexOption.IGNORE_CASE),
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

    private val auxiliary = Regex("""\.(?:sha(?:1|256|512)|md5|asc|sig|txt|json|xml)$""", RegexOption.IGNORE_CASE)
    private val bundled =
        Regex("""(?:^|[-_.])(?:self[-_]?contained|with[-_]?(?:jre|jdk|java|python)|bundled[-_]?jre)(?:[-_.]|$)""", RegexOption.IGNORE_CASE)
    private val boundary =
        Regex("""[;\n。；，,！!？?]|\.(?=\s|$)|\b(?:but|however)\b|\band\s+(?=(?:requires?|needs?|no|without|includes?)\b)|但是|但(?=需)""", RegexOption.IGNORE_CASE)
    private val excluded =
        Regex(
            """\b(?:no|without|optional|bundled|includes?(?!\s+(?:support|examples?|instructions?)\b)|not required|not needed|(?:not|never) (?:need|require)s?)\b""" +
                """|无需|无须|不需|不用|不必|自带|内置|可选|無需|無須|自帶|內建|可選""",
            RegexOption.IGNORE_CASE,
        )

    // 按分句过滤否定和自带运行库的说明，保留后续独立的依赖要求。
    private fun runtimeText(readme: String): String =
        boundary.splitToSequence(readme).filterNot(excluded::containsMatchIn).joinToString("\n")

    fun detect(
        assetNames: List<String>,
        readme: String?,
    ): List<RuntimeRequirement> {
        val text = runtimeText(readme.orEmpty().take(MAX_README_LENGTH))
        val candidates = assetNames.filterNot { auxiliary.containsMatchIn(it) || bundled.containsMatchIn(it) }
        return RuntimeFamily.entries.mapNotNull { family ->
            val rule = rules.getValue(family)
            val evidence = candidates.firstOrNull(rule.asset::containsMatchIn) ?: rule.text.find(text)?.value
            evidence?.let { RuntimeRequirement(family, it.trim().take(MAX_EVIDENCE_LENGTH)) }
        }
    }
}
