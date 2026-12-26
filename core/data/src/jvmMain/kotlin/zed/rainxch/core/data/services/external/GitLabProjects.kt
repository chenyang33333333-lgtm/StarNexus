package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import zed.rainxch.core.domain.model.system.SystemArchitecture
import zed.rainxch.core.domain.utils.AssetArchitectureMatcher
import zed.rainxch.core.domain.utils.isWindowsPortableArchive
import java.util.concurrent.TimeUnit

object GitLabProjects {
    private const val MAX_BODY_BYTES = 2 * 1024 * 1024
    private const val MAX_PATH_SEGMENTS = 20
    private const val MAX_TAG_LENGTH = 160
    private const val MAX_NAME_LENGTH = 220
    private const val CALL_TIMEOUT_SECONDS = 20L
    private const val PAGE_SIZE = "30"
    private const val RELEASE_PAGE_SIZE = "10"
    private val RESERVED = "\\/:*?\"<>|".toSet()
    private val segment = Regex("[A-Za-z0-9_][A-Za-z0-9._-]{0,149}")

    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()
    }

    internal fun url(term: String, page: Int = 1) = "https://gitlab.com/api/v4/projects".toHttpUrl().newBuilder()
        .addQueryParameter("page", page.toString())
        .addQueryParameter("visibility", "public")
        .addQueryParameter("per_page", PAGE_SIZE)
        .addQueryParameter("search", term)
        .build()

    suspend fun search(term: String, page: Int = 1): List<FederatedSearch.Hit> = parse(fetch(url(term, page)))

    private suspend fun fetch(endpoint: HttpUrl): String = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder().url(endpoint).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val bytes = response.body.byteStream().readNBytes(MAX_BODY_BYTES + 1)
            require(bytes.size <= MAX_BODY_BYTES)
            bytes.decodeToString()
        }
    }

    data class Release(val tag: String, val candidates: List<String>)

    internal fun releaseUrl(project: FederatedSearch.Project): HttpUrl {
        require(project.source == FederatedSearch.Source.GITLAB)
        val parts = project.path.split('/')
        require(parts.size in 2..MAX_PATH_SEGMENTS && parts.all { segment.matches(it) && ".." !in it && !it.endsWith('.') })
        return "https://gitlab.com/api/v4/projects".toHttpUrl().newBuilder()
            .addPathSegment(project.path)
            .addPathSegment("releases")
            .addQueryParameter("per_page", RELEASE_PAGE_SIZE)
            .build()
    }

    suspend fun latest(project: FederatedSearch.Project, arch: SystemArchitecture): Release? =
        parseRelease(fetch(releaseUrl(project)), arch)

    internal fun parseRelease(body: String, arch: SystemArchitecture): Release? {
        val release =
            Json.parseToJsonElement(body).jsonArray.firstOrNull {
                val upcoming = it.jsonObject["upcoming_release"]
                upcoming == null || upcoming == JsonPrimitive(false)
            }?.jsonObject ?: return null
        val tag = requireNotNull(release.field("tag_name"))
        val clean = tag.none(Char::isISOControl) && tag.none { it.category == CharCategory.FORMAT }
        require(tag.isNotBlank() && tag.length <= MAX_TAG_LENGTH && clean)
        val links = release.getValue("assets").jsonObject.getValue("links").jsonArray
        return Release(tag, links.mapNotNull { candidate(it, arch) }.distinct())
    }

    private fun candidate(
        node: JsonElement,
        arch: SystemArchitecture,
    ): String? = (node as? JsonObject)?.field("url")?.toHttpUrlOrNull()?.let { linkTarget(it, arch) }

    private fun linkTarget(
        target: HttpUrl,
        arch: SystemArchitecture,
    ): String? {
        val name = target.pathSegments.last()
        val trusted = target.isHttps && target.username.isEmpty() && target.password.isEmpty()
        val installable =
            name.endsWith(".exe", true) || name.endsWith(".msi", true) || isWindowsPortableArchive(name)
        val compatible = arch != SystemArchitecture.UNKNOWN && AssetArchitectureMatcher.isCompatible(name, arch)
        val usable = trusted && usableName(name) && installable && compatible
        return if (usable) target.host + "  |  " + name else null    }

    private fun usableName(name: String): Boolean {
        val clean =
            name.none(Char::isISOControl) && name.none { it.category == CharCategory.FORMAT } && name.none { it in RESERVED }
        return name.length in 1..MAX_NAME_LENGTH && clean
    }

    private fun JsonObject.field(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    internal fun parse(body: String): List<FederatedSearch.Hit> =
        Json.parseToJsonElement(body).jsonArray.mapNotNull {
            val project = it as? JsonObject ?: return@mapNotNull null
            val path = project.field("path_with_namespace") ?: return@mapNotNull null
            if (project.field("visibility") != "public") return@mapNotNull null
            FederatedSearch.Hit(path, project.field("description"))
        }
}
