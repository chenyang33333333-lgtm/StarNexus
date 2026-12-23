package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class UpdateBatch(selected: List<WindowsUpdates.Result>) {
    enum class State { WAITING, BLOCKED, SKIPPED, RETRY, BACKED_UP, DOWNLOADED, INSTALLED, VERIFY, RESTART, BUSY }
    enum class Choice { CONTINUE, SKIP, STOP }

    val rows = selected.toList()
    private val states = MutableList(rows.size) { State.WAITING }
    val results get() = states.toList()

    init {
        require(rows.size in 1..20 && rows.distinctBy { it.source.identity }.size == rows.size)
        val ids = rows.mapNotNull { it.local?.id }
        require(ids.distinct().size == ids.size)
    }

    suspend fun run(
        indices: List<Int>,
        allowed: suspend (WindowsUpdates.Result) -> Boolean,
        choose: suspend (Int) -> Choice,
        process: suspend (WindowsUpdates.Result) -> State,
    ) {
        require(indices.isNotEmpty() && indices.distinct().size == indices.size)
        require(indices.all { it in rows.indices && states[it] in setOf(State.WAITING, State.RETRY) })
        require(states.none { it == State.RESTART || it == State.BUSY })
        for (index in indices) {
            currentCoroutineContext().ensureActive()
            val row = rows[index]
            if (row.local == null || !ManagedDownload.supported(row) || !allowed(row)) {
                states[index] = State.BLOCKED
                continue
            }
            when (choose(index)) {
                Choice.STOP -> return
                Choice.SKIP -> {
                    states[index] = State.SKIPPED
                    continue
                }
                Choice.CONTINUE -> Unit
            }
            states[index] = try {
                process(row)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                State.VERIFY
            }
            if (states[index] == State.RESTART || states[index] == State.BUSY) return
        }
    }

    companion object {
        fun installation(outcome: ManagedInstall.Outcome): State = when (outcome) {
            ManagedInstall.Outcome.INSTALLED -> State.INSTALLED
            ManagedInstall.Outcome.RESTART_REQUIRED, ManagedInstall.Outcome.RESTART_STARTED -> State.RESTART
            ManagedInstall.Outcome.BUSY -> State.BUSY
            ManagedInstall.Outcome.CANCELLED, ManagedInstall.Outcome.USER_EXIT -> State.DOWNLOADED
            else -> State.VERIFY
        }
    }
}
