package zed.rainxch.core.domain.model.analysis

object AiEndpoint {
    private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "[::1]")
    private val PATTERN = Regex("^(https?)://([^/?#]+)(/.*)?$", RegexOption.IGNORE_CASE)
    private const val MAX_LENGTH = 2048

    // Plain http would send the key in the clear, so it is only accepted on this machine.
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        val match = PATTERN.matchEntire(trimmed) ?: return null
        val authority = match.groupValues[2]
        val host = authority.substringBeforeLast(':').ifBlank { authority }
        val wellFormed =
            trimmed.length <= MAX_LENGTH &&
                trimmed.none { it.isWhitespace() } &&
                '?' !in trimmed &&
                '#' !in trimmed
        val authorityIsSafe = authority.isNotEmpty() && '@' !in authority
        val isLoopback = host.lowercase() in LOOPBACK_HOSTS
        val schemeIsSafe = match.groupValues[1].equals("https", ignoreCase = true) || isLoopback
        return if (wellFormed && authorityIsSafe && schemeIsSafe) trimmed.trimEnd('/') else null
    }

    fun hostOf(normalized: String): String? = PATTERN.matchEntire(normalized)?.groupValues?.get(2)
}
