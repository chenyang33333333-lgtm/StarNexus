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
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.InputStream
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
    private const val HTTP_NOT_FOUND = 404
    private const val HTTP_GONE = 410
    private const val HTTP_PARTIAL_CONTENT = 206

    suspend fun fetch(
        client: OkHttpClient,
        total: Long,
        target: File,
        request: suspend (rangeHeader: String?) -> Request,
        register: (Call) -> Unit = {},
        unregister: (Call) -> Unit = {},
        progress: suspend (Long) -> Unit = {},
    ): SegmentedOutcome {
        val transfer =
            Transfer(
                client = client,
                total = total,
                target = target,
                request = request,
                register = register,
                unregister = unregister,
            )
        val outcome = SegmentedPlan.plan(total)?.let { spans -> transfer.probe() ?: transfer.run(spans, progress) }
        return outcome ?: SegmentedOutcome.Unsupported
    }

    private class Transfer(
        val client: OkHttpClient,
        val total: Long,
        val target: File,
        val request: suspend (String?) -> Request,
        val register: (Call) -> Unit,
        val unregister: (Call) -> Unit,
    ) {
        suspend fun run(
            spans: List<SegmentedPlan.Span>,
            progress: suspend (Long) -> Unit,
        ): SegmentedOutcome {
            if (target.exists() && !target.delete()) return SegmentedOutcome.Unsupported
            target.parentFile?.mkdirs()
            val received = AtomicLong(0)
            val failure = AtomicReference<Throwable?>(null)
            val ticks = Channel<Long>(Channel.CONFLATED)
            val outcome =
                try {
                    collect(spans, failure, received, ticks, progress)
                    if (received.get() == total) {
                        progress(total)
                        SegmentedOutcome.Complete(total)
                    } else {
                        SegmentedOutcome.Failed
                    }
                } catch (e: CancellationException) {
                    target.delete()
                    throw e
                } catch (_: SegmentFailed) {
                    SegmentedOutcome.Failed
                } catch (_: IOException) {
                    SegmentedOutcome.Failed
                } finally {
                    ticks.close()
                }
            return if (outcome is SegmentedOutcome.Complete) outcome else failed()
        }

        private fun failed(): SegmentedOutcome.Failed {
            target.delete()
            return SegmentedOutcome.Failed
        }

        private suspend fun collect(
            spans: List<SegmentedPlan.Span>,
            failure: AtomicReference<Throwable?>,
            received: AtomicLong,
            ticks: Channel<Long>,
            progress: suspend (Long) -> Unit,
        ) {
            supervisorScope {
                val segments =
                    spans.map { span ->
                        async(Dispatchers.IO) { downloadGuarded(span, failure, received, ticks) }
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
        }

        private suspend fun downloadGuarded(
            span: SegmentedPlan.Span,
            failure: AtomicReference<Throwable?>,
            received: AtomicLong,
            ticks: Channel<Long>,
        ) {
            try {
                downloadSegment(span, received, ticks)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure.compareAndSet(null, e)
                throw e
            }
        }

        suspend fun probe(): SegmentedOutcome? {
            val call = client.newCall(request(null).newBuilder().head().build())
            register(call)
            return try {
                call.execute().use { response -> probeOutcome(response) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                if (call.isCanceled()) throw CancellationException("segmented probe cancelled")
                SegmentedOutcome.Unsupported
            } finally {
                unregister(call)
            }
        }

        private fun probeOutcome(response: Response): SegmentedOutcome? =
            when {
                response.code == HTTP_NOT_FOUND || response.code == HTTP_GONE -> SegmentedOutcome.Gone
                !response.isSuccessful -> SegmentedOutcome.Unsupported
                response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) != true -> SegmentedOutcome.Unsupported
                response
                    .header("Content-Length")
                    ?.trim()
                    ?.toLongOrNull()
                    ?.let { it != total } == true -> SegmentedOutcome.Unsupported
                else -> null
            }

        private suspend fun downloadSegment(
            span: SegmentedPlan.Span,
            received: AtomicLong,
            ticks: Channel<Long>,
        ) {
            val call = client.newCall(request(span.header()))
            register(call)
            try {
                call.execute().use { response -> write(response, span, received, ticks) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                throw if (call.isCanceled()) e else SegmentFailed()
            } finally {
                unregister(call)
            }
        }

        private fun write(
            response: Response,
            span: SegmentedPlan.Span,
            received: AtomicLong,
            ticks: Channel<Long>,
        ) {
            if (response.code != HTTP_PARTIAL_CONTENT) throw SegmentFailed()
            val range = ContentRange.parse(response.header("Content-Range"))
            if (range?.start != span.start || range.total != total) throw SegmentFailed()
            RandomAccessFile(target, "rw").use { output ->
                output.seek(span.start)
                response.body.byteStream().use { input -> copy(input, output, span, received, ticks) }
            }
        }

        private fun copy(
            input: InputStream,
            output: RandomAccessFile,
            span: SegmentedPlan.Span,
            received: AtomicLong,
            ticks: Channel<Long>,
        ) {
            var written = 0L
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (written + read > span.length) throw SegmentFailed()
                output.write(buffer, 0, read)
                written += read
                ticks.trySend(received.addAndGet(read.toLong()))
            }
            if (written != span.length) throw SegmentFailed()
        }
    }

    private class SegmentFailed : Exception()
}
