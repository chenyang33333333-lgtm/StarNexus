package zed.rainxch.core.data.services.external

object RuntimeCatalog {
    private const val MIN_MAJOR = 5
    private const val MAX_DESCRIPTION_LENGTH = 300
    private val supported = Regex("""[1-9]\d{0,2}\.0\.\d{1,5}""")

    private val families = mapOf(
        "Microsoft.NETCore.App" to "Runtime",
        "Microsoft.WindowsDesktop.App" to "DesktopRuntime",
        "Microsoft.AspNetCore.App" to "AspNetCore",
    )

    fun suggestedId(match: DotNetRequirements.Match): String? {
        val family = families[match.framework]
        if (family == null || !supported.matches(match.version)) return null
        val major = match.version.substringBefore('.').toInt()
        return if (major >= MIN_MAJOR) "Microsoft.DotNet.$family.$major" else null
    }

    suspend fun resolve(
        match: DotNetRequirements.Match,
        lookup: suspend (String) -> List<FederatedSearch.Hit> = PackageCatalogs::winGet,
    ): FederatedSearch.Project? {
        val id = suggestedId(match) ?: return null
        val hit = lookup(id).singleOrNull { it.path.equals(id, ignoreCase = true) } ?: return null
        val description = hit.description.orEmpty().take(MAX_DESCRIPTION_LENGTH)
            .filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }
        return FederatedSearch.Project(FederatedSearch.Source.WINGET, id, description)
    }
}
