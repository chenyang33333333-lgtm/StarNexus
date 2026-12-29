package zed.rainxch.core.presentation.components.surfaces

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import zed.rainxch.core.presentation.personality.model.PersonalityColors

enum class GlassMode(val cardAlpha: Float, val tabAlpha: Float) {
    FULL(0.62f, 0.86f),
    LIGHT(0.88f, 0.96f),
    OFF(1f, 1f);

    internal fun overlayAlpha(dark: Boolean, amoled: Boolean): Float = when {
        amoled || this == OFF -> 1f
        this == LIGHT -> 0.98f
        dark -> 0.96f
        else -> 0.92f
    }
}

data class GlassWallpaper(val image: androidx.compose.ui.graphics.ImageBitmap, val opacity: Int, val blur: Int)

val LocalGlassWallpaper = androidx.compose.runtime.staticCompositionLocalOf<GlassWallpaper?> { null }

enum class DetailPaneMode {
    AUTO, PINNED, OFF;

    fun canSplit(width: Float, threshold: Float) = this != OFF && width >= threshold
    fun showPane(selected: Boolean) = this == PINNED || (this == AUTO && selected)
}

class DownloadFolderControls(
    val path: String,
    val ask: Boolean,
    val choose: () -> Unit,
    val open: () -> Unit,
    val reset: () -> Unit,
    val toggle: (Boolean) -> Unit,
)

class AgentLauncher(val name: String, val path: String, val check: suspend () -> Boolean)

data class AgentConfig(val toml: String, val json: String)

class DesktopAppearance(
    val detailPane: DetailPaneMode,
    val selectDetailPane: (DetailPaneMode) -> Unit,
    val selectGlass: (GlassMode) -> Unit,
    val editWallpaper: () -> Unit,
)

val LocalDesktopAppearance = androidx.compose.runtime.staticCompositionLocalOf<DesktopAppearance?> { null }

class DesktopCommands(
    val tools: Map<org.jetbrains.compose.resources.StringResource, () -> Unit>,
    val downloads: DownloadFolderControls? = null,
    val agents: List<AgentLauncher> = emptyList(),
    val bridgeEnabled: Boolean = false,
    val toggleBridge: (() -> Unit)? = null,
    val bridgeHistory: () -> String = { "" },
    val bridgeConfig: () -> AgentConfig? = { null },
    val probeBridge: suspend () -> Boolean = { false },
    val copyConfig: (String) -> Boolean = { false },
)

val LocalDesktopCommands = androidx.compose.runtime.staticCompositionLocalOf<DesktopCommands?> { null }

val LocalGlassMode = androidx.compose.runtime.staticCompositionLocalOf { GlassMode.FULL }

@Composable
internal fun Modifier.pressLens(
    interaction: MutableInteractionSource,
    colors: PersonalityColors,
): Modifier {
    var active by remember(interaction) { mutableStateOf<PressInteraction.Press?>(null) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> active = event
                is PressInteraction.Release -> if (active == event.press) active = null
                is PressInteraction.Cancel -> if (active == event.press) active = null
            }
        }
    }
    val press = active ?: return this
    val layer = rememberGraphicsLayer()
    return drawWithContent {
        val point = press.pressPosition
        val pivot = if (point.x.isFinite() && point.y.isFinite()) point else center
        val radius = minOf(54.dp.toPx(), size.minDimension * 0.45f)
        val lens = Path().apply { addOval(Rect(pivot, radius)) }
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
        clipPath(lens) {
            scale(1.09f, pivot) { drawLayer(layer) }
            drawCircle(colors.primary.copy(alpha = 0.08f), radius, pivot)
        }
    }
}

internal fun glassEdge(colors: PersonalityColors): BorderStroke {
    val glint = if (colors.isDark) colors.onSurface else colors.surface
    return BorderStroke(
        1.dp,
        Brush.linearGradient(
            listOf(
                glint.copy(alpha = if (colors.isDark) 0.17f else 0.68f),
                colors.primary.copy(alpha = 0.12f),
                colors.outline.copy(alpha = 0.28f),
                glint.copy(alpha = if (colors.isDark) 0.09f else 0.44f),
            ),
        ),
    )
}

internal fun Modifier.glassSheen(colors: PersonalityColors): Modifier =
    drawWithCache {
        val light = if (colors.isDark) colors.onSurface else colors.surface
        val reflection =
            Brush.linearGradient(
                listOf(
                    light.copy(alpha = if (colors.isDark) 0.045f else 0.52f),
                    light.copy(alpha = 0f),
                    colors.primary.copy(alpha = if (colors.isDark) 0.025f else 0.06f),
                ),
            )
        onDrawBehind { drawRect(reflection) }
    }

private val HALO_CENTER = Offset(0.08f, 0.1f)
private val GLOW_CENTER = Offset(0.9f, 0.8f)

internal fun Modifier.glassBackdrop(colors: PersonalityColors): Modifier =
    drawWithCache {
        val radius = size.maxDimension.coerceAtLeast(1f)
        val halo =
            Brush.radialGradient(
                listOf(colors.primary.copy(alpha = if (colors.isDark) 0.075f else 0.22f), colors.primary.copy(alpha = 0f)),
                center = Offset(size.width * HALO_CENTER.x, size.height * HALO_CENTER.y),
                radius = radius * 0.72f,
            )
        val glow =
            Brush.radialGradient(
                listOf(colors.primaryContainer.copy(alpha = if (colors.isDark) 0.15f else 0.56f), colors.primaryContainer.copy(alpha = 0f)),
                center = Offset(size.width * GLOW_CENTER.x, size.height * GLOW_CENTER.y),
                radius = radius * 0.58f,
            )
        onDrawBehind {
            drawRect(colors.background)
            if (colors.background != androidx.compose.ui.graphics.Color.Black) {
                drawRect(halo)
                drawRect(glow)
            }
        }
    }
