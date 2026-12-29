package zed.rainxch.githubstore

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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
import zed.rainxch.githubstore.core.presentation.res.close_window_title
import zed.rainxch.githubstore.core.presentation.res.close_window_hint
import zed.rainxch.githubstore.core.presentation.res.close_remember
import zed.rainxch.githubstore.core.presentation.res.tray_minimize
import zed.rainxch.githubstore.core.presentation.res.close_exit

internal data class WindowDecision(val action: TrayExitPolicy.WindowAction, val remember: Boolean)

internal suspend fun chooseWindowAction(): WindowDecision? {
    var checked by mutableStateOf(false)
    val hint = getString(Res.string.close_window_hint)
    val label = getString(Res.string.close_remember)
    val answer = ToolSheets.interactive(
        title = getString(Res.string.close_window_title),
        actions = listOf(getString(Res.string.close_exit), getString(Res.string.tray_minimize)),
        dismiss = -1,
        maxWidth = 420.dp,
    ) {
        ToolNote(hint)
        RememberCloseChoice(label, checked) { checked = it }
    }
    return when (answer) {
        0 -> WindowDecision(TrayExitPolicy.WindowAction.EXIT, checked)
        1 -> WindowDecision(TrayExitPolicy.WindowAction.TRAY, checked)
        else -> null
    }
}

@androidx.compose.runtime.Composable
internal fun RememberCloseChoice(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, modifier = Modifier.padding(start = 10.dp))
    }
}

internal suspend fun confirmTrayExit(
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
        val picked = DesktopForms.options(
            getString(Res.string.close_tasks_message, tasks.total),
            getString(Res.string.close_tasks_title),
            options,
            cancelLast = true,
        )
        choices.getOrNull(picked) ?: TrayExitPolicy.Choice.STAY
    }
