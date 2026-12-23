package zed.rainxch.core.data.services.external

object RuntimeCatalog {
    private val families = mapOf(
        "Microsoft.NETCore.App" to "Runtime",
        "Microsoft.WindowsDesktop.App" to "DesktopRuntime",
        "Microsoft.AspNetCore.App" to "AspNetCore",
    )

    fun suggestedId(match: DotNetRequirements.Match): String? {
        val family = families[match.framework] ?: return null
        if (!match.version.matches(Regex("""[1-9]\d{0,2}\.0\.\d{1,5}"""))) return null
        val major = match.version.substringBefore('.').toInt()
        if (major < 5) return null
        return "Microsoft.DotNet.$family.$major"
    }

    suspend fun resolve(
        match: DotNetRequirements.Match,
        lookup: suspend (String) -> List<FederatedSearch.Hit> = PackageCatalogs::winGet,
    ): FederatedSearch.Project? {
        val id = suggestedId(match) ?: return null
        val hit = lookup(id).singleOrNull { it.path.equals(id, ignoreCase = true) } ?: return null
        val description = hit.description.orEmpty().take(300)
            .filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }
        return FederatedSearch.Project(FederatedSearch.Source.WINGET, id, description)
    }
}
