@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package zed.rainxch.githubstore

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.MaterialTheme
import zed.rainxch.core.presentation.components.surfaces.*
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.core.presentation.locals.LocalScrollbarEnabled
import zed.rainxch.core.presentation.personality.classicPersonality
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onSizeChanged
import javax.swing.JList
import javax.swing.JScrollPane
import javax.swing.ListSelectionModel
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.core.domain.system.InstallPolicy
import zed.rainxch.core.domain.system.OrchestratedDownload

class DesktopSheetsTest {
    @Test
    fun scrollHundredResultsAcrossThemes() {
        if (System.getenv("STARNEXUS_SHEET_BENCH") != "1" || java.awt.GraphicsEnvironment.isHeadless()) return
        val done = java.util.concurrent.CompletableFuture<Unit>()
        val labels = List(100) { "StarNexus · 项目 $it\n跨平台工具 · Windows / Linux" }
        val bitmap = androidx.compose.ui.graphics.ImageBitmap(320, 240)
        androidx.compose.ui.graphics.Canvas(bitmap).drawCircle(
            androidx.compose.ui.geometry.Offset(160f, 120f), 95f,
            androidx.compose.ui.graphics.Paint().apply { color = androidx.compose.ui.graphics.Color.Cyan },
        )
        val themes = listOf("light", "dark", "black", "wallpaper")
        val theme = androidx.compose.runtime.mutableStateOf(themes.first())
        val mode = androidx.compose.runtime.mutableStateOf(GlassMode.FULL)
        lateinit var window: androidx.compose.ui.awt.ComposeWindow
        SwingUtilities.invokeAndWait {
            window = androidx.compose.ui.awt.ComposeWindow().apply {
                title = "StarNexus · 100"
                isAutoRequestFocus = false
                setSize(620, 400)
                setContent {
                    val state = rememberLazyListState()
                    val personality = classicPersonality(theme.value in listOf("dark", "black"), theme.value == "black")
                    CompositionLocalProvider(
                        LocalPersonality provides personality,
                        LocalGlassMode provides mode.value,
                        LocalGlassWallpaper provides if (theme.value == "wallpaper") GlassWallpaper(bitmap, 65, 10) else null,
                        LocalScrollbarEnabled provides true,
                    ) {
                        MaterialTheme(personality.colorScheme) {
                            zed.rainxch.core.presentation.components.scaffold.KomiScaffold {
                                ToolResults(labels, setOf(4), state) {}
                            }
                        }
                    }
                    LaunchedEffect(Unit) {
                        try {
                            for (name in themes) for (glass in GlassMode.entries) {
                                theme.value = name
                                mode.value = glass
                                repeat(20) { state.scrollToItem(it); withFrameNanos { } }
                                val start = System.currentTimeMillis()
                                var last = withFrameNanos { it }
                                val times = List(100) { index ->
                                    state.scrollToItem(index)
                                    val now = withFrameNanos { it }
                                    val elapsed = (now - last) / 1e6
                                    last = now
                                    elapsed
                                }.sorted()
                                assertEquals(99, state.layoutInfo.visibleItemsInfo.last().index)
                                val heap = Runtime.getRuntime().let { (it.totalMemory() - it.freeMemory()) / 1048576 }
                                println("SN122 $name $glass $start ${System.currentTimeMillis()} ${times[49]} ${times[94]} $heap")
                            }
                            done.complete(Unit)
                        } catch (error: Throwable) {
                            done.completeExceptionally(error)
                        }
                    }
                }
                isVisible = true
            }
        }
        try {
            done.get(120, java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            SwingUtilities.invokeAndWait { window.dispose() }
        }
    }

    @Test
    fun startupAndTrayRenderAtSmallSizes() {
        val tray = zed.rainxch.githubstore.desktop.nexusTrayImage() as java.awt.image.MultiResolutionImage
        for (size in listOf(16, 20, 24, 32, 48, 64)) {
            val image = tray.getResolutionVariant(size.toDouble(), size.toDouble()) as java.awt.image.BufferedImage
            assertEquals(size, image.width)
            assertTrue((image.getRGB(0, 0) ushr 24) <= 1)
            assertEquals(255, image.getRGB(size / 2, size / 2) ushr 24)
        }
        for (mode in GlassMode.entries) for (dark in listOf(false, true)) {
            val scene = ImageComposeScene(width = 320, height = 220) { NexusStartup(mode, dark) }
            try {
                val start = System.nanoTime()
                repeat(8) { scene.render(start + it * 100_000_000L).close() }
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun windowsAlternativesRequireCompletedReleaseLookup() {
        val state = zed.rainxch.details.presentation.DetailsState(
            devicePlatform = zed.rainxch.core.domain.model.repository.DiscoveryPlatform.Windows,
            isLoading = false,
        )
        assertTrue(state.showWindowsAlternativesWithoutRelease)
        assertTrue(!state.copy(releasesLoadFailed = true).showWindowsAlternativesWithoutRelease)
        assertTrue(!state.copy(isRetryingReleases = true).showWindowsAlternativesWithoutRelease)
        assertTrue(!state.copy(isLoading = true).showWindowsAlternativesWithoutRelease)
        assertTrue(!state.copy(isRefreshing = true).showWindowsAlternativesWithoutRelease)
        assertTrue(!state.copy(devicePlatform = zed.rainxch.core.domain.model.repository.DiscoveryPlatform.Android)
            .showWindowsAlternativesWithoutRelease)
    }

    @Test
    fun notificationOpensOnlyOnClick() {
        var opened = 0
        DesktopInbox.history.post("StarNexus", "测试通知")
        val scene = ImageComposeScene(width = 480, height = 240) { DesktopInbox.Toast { opened++ } }
        try {
            scene.render().close()
            assertEquals(0, opened)
            scene.click(420f, 42f)
            assertEquals(1, opened)
            DesktopInbox.history.read()
            scene.render().close()
            scene.click(420f, 42f)
            assertEquals(1, opened)
        } finally {
            scene.close()
            DesktopInbox.history.clear()
        }
    }

    @Test
    fun pickerAcceptsSelectionAtFarEdge() {
        SwingUtilities.invokeAndWait {
            for (width in listOf(320, 660)) {
                var chosen = ""
                val scene = ImageComposeScene(width = width, height = 510) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        zed.rainxch.core.presentation.locals.LocalPersonality provides
                            zed.rainxch.core.presentation.personality.classicPersonality(),
                    ) {
                        Column {
                            zed.rainxch.tweaks.presentation.aisettings.AiPicker(
                                "模型", "model-17", List(500) { "model-$it" }, true,
                            ) { chosen = it }
                        }
                    }
                }
                try {
                    scene.render().close()
                    scene.click(width - 30f, 20f)
                    repeat(12) { scene.render(System.nanoTime() + it * 30_000_000L).close() }
                    scene.click(width - 40f, 182f)
                    assertTrue(chosen.startsWith("model-"), "width=$width")
                } finally {
                    scene.close()
                }
            }
        }
    }

    private fun ImageComposeScene.click(x: Float, y: Float) {
        val point = Offset(x, y)
        sendPointerEvent(PointerEventType.Press, point, type = PointerType.Mouse)
        sendPointerEvent(PointerEventType.Release, point, type = PointerType.Mouse)
        render().close()
    }

    @Test
    fun rememberCloseChoiceTogglesFromLabelAndBox() {
        SwingUtilities.invokeAndWait {
            val checked = androidx.compose.runtime.mutableStateOf(false)
            val scene = ImageComposeScene(width = 300, height = 80) {
                Column { RememberCloseChoice("下次不再询问", checked.value) { checked.value = it } }
            }
            try {
                scene.render().close()
                scene.click(52f, 16f)
                assertTrue(checked.value)
                scene.click(10f, 16f)
                assertTrue(!checked.value)
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun dismissalIsNotApproval() {
        assertEquals(-1, DesktopForms.confirmationResult(-1))
        assertEquals(-1, DesktopForms.confirmationResult(0))
        assertEquals(DesktopForms.OK, DesktopForms.confirmationResult(1))
    }

    @Test
    fun longChoicesRespectDisabledRowsAndUseBoundedHeight() {
        val labels = List(100) { "项目 $it" }
        val picked = mutableListOf<Int>()
        var height = 0
        val scene = ImageComposeScene(width = 460, height = 500) {
            CompositionLocalProvider(LocalScrollbarEnabled provides true) {
                Column(Modifier.onSizeChanged { height = it.height }) {
                    ToolChoices(labels, { false }, { it != 0 }) { picked.add(it) }
                }
            }
        }
        try {
            scene.render().close()
            assertEquals(280, height)
            scene.click(35f, 22f)
            assertTrue(picked.isEmpty())
            scene.click(35f, 78f)
            assertEquals(listOf(1), picked)
        } finally {
            scene.close()
        }
    }

    @Test
    fun singleAndMultipleSelection() {
        SwingUtilities.invokeAndWait {
            for (single in listOf(true, false)) {
                val list = JList(arrayOf("one", "two"))
                if (single) list.selectionMode = ListSelectionModel.SINGLE_SELECTION
                val content = JScrollPane(list)
                val scene = ImageComposeScene(width = 480, height = 320) {
                    Column { DesktopForms.Body(content) }
                }
                try {
                    scene.render().close()
                    scene.click(35f, 22f)
                    scene.click(35f, 78f)
                    assertEquals(if (single) listOf(1) else listOf(0, 1), list.selectedIndices.toList())
                } finally {
                    scene.close()
                }
            }
        }
    }

    @Test
    fun emptyQueueFitsMessageAndTaskActionTargetsCorrectItem() {
        val task = OrchestratedDownload(
            id = "sample", packageName = "demo", repoOwner = "owner", repoName = "sample",
            displayAppName = "demo", assetName = "demo.zip", assetSize = 100L, downloadUrl = "",
            releaseTag = "v1", filePath = null, installPolicy = InstallPolicy.DeferUntilUserAction,
            stage = DownloadStage.Paused, progressPercent = 32, requireReviewedAsset = true,
        )
        for (row in listOf(null, task, task.copy(stage = DownloadStage.Failed, errorMessage = "Checksum mismatch"))) {
            val empty = row == null
            var height = 0
            val clicked = mutableListOf<Pair<String, Boolean>>()
            val scene = ImageComposeScene(width = 480, height = 420) {
                Column(Modifier.fillMaxWidth()) {
                    Column(Modifier.onSizeChanged { height = it.height }) {
                        QueueRows(
                            listOfNotNull(row), rememberLazyListState(),
                            mapOf(task.stage to "Paused", DownloadStage.Failed to "Failed"),
                            mapOf(task.stage to "Resume", DownloadStage.Failed to "Retry"), "Empty", "Remove",
                        ) { item, remove -> clicked.add(item.id to remove) }
                    }
                }
            }
            try {
                scene.render().close()
                if (empty) {
                    assertTrue(height in 1..60)
                } else {
                    scene.click(420f, height - 38f)
                    scene.click(320f, height - 38f)
                    assertEquals(listOf("sample" to false, "sample" to true), clicked)
                }
            } finally {
                scene.close()
            }
        }
    }
}
