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
            if (!ctrl && !shift && !alt) return null
            val upper = key.uppercaseChar()
            if (!upper.isLetterOrDigit() || upper > 'z') return null
            return GlobalHotkey(ctrl, shift, alt, upper)
        }

        fun parse(raw: String?): GlobalHotkey? {
            val parts =
                raw
                    ?.trim()
                    ?.split('+')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() } ?: return null
            if (parts.size < 2) return null
            val key = parts.last().singleOrNull() ?: return null
            var ctrl = false
            var shift = false
            var alt = false
            for (modifier in parts.dropLast(1)) {
                when (modifier.lowercase()) {
                    "ctrl", "control" -> ctrl = true
                    "shift" -> shift = true
                    "alt" -> alt = true
                    else -> return null
                }
            }
            return of(ctrl, shift, alt, key)
        }
    }
}
