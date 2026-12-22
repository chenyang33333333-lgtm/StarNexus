package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.domain.system.DownloadOrchestrator
import zed.rainxch.core.data.services.external.SetupHistory
import zed.rainxch.core.data.services.external.BoundVersion
import zed.rainxch.core.domain.system.Installer
import zed.rainxch.core.domain.repository.InstalledAppsRepository
import zed.rainxch.githubstore.core.presentation.res.zentra_history_restore
import zed.rainxch.githubstore.core.presentation.res.zentra_history_notice
import zed.rainxch.githubstore.core.presentation.res.zentra_history_blocked
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.core.domain.system.OrchestratedDownload
import zed.rainxch.githubstore.core.presentation.res.Res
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
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Window
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import javax.swing.JButton
import javax.swing.JDialog
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.ListSelectionModel
import javax.swing.Timer

internal class SetupQueueDialog(
    private val owner: Window,
    private val scope: CoroutineScope,
) {
    private var active: JDialog? = null
    private val busy = mutableSetOf<String>()

    suspend fun show() {
        active?.takeIf { it.isDisplayable }?.let {
            it.toFront()
            return
        }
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
        val dialog = JDialog(owner, title)
        val list = JList<String>().apply { selectionMode = ListSelectionModel.SINGLE_SELECTION }
        val primary = JButton()
        val clear = JButton(getString(Res.string.zentra_queue_clear))
        var rows = emptyList<OrchestratedDownload>()

        fun selected() = rows.getOrNull(list.selectedIndex)

        fun buttons() {
            val item = selected()
            val available = item != null && item.id !in busy
            primary.text = actions[item?.stage] ?: actions.getValue(DownloadStage.AwaitingInstall)
            primary.isEnabled = available && item.stage in actions.keys
            clear.isEnabled = available && item.stage in setOf(
                DownloadStage.Paused, DownloadStage.Failed, DownloadStage.Completed,
                DownloadStage.Cancelled, DownloadStage.AwaitingInstall,
            )
        }

        fun refresh() {
            val next = queue.downloads.value.values.filter { it.requireReviewedAsset }
            if (next != rows || list.model.size == 0) {
                val key = selected()?.packageName
                rows = next
                list.setListData(rows.map { item ->
                    val percent = item.progressPercent?.let { "  $it%" }.orEmpty()
                    item.packageName + "    " + item.releaseTag + "    " + labels[item.stage] + percent + "    " + item.assetName
                }.ifEmpty { listOf(empty) }.toTypedArray())
                list.selectedIndex = rows.indexOfFirst { it.packageName == key }
            }
            buttons()
        }

        fun runAction(remove: Boolean) {
            val item = selected() ?: return
            if (remove && JOptionPane.showConfirmDialog(dialog, warning, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
            if (!busy.add(item.id)) return
            buttons()
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val key = item.packageName
                        val current = queue.downloads.value[key]
                        check(current?.id == item.id && current.stage == item.stage)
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
                    if (dialog.isDisplayable) JOptionPane.showMessageDialog(dialog, error)
                } finally {
                    busy.remove(item.id)
                    if (dialog.isDisplayable) refresh()
                }
            }
        }

        list.addListSelectionListener { buttons() }
        primary.addActionListener { runAction(false) }
        clear.addActionListener { runAction(true) }
        val restore = JButton(getString(Res.string.zentra_history_restore))
        restore.addActionListener {
            restore.isEnabled = false
            scope.launch {
                try {
                    val tasks = withContext(Dispatchers.IO) { SetupHistory().read().reversed() }
                    if (tasks.isEmpty()) {
                        JOptionPane.showMessageDialog(dialog, empty)
                        return@launch
                    }
                    val picker = JList(tasks.map { it.packageName + "    " + it.releaseTag + "    " + it.asset.name }.toTypedArray())
                    val content = arrayOf(getString(Res.string.zentra_history_notice), JScrollPane(picker))
                    if (JOptionPane.showConfirmDialog(dialog, content, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                        return@launch
                    }
                    val failed = mutableListOf<String>()
                    for (index in picker.selectedIndices) {
                        if (!dialog.isDisplayable) break
                        val spec = tasks[index]
                        val ok = withContext(Dispatchers.IO) {
                            val koin = GlobalContext.get()
                            !BoundVersion.alreadyBound(spec.packageName) &&
                                koin.get<Installer>().isAssetInstallable(spec.asset.name) &&
                                koin.get<InstalledAppsRepository>().getAppsByRepoId(requireNotNull(spec.repoId)).isEmpty() &&
                                queue.restoreReviewed(spec)
                        }
                        if (!ok) failed.add(spec.packageName)
                    }
                    if (failed.isNotEmpty() && dialog.isDisplayable) {
                        val message = getString(Res.string.zentra_history_blocked)
                        JOptionPane.showMessageDialog(dialog, arrayOf(message, JScrollPane(JList(failed.toTypedArray()))))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (dialog.isDisplayable) JOptionPane.showMessageDialog(dialog, error)
                } finally {
                    restore.isEnabled = true
                }
            }
        }
        val controls = JPanel().apply {
            add(restore)
            add(primary)
            add(clear)
        }
        val timer = Timer(400) { refresh() }
        dialog.apply {
            defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
            add(JScrollPane(list).apply { preferredSize = Dimension(810, 330) })
            add(controls, BorderLayout.SOUTH)
            addWindowListener(object : WindowAdapter() {
                override fun windowClosed(e: WindowEvent) {
                    timer.stop()
                    if (active === dialog) active = null
                }
            })
            pack()
            setLocationRelativeTo(owner)
        }
        active = dialog
        refresh()
        dialog.isVisible = true
        timer.start()
    }
}
