package zed.rainxch.core.domain.system

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrayExitPolicyTest {
    @Test
    fun windowCloseRequiresAChoiceUnlessRememberedAndNeverHidesWithoutATray() {
        assertEquals(TrayExitPolicy.WindowAction.ASK, TrayExitPolicy.windowAction(null, true))
        assertEquals(TrayExitPolicy.WindowAction.ASK, TrayExitPolicy.windowAction("invalid", true))
        assertEquals(TrayExitPolicy.WindowAction.ASK, TrayExitPolicy.windowAction("ASK", true))
        assertEquals(TrayExitPolicy.WindowAction.TRAY, TrayExitPolicy.windowAction("TRAY", true))
        assertEquals(TrayExitPolicy.WindowAction.EXIT, TrayExitPolicy.windowAction("EXIT", true))
        assertEquals(TrayExitPolicy.WindowAction.EXIT, TrayExitPolicy.windowAction("TRAY", false))
    }

    @Test
    fun onlyLiveAndInstallingStagesKeepTheAppBusy() {
        val tasks =
            TrayExitPolicy.count(
                listOf(
                    DownloadStage.Queued,
                    DownloadStage.Downloading,
                    DownloadStage.Installing,
                    DownloadStage.Completed,
                    DownloadStage.Failed,
                    DownloadStage.Paused,
                ),
            )
        assertEquals(2, tasks.live)
        assertEquals(1, tasks.installing)
        assertEquals(3, tasks.total)
        assertTrue(tasks.busy)
    }

    @Test
    fun explicitQuitOnlyAsksWhenBusy() {
        val idle =
            TrayExitPolicy.count(
                listOf(DownloadStage.Completed, DownloadStage.Cancelled, DownloadStage.Failed, DownloadStage.AwaitingInstall),
            )
        assertFalse(idle.busy)
        assertEquals(TrayExitPolicy.CloseAction.EXIT, TrayExitPolicy.onClose(idle))
        assertEquals(TrayExitPolicy.CloseAction.ASK, TrayExitPolicy.onClose(TrayExitPolicy.Tasks(1, 0)))
        assertEquals(TrayExitPolicy.CloseAction.ASK, TrayExitPolicy.onClose(TrayExitPolicy.Tasks(0, 1)))
    }

    @Test
    fun theTrayChoiceIsOnlyOfferedWhenATrayExists() {
        assertEquals(
            listOf(TrayExitPolicy.Choice.HIDE_TO_TRAY, TrayExitPolicy.Choice.CANCEL_AND_EXIT, TrayExitPolicy.Choice.STAY),
            TrayExitPolicy.choices(trayAvailable = true),
        )
        assertEquals(
            listOf(TrayExitPolicy.Choice.CANCEL_AND_EXIT, TrayExitPolicy.Choice.STAY),
            TrayExitPolicy.choices(trayAvailable = false),
        )
    }

    @Test
    fun activeKeysSelectOnlyEntriesThatAreStillRunning() {
        val downloads =
            mapOf(
                "running" to entry(DownloadStage.Downloading),
                "installing" to entry(DownloadStage.Installing),
                "done" to entry(DownloadStage.Completed),
                "failed" to entry(DownloadStage.Failed),
                "paused" to entry(DownloadStage.Paused),
            )
        assertEquals(setOf("running", "installing"), TrayExitPolicy.activeKeys(downloads))
    }

    private fun entry(stage: DownloadStage) =
        OrchestratedDownload(
            id = stage.name,
            packageName = "zed.example",
            repoOwner = "owner",
            repoName = "repo",
            displayAppName = "Example",
            assetName = "example.exe",
            assetSize = 1L,
            downloadUrl = "https://example.invalid/$stage",
            releaseTag = "v1",
            filePath = null,
            installPolicy = InstallPolicy.DeferUntilUserAction,
            stage = stage,
            progressPercent = null,
        )
}
