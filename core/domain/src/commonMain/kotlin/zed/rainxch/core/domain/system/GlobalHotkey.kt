package zed.rainxch.core.domain.system

data class GlobalHotkey(
    val ctrl: Boolean,
    val shift: Boolean,
    val alt: Boolean,
    val key: Char,
) {
    val virtualKey: Int get() = key.uppercaseChar().code

    fun modifiersMask(noRepeat: Boolean = true): Int {
        var mask = 0
        if (alt) mask = mask or MOD_ALT
        if (ctrl) mask = mask or MOD_CONTROL
        if (shift) mask = mask or MOD_SHIFT
        if (noRepeat) mask = mask or MOD_NOREPEAT
        return mask
    }

    fun serialize(): String =
        buildList {
            if (ctrl) add("Ctrl")
            if (shift) add("Shift")
            if (alt) add("Alt")
            add(key.uppercaseChar().toString())
        }.joinToString("+")

    companion object {
        const val MOD_ALT = 0x0001
        const val MOD_CONTROL = 0x0002
        const val MOD_SHIFT = 0x0004
        const val MOD_NOREPEAT = 0x4000

        private val MODIFIER_NAMES = setOf("ctrl", "control", "shift", "alt")

        val DEFAULT = GlobalHotkey(ctrl = true, shift = true, alt = false, key = 'Z')

        val PRESETS =
            listOf(
                DEFAULT,
                GlobalHotkey(ctrl = true, shift = true, alt = false, key = 'F'),
                GlobalHotkey(ctrl = true, shift = false, alt = true, key = 'S'),
            )

        fun of(
            ctrl: Boolean,
            shift: Boolean,
            alt: Boolean,
            key: Char,
        ): GlobalHotkey? {
            val upper = key.uppercaseChar()
            val usable = (ctrl || shift || alt) && upper.isLetterOrDigit() && upper <= 'z'
            return if (usable) GlobalHotkey(ctrl, shift, alt, upper) else null
        }

        fun parse(raw: String?): GlobalHotkey? {
            val parts = raw?.trim()?.split('+')?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()
            val key = parts.lastOrNull()?.singleOrNull()
            if (parts.size < 2 || key == null) return null
            val modifiers = parts.dropLast(1)
            val known = modifiers.all { it.lowercase() in MODIFIER_NAMES }
            return if (known) {
                of(
                    ctrl = modifiers.hasAny("ctrl", "control"),
                    shift = modifiers.hasAny("shift"),
                    alt = modifiers.hasAny("alt"),
                    key = key,
                )
            } else {
                null
            }
        }

        private fun List<String>.hasAny(vararg names: String): Boolean = any { it.lowercase() in names }
    }
}
