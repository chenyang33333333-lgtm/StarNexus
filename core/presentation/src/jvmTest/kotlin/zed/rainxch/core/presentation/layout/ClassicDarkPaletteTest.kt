package zed.rainxch.core.presentation.layout

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import zed.rainxch.core.domain.model.appearance.AccentId
import zed.rainxch.core.presentation.personality.classic.classicColorScheme
import zed.rainxch.core.presentation.personality.classic.classicSeedScheme

import zed.rainxch.core.presentation.components.surfaces.GlassMode

class ClassicDarkPaletteTest {
    @Test
    fun glassOverlaysStayOpaqueOnAmoledAndWhenDisabled() {
        for (mode in GlassMode.entries) assertEquals(1f, mode.overlayAlpha(true, true))
        for (dark in listOf(false, true)) {
            assertEquals(1f, GlassMode.OFF.overlayAlpha(dark, false))
            assertTrue(GlassMode.FULL.overlayAlpha(dark, false) < GlassMode.LIGHT.overlayAlpha(dark, false))
        }
        assertTrue(GlassMode.FULL.overlayAlpha(true, false) > GlassMode.FULL.overlayAlpha(false, false))
    }

    @Test
    fun accentsKeepNeutralSurfacesAndReadableLabels() {
        for (accent in AccentId.entries) {
            val colors = classicColorScheme(accent, dark = true)
            assertEquals(Color(0xFF101114), colors.background)
            assertEquals(Color(0xFF25262B), colors.surfaceContainer)
            val card = colors.surfaceContainerHighest.luminance()
            for (label in listOf(colors.onSurface, colors.onSurfaceVariant)) {
                assertTrue((label.luminance() + 0.05f) / (card + 0.05f) >= 4.5f)
            }
        }
        assertNotEquals(
            classicColorScheme(AccentId.CRIMSON, true).primary,
            classicColorScheme(AccentId.COBALT, true).primary,
        )
    }

    @Test
    fun amoledOnlyChangesDarkBackgrounds() {
        val light = classicColorScheme(AccentId.FROST, false)
        assertEquals(light.background, classicColorScheme(AccentId.FROST, false, amoled = true).background)
        val dark = classicColorScheme(AccentId.FROST, true, amoled = true)
        assertEquals(Color.Black, dark.background)
        assertEquals(Color.Black, dark.surface)
        assertNotEquals(Color.Black, dark.surfaceContainer)
        assertEquals(Color.Black, classicSeedScheme(Color.Red, true, amoled = true).background)
    }
}
