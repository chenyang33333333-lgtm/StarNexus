package zed.rainxch.core.data.services

import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.domain.system.GlobalHotkey
import java.io.File
import java.util.Properties

data class HotkeyPreference(
    val enabled: Boolean,
    val combo: GlobalHotkey,
)

class GlobalHotkeyStore internal constructor(
    private val file: File,
) {
    constructor() : this(File(DesktopAppDataPaths.appDataDir(), FILE_NAME))

    fun load(): HotkeyPreference {
        if (!file.isFile) return HotkeyPreference(enabled = true, combo = GlobalHotkey.DEFAULT)
        val properties = Properties()
        file.inputStream().use { properties.load(it) }
        val enabled = properties.getProperty(KEY_ENABLED)?.trim()?.toBooleanStrictOrNull() ?: true
        val combo = GlobalHotkey.parse(properties.getProperty(KEY_COMBO)) ?: GlobalHotkey.DEFAULT
        return HotkeyPreference(enabled, combo)
    }

    fun save(preference: HotkeyPreference) {
        file.parentFile?.mkdirs()
        val properties = Properties()
        properties.setProperty(KEY_ENABLED, preference.enabled.toString())
        properties.setProperty(KEY_COMBO, preference.combo.serialize())
        file.outputStream().use { properties.store(it, "StarNexus global search hotkey") }
    }

    private companion object {
        const val FILE_NAME = "global-hotkey.properties"
        const val KEY_ENABLED = "enabled"
        const val KEY_COMBO = "combo"
    }
}
