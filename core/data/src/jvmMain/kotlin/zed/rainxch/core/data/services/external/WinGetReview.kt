package zed.rainxch.core.data.services.external

object WinGetReview {
    data class Report(val id: String, val version: String, val details: String, val installed: String?)

    private val versionPattern = Regex("[A-Za-z0-9][A-Za-z0-9._+-]{0,79}")

    internal fun installedVersion(id: String, output: String): String? {
        val lines = output.lines()
        val divider = lines.indexOfFirst { it.trim().matches(Regex("-{5,}")) }
        if (divider < 1) return null
        val row = lines.drop(divider + 1).filter { it.isNotBlank() }.singleOrNull() ?: return null
        val fields = row.trim().split(Regex("\\s+"))
        val index = fields.indices.singleOrNull { fields[it].equals(id, true) } ?: return null
        if (index == 0) return null
        return fields.getOrNull(index + 1)?.takeIf {
            versionPattern.matches(it) && it.any(Char::isDigit)
        }
    }

    suspend fun review(source: WindowsSource): Report =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            inspect(source, PackageCatalogs::winGet, source::readWinGet)
        }

    internal suspend fun inspect(
        source: WindowsSource,
        search: suspend (String) -> List<FederatedSearch.Hit>,
        read: (List<String>) -> String,
    ): Report {
        val args = source.arguments()
        val id = source.identifier
        val hit = search(id).single { it.path.equals(id, true) }
        val version = requireNotNull(hit.description).substringAfterLast(' ')
        require(versionPattern.matches(version) && version.any(Char::isDigit))
        val details = read(args + listOf("--version", version))
        require(details.isNotBlank())
        val installed = try {
            installedVersion(id, read(listOf("list") + args.drop(1)))
        } catch (_: java.io.IOException) {
            null
        }
        return Report(id, version, details, installed)
    }
}
