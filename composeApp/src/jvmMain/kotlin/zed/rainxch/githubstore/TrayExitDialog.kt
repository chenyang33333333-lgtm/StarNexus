package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.domain.system.TrayExitPolicy
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.close_tasks_background
import zed.rainxch.githubstore.core.presentation.res.close_tasks_exit
import zed.rainxch.githubstore.core.presentation.res.close_tasks_message
import zed.rainxch.githubstore.core.presentation.res.close_tasks_stay
import zed.rainxch.githubstore.core.presentation.res.close_tasks_title
import java.awt.Window
import javax.swing.JOptionPane

internal suspend fun confirmTrayExit(
    owner: Window?,
    tasks: TrayExitPolicy.Tasks,
    trayAvailable: Boolean,
): TrayExitPolicy.Choice =
    withContext(Dispatchers.Main) {
        val choices = TrayExitPolicy.choices(trayAvailable)
        val options =
            choices
                .map { choice ->
                    when (choice) {
                        TrayExitPolicy.Choice.HIDE_TO_TRAY -> getString(Res.string.close_tasks_background)
                        TrayExitPolicy.Choice.CANCEL_AND_EXIT -> getString(Res.string.close_tasks_exit)
                        TrayExitPolicy.Choice.STAY -> getString(Res.string.close_tasks_stay)
                    }
                }.toTypedArray()
        val picked =
            JOptionPane.showOptionDialog(
                owner,
                getString(Res.string.close_tasks_message, tasks.total),
                getString(Res.string.close_tasks_title),
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options.last(),
            )
        choices.getOrNull(picked) ?: TrayExitPolicy.Choice.STAY
    }
