package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

object PackageCatalogs {
    private const val MAX_TERM_LENGTH = 120
    private const val CALL_TIMEOUT_SECONDS = 20L
    private const val WINGET_TIMEOUT_SECONDS = 22L
    private const val OUTPUT_WAIT_SECONDS = 3L
    private const val WINGET_OUTPUT_BYTES = 128 * 1024
    private const val SCOOP_TREE_BYTES = 4 * 1024 * 1024
    private const val MANIFEST_BYTES = 256 * 1024
    private const val MIN_ROW_TOKENS = 3

    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
    }

    internal fun executable() = File(System.getenv("LOCALAPPDATA"), "Microsoft/WindowsApps/winget.exe")

    fun hasWinGet() = executable().isFile

    internal fun arguments(term: String): List<String> {
        require(term.length in 1..MAX_TERM_LENGTH && !term.startsWith('-') && term.none { it.isISOControl() || it == '"' })
        return listOf("search", "--id", term, "--source", "winget", "--count", "30", "--disable-interactivity")
    }

    suspend fun winGet(term: String): List<FederatedSearch.Hit> = runInterruptible(Dispatchers.IO) {
        val exe = executable()
        require(exe.isAbsolute && exe.isFile)
        val process = ProcessBuilder(listOf(exe.absolutePath) + arguments(term)).redirectErrorStream(true).start()
        try {
            process.outputStream.close()
            val output = CompletableFuture.supplyAsync { process.inputStream.readNBytes(WINGET_OUTPUT_BYTES + 1) }
            check(process.waitFor(WINGET_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val bytes = output.get(OUTPUT_WAIT_SECONDS, TimeUnit.SECONDS)
            check(bytes.size <= WINGET_OUTPUT_BYTES && process.exitValue() == 0)
            parseWinGet(bytes.decodeToString(), term)
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    internal fun parseWinGet(body: String, term: String): List<FederatedSearch.Hit> {
        val lines = body.lines()
        val divider = lines.indexOfFirst { it.trim().matches(Regex("-{5,}")) }
        require(divider > 0)
        val rows = lines.drop(divider + 1).filter { it.isNotBlank() }
        val hits = rows.mapNotNull { line ->
            val tokens = line.trim().split(Regex("\\s+")).dropLastWhile { it.equals("winget", true) }
            if (tokens.size < MIN_ROW_TOKENS) return@mapNotNull null
            val id = tokens[tokens.lastIndex - 1]
            if (!id.contains(term, true) || WindowsSource.parse("winget:" + id) == null) return@mapNotNull null
            FederatedSearch.Hit(id, tokens.dropLast(2).joinToString(" ") + "  " + tokens.last())
        }
        require(rows.isEmpty() || hits.isNotEmpty())
        return hits
    }

    suspend fun scoop(term: String): List<FederatedSearch.Hit> = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/ScoopInstaller/Main/git/trees/master?recursive=1")
            .header("Accept", "application/vnd.github+json")
            .build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val bytes = response.body.byteStream().readNBytes(SCOOP_TREE_BYTES + 1)
            require(bytes.size <= SCOOP_TREE_BYTES)
            parseScoop(bytes.decodeToString(), term)
        }
    }

    internal fun manifestUrl(source: WindowsSource): String {
        require(source.provider == "scoop" && source.identifier.startsWith("main/"))
        val name = source.identifier.substringAfter('/')
        return "https://raw.githubusercontent.com/ScoopInstaller/Main/master/bucket/$name.json"
    }

    internal fun manifestVersion(body: String): String {
        val value = Json.parseToJsonElement(body).jsonObject["version"] as? JsonPrimitive
        require(value != null && value.isString)
        require(value.content.matches(Regex("[A-Za-z0-9][A-Za-z0-9._+-]{0,79}")))
        return value.content
    }

    suspend fun scoopVersion(source: WindowsSource): String = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder().url(manifestUrl(source)).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val bytes = response.body.byteStream().readNBytes(MANIFEST_BYTES + 1)
            require(bytes.size <= MANIFEST_BYTES)
            manifestVersion(bytes.decodeToString(throwOnInvalidSequence = true))
        }
    }

    internal fun parseScoop(body: String, term: String): List<FederatedSearch.Hit> {
        val json = Json.parseToJsonElement(body).jsonObject
        require(json["truncated"] == JsonPrimitive(false))
        return json.getValue("tree").jsonArray.mapNotNull { node ->
            val entry = node as? JsonObject ?: return@mapNotNull null
            if (entry["type"] != JsonPrimitive("blob")) return@mapNotNull null
            val path = (entry["path"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            if (!path.startsWith("bucket/") || !path.endsWith(".json")) return@mapNotNull null
            val name = path.removePrefix("bucket/").removeSuffix(".json")
            if (!name.contains(term, true) || WindowsSource.parse("scoop:main/" + name) == null) return@mapNotNull null
            FederatedSearch.Hit("main/" + name)
        }.sortedBy { !it.path.substringAfter('/').equals(term, true) }
    }
}
