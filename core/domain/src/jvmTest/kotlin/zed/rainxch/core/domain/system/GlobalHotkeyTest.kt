package zed.rainxch.core.domain.system

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlobalHotkeyTest {
    @Test
    fun everyPresetIsUsableAndRoundTrips() {
        GlobalHotkey.PRESETS.forEach { preset ->
            assertEquals(preset, GlobalHotkey.parse(preset.serialize()))
            assertTrue(preset.virtualKey in '0'.code..'Z'.code)
        }
    }

    @Test
    fun parsingAcceptsKnownModifierSpellings() {
        assertEquals(GlobalHotkey.DEFAULT, GlobalHotkey.parse("Ctrl+Shift+Z"))
        assertEquals(GlobalHotkey.DEFAULT, GlobalHotkey.parse("control + shift + z"))
        assertEquals(GlobalHotkey(true, false, true, 'S'), GlobalHotkey.parse("Ctrl+Alt+S"))
    }

    @Test
    fun aBareKeyOrUnknownModifierIsRejected() {
        assertNull(GlobalHotkey.parse("Z"))
        assertNull(GlobalHotkey.parse("Ctrl+"))
        assertNull(GlobalHotkey.parse("Meta+Z"))
        assertNull(GlobalHotkey.parse(null))
        assertNull(GlobalHotkey.parse("Ctrl+中文"))
        assertNull(GlobalHotkey.of(ctrl = false, shift = false, alt = false, key = 'Z'))
    }

    @Test
    fun theMaskMatchesTheWin32ModifierBits() {
        assertEquals(
            GlobalHotkey.MOD_CONTROL or GlobalHotkey.MOD_SHIFT or GlobalHotkey.MOD_NOREPEAT,
            GlobalHotkey.DEFAULT.modifiersMask(),
        )
        assertEquals(GlobalHotkey.MOD_CONTROL or GlobalHotkey.MOD_SHIFT, GlobalHotkey.DEFAULT.modifiersMask(noRepeat = false))
        assertEquals(GlobalHotkey.MOD_ALT, GlobalHotkey(ctrl = false, shift = false, alt = true, key = 'A').modifiersMask(noRepeat = false))
        assertEquals('Z'.code, GlobalHotkey.DEFAULT.virtualKey)
    }
}
