package zed.rainxch.core.data.download

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SegmentedTransferTest {
    private val body = ByteArray(9 * 1024 * 1024) { (it * 31 and 0xFF).toByte() }

    @Test
    fun smallBodiesAreLeftToTheSingleStream() {
        assertNull(SegmentedPlan.plan(SegmentedPlan.MIN_TOTAL_BYTES - 1))
        assertNull(SegmentedPlan.plan(0))
    }

    @Test
    fun thePlanCoversEveryByteExactlyOnce() {
        val spans = requireNotNull(SegmentedPlan.plan(body.size.toLong()))
        assertEquals(SegmentedPlan.MAX_SEGMENTS, spans.size)
        assertEquals(0L, spans.first().start)
        assertEquals(body.size - 1L, spans.last().endInclusive)
        assertEquals(body.size.toLong(), spans.sumOf { it.length })
        spans.zipWithNext().forEach { (left, right) ->
            assertEquals(left.endInclusive + 1, right.start)
        }
    }

    @Test
    fun everySpanIsFetchedInParallelAndMergedIntoTheWholeAsset() =
        runBlocking {
            withServer(Mode.HONOUR_RANGE) { server ->
                val target = tempFile()
                val outcome = transfer(server, target)

                assertTrue(outcome is SegmentedOutcome.Complete, "expected a completed transfer, got $outcome")
                assertContentEquals(body, target.readBytes())
                assertEquals(SegmentedPlan.MAX_SEGMENTS, server.ranges.size, "one request per span")
                assertTrue(server.ranges.none { it == null }, "every span must ask for an explicit range")
            }
        }

    @Test
    fun aServerWithoutRangeSupportLeavesNothingBehind() =
        runBlocking {
            withServer(Mode.IGNORE_RANGE) { server ->
                val target = tempFile()
                val outcome = transfer(server, target)

                assertEquals(SegmentedOutcome.Unsupported, outcome)
                assertFalse(target.exists(), "the fallback owns the destination, so the probe must not leave a file")
            }
        }

    @Test
    fun aSpanAnsweredForAnotherOffsetFailsInsteadOfSplicing() =
        runBlocking {
            withServer(Mode.ANSWER_FOR_ZERO) { server ->
                val target = tempFile()
                val outcome = transfer(server, target)

                assertEquals(SegmentedOutcome.Failed, outcome)
                assertFalse(target.exists(), "a partial merge must never be published as the asset")
            }
        }

    @Test
    fun aGoneAssetIsReportedSeparatelyFromAnUnsupportedOne() =
        runBlocking {
            withServer(Mode.GONE) { server ->
                val target = tempFile()
                assertEquals(SegmentedOutcome.Gone, transfer(server, target))
                assertFalse(target.exists())
            }
        }

    @Test
    fun aStaleSegmentFileIsRecognisedAsAPartial() {
        assertTrue(PartialNaming.isPartFile(PartialNaming.segment("tool.exe")))
        assertEquals("tool.exe", PartialNaming.assetNameOfPart(PartialNaming.segment("tool.exe")))
    }

    private suspend fun transfer(
        server: RangeServer,
        target: File,
    ): SegmentedOutcome =
        SegmentedTransfer.fetch(
            client = OkHttpClient(),
            total = body.size.toLong(),
            target = target,
            request = { range ->
                val builder = Request.Builder().url(server.url)
                if (range != null) builder.header("Range", range)
                builder.build()
            },
        )

    private enum class Mode { HONOUR_RANGE, IGNORE_RANGE, ANSWER_FOR_ZERO, GONE }

    private class RangeServer(
        private val body: ByteArray,
        private val mode: Mode,
    ) {
        private val pool = Executors.newFixedThreadPool(6)
        private val server =
            HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
                executor = pool
                createContext("/asset.exe") { exchange -> respond(exchange) }
            }
        private val log = Collections.synchronizedList(mutableListOf<String?>())

        val url: String get() = "http://127.0.0.1:${server.address.port}/asset.exe"

        val ranges: List<String?> get() = log.toList()

        fun start() = server.start()

        fun stop() {
            server.stop(0)
            pool.shutdownNow()
        }

        private fun respond(exchange: HttpExchange) {
            try {
                if (mode == Mode.GONE) {
                    exchange.sendResponseHeaders(404, -1)
                    return
                }
                if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
                    if (mode != Mode.IGNORE_RANGE) exchange.responseHeaders.add("Accept-Ranges", "bytes")
                    exchange.responseHeaders.add("Content-Length", body.size.toString())
                    exchange.sendResponseHeaders(200, -1)
                    return
                }

                val range = exchange.requestHeaders.getFirst("Range")
                log.add(range)
                if (mode == Mode.IGNORE_RANGE || range == null) {
                    exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                    return
                }

                val requested =
                    RANGE.find(range) ?: run {
                        exchange.sendResponseHeaders(416, -1)
                        return
                    }
                val start = requested.groupValues[1].toLong()
                val end = requested.groupValues[2].toLong().coerceAtMost(body.size - 1L)
                val span = body.copyOfRange(start.toInt(), end.toInt() + 1)
                val announcedStart = if (mode == Mode.ANSWER_FOR_ZERO) 0L else start
                exchange.responseHeaders.add("Content-Range", "bytes $announcedStart-$end/${body.size}")
                exchange.sendResponseHeaders(206, span.size.toLong())
                exchange.responseBody.use { it.write(span) }
            } finally {
                exchange.close()
            }
        }
    }

    private suspend fun withServer(
        mode: Mode,
        block: suspend (RangeServer) -> Unit,
    ) {
        val server = RangeServer(body, mode)
        server.start()
        try {
            block(server)
        } finally {
            server.stop()
        }
    }

    private fun tempFile(): File {
        val dir = Files.createTempDirectory("zentra-segments").toFile()
        dir.deleteOnExit()
        return File(dir, "asset.exe")
    }

    private companion object {
        val RANGE = Regex("""bytes=(\d+)-(\d+)""")
    }
}
