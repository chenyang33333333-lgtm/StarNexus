package zed.rainxch.core.domain.system

object DesktopOs {
    val rawName: String = System.getProperty("os.name").orEmpty()
    val version: String = System.getProperty("os.version").orEmpty()

    private val normalized: String = rawName.lowercase()

    internal fun windowsName(name: String): Boolean = name.startsWith("Windows", ignoreCase = true)

    val isWindows: Boolean = windowsName(rawName)
    val isMac: Boolean = normalized.contains("mac") || normalized.contains("darwin")
    val isLinux: Boolean = normalized.contains("linux")
}
