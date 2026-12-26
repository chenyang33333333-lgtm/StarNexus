package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MAX_ROWS = 20

class UpdateBatch(selected: List<WindowsUpdates.Result>) {
    private enum class Flow { CONTINUE, STOP }

    enum class State { WAITING, BLOCKED, SKIPPED, RETRY, BACKED_UP, DOWNLOADED, INSTALLED, VERIFY, RESTART, BUSY }
    enum class Choice { CONTINUE, SKIP, STOP }

    val rows = selected.toList()
    private val states = MutableList(rows.size) { State.WAITING }
    val results get() = states.toList()

    init {
        require(rows.size in 1..MAX_ROWS && rows.distinctBy { it.source.identity }.size == rows.size)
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
            if (step(index, allowed, choose, process) == Flow.STOP) return
        }
    }

    private suspend fun step(
        index: Int,
        allowed: suspend (WindowsUpdates.Result) -> Boolean,
        choose: suspend (Int) -> Choice,
        process: suspend (WindowsUpdates.Result) -> State,
    ): Flow {
        val row = rows[index]
        if (row.local != null && ManagedDownload.supported(row) && allowed(row)) {
            return decide(index, choose(index), row, process)
        }
        states[index] = State.BLOCKED
        return Flow.CONTINUE
    }

    private suspend fun decide(
        index: Int,
        choice: Choice,
        row: WindowsUpdates.Result,
        process: suspend (WindowsUpdates.Result) -> State,
    ): Flow =
        when (choice) {
            Choice.STOP -> Flow.STOP
            Choice.SKIP -> {
                states[index] = State.SKIPPED
                Flow.CONTINUE
            }
            Choice.CONTINUE -> apply(index, row, process)
        }

    private suspend fun apply(
        index: Int,
        row: WindowsUpdates.Result,
        process: suspend (WindowsUpdates.Result) -> State,
    ): Flow {
        states[index] =
            try {
                process(row)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                State.VERIFY
            }
        val halting = states[index] == State.RESTART || states[index] == State.BUSY
        return if (halting) Flow.STOP else Flow.CONTINUE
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
