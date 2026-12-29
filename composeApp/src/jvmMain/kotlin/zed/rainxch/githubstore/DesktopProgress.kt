package zed.rainxch.githubstore

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.presentation.components.overlays.KomiSheet
import zed.rainxch.core.presentation.components.overlays.KomiSheetPlacement
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel

internal class DesktopProgress(label: String, private val total: Int? = null, private val cancellable: Boolean = false) {
    var title by mutableStateOf(label)
    var value by mutableIntStateOf(0)
    var isIndeterminate by mutableStateOf(total == null)
    var isVisible: Boolean
        get() = this in visible
        set(show) {
            if (show && !isVisible) visible.add(this)
            if (!show) visible.remove(this)
        }

    fun dispose() { isVisible = false }

    companion object {
        private val visible = mutableStateListOf<DesktopProgress>()

        @Composable
        fun Host() {
            val task = visible.lastOrNull() ?: return
            key(task) {
                KomiSheet(
                    title = task.title,
                    placement = KomiSheetPlacement.Center,
                    maxWidth = 620.dp,
                    onDismiss = { if (task.cancellable) task.dispose() },
                ) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val total = task.total
                        if (task.isIndeterminate || total == null || total <= 0) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            ToolNote("${task.value} / $total")
                            LinearProgressIndicator(
                                progress = { (task.value.toFloat() / total).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (task.cancellable) {
                            TextButton(onClick = { task.dispose() }) { Text(stringResource(Res.string.win_cancel)) }
                        }
                    }
                }
            }
        }
    }
}
