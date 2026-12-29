package zed.rainxch.githubstore

import androidx.compose.runtime.*
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.*
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.local.DesktopAppDataPaths
import zed.rainxch.core.data.services.BuildKonfigAppVersionInfo
import zed.rainxch.githubstore.core.presentation.res.*

internal object StarUpdates {
    const val repo = "chenyang33333333-lgtm/StarNexus"
    private const val page = "https://github.com/$repo/releases"
    private val gate = Mutex()
    private val config get() = File(DesktopAppDataPaths.appDataDir(), "self-update.txt")
    private val version = Regex("""v?([0-9]+)\.([0-9]+)\.([0-9]+)""")
    private fun parts(value: String): Triple<Int, Int, Int>? = version.matchEntire(value)?.destructured?.let { (a, b, c) ->
        Triple(a.toIntOrNull() ?: return null, b.toIntOrNull() ?: return null, c.toIntOrNull() ?: return null)
    }

    internal fun latest(json: String, current: String, preview: Boolean): JsonObject? {
        val base = requireNotNull(parts(current))
        val order = compareBy<Triple<Int, Int, Int>>({ it.first }, { it.second }, { it.third })
        return Json.parseToJsonElement(json).jsonArray.mapNotNull {
            val r = it.jsonObject
            if (r["draft"]?.jsonPrimitive?.booleanOrNull != false ||
                (!preview && r["prerelease"]?.jsonPrimitive?.booleanOrNull != false)) return@mapNotNull null
            val tag = r["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val v = parts(tag) ?: return@mapNotNull null
            if (order.compare(v, base) > 0) v to r else null
        }.maxWithOrNull { a, b -> order.compare(a.first, b.first) }?.second
    }

    private fun releases(): String {
        val request = HttpRequest.newBuilder(URI("https://api.github.com/repos/$repo/releases?per_page=30"))
            .timeout(Duration.ofSeconds(20)).header("User-Agent", "StarNexus").build()
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build().use {
            val response = it.send(request, HttpResponse.BodyHandlers.ofString())
            check(response.statusCode() == 200)
            response.body()
        }
    }

    internal fun store(input: java.io.InputStream, root: File, tag: String, size: Long, digest: String): File {
        require(parts(tag) != null && size in 1L..1073741824L && digest.matches(Regex("sha256:[a-fA-F0-9]{64}")))
        val dir = File(root, tag)
        check(dir.mkdirs() || dir.isDirectory)
        check(dir.usableSpace >= size)
        val stage = java.nio.file.Files.createTempFile(dir.toPath(), "StarNexus-", ".part")
        val sha = java.security.MessageDigest.getInstance("SHA-256")
        try {
            java.nio.file.Files.newOutputStream(stage).use { output ->
                val buffer = ByteArray(65536)
                var total = 0L
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw CancellationException()
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    check(total <= size)
                    sha.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
                check(total == size)
            }
            val hash = java.util.HexFormat.of().formatHex(sha.digest())
            check(hash.equals(digest.substringAfter(':'), true))
            val target = File(dir, "StarNexus.exe")
            if (target.exists()) {
                check(target.isFile && target.length() == size)
                val existing = target.inputStream().use { java.security.DigestInputStream(it, sha).transferTo(java.io.OutputStream.nullOutputStream()) }
                check(existing == size && java.util.HexFormat.of().formatHex(sha.digest()) == hash)
            } else {
                java.nio.file.Files.move(stage, target.toPath())
            }
            return target
        } finally {
            java.nio.file.Files.deleteIfExists(stage)
        }
    }

    private fun download(tag: String, asset: JsonObject): File {
        val size = asset.getValue("size").jsonPrimitive.long
        val digest = asset.getValue("digest").jsonPrimitive.content
        val root = File(requireNotNull(System.getenv("LOCALAPPDATA")), "StarNexus/Versions")
        val url = URI("$page/download/$tag/StarNexus.exe").toURL()
        val connection = url.openConnection() as javax.net.ssl.HttpsURLConnection
        connection.connectTimeout = 10000
        connection.readTimeout = 20000
        connection.setRequestProperty("User-Agent", "StarNexus")
        try {
            check(connection.responseCode == 200 && connection.url.protocol == "https")
            return connection.inputStream.use { store(it, root, tag, size, digest) }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun checkRelease(automatic: Boolean = false) {
        var prompted = false
        if (!gate.tryLock()) return
        try {
            val title = getString(Res.string.sn_self_update)
            val cancel = getString(Res.string.cancel)
            val current = BuildKonfigAppVersionInfo().versionName
            val prefs = withContext(Dispatchers.IO) { if (config.isFile) config.readLines() else emptyList() }
            var auto by mutableStateOf("auto" in prefs)
            var preview by mutableStateOf("preview" in prefs)
            suspend fun save(skip: String) = withContext(Dispatchers.IO) {
                config.writeText(listOf(if (auto) "auto" else "manual", if (preview) "preview" else "stable", skip).joinToString("\n"))
            }
            if (automatic && !auto) return
            if (!automatic) {
                val labels = listOf(getString(Res.string.sn_self_auto), getString(Res.string.sn_self_preview))
                if (ToolSheets.show(title, listOf(cancel, title)) {
                        ToolNote("StarNexus $current · GitHub")
                        ToolChoices(labels, { if (it == 0) auto else preview }) {
                            if (it == 0) auto = !auto else preview = !preview
                        }
                    } != 1) return
                save(prefs.getOrNull(2).orEmpty())
            }
            val json = if (automatic) runInterruptible(Dispatchers.IO) { releases() }
                else ToolSheets.loading(title, cancel) { runInterruptible(Dispatchers.IO) { releases() } } ?: return
            val release = withContext(Dispatchers.Default) { latest(json, current, preview) }
            if (release == null) {
                if (!automatic) ToolSheets.notice(getString(Res.string.sn_self_latest), title)
                return
            }
            val tag = release.getValue("tag_name").jsonPrimitive.content
            if (automatic && tag == prefs.getOrNull(2)) return
            prompted = true
            val notes = release["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val asset = release["assets"]?.jsonArray?.map { it.jsonObject }?.singleOrNull {
                it["name"]?.jsonPrimitive?.content == "StarNexus.exe" &&
                    it["digest"]?.jsonPrimitive?.content?.matches(Regex("sha256:[a-fA-F0-9]{64}")) == true
            }?.takeIf { zed.rainxch.core.domain.system.DesktopOs.isWindows &&
                System.getProperty("os.arch") in listOf("amd64", "x86_64") }
            val actions = listOfNotNull(cancel, getString(Res.string.sn_self_skip), "GitHub", asset?.let { getString(Res.string.sn_self_get) })
            when (ToolSheets.show("StarNexus $current → $tag", actions) {
                ToolPreview(notes.take(3000))
            }) {
                3 -> {
                    val file = ToolSheets.loading(getString(Res.string.sn_self_get), cancel) {
                        runInterruptible(Dispatchers.IO) { download(tag, requireNotNull(asset)) }
                    } ?: return
                    val ready = getString(Res.string.sn_self_ready)
                    if (ToolSheets.show(title, listOf(cancel, getString(Res.string.sn_self_open))) {
                            ToolPreview(ready + "\n" + file.absolutePath)
                        } == 1) withContext(Dispatchers.IO) { Desktop.getDesktop().open(file.parentFile) }
                }
                1 -> save(tag)
                2 -> withContext(Dispatchers.IO) { Desktop.getDesktop().browse(URI("$page/tag/$tag")) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!automatic || prompted) {
                val note = getString(Res.string.sn_self_error)
                if (ToolSheets.show(getString(Res.string.sn_self_update), listOf(getString(Res.string.close), "GitHub")) {
                        ToolNote(note)
                    } == 1) runCatching { Desktop.getDesktop().browse(URI(page)) }
            }
        } finally {
            gate.unlock()
        }
    }
}
