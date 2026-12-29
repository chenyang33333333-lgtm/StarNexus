package zed.rainxch.core.presentation.personality.classic

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import zed.rainxch.core.domain.model.appearance.AccentId
import zed.rainxch.core.presentation.personality.model.PersonalityColors

// Material's 2025 color spec, TonalSpot: the seed's hue drives primary, secondary and
// tertiary stay near it, and the neutrals carry a trace of it, as wallpaper colors do.
fun classicColorScheme(
    accent: AccentId,
    dark: Boolean,
    amoled: Boolean = false,
    wallpaper: ColorScheme? = null,
): ColorScheme {
    val scheme =
        wallpaper.takeIf { accent == AccentId.WALLPAPER }
            ?: dynamicColorScheme(
                seedColor = accent.seed,
                isDark = dark,
                style = if (accent == AccentId.MONO) PaletteStyle.Monochrome else PaletteStyle.TonalSpot,
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
            )
    return if (dark) scheme.nightSurfaces(amoled) else scheme
}

// The same spec and style as the accents, from any seed: an app's icon color on its own page.
fun classicSeedScheme(
    seed: Color,
    dark: Boolean,
    amoled: Boolean = false,
): ColorScheme {
    val scheme =
        dynamicColorScheme(
            seedColor = seed,
            isDark = dark,
            style = PaletteStyle.TonalSpot,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
        )
    return if (dark) scheme.nightSurfaces(amoled) else scheme
}

fun classicAccentSwatch(
    accent: AccentId,
    dark: Boolean,
): Pair<Color, Color> = classicColorScheme(accent, dark).let { it.primary to it.onPrimary }

// WALLPAPER falls back to Crimson where the platform has no wallpaper colors.
private val AccentId.seed: Color
    get() =
        when (this) {
            AccentId.COBALT -> Color(0xFF3B5BDB)
            AccentId.CRIMSON, AccentId.WALLPAPER -> Color(0xFFB3261E)
            AccentId.SUN -> Color(0xFFF4BE48)
            AccentId.FROST -> Color(0xFF00696E)
            AccentId.MONO -> Color(0xFF5E5E5E)
        }

// 深色主题只统一中性色阶，保留用户强调色及其对应的前景色。
private fun ColorScheme.nightSurfaces(amoled: Boolean): ColorScheme {
    val base = if (amoled) Color.Black else Color(0xFF101114)
    return copy(
        background = base,
        surface = base,
        surfaceDim = base,
        surfaceBright = Color(0xFF36373F),
        surfaceContainerLowest = base,
        surfaceContainerLow = Color(0xFF1B1C21),
        surfaceContainer = Color(0xFF25262B),
        surfaceContainerHigh = Color(0xFF2D2E35),
        surfaceContainerHighest = Color(0xFF37383F),
        surfaceVariant = Color(0xFF303137),
        onBackground = Color(0xFFF5F5F7),
        onSurface = Color(0xFFF5F5F7),
        onSurfaceVariant = Color(0xFFB6B7C1),
        outline = Color(0xFF83858F),
        outlineVariant = Color(0xFF414249),
    )
}

// Komi's surface is the card fill, which Material calls surfaceContainerLow.
internal fun ColorScheme.toClassicColors(): PersonalityColors =
    PersonalityColors(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surfaceContainerLow,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        outline = outline,
        outlineVariant = outlineVariant,
        divider = if (background == Color.Black || background == Color(0xFF101114)) Color.White.copy(alpha = 0.12f) else outlineVariant,
        error = error,
        onError = onError,
        shadow = Color.Black,
        scrim = scrim,
        screentoneOpacity = 0f,
        gridOpacity = 0f,
    )
