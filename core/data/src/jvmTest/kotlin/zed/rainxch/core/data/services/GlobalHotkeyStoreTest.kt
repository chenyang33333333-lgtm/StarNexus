package zed.rainxch.core.data.services

import zed.rainxch.core.domain.system.GlobalHotkey
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlobalHotkeyStoreTest {
    @Test
    fun aMissingFileMeansEnabledWithTheDefaultCombo() {
        withStore { store, _ ->
            val preference = store.load()
            assertTrue(preference.enabled)
            assertEquals(GlobalHotkey.DEFAULT, preference.combo)
        }
    }

    @Test
    fun thePreferenceSurvivesARoundTrip() {
        withStore { store, _ ->
            val preference = HotkeyPreference(enabled = false, combo = GlobalHotkey.PRESETS[1])
            store.save(preference)
            assertEquals(preference, store.load())
            assertFalse(store.load().enabled)
        }
    }

    @Test
    fun aDamagedComboFallsBackInsteadOfThrowing() {
        withStore { store, file ->
            file.writeText("enabled=false\ncombo=not a combo\n")
            val preference = store.load()
            assertFalse(preference.enabled)
            assertEquals(GlobalHotkey.DEFAULT, preference.combo)
        }
    }

    private fun withStore(block: (GlobalHotkeyStore, File) -> Unit) {
        val dir = Files.createTempDirectory("zentra-hotkey").toFile()
        val file = File(dir, "global-hotkey.properties")
        try {
            block(GlobalHotkeyStore(file), file)
        } finally {
            file.delete()
            dir.delete()
        }
    }
}
