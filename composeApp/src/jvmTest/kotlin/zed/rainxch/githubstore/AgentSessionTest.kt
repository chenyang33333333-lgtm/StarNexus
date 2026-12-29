package zed.rainxch.githubstore

import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlinx.coroutines.flow.MutableStateFlow
import zed.rainxch.core.domain.system.*

class AgentSessionTest {
    @Test
    fun sharedQueueUsesTaskIdentityAndRequiresApproval() = runBlocking {
        val task = OrchestratedDownload(
            id = "sample", packageName = "owner/demo", repoOwner = "owner", repoName = "demo",
            displayAppName = "demo", assetName = "demo.msi", assetSize = 100L, downloadUrl = "",
            releaseTag = "v1", filePath = null, installPolicy = InstallPolicy.DeferUntilUserAction,
            stage = DownloadStage.Downloading, progressPercent = 32, requireReviewedAsset = true,
        )
        val queue = object : DownloadOrchestrator {
            override val downloads = MutableStateFlow(mapOf(task.packageName to task))
            override fun observe(packageName: String) = error("不应订阅")
            override suspend fun enqueue(spec: DownloadSpec) = error("不应重复入队")
            override suspend fun downgradeToDeferred(packageName: String) = error("不应更改策略")
            override suspend fun retry(packageName: String) = error("不应重试")
            override suspend fun installPending(packageName: String) = error("不应直接安装")
            override fun dismiss(packageName: String) = error("不应隐藏")
            override suspend fun cancel(packageName: String) {
                downloads.value = mapOf(packageName to task.copy(stage = DownloadStage.Paused))
            }
            override suspend fun resume(packageName: String) { downloads.value = mapOf(packageName to task) }
            override suspend fun discard(packageName: String) { downloads.value = emptyMap() }
        }
        var forgotten = ""
        var allow = true
        suspend fun run(op: String, arg: String = task.id) = AgentBridge.handle(
            op, arg, queue, null, { allow }, { forgotten = it },
        ) { error("不应打开管理页") }
        assertEquals(reply("ok", JsonPrimitive(task.id)), run("download", task.packageName))
        assertEquals(reply("unknown_task"), run("pause", "another"))
        allow = false
        assertEquals(reply("denied"), run("pause"))
        assertEquals(task, queue.downloads.value[task.packageName])
        allow = true
        assertEquals(reply("pause_first"), run("cancel"))
        assertEquals(reply("submitted"), run("pause"))
        assertTrue(run("queue", "").toString().contains("Paused"))
        assertEquals(reply("submitted"), run("resume"))
        assertEquals(reply("submitted"), run("pause"))
        assertEquals(reply("submitted"), run("cancel"))
        assertEquals(task.packageName, forgotten)
        assertTrue(queue.downloads.value.isEmpty())

        val root = Files.createTempDirectory("sn-agent-download").toFile()
        try {
            val folders = zed.rainxch.core.data.services.WindowsDownloadFolders(root.resolve("options"), root)
            val asset = zed.rainxch.core.domain.model.account.github.GithubAsset(
                1, "demo.msi", "", 100, "https://github.com/owner/demo/releases/download/v1/demo.msi",
                digest = "a".repeat(64),
            )
            val check = zed.rainxch.core.data.services.external.SetupCheck(
                zed.rainxch.core.data.services.external.SetupCheck.State.INSTALLER, "v1", asset, 2,
            )
            var submissions = 0
            suspend fun request() = AgentBridge.handle(
                "download", task.packageName, queue, folders,
                confirm = { allow },
                inspect = { check.deferredDownload(it, 3L) },
                enqueue = { spec, _ ->
                    assertEquals(InstallPolicy.DeferUntilUserAction, spec.installPolicy)
                    submissions++
                    queue.downloads.value = mapOf(spec.packageName to task)
                    "ok"
                },
            ) { error("不应自动安装") }
            allow = false
            assertEquals(reply("denied"), request())
            allow = true
            assertEquals(reply("submitted", JsonPrimitive(task.id)), request())
            assertEquals(reply("ok", JsonPrimitive(task.id)), request())
            assertEquals(1, submissions)
        } finally {
            root.delete()
        }
    }

    @Test
    fun clientConfigRequiresLaunchFilesAndEscapesPaths() {
        val dir = Files.createTempDirectory("星枢 MCP ").toFile()
        val args = dir.resolve("cli.args")
        val java = dir.resolve("java.exe")
        val session = AgentSession { dir }
        try {
            assertNull(session.config(args, java))
            java.createNewFile()
            args.createNewFile()
            assertNull(session.config(args, java))
            args.writeText("仅作占位")
            val config = assertNotNull(session.config(args, java))
            val client = Json.parseToJsonElement(config.json).jsonObject.getValue("mcpServers")
                .jsonObject.getValue("starnexus").jsonObject
            assertEquals(java.absolutePath, client.getValue("command").jsonPrimitive.content)
            assertEquals(listOf("@" + args.absolutePath, "mcp"), client.getValue("args").jsonArray.map { it.jsonPrimitive.content })
            assertTrue(config.toml.startsWith("[mcp_servers.starnexus]"))
            assertTrue(config.toml.contains(JsonPrimitive("@" + args.absolutePath).toString()))
            assertFalse(config.toString().contains("仅作占位"))
        } finally {
            args.delete()
            java.delete()
            dir.delete()
        }
    }

    @Test
    fun toolsAreRestricted() {
        assertEquals(StarCli.commands.keys, StarCli.schemas().map { it.jsonObject.getValue("name").jsonPrimitive.content }.toSet())
        assertTrue(StarCli.valid("download", "owner/repo"))
        assertFalse(StarCli.valid("download", "https://example.com/app.exe"))
        assertFalse(StarCli.valid("info", "owner/.."))
        assertFalse(StarCli.valid("queue", "extra"))
        assertFalse(StarCli.valid("search", "a\nb"))
        assertFalse(StarCli.valid("unknown", "test"))
        assertFalse(StarCli.valid("uninstall", "app.exe"))
    }

    @Test
    fun sessionRevokeReconnectAndAudit() = runBlocking {
        val dir = Files.createTempDirectory("star-bridge").toFile()
        val session = AgentSession { dir }
        try {
            assertFalse(session.available())
            repeat(2) {
                session.start(this) { op, _ -> if (op == "download") reply("denied") else reply("ok") }
                assertTrue(session.available())
                val before = session.history()
                assertTrue(session.probe())
                assertEquals(before, session.history())
                assertEquals(reply("ok"), session.call("queue", ""))
                assertEquals(reply("denied"), session.call("download", "owner/private"))
                assertFalse(session.history().contains("private"))
                assertTrue(session.history().contains("denied"))
                session.stop()
                assertFalse(session.probe())
                assertEquals(reply("desktop_required"), session.call("queue", ""))
            }
        } finally {
            session.stop()
            dir.resolve("agent-events.log").delete()
            dir.delete()
        }
    }

    @Test
    fun revokeCancelsPendingApproval() = runBlocking {
        val dir = Files.createTempDirectory("star-revoke").toFile()
        val session = AgentSession { dir }
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        try {
            session.start(this) { _, _ ->
                started.complete(Unit)
                try { awaitCancellation() } finally { cancelled.complete(Unit) }
            }
            val request = async(Dispatchers.IO) { runCatching { session.call("download", "owner/test") } }
            withTimeout(5000) { started.await() }
            session.stop()
            withTimeout(5000) {
                cancelled.await()
                assertNotEquals(reply("submitted"), request.await().getOrNull())
            }
        } finally {
            session.stop()
            dir.delete()
        }
    }
}