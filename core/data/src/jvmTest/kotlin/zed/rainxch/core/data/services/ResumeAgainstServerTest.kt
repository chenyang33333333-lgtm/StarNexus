package zed.rainxch.core.data.services

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import zed.rainxch.core.data.download.AssetSourceGoneException
import zed.rainxch.core.data.download.PartialIdentity
import zed.rainxch.core.data.download.PartialNaming
import zed.rainxch.core.data.download.PartialRetry
import zed.rainxch.core.data.network.DesktopDigestVerifier
import zed.rainxch.core.data.services.external.BoundVersion
import zed.rainxch.core.data.services.external.ManagedDownload
import zed.rainxch.core.data.services.external.SetupCheck
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.core.data.services.external.WindowsUpdates
import zed.rainxch.core.domain.model.account.github.GithubAsset
import zed.rainxch.core.domain.network.AssetIdentity
import zed.rainxch.core.domain.utils.AssetFileName
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResumeAgainstServerTest {
    private val body = ByteArray(4096) { (it * 7 and 0xFF).toByte() }
    private val resumeFrom = 500L
    private val scopedName = AssetFileName.scoped("owner", "repo", "app.apk")
    private val identity =
        AssetIdentity(assetId = 42L, digest = "sha256:" + sha256Hex(body), size = body.size.toLong())

    @Test
    fun managedUpdateResumesAfterSweepOnlyWithMatchingMetadata() = runBlocking {
        val asset = GithubAsset(
            identity.assetId, "tool.exe", "", identity.size,
            "https://github.com/org/tool/releases/download/2.0/tool.exe", digest = identity.digest,
        )
        fun review() = WindowsUpdates.Result(
            requireNotNull(WindowsSource.parse("github:org/tool")),
            WindowsInventory("local", "Tool", "1.0", "Example"),
            SetupCheck(SetupCheck.State.INSTALLER, "2.0", asset, 10, 11),
            BoundVersion.UPDATE,
        )
        for (matches in listOf(true, false)) {
            withServer(Mode.HONOUR_RANGE) { server ->
                withTempDownloadsDir { dir ->
                    val name = ManagedDownload.pendingName(review())
                    File(dir, PartialNaming.part(name)).writeBytes(body.copyOf(resumeFrom.toInt()))
                    val stored = PartialIdentity(if (matches) identity.assetId else 999L, identity.digest, identity.size)
                    File(dir, PartialNaming.meta(name)).writeText(stored.serialize())
                    val downloader = newDownloader(dir)
                    downloader.reclaimOrphanedPartials(emptySet())
                    val fresh = review()
                    assertEquals(if (matches) resumeFrom else 0L, ManagedDownload.resumeBytes(fresh, dir))
                    downloader.download(server.url, ManagedDownload.pendingName(fresh), true, identity).toList()
                    assertContentEquals(body, File(dir, name).readBytes())
                    assertEquals(if (matches) "bytes=$resumeFrom-" else null, server.ranges.single())
                }
            }
        }
    }

    @Test
    fun a_206_at_the_requested_offset_resumes_and_lands_the_whole_asset() =
        runBlocking {
            withServer(Mode.HONOUR_RANGE) { server ->
                withTempDownloadsDir { dir ->
                    writeResumablePartial(dir)
                    val downloader = newDownloader(dir)

                    downloader
                        .download(
                            url = server.url,
                            suggestedFileName = scopedName,
                            bypassMirror = true,
                            identity = identity,
                        ).toList()

                    assertContentEquals(body, File(dir, scopedName).readBytes())
                    assertEquals(listOf("bytes=$resumeFrom-"), server.ranges)
                }
            }
        }

    @Test
    fun a_206_naming_a_different_span_restarts_instead_of_splicing() =
        runBlocking {
            withServer(Mode.ANSWER_206_FOR_THE_WRONG_SPAN) { server ->
                withTempDownloadsDir { dir ->
                    writeResumablePartial(dir)
                    val downloader = newDownloader(dir)

                    downloader
                        .download(
                            url = server.url,
                            suggestedFileName = scopedName,
                            bypassMirror = true,
                            identity = identity,
                        ).toList()

                    assertContentEquals(
                        body,
                        File(dir, scopedName).readBytes(),
                        "the asset, not our prefix spliced onto a body that did not continue it",
                    )
                    assertEquals(
                        "bytes=$resumeFrom-",
                        server.ranges.first(),
                        "the partial must genuinely have been offered for resume",
                    )
                    assertNull(
                        server.ranges.getOrNull(1),
                        "the restart must re-request without a Range header",
                    )
                }
            }
        }

    @Test
    fun a_cancel_during_the_retry_backoff_stops_the_transfer() =
        runBlocking {
            withTimeout(30_000) {
                withServer(Mode.FAIL_FIRST_REQUEST) { server ->
                    withTempDownloadsDir { dir ->
                        val downloader = newDownloader(dir)

                        var failure: Throwable? = null
                        val job =
                            launch(Dispatchers.IO) {
                                try {
                                    downloader
                                        .download(
                                            url = server.url,
                                            suggestedFileName = scopedName,
                                            bypassMirror = true,
                                            identity = identity,
                                        ).toList()
                                } catch (e: Throwable) {
                                    failure = e
                                }
                            }

                        assertTrue(
                            server.awaitFirstRequest(10_000),
                            "the first attempt must reach the server",
                        )
                        Thread.sleep(BACKOFF_WINDOW_PROBE_MILLIS)

                        assertTrue(
                            downloader.cancelDownload(scopedName),
                            "a live transfer existed, so the pause must be accepted",
                        )

                        job.join()

                        assertTrue(
                            failure != null,
                            "the transfer must end, not run on to completion after being cancelled",
                        )
                        assertEquals(
                            1,
                            server.requestCount,
                            "the retry must never reach the server",
                        )
                        assertTrue(
                            !File(dir, scopedName).exists(),
                            "nothing was downloaded, so no finished file may be left behind",
                        )
                    }
                }
            }
        }

    @Test
    fun a_source_without_range_support_rewrites_the_partial_instead_of_splicing() =
        runBlocking {
            withServer(Mode.IGNORE_RANGE) { server ->
                withTempDownloadsDir { dir ->
                    writeResumablePartial(dir)
                    val downloader = newDownloader(dir)

                    downloader
                        .download(
                            url = server.url,
                            suggestedFileName = scopedName,
                            bypassMirror = true,
                            identity = identity,
                        ).toList()

                    assertContentEquals(
                        body,
                        File(dir, scopedName).readBytes(),
                        "a 200 says the server ignored Range, so the partial had to be rewritten",
                    )
                    assertEquals(
                        "bytes=$resumeFrom-",
                        server.ranges.first(),
                        "the partial must genuinely have been offered for resume first",
                    )
                    assertEquals(
                        1,
                        server.requestCount,
                        "the fallback is a rewrite, not an error, so it must not need a retry",
                    )
                    assertTrue(
                        !File(dir, PartialNaming.meta(scopedName)).exists(),
                        "completing the transfer consumes the sidecar",
                    )
                }
            }
        }

    @Test
    fun a_gone_asset_drops_the_partial_and_fails_without_retrying() =
        runBlocking {
            withServer(Mode.GONE) { server ->
                withTempDownloadsDir { dir ->
                    writeResumablePartial(dir)
                    val downloader = newDownloader(dir)

                    assertFailsWith<AssetSourceGoneException> {
                        downloader
                            .download(
                                url = server.url,
                                suggestedFileName = scopedName,
                                bypassMirror = true,
                                identity = identity,
                            ).toList()
                    }

                    assertEquals(1, server.requestCount)
                    assertTrue(!File(dir, PartialNaming.part(scopedName)).exists())
                    assertTrue(!File(dir, PartialNaming.meta(scopedName)).exists())
                }
            }
        }

    private enum class Mode {
        HONOUR_RANGE,

        ANSWER_206_FOR_THE_WRONG_SPAN,

        IGNORE_RANGE,

        FAIL_FIRST_REQUEST,

        DROP_FIRST_BODY,

        GONE,
    }

    private class RangeServer(
        private val body: ByteArray,
        private val mode: Mode,
    ) {
        private val pool = Executors.newFixedThreadPool(4)
        private val server =
            HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
                executor = pool
                createContext("/app.apk") { exchange -> respond(exchange) }
            }
        private val requestLog = Collections.synchronizedList(mutableListOf<String?>())
        private val arrival = CountDownLatch(1)

        val url: String get() = "http://127.0.0.1:${server.address.port}/app.apk"
        val requestCount: Int get() = requestLog.size

        val ranges: List<String?> get() = requestLog.toList()

        fun start() = server.start()

        fun stop() {
            server.stop(0)
            pool.shutdownNow()
        }

        fun awaitFirstRequest(timeoutMillis: Long): Boolean = arrival.await(timeoutMillis, TimeUnit.MILLISECONDS)

        private fun respond(exchange: HttpExchange) {
            val range = exchange.requestHeaders.getFirst("Range")
            requestLog.add(range)
            if (requestLog.size == 1) arrival.countDown()

            if (mode == Mode.DROP_FIRST_BODY && requestLog.size == 1) {
                exchange.responseHeaders.add("Connection", "close")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.write(body, 0, 1024)
                exchange.responseBody.flush()
                exchange.close()
                return
            }

            if (mode == Mode.FAIL_FIRST_REQUEST && requestLog.size == 1) {
                exchange.sendResponseHeaders(500, -1)
                exchange.close()
                return
            }

            if (mode == Mode.GONE) {
                exchange.sendResponseHeaders(404, -1)
                exchange.close()
                return
            }

            if (mode == Mode.IGNORE_RANGE) {
                send(exchange, 200, body, contentRange = null)
                return
            }

            val requested =
                range?.let {
                    RANGE_HEADER
                        .find(it)
                        ?.groupValues
                        ?.get(1)
                        ?.toLong()
                }
            if (requested == null) {
                send(exchange, 200, body, contentRange = null)
                return
            }
            when (mode) {
                Mode.ANSWER_206_FOR_THE_WRONG_SPAN -> {
                    send(exchange, 206, body, contentRange = "bytes 0-${body.size - 1}/${body.size}")
                }

                else -> {
                    send(
                        exchange,
                        206,
                        body.copyOfRange(requested.toInt(), body.size),
                        contentRange = "bytes $requested-${body.size - 1}/${body.size}",
                    )
                }
            }
        }

        private fun send(
            exchange: HttpExchange,
            code: Int,
            payload: ByteArray,
            contentRange: String?,
        ) {
            if (contentRange != null) exchange.responseHeaders.add("Content-Range", contentRange)
            exchange.sendResponseHeaders(code, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
    }

    private inline fun withServer(
        mode: Mode,
        block: (RangeServer) -> Unit,
    ) {
        val server = RangeServer(body, mode)
        server.start()
        try {
            block(server)
        } finally {
            server.stop()
        }
    }

    private fun writeResumablePartial(dir: File) {
        File(dir, PartialNaming.part(scopedName)).writeBytes(body.copyOfRange(0, resumeFrom.toInt()))
        File(dir, PartialNaming.meta(scopedName)).writeText(
            PartialIdentity(assetId = 42L, digest = identity.digest, size = identity.size)
                .serialize(),
        )
    }

    @Test
    fun disconnectedBodyResumesFromDurableOffset() = runBlocking {
        withServer(Mode.DROP_FIRST_BODY) { server ->
            withTempDownloadsDir { dir ->
                withTimeout(15000) {
                    newDownloader(dir).download(server.url, scopedName, true, identity).toList()
                }
                assertContentEquals(body, File(dir, scopedName).readBytes())
                assertEquals(listOf(null, "bytes=1024-"), server.ranges)
            }
        }
    }

    @Test
    fun unsignedDownloadCannotReplaceDifferentFile() = runBlocking {
        withServer(Mode.HONOUR_RANGE) { server ->
            withTempDownloadsDir { dir ->
                val downloader = DesktopDownloader(
                    DesktopFileLocationsProvider(zed.rainxch.core.domain.model.system.Platform.WINDOWS, File(dir, "data"), dir),
                    FakeTokenStore(), DesktopDigestVerifier(),
                )
                assertTrue(downloader.prepareDestination(scopedName, "Project"))
                val target = File(dir, "StarNexus Downloads/Project/$scopedName")
                target.writeText("keep")
                assertFailsWith<java.io.IOException> {
                    downloader.download(server.url, scopedName, true, identity.copy(digest = null)).toList()
                }
                assertEquals("keep", target.readText())
                assertEquals(1, server.requestCount)
            }
        }
    }

    @Test
    fun verifiedCompletePartialRecoversOfflineAndConflictIsPreserved() = runBlocking {
        withServer(Mode.HONOUR_RANGE) { server ->
            withTempDownloadsDir { dir ->
                fun downloader() = DesktopDownloader(
                    DesktopFileLocationsProvider(zed.rainxch.core.domain.model.system.Platform.WINDOWS, File(dir, "data"), dir),
                    FakeTokenStore(), DesktopDigestVerifier(),
                )
                assertTrue(downloader().prepareDestination(scopedName, "Project"))
                val project = File(dir, "StarNexus Downloads/Project")
                writeResumablePartial(project)
                val part = File(project, PartialNaming.part(scopedName))
                part.writeBytes(body)
                val fresh = downloader()
                fresh.download(server.url, scopedName, true, identity).toList()
                val target = File(project, scopedName)
                assertContentEquals(body, target.readBytes())
                assertTrue(!part.exists())
                target.writeText("other")
                assertFailsWith<java.io.IOException> {
                    fresh.download(server.url, scopedName, true, identity).toList()
                }
                assertEquals("other", target.readText())
                assertTrue(server.ranges.isEmpty())
            }
        }
    }

    @Test
    fun wrongSizeAndInsufficientSpaceNeverPublishOrRetry() = runBlocking {
        withServer(Mode.HONOUR_RANGE) { server ->
            withTempDownloadsDir { dir ->
                for (size in listOf(Long.MAX_VALUE, identity.size + 1)) {
                    assertFailsWith<java.io.IOException> {
                        newDownloader(dir).download(server.url, scopedName, true, identity.copy(size = size)).toList()
                    }
                    assertTrue(!File(dir, scopedName).exists())
                }
                assertEquals(1, server.ranges.size)
            }
        }
    }

    @Test
    fun projectDownloadSurvivesRestartAndCacheClear() = runBlocking {
        withServer(Mode.HONOUR_RANGE) { server ->
            withTempDownloadsDir { dir ->
                val data = File(dir, "data")
                val custom = File(dir, "custom").apply { mkdirs() }
                val platform = zed.rainxch.core.domain.model.system.Platform.WINDOWS
                fun locations() = DesktopFileLocationsProvider(platform, data, dir)
                val files = locations()
                val folders = requireNotNull(files.downloadFolders)
                assertEquals(File(dir, "StarNexus Downloads"), folders.root)
                folders.setRoot(custom)
                val keep = File(custom, "user.part").apply { writeText("keep") }
                val downloader = DesktopDownloader(files, FakeTokenStore(), DesktopDigestVerifier())
                assertTrue(downloader.prepareDestination(scopedName, "My Project"))
                downloader.download(server.url, scopedName, true, identity).toList()
                val expected = File(custom, "My Project/$scopedName")
                assertContentEquals(body, expected.readBytes())
                assertEquals(custom, locations().downloadFolders?.root)
                folders.setRoot(folders.defaultRoot)
                assertTrue(files.clearCacheFiles())
                downloader.reclaimOrphanedPartials(emptySet())
                assertEquals("keep", keep.readText())
                val fresh = DesktopDownloader(locations(), FakeTokenStore(), DesktopDigestVerifier())
                assertEquals(expected.absolutePath, fresh.getDownloadedFilePath(scopedName))
                assertContentEquals(body, expected.readBytes())
            }
        }
    }

    @Test
    fun unavailableAndOccupiedTargetsKeepOtherFilesIntact() = runBlocking {
        withTempDownloadsDir { dir ->
            val config = File(dir, "config.properties")
            val folders = WindowsDownloadFolders(config, dir)
            folders.setAsk(true)
            val project = File(dir, "Project").apply { mkdir() }
            val other = File(project, "file.exe").apply { writeText("other") }
            assertFailsWith<IllegalArgumentException> { folders.prepare("file.exe", "Project") { dir } }
            assertFailsWith<IllegalArgumentException> { folders.prepare("tool.exe", "Project") { File(dir, "offline") } }
            for (name in listOf("CON.exe", "tool.exe.", "tool.exe ", "bad?.exe")) {
                assertFailsWith<IllegalArgumentException> { folders.prepare(name, "Project") { dir } }
            }
            assertTrue(folders.prepare("tool.exe", "Project") { dir })
            val part = File(project, "tool.exe.part").apply { writeText("partial") }
            File(project, "tool.exe").mkdir()
            val restarted = WindowsDownloadFolders(config, dir)
            assertFailsWith<IllegalArgumentException> { restarted.prepare("tool.exe", "Project") { dir } }
            assertEquals("partial", part.readText())
            assertEquals("other", other.readText())
            assertEquals(project, restarted.directory("tool.exe"))
        }
    }

    @Test
    fun windowsOfflineDriveAndReadOnlyPartialPreserveHistory() = runBlocking {
        if (!System.getProperty("os.name").startsWith("Windows")) return@runBlocking
        withTempDownloadsDir { dir ->
            val config = File(dir, "config.properties")
            val unused = ('Z' downTo 'D').first { letter -> File.listRoots().none { it.path.first().equals(letter, true) } }
            val offline = File("$unused:/Project")
            config.writeText("ask=true\nfile.offline.exe=$unused:/Project\n")
            val folders = WindowsDownloadFolders(config, dir)
            assertFailsWith<IllegalArgumentException> { folders.prepare("offline.exe", "Project") { dir } }
            assertEquals(offline, WindowsDownloadFolders(config, dir).directory("offline.exe"))
            assertTrue(folders.prepare("live.exe", "Project") { dir })
            val part = File(dir, "Project/live.exe.part").apply { writeText("partial") }
            try {
                assertTrue(part.setReadOnly())
                assertFailsWith<IllegalArgumentException> { folders.prepare("live.exe", "Project") { dir } }
                assertEquals("partial", part.readText())
            } finally {
                part.setWritable(true)
            }
            assertTrue(folders.prepare("live.exe", "Project") { error("应在原目录续传") })
        }
    }

    @Test
    fun promptCancelAndResumeKeepCorrectFolder() = runBlocking {
        withTempDownloadsDir { dir ->
            val config = File(dir, "config.properties")
            val folders = WindowsDownloadFolders(config, dir)
            folders.setAsk(true)
            assertTrue(!folders.prepare("file.exe", "Project") { null })
            assertTrue(!folders.defaultRoot.exists())
            assertTrue(folders.prepare("file.exe", "Project") { dir })
            val target = File(dir, "Project")
            File(target, "file.exe.part").writeText("partial")
            val restored = WindowsDownloadFolders(config, dir)
            assertTrue(restored.ask)
            assertTrue(restored.prepare("file.exe", "Project") { error("续传不重复询问") })
            assertEquals(target, restored.directory("file.exe"))
            assertEquals(folders.defaultRoot, restored.root)
            assertEquals("_CON", WindowsDownloadFolders.projectFolder("CON"))
            assertEquals("Unknown", WindowsDownloadFolders.projectFolder(".."))
            assertEquals("a_b_c", WindowsDownloadFolders.projectFolder("a/b:c"))
            assertFailsWith<IllegalArgumentException> { restored.prepare("../outside", "Project") { dir } }
            val legacy = File(dir, "Komi Store Downloads").apply { mkdirs() }
            File(legacy, "old.zip").writeText("old")
            assertEquals(legacy, restored.directory("old.zip"))
        }
    }

    private fun newDownloader(dir: File) =
        DesktopDownloader(
            files = FakeFileLocations(dir),
            tokenStore = FakeTokenStore(),
            digestVerifier = DesktopDigestVerifier(),
        )

    private suspend fun withTempDownloadsDir(block: suspend (File) -> Unit) {
        val dir = Files.createTempDirectory("komi-resume-server").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private companion object {
        val RANGE_HEADER = Regex("""bytes=(\d+)-""")

        val BACKOFF_WINDOW_PROBE_MILLIS = PartialRetry.backoffMillis(0) / 3
    }
}
