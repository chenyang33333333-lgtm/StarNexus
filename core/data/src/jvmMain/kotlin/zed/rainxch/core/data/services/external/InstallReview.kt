package zed.rainxch.core.data.services.external

object InstallReview {
    private val drive = Regex("""[A-Za-z]:\\[^:*?"<>|/]+""")

    internal fun directory(raw: String?): String? {
        val path = raw?.trim()?.trim('"')?.trimEnd('\\') ?: return null
        if (!drive.matches(path) || path.any { it.isISOControl() }) return null
        val parts = path.drop(3).split('\\')
        if (parts.any { it.isBlank() || it.endsWith('.') || it.endsWith(' ') }) return null
        return path
    }

    fun matches(folder: String?, commands: List<String>): Boolean =
        folder != null && commands.any { it.startsWith(folder + "\\", ignoreCase = true) }

    fun related(apps: List<WindowsInventory>): Set<String> =
        apps.filter { it.publisher.isNotBlank() }
            .groupBy {
                it.publisher.lowercase() to it.label.lowercase().replace(Regex("""\s+v?\d+(?:\.\d+)+$"""), "")
            }.values.filter { it.size > 1 }.flatten().map { it.id }.toSet()
}
