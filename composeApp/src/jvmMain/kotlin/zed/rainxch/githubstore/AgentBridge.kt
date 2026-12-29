package zed.rainxch.githubstore

import androidx.compose.material3.Text
import zed.rainxch.core.presentation.components.surfaces.AgentConfig
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.data.services.WindowsDownloadFolders
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.core.domain.system.*
import zed.rainxch.githubstore.core.presentation.res.*
import java.io.File
import java.net.*
import java.time.Instant
import java.util.UUID

internal val AgentBridge = AgentSession(DesktopAppDataPaths::appDataDir)

internal class AgentSession(private val directory: () -> File) {
    private val local = InetAddress.getByName("127.0.0.1")
    private val session get() = File(directory(), "agent-session")
    private val audit get() = File(directory(), "agent-events.log")
    private var server: ServerSocket? = null
    private var job: Job? = null

    fun config(
        args: File = File("composeApp/build/desktop-launch/cli.args").absoluteFile,
        java: File = File(System.getProperty("java.home"), "bin/java.exe"),
    ): AgentConfig? {
        if (!args.isFile || !java.isFile || args.length() == 0L) return null
        val executable = java.absolutePath
        val toml = "[mcp_servers.starnexus]\ncommand = ${JsonPrimitive(executable)}\nargs = [${JsonPrimitive("@" + args.absolutePath)}, \"mcp\"]"
        val json = buildJsonObject {
            putJsonObject("mcpServers") {
                putJsonObject("starnexus") {
                    put("command", executable)
                    putJsonArray("args") { add("@" + args.absolutePath); add("mcp") }
                }
            }
        }.toString()
        return AgentConfig(toml, json)
    }

    fun available() = runCatching {
        val pid = session.readLines().first().toLong()
        ProcessHandle.of(pid).orElse(null)?.isAlive == true
    }.getOrDefault(false)

    suspend fun probe(): Boolean = withContext(Dispatchers.IO) {
        runCatching { call("ping", "", 1800) == reply("ok") }.getOrDefault(false)
    }

    fun call(op: String, value: String, timeout: Int = 100000): JsonObject {
        if (!available()) return reply("desktop_required")
        val (_, port, token) = session.readLines()
        return java.nio.channels.SocketChannel.open().use { channel ->
            val socket = channel.socket()
            socket.connect(InetSocketAddress(local, port.toInt()), 1500)
            socket.soTimeout = timeout
            socket.getOutputStream().bufferedWriter(Charsets.UTF_8).apply {
                write("$token\n$op\n$value\n")
                flush()
            }
            val line = socket.getInputStream().bufferedReader(Charsets.UTF_8).readLine()
            if (line == null) reply("disconnected") else Json.parseToJsonElement(line).jsonObject
        }
    }

    fun stop() {
        server?.close()
        job?.cancel()
        if (server != null) session.delete()
        server = null
        job = null
    }

    fun history() = runCatching { audit.readLines().takeLast(10).joinToString("\n") }.getOrDefault("—")

    fun start(scope: CoroutineScope, handler: suspend (String, String) -> JsonObject) {
        stop()
        val token = UUID.randomUUID().toString()
        val listener = ServerSocket(0, 4, local)
        server = listener
        session.writeText("${ProcessHandle.current().pid()}\n${listener.localPort}\n$token")
        job = scope.launch(Dispatchers.IO) {
            while (isActive && !listener.isClosed) {
                val peer = try { listener.accept() } catch (_: SocketException) { break }
                peer.use {
                    runCatching {
                        peer.soTimeout = 2500
                        val input = peer.getInputStream().bufferedReader(Charsets.UTF_8)
                        fun line(limit: Int): String = buildString {
                            while (length <= limit) {
                                val c = input.read()
                                if (c == 10) return@buildString
                                require(c >= 0)
                                append(c.toChar())
                            }
                            error("请求过长")
                        }
                        if (line(36) != token) return@runCatching
                        val op = line(16)
                        val value = line(200)
                        if (op == "ping" && value.isEmpty()) {
                            peer.getOutputStream().write((reply("ok").toString() + "\n").toByteArray())
                            return@runCatching
                        }
                        if (!StarCli.valid(op, value)) return@runCatching
                        val result = try {
                            process(peer, input) { handler(op, value) }
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            reply("unavailable")
                        }
                        if (audit.length() > 128000) audit.writeText("")
                        audit.appendText("${Instant.now()} $op ${result["status"]}\n")
                        peer.getOutputStream().write(("$result\n").toByteArray())
                    }
                }
            }
        }
    }

    private suspend fun process(peer: Socket, input: java.io.BufferedReader, handler: suspend () -> JsonObject) =
        coroutineScope {
            val work = async {
                withTimeoutOrNull(90000) { handler() } ?: reply("expired")
            }
            peer.soTimeout = 250
            while (!work.isCompleted) {
                try {
                    input.read()
                    work.cancel()
                    break
                } catch (_: SocketTimeoutException) {
                    ensureActive()
                }
            }
            if (work.isCancelled) reply("cancelled") else work.await()
        }

    suspend fun handle(
        op: String, value: String, queue: DownloadOrchestrator, folders: WindowsDownloadFolders?,
        confirm: (suspend (String) -> Boolean)? = null,
        forget: (String) -> Unit = { zed.rainxch.core.data.services.external.SetupHistory().forget(it) },
        inspect: suspend (WindowsSource) -> DownloadSpec? = { source ->
            var result: DownloadSpec? = null
            inspectSource(source) { result = it }
            result
        },
        enqueue: suspend (DownloadSpec, String) -> String = ::enqueueReviewed,
        open: (String) -> Unit,
    ): JsonObject {
        suspend fun approve(detail: String): Boolean = confirm?.invoke(detail) ?: withContext(Dispatchers.Main) {
            val warning = getString(Res.string.sn_bridge_warning)
            ToolSheets.show("StarNexus · $op", listOf(getString(Res.string.win_cancel), getString(Res.string.sn_bridge_allow))) {
                Text("$warning\n\n$value\n$detail")
            } == 1
        }
        val entries = queue.downloads.value
        if (op == "queue") return reply("ok", buildJsonArray {
            entries.values.filter { it.requireReviewedAsset }.forEach { task ->
                add(buildJsonObject {
                    put("id", task.id); put("repo", task.repoOwner + "/" + task.repoName)
                    put("version", task.releaseTag); put("stage", task.stage.name); put("progress", task.progressPercent)
                })
            }
        })
        if (op == "list") return if (approve("Windows")) StarCli.inventory() else reply("denied")
        if (op == "download") {
            val source = WindowsSource.parse("github:$value") ?: return reply("invalid_arguments")
            entries.values.firstOrNull {
                it.requireReviewedAsset && it.packageName.equals(source.identifier, true) &&
                    it.stage !in setOf(DownloadStage.Failed, DownloadStage.Cancelled)
            }?.let { return reply("ok", JsonPrimitive(it.id)) }
            if (folders == null || folders.ask) return reply("selection_required")
            val spec = inspect(source) ?: return reply("no_verified_asset")
            if (!spec.requireReviewedAsset || spec.installPolicy != InstallPolicy.DeferUntilUserAction ||
                !spec.asset.hasPublishedSha256() || !spec.packageName.equals(source.identifier, true)
            ) return reply("no_verified_asset")
            fun existing() = queue.downloads.value.values.firstOrNull {
                it.requireReviewedAsset && it.packageName.equals(spec.packageName, true) && it.stage !in setOf(DownloadStage.Cancelled, DownloadStage.Failed)
            }
            existing()?.let { return reply("ok", JsonPrimitive(it.id)) }
            val root = folders.root
            if (!approve("github.com · ${spec.releaseTag}\n${spec.asset.name} · ${spec.asset.size} B\n${spec.asset.digest}\n$root")) return reply("denied")
            if (folders.root != root || folders.ask) return reply("selection_required")
            currentCoroutineContext().ensureActive()
            val message = enqueue(spec, source.key)
            return existing()?.let { reply("submitted", JsonPrimitive(it.id)) } ?: reply("blocked", JsonPrimitive(message))
        }
        val task = entries.values.find { it.id == value && it.requireReviewedAsset }
        if (op in setOf("pause", "resume", "cancel", "install")) {
            if (task == null) return reply("unknown_task")
            if (!approve("${task.repoOwner}/${task.repoName} · ${task.releaseTag}\n${task.assetName}\n${task.filePath.orEmpty()}")) return reply("denied")
            val current = queue.downloads.value[task.packageName]
            if (current?.id != task.id || current.stage != task.stage) return reply("changed")
            currentCoroutineContext().ensureActive()
            when {
                op == "pause" && task.stage in setOf(DownloadStage.Queued, DownloadStage.Downloading) -> queue.cancel(task.packageName)
                op == "resume" && task.stage == DownloadStage.Paused -> queue.resume(task.packageName)
                op == "cancel" && task.stage == DownloadStage.Paused -> {
                    queue.discard(task.packageName)
                    forget(task.packageName)
                }
                op == "cancel" -> return reply("pause_first")
                op == "install" && task.stage == DownloadStage.AwaitingInstall -> Unit
                else -> return reply("invalid_stage")
            }
            if (op != "install") return reply("submitted")
        } else {
            val detail = when (op) {
                "uninstall" -> {
                    val app = zed.rainxch.core.data.services.external.WindowsInventory.scan().singleOrNull { it.id == value }
                        ?: return reply("not_found")
                    listOfNotNull(app.label, app.version, app.publisher, app.directory).joinToString("\n")
                }
                "update", "rollback" -> "github.com/$value"
                else -> return reply("denied")
            }
            if (!approve(detail)) return reply("denied")
        }
        withContext(Dispatchers.Main) { open(op) }
        return reply("opened_for_review")
    }
}
