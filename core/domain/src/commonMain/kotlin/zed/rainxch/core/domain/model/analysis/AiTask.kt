package zed.rainxch.core.domain.model.analysis

enum class AiTask(val instruction: String) {
    GENERAL("Give a balanced assessment and cite specific fields."),
    EXPLAIN("Explain in plain language who this project is for, what it does and its limits. Cite the description or topics."),
    RELEASE("Summarize only the selected release excerpt, user impact, breaking changes and migration notes. Flag missing details."),
    HEALTH("Assess maintenance using dated activity, releases, archive status and issues. Do not equate popularity with quality."),
    RUNTIME("Explain inferred runtime families, compatible assets and checks before installation. Do not infer local system state."),
    BUILD("Explain source build feasibility, missing evidence and license questions. Give no commands or executable scripts."),
    TROUBLESHOOT("Suggest non-destructive installation checks from release assets, checksums and dependencies. Do not assume a specific failure."),
    RECOMMEND("Match the described need only to the supplied catalog. State when no option fits. Never invent a link or command."),
    COMPARE("Compare projects A and B by intended use, maintenance, license and distribution. Cite each side and flag missing evidence."),
    ;

    fun sheet(facts: AiProjectFacts, baseline: String? = null): String {
        val identity = AiProjectFacts(project = facts.project, host = facts.host, selectedTag = facts.selectedTag)
        val selected = when (this) {
            RECOMMEND -> error("Catalog input required")
            GENERAL -> facts
            EXPLAIN -> identity.copy(description = facts.description, topics = facts.topics, language = facts.language)
            RELEASE -> identity.copy(
                selectedPublishedAtEpochSeconds = facts.selectedPublishedAtEpochSeconds,
                selectedIsPrerelease = facts.selectedIsPrerelease,
                releaseNotes = facts.releaseNotes,
            )
            HEALTH -> facts.copy(assets = emptyList(), releaseNotes = null, runtimeRequirements = emptyList(), localFindings = emptyList())
            RUNTIME, TROUBLESHOOT -> identity.copy(
                runtimeRequirements = facts.runtimeRequirements,
                assets = facts.assets,
                selectedHasChecksum = facts.selectedHasChecksum,
                selectedIsPrerelease = facts.selectedIsPrerelease,
            )
            BUILD -> identity.copy(language = facts.language, license = facts.license, topics = facts.topics, assets = facts.assets)
            COMPARE -> comparison(facts)
        }
        val current = AiFactSheet.build(selected)
        if (this != COMPARE) return current
        require(!baseline.isNullOrBlank())
        return "A:\n$baseline\n\nB:\n$current"
    }

    companion object {
        fun pin(facts: AiProjectFacts): String = AiFactSheet.build(comparison(facts))

        private fun comparison(facts: AiProjectFacts) =
            facts.copy(
                releaseNotes = null,
                localLevel = null,
                localFindings = emptyList(),
                selectedPublisher = null,
                ratingAverage = null,
                ratingCount = null,
            )
    }
}
