package zed.rainxch.githubstore

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.core.domain.system.OrchestratedDownload
import zed.rainxch.core.presentation.utils.ActivityHistory
import zed.rainxch.githubstore.core.presentation.res.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal object DesktopInbox {
    val history = ActivityHistory()
    private var live by mutableStateOf(emptyList<OrchestratedDownload>())
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

    suspend fun update(tasks: Collection<OrchestratedDownload>) {
        live = tasks.filter { it.stage in setOf(DownloadStage.Queued, DownloadStage.Downloading, DownloadStage.Installing, DownloadStage.Paused) }
        val changed = history.changes(tasks.associate { it.id to it.stage })
        for (task in tasks.filter { it.id in changed }) {
            val message = when (task.stage) {
                DownloadStage.Failed -> Res.string.zentra_queue_failed
                DownloadStage.AwaitingInstall -> Res.string.ready_to_install
                DownloadStage.Completed -> if (task.requireReviewedAsset) Res.string.zentra_queue_handoff else Res.string.sn_finished
                else -> continue
            }
            history.post(task.displayAppName.ifBlank { task.packageName }, getString(message), task.stage == DownloadStage.Failed)
        }
    }

    suspend fun open(queue: suspend () -> Unit) {
        val buttons = listOf(getString(Res.string.close), getString(Res.string.zentra_queue_title))
        val choice = ToolSheets.show(getString(Res.string.sn_inbox), buttons) {
            val entries = history.entries
            LaunchedEffect(entries.firstOrNull()?.id) { history.read() }
            if (entries.isEmpty() && live.isEmpty()) ToolNote(stringResource(Res.string.sn_empty_inbox))
            if (entries.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.sn_recent), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { history.clear() }) { Text(stringResource(Res.string.sn_clear_inbox)) }
                }
            }
            ToolList(390.dp, 8.dp) {
                items(live) { task ->
                    val label = when (task.stage) {
                        DownloadStage.Queued -> Res.string.zentra_queue_waiting
                        DownloadStage.Paused -> Res.string.paused
                        DownloadStage.Installing -> Res.string.installing
                        else -> Res.string.downloading
                    }
                    Text(task.displayAppName + " · " + stringResource(label) + (task.progressPercent?.let { "  $it%" } ?: ""))
                }
                items(entries, key = { it.id }) { entry ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(clock.format(Instant.ofEpochMilli(entry.time)) + "  " + entry.title, style = MaterialTheme.typography.labelLarge)
                            if (entry.failed) Text(stringResource(Res.string.sn_attention), color = MaterialTheme.colorScheme.error)
                            Text(entry.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        if (choice == 1) queue()
    }

    @Composable
    fun Toast(open: () -> Unit) {
        val entry = history.entries.firstOrNull() ?: return
        if (history.unread == 0 || System.currentTimeMillis() - entry.time > 5000) return
        var visible by remember(entry.id) { mutableStateOf(true) }
        LaunchedEffect(entry.id) {
            delay((entry.time + 5000 - System.currentTimeMillis()).coerceIn(0L, 5000L))
            visible = false
        }
        if (visible) {
            Box(Modifier.fillMaxSize().zIndex(10f).padding(16.dp), contentAlignment = Alignment.TopEnd) {
                Surface(
                    onClick = open,
                    modifier = Modifier.widthIn(max = 340.dp),
                    shape = MaterialTheme.shapes.large,
                    color = if (entry.failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 6.dp,
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(entry.message, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                    }
                }
            }
        }
    }
}
