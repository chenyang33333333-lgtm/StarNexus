package zed.rainxch.core.domain.system

object TrayExitPolicy {
    data class Tasks(
        val live: Int,
        val installing: Int,
    ) {
        val busy: Boolean get() = live > 0 || installing > 0
        val total: Int get() = live + installing
    }

    enum class CloseAction { EXIT, ASK }

    enum class WindowAction { ASK, TRAY, EXIT }

    fun windowAction(saved: String?, trayInstalled: Boolean): WindowAction =
        when {
            !trayInstalled -> WindowAction.EXIT
            saved == WindowAction.TRAY.name -> WindowAction.TRAY
            saved == WindowAction.EXIT.name -> WindowAction.EXIT
            else -> WindowAction.ASK
        }

    enum class Choice { HIDE_TO_TRAY, CANCEL_AND_EXIT, STAY }

    fun count(stages: Iterable<DownloadStage>): Tasks {
        var live = 0
        var installing = 0
        for (stage in stages) {
            when (stage.phase) {
                DownloadStagePhase.Live -> live++
                DownloadStagePhase.Installing -> installing++
                DownloadStagePhase.Resting, DownloadStagePhase.Failed -> Unit
            }
        }
        return Tasks(live, installing)
    }

    fun activeKeys(downloads: Map<String, OrchestratedDownload>): Set<String> =
        downloads
            .filterValues { it.stage.phase == DownloadStagePhase.Live || it.stage.phase == DownloadStagePhase.Installing }
            .keys

    fun onClose(tasks: Tasks): CloseAction = if (tasks.busy) CloseAction.ASK else CloseAction.EXIT

    fun choices(trayAvailable: Boolean): List<Choice> =
        if (trayAvailable) {
            listOf(Choice.HIDE_TO_TRAY, Choice.CANCEL_AND_EXIT, Choice.STAY)
        } else {
            listOf(Choice.CANCEL_AND_EXIT, Choice.STAY)
        }
}
