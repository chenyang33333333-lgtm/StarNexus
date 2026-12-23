package zed.rainxch.core.data.services.external

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.UpdateBatch.Choice
import zed.rainxch.core.data.services.external.UpdateBatch.State
import zed.rainxch.core.domain.model.account.github.GithubAsset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UpdateBatchTest {
    private val rows = (1..3).map { id ->
        val source = requireNotNull(WindowsSource.parse("github:org/tool$id"))
        val app = WindowsInventory(id.toString(), "Tool", "1.0", "Example")
        val asset = GithubAsset(
            1, "tool.exe", "", 3, "https://github.com/org/tool$id/releases/download/2.0/tool.exe", digest = "a".repeat(64),
        )
        WindowsUpdates.Result(source, app, SetupCheck(SetupCheck.State.INSTALLER, "2.0", asset, 2, 3), BoundVersion.UPDATE)
    }

    @Test
    fun retryDoesNotRepeatCompletedRows() = runBlocking {
        val batch = UpdateBatch(rows)
        val calls = mutableListOf<String>()
        batch.run(listOf(0, 1, 2), { true }, { Choice.CONTINUE }) {
            calls.add(it.source.identifier)
            if (it == rows[1]) State.RETRY else State.INSTALLED
        }
        assertEquals(listOf(State.INSTALLED, State.RETRY, State.INSTALLED), batch.results)
        assertFailsWith<IllegalArgumentException> {
            batch.run(listOf(0, 1), { true }, { Choice.CONTINUE }) { error("unexpected") }
        }
        batch.run(listOf(1), { true }, { Choice.CONTINUE }) {
            calls.add(it.source.identifier)
            State.DOWNLOADED
        }
        assertEquals(listOf("org/tool1", "org/tool2", "org/tool3", "org/tool2"), calls)
        assertEquals(State.DOWNLOADED, batch.results[1])
    }

    @Test
    fun respectsSkipStopAndFreshEligibility() = runBlocking {
        val batch = UpdateBatch(rows)
        batch.run(listOf(0, 1, 2), { it != rows.first() }, { if (it == 1) Choice.SKIP else Choice.STOP }) {
            error("unexpected")
        }
        assertEquals(listOf(State.BLOCKED, State.SKIPPED, State.WAITING), batch.results)
        batch.run(listOf(2), { true }, { Choice.CONTINUE }) { State.VERIFY }
        assertEquals(State.VERIFY, batch.results.last())
    }

    @Test
    fun pausesForRestartAndRejectsDuplicateRequests() = runBlocking {
        assertFailsWith<IllegalArgumentException> { UpdateBatch(rows + rows.first()) }
        for (state in listOf(State.RESTART, State.BUSY)) {
            val batch = UpdateBatch(rows)
            batch.run(listOf(0, 1, 2), { true }, { Choice.CONTINUE }) { state }
            assertEquals(listOf(state, State.WAITING, State.WAITING), batch.results)
            assertFailsWith<IllegalArgumentException> {
                batch.run(listOf(1), { true }, { Choice.CONTINUE }) { error("unexpected") }
            }
        }
    }

    @Test
    fun propagatesCancellationAndDoesNotRetryUncertainInstallation() = runBlocking {
        val batch = UpdateBatch(rows)
        assertFailsWith<CancellationException> {
            batch.run(listOf(0, 1, 2), { true }, { Choice.CONTINUE }) {
                if (it == rows.first()) error("unverified")
                throw CancellationException()
            }
        }
        assertEquals(listOf(State.VERIFY, State.WAITING, State.WAITING), batch.results)
        assertEquals(State.VERIFY, UpdateBatch.installation(ManagedInstall.Outcome.FAILED))
        assertEquals(State.RESTART, UpdateBatch.installation(ManagedInstall.Outcome.RESTART_REQUIRED))
    }
}
