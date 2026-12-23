package zed.rainxch.core.data.download

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

internal sealed interface SegmentedOutcome {
    data class Complete(
        val bytes: Long,
    ) : SegmentedOutcome

    data object Unsupported : SegmentedOutcome

    data object Gone : SegmentedOutcome

    data object Failed : SegmentedOutcome
}

internal object SegmentedTransfer {
    private const val BUFFER_BYTES = 64 * 1024
    private const val PROGRESS_TICK_MILLIS = 120L

    suspend fun fetch(
        client: OkHttpClient,
        total: Long,
        target: File,
        request: suspend (rangeHeader: String?) -> Request,
        register: (Call) -> Unit = {},
        unregister: (Call) -> Unit = {},
        progress: suspend (Long) -> Unit = {},
    ): SegmentedOutcome {
        val spans = SegmentedPlan.plan(total) ?: return SegmentedOutcome.Unsupported

        probe(client, total, request, register, unregister)?.let { return it }

        if (target.exists() && !target.delete()) return SegmentedOutcome.Unsupported
        target.parentFile?.mkdirs()

        val received = AtomicLong(0)
        val failure = AtomicReference<Throwable?>(null)
        val ticks = Channel<Long>(Channel.CONFLATED)
        var outcome: SegmentedOutcome = SegmentedOutcome.Failed
        try {
            supervisorScope {
                val segments =
                    spans.map { span ->
                        async(Dispatchers.IO) {
                            try {
                                downloadSegment(client, span, total, target, request, register, unregister, received, ticks)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Throwable) {
                                failure.compareAndSet(null, e)
                                throw e
                            }
                        }
                    }
                while (true) {
                    val problem = failure.get()
                    if (problem != null) {
                        segments.forEach { it.cancel() }
                        runCatching { segments.awaitAll() }
                        throw problem
                    }
                    if (segments.none { it.isActive }) break
                    val value = withTimeoutOrNull(PROGRESS_TICK_MILLIS) { ticks.receive() }
                    if (value != null) progress(value)
                }
                segments.awaitAll()
            }
            if (received.get() == total) {
                progress(total)
                outcome = SegmentedOutcome.Complete(total)
            }
        } catch (e: CancellationException) {
            target.delete()
            throw e
        } catch (_: SegmentFailed) {
            outcome = SegmentedOutcome.Failed
        } catch (_: IOException) {
            outcome = SegmentedOutcome.Failed
        } finally {
            ticks.close()
        }

        return if (outcome is SegmentedOutcome.Complete) {
            outcome
        } else {
            target.delete()
            SegmentedOutcome.Failed
        }
    }

    private suspend fun probe(
        client: OkHttpClient,
        total: Long,
        request: suspend (String?) -> Request,
        register: (Call) -> Unit,
        unregister: (Call) -> Unit,
    ): SegmentedOutcome? {
        val call = client.newCall(request(null).newBuilder().head().build())
        register(call)
        return try {
            call.execute().use { response ->
                when {
                    response.code == 404 || response.code == 410 -> {
                        SegmentedOutcome.Gone
                    }

                    !response.isSuccessful -> {
                        SegmentedOutcome.Unsupported
                    }

                    response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) != true -> {
                        SegmentedOutcome.Unsupported
                    }

                    response
                        .header("Content-Length")
                        ?.trim()
                        ?.toLongOrNull()
                        ?.let { it != total } == true -> {
                        SegmentedOutcome.Unsupported
                    }

                    else -> {
                        null
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            if (call.isCanceled()) throw CancellationException("segmented probe cancelled")
            SegmentedOutcome.Unsupported
        } finally {
            unregister(call)
        }
    }

    private suspend fun downloadSegment(
        client: OkHttpClient,
        span: SegmentedPlan.Span,
        total: Long,
        target: File,
        request: suspend (String?) -> Request,
        register: (Call) -> Unit,
        unregister: (Call) -> Unit,
        received: AtomicLong,
        ticks: Channel<Long>,
    ) {
        val call = client.newCall(request(span.header()))
        register(call)
        try {
            call.execute().use { response ->
                if (response.code != 206) throw SegmentFailed()
                val range = ContentRange.parse(response.header("Content-Range"))
                if (range?.start != span.start || range.total != total) throw SegmentFailed()
                var written = 0L
                RandomAccessFile(target, "rw").use { output ->
                    output.seek(span.start)
                    response.body.byteStream().use { input ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (written + read > span.length) throw SegmentFailed()
                            output.write(buffer, 0, read)
                            written += read
                            ticks.trySend(received.addAndGet(read.toLong()))
                        }
                    }
                }
                if (written != span.length) throw SegmentFailed()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (call.isCanceled()) throw e
            throw SegmentFailed()
        } finally {
            unregister(call)
        }
    }

    private class SegmentFailed : Exception()
}
