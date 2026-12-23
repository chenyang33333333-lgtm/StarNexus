package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).callTimeout(20, TimeUnit.SECONDS).build()
    }

    internal fun url(term: String, page: Int = 1) = "https://gitlab.com/api/v4/projects".toHttpUrl().newBuilder()
        .addQueryParameter("page", page.toString())
        .addQueryParameter("visibility", "public")
        .addQueryParameter("per_page", "30")
        .addQueryParameter("search", term)
        .build()

    suspend fun search(term: String, page: Int = 1): List<FederatedSearch.Hit> = parse(fetch(url(term, page)))

    private suspend fun fetch(endpoint: HttpUrl): String = runInterruptible(Dispatchers.IO) {
        val request = Request.Builder().url(endpoint).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val bytes = response.body.byteStream().readNBytes(2097153)
            require(bytes.size <= 2097152)
            bytes.decodeToString()
        }
    }

    data class Release(val tag: String, val candidates: List<String>)

    internal fun releaseUrl(project: FederatedSearch.Project): HttpUrl {
        require(project.source == FederatedSearch.Source.GITLAB)
        val parts = project.path.split('/')
        require(parts.size in 2..20 && parts.all {
            it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9._-]{0,149}")) && ".." !in it && !it.endsWith('.')
        })
        return "https://gitlab.com/api/v4/projects".toHttpUrl().newBuilder()
            .addPathSegment(project.path)
            .addPathSegment("releases")
            .addQueryParameter("per_page", "10")
            .build()
    }

    suspend fun latest(project: FederatedSearch.Project, arch: SystemArchitecture): Release? =
        parseRelease(fetch(releaseUrl(project)), arch)

    internal fun parseRelease(body: String, arch: SystemArchitecture): Release? {
        val release = Json.parseToJsonElement(body).jsonArray.firstOrNull {
            val upcoming = it.jsonObject["upcoming_release"]
            upcoming == null || upcoming == JsonPrimitive(false)
        }?.jsonObject ?: return null
        fun JsonObject.field(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
        val tag = requireNotNull(release.field("tag_name"))
        require(tag.isNotBlank() && tag.length <= 160 && tag.none { it.isISOControl() || it.category == CharCategory.FORMAT })
        val links = release.getValue("assets").jsonObject.getValue("links").jsonArray
        val candidates = links.mapNotNull { node ->
            val link = node as? JsonObject ?: return@mapNotNull null
            val target = link.field("url")?.toHttpUrlOrNull() ?: return@mapNotNull null
            if (!target.isHttps || target.username.isNotEmpty() || target.password.isNotEmpty()) return@mapNotNull null
            val name = target.pathSegments.last()
            if (name.length !in 1..220 || name.any { it.isISOControl() || it.category == CharCategory.FORMAT || it in "\\/:*?\"<>|" }) {
                return@mapNotNull null
            }
            if (!name.endsWith(".exe", true) && !name.endsWith(".msi", true) && !isWindowsPortableArchive(name)) {
                return@mapNotNull null
            }
            if (arch == SystemArchitecture.UNKNOWN || !AssetArchitectureMatcher.isCompatible(name, arch)) return@mapNotNull null
            target.host + "  |  " + name
        }.distinct()
        return Release(tag, candidates)
    }

    internal fun parse(body: String): List<FederatedSearch.Hit> =
        Json.parseToJsonElement(body).jsonArray.mapNotNull {
            val project = it as? JsonObject ?: return@mapNotNull null
            fun field(key: String) = (project[key] as? JsonPrimitive)?.takeIf { value -> value.isString }?.content
            val path = field("path_with_namespace") ?: return@mapNotNull null
            if (field("visibility") != "public") return@mapNotNull null
            FederatedSearch.Hit(path, field("description"))
        }
}
