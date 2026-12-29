package zed.rainxch.core.presentation.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import zed.rainxch.core.presentation.components.adaptive.*
import zed.rainxch.core.presentation.components.surfaces.*
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.core.presentation.personality.classicPersonality

class DetailPaneTest {
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun checkLayout(width: Int, mode: DetailPaneMode, canSplit: Boolean) {
        val state = AdaptiveListDetailState()
        val commands = DesktopAppearance(mode, {}, {}, {})
        var listWidth = 0
        var split = false
        val scene = ImageComposeScene(width = width, height = 450) {
            CompositionLocalProvider(
                LocalDesktopAppearance provides commands,
                LocalPersonality provides classicPersonality(),
            ) {
                check(LocalDesktopCommands.current == null)
                AdaptiveListDetailScaffold(
                    state = state,
                    list = { enabled ->
                        split = enabled
                        Box(Modifier.fillMaxSize().onSizeChanged { listWidth = it.width })
                    },
                    detail = { Box(Modifier.fillMaxSize()) },
                    emptyPaneTitle = "仓库",
                    emptyPaneSubtitle = "",
                )
            }
        }
        try {
            scene.render().close()
            assertEquals(canSplit, split)
            val initial = listWidth
            if (mode != DetailPaneMode.PINNED || !canSplit) assertEquals(width, initial)
            else assertTrue(initial < width)
            state.select(AdaptiveDetailArgs(repositoryId = 42))
            scene.render().close()
            if (canSplit) {
                assertTrue(listWidth in 580..(width - 610))
                assertTrue(gridColumnCount(listWidth.toFloat(), CardGridSpec.InfoMaxCardWidth.value) >= 2)
            } else assertEquals(width, listWidth)
            state.clear()
            scene.render().close()
            assertEquals(initial, listWidth)
        } finally {
            scene.close()
        }
    }

    @Test fun autoExpandsAndCloses() = checkLayout(1280, DetailPaneMode.AUTO, true)
    @Test fun alwaysOpen() = checkLayout(1280, DetailPaneMode.PINNED, true)
    @Test fun disabled() = checkLayout(1280, DetailPaneMode.OFF, false)
    @Test
    fun listAndGridWidthsRemainPositiveAcrossDpiChanges() {
        for (scale in listOf(1f, 1.25f, 1.5f, 2f)) {
            val density = androidx.compose.ui.unit.Density(scale)
            for (width in listOf(480, 580, 1189, 1190, 1280, 1920, 580, 480)) {
                val pixels = (width * scale).toInt()
                val gap = (10 * scale).toInt()
                for (cap in listOf(CardGridSpec.InfoMaxCardWidth, CardGridSpec.CompactMaxCardWidth)) {
                    val cells = widthCappedCellWidths(density, pixels, gap, cap, androidx.compose.ui.unit.Dp(0f))
                    assertTrue(cells.isNotEmpty() && cells.all { it > 0 })
                    assertEquals(pixels, cells.sum() + gap * (cells.size - 1))
                }
            }
        }
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun resizingWithSelectionRestoresDetailAndClearingFillsList() {
        val state = AdaptiveListDetailState()
        val width = androidx.compose.runtime.mutableIntStateOf(1280)
        val commands = DesktopAppearance(DetailPaneMode.AUTO, {}, {}, {})
        var measured = 0
        val scene = ImageComposeScene(width = 1440, height = 450) {
            CompositionLocalProvider(LocalDesktopAppearance provides commands, LocalPersonality provides classicPersonality()) {
                Box(Modifier.width(width.intValue.dp)) {
                    check(LocalDesktopCommands.current == null)
                AdaptiveListDetailScaffold(
                        state = state,
                        list = { Box(Modifier.fillMaxSize().onSizeChanged { measured = it.width }) },
                        detail = { Box(Modifier.fillMaxSize()) },
                        emptyPaneTitle = "仓库",
                        emptyPaneSubtitle = "",
                    )
                }
            }
        }
        try {
            state.select(AdaptiveDetailArgs(repositoryId = 42))
            repeat(3) {
                width.intValue = 480
                scene.render().close()
                assertEquals(480, measured)
                width.intValue = 1280
                scene.render().close()
                assertTrue(measured in 580..670)
            }
            state.clear()
            scene.render().close()
            assertEquals(1280, measured)
        } finally {
            scene.close()
        }
    }

    @Test fun minimumWindow() = checkLayout(480, DetailPaneMode.PINNED, false)
    @Test fun belowSplitLimit() = checkLayout(1189, DetailPaneMode.AUTO, false)
    @Test fun narrowWindow() = checkLayout(980, DetailPaneMode.AUTO, false)
}
