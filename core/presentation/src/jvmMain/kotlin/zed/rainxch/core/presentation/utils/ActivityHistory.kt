package zed.rainxch.core.presentation.utils

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import zed.rainxch.core.domain.system.DownloadStage

class ActivityHistory {
    data class Entry(val id: Long, val title: String, val message: String, val failed: Boolean, val time: Long, val taskId: String? = null)

    private var sequence = 0L
    private var seen by mutableStateOf(0L)
    var entries by mutableStateOf(emptyList<Entry>())
        private set
    val unread get() = entries.count { it.id > seen }

    fun post(title: String, message: String, failed: Boolean = false, taskId: String? = null) {
        val entry = Entry(++sequence, title, message, failed, System.currentTimeMillis(), taskId)
        entries = listOf(entry) + entries.take(99)
    }

    fun read() { seen = sequence }

    fun clear() {
        entries = emptyList()
        read()
    }

    private var previous: Map<String, DownloadStage>? = null

    fun changes(current: Map<String, DownloadStage>): Set<String> {
        val last = previous
        previous = current.toMap()
        if (last == null) return emptySet()
        return current.filter { (id, stage) ->
            last[id] != stage && when (stage) {
                DownloadStage.Completed, DownloadStage.Failed, DownloadStage.AwaitingInstall -> true
                else -> false
            }
        }.keys
    }
}
