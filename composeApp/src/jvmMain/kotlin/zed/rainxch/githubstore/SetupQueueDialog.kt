package zed.rainxch.githubstore

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import zed.rainxch.githubstore.core.presentation.res.close
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.domain.system.DownloadOrchestrator
import zed.rainxch.core.data.services.external.SetupHistory
import zed.rainxch.core.data.services.external.SetupCheck
import zed.rainxch.core.data.services.external.BoundVersion
import zed.rainxch.core.domain.system.Installer
import zed.rainxch.core.domain.repository.InstalledAppsRepository
import zed.rainxch.githubstore.core.presentation.res.zentra_history_restore
import zed.rainxch.githubstore.core.presentation.res.zentra_history_notice
import zed.rainxch.githubstore.core.presentation.res.zentra_history_blocked
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.core.domain.system.OrchestratedDownload
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.sn_queue_storage
import zed.rainxch.githubstore.core.presentation.res.sn_queue_conflict
import zed.rainxch.githubstore.core.presentation.res.sn_queue_integrity
import zed.rainxch.githubstore.core.presentation.res.sn_queue_retry
import zed.rainxch.githubstore.core.presentation.res.sn_queue_approval
import zed.rainxch.githubstore.core.presentation.res.sn_exe_open
import zed.rainxch.githubstore.core.presentation.res.sn_exe_pending
import zed.rainxch.core.domain.system.needsWindowsOpen
import zed.rainxch.githubstore.core.presentation.res.pause
import zed.rainxch.githubstore.core.presentation.res.resume
import zed.rainxch.githubstore.core.presentation.res.retry
import zed.rainxch.githubstore.core.presentation.res.install
import zed.rainxch.githubstore.core.presentation.res.ready_to_install
import zed.rainxch.githubstore.core.presentation.res.installing
import zed.rainxch.githubstore.core.presentation.res.downloading
import zed.rainxch.githubstore.core.presentation.res.paused
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_title
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_waiting
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_handoff
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_cancelled
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_remove
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_clear
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_error

internal class SetupQueueDialog {
    private val gate = Mutex()

    suspend fun show(taskId: String? = null) {
        if (!gate.tryLock()) return
        try {
            showQueue(taskId)
        } finally {
            gate.unlock()
        }
    }

    private suspend fun showQueue(taskId: String?) {
        val queue = GlobalContext.get().get<DownloadOrchestrator>()
        val title = getString(Res.string.zentra_queue_title)
        val empty = getString(Res.string.zentra_queue_empty)
        val warning = getString(Res.string.zentra_queue_remove)
        val error = getString(Res.string.zentra_queue_error)
        val labels = mapOf(
            DownloadStage.Queued to getString(Res.string.zentra_queue_waiting),
            DownloadStage.Downloading to getString(Res.string.downloading),
            DownloadStage.Paused to getString(Res.string.paused),
            DownloadStage.Installing to getString(Res.string.installing),
            DownloadStage.AwaitingInstall to getString(Res.string.ready_to_install),
            DownloadStage.Completed to getString(Res.string.zentra_queue_handoff),
            DownloadStage.Failed to getString(Res.string.zentra_queue_failed),
            DownloadStage.Cancelled to getString(Res.string.zentra_queue_cancelled),
        )
        val actions = mapOf(
            DownloadStage.Queued to getString(Res.string.pause),
            DownloadStage.Downloading to getString(Res.string.pause),
            DownloadStage.Paused to getString(Res.string.resume),
            DownloadStage.Failed to getString(Res.string.retry),
            DownloadStage.AwaitingInstall to getString(Res.string.install),
        )
        val cancel = getString(Res.string.win_cancel)
        val clear = getString(Res.string.zentra_queue_clear)
        val restore = getString(Res.string.zentra_history_restore)
        val footer = listOf(getString(Res.string.close), restore)
        val scroll = androidx.compose.foundation.lazy.LazyListState()
        while (true) {
            var target: OrchestratedDownload? = null
            val choice = ToolSheets.interactive(title, footer) { finish ->
                val downloads by queue.downloads.collectAsState()
                val rows = downloads.values.filter { it.requireReviewedAsset && (taskId == null || it.id == taskId) }
                QueueRows(rows, scroll, labels, actions, empty, clear) { item, remove ->
                    if (target == null) {
                        target = item
                        finish(if (remove) 3 else 2)
                    }
                }
            }
            if (choice == 0) return
            try {
                if (choice == 1) {
                    restoreHistory(queue, title, cancel, restore, empty)
                    continue
                }
                val item = target ?: continue
                val remove = choice == 3
                if (remove && ToolSheets.show(title, listOf(cancel, clear)) {
                        ToolNote(warning)
                        ToolPreview(item.packageName + " · " + item.releaseTag + "\n" + item.assetName)
                    } != 1
                ) continue
                // 先释放队列弹层，再进入安装复查，避免两个弹层互相等待。
                withContext(Dispatchers.IO) {
                    val key = item.packageName
                    val current = queue.downloads.value[key]
                    check(current?.id == item.id && current.stage == item.stage && current.requireReviewedAsset)
                    check(if (remove) item.stage in removableStages else item.stage in actions)
                    if (!remove && item.stage in setOf(DownloadStage.Paused, DownloadStage.Failed, DownloadStage.AwaitingInstall)) {
                        check(!BoundVersion.alreadyBound(key))
                    }
                    when {
                        remove -> {
                            SetupHistory().forget(key)
                            if (item.stage == DownloadStage.AwaitingInstall) queue.cancel(key) else queue.dismiss(key)
                        }
                        item.stage == DownloadStage.Paused -> queue.resume(key)
                        item.stage == DownloadStage.Failed -> queue.retry(key)
                        item.stage == DownloadStage.AwaitingInstall -> queue.installPending(key)
                        item.stage == DownloadStage.Queued || item.stage == DownloadStage.Downloading -> queue.cancel(key)
                        else -> Unit
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ToolSheets.notice(error, title)
            }
        }
    }

    private suspend fun restoreHistory(queue: DownloadOrchestrator, title: String, cancel: String, restore: String, empty: String) {
        val tasks = withContext(Dispatchers.IO) { SetupHistory().read().reversed() }
        if (tasks.isEmpty()) {
            ToolSheets.notice(empty, title)
            return
        }
        val notice = getString(Res.string.zentra_history_notice)
        val labels = tasks.map { it.packageName + " · " + it.releaseTag + "\n" + it.asset.name }
        var selected by mutableStateOf(emptySet<Int>())
        val choice = ToolSheets.show(title, listOf(cancel, restore), { it != 1 || selected.isNotEmpty() }) {
            ToolNote(notice)
            ToolResults(labels, selected) { index ->
                selected = if (index in selected) selected - index else selected + index
            }
        }
        if (choice != 1) return
        val failed = mutableListOf<String>()
        for (index in selected.sorted()) {
            val spec = tasks[index]
            val ok = try {
                withContext(Dispatchers.IO) {
                    val koin = GlobalContext.get()
                    val installer = koin.get<Installer>()
                    SetupCheck.canRestoreInstaller(spec.asset, installer.detectSystemArchitecture()) &&
                        !BoundVersion.alreadyBound(spec.packageName) &&
                        installer.isAssetInstallable(spec.asset.name) &&
                        koin.get<InstalledAppsRepository>().getAppsByRepoId(requireNotNull(spec.repoId)).isEmpty() &&
                        queue.restoreReviewed(spec)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (!ok) failed.add(spec.packageName)
        }
        if (failed.isNotEmpty()) {
            val message = getString(Res.string.zentra_history_blocked)
            ToolSheets.notice(message + "\n" + failed.joinToString("\n"), title)
        }
    }
}

private val removableStages = setOf(
    DownloadStage.Paused, DownloadStage.Failed, DownloadStage.Completed,
    DownloadStage.Cancelled, DownloadStage.AwaitingInstall,
)

@Composable
internal fun QueueRows(
    rows: List<OrchestratedDownload>,
    scroll: androidx.compose.foundation.lazy.LazyListState,
    labels: Map<DownloadStage, String>,
    actions: Map<DownloadStage, String>,
    empty: String,
    clear: String,
    choose: (OrchestratedDownload, Boolean) -> Unit,
) {
    if (rows.isEmpty()) {
        ToolNote(empty)
    } else {
        ToolList(390.dp, 8.dp, scroll) {
            items(rows, key = { it.id }) { item ->
                val action = if (item.needsWindowsOpen) {
                    org.jetbrains.compose.resources.stringResource(Res.string.sn_exe_open)
                } else actions[item.stage]
                val removable = item.stage in removableStages
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.packageName + " · " + item.releaseTag, style = MaterialTheme.typography.titleSmall)
                        Text(item.assetName, style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val percent = item.progressPercent?.coerceIn(0, 100)
                        val active = item.stage == DownloadStage.Downloading || item.stage == DownloadStage.Paused
                        Text(
                            if (item.needsWindowsOpen) org.jetbrains.compose.resources.stringResource(Res.string.sn_exe_pending)
                            else labels.getValue(item.stage) + if (active && percent != null) "  $percent%" else "",
                            color = if (item.stage == DownloadStage.Failed) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (item.stage == DownloadStage.Failed) {
                            // 只显示本地化处理建议，避免直接暴露异常中的地址、凭据或本机路径。
                            val reason = item.errorMessage.orEmpty()
                            val hint = when {
                                reason.contains("同名文件") || reason.startsWith("目标文件已存在") -> Res.string.sn_queue_conflict
                                reason.contains("磁盘") || reason.contains("目录") || reason.contains("不可写") -> Res.string.sn_queue_storage
                                reason.startsWith("Checksum mismatch") || reason.startsWith("下载大小") ||
                                    reason.startsWith("下载内容超出") || reason == "Reviewed release unavailable" -> Res.string.sn_queue_integrity
                                reason == "Windows package not approved" -> Res.string.sn_queue_approval
                                else -> Res.string.sn_queue_retry
                            }
                            ToolNote(org.jetbrains.compose.resources.stringResource(hint))
                        }
                        if (active && percent != null) {
                            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                        } else if (item.stage == DownloadStage.Downloading || item.stage == DownloadStage.Installing) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (removable || action != null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (removable) TextButton(onClick = {
                                    choose(item, true)
                                }) { Text(clear) }
                                if (action != null) Button(onClick = {
                                    choose(item, false)
                                }) { Text(action) }
                            }
                        }
                    }
                }
            }
        }
    }
}
