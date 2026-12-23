package zed.rainxch.core.data.services.external

object AlternativeCatalog {
    enum class Purpose(val reference: String) {
        SCREENSHOT("Snagit"),
        RECORDING("Bandicam"),
        EDITING("Sublime Text"),
        PASSWORDS("1Password"),
    }

    enum class App(val title: String, val repository: String, vararg val purposes: Purpose) {
        SHAREX("ShareX", "ShareX/ShareX", Purpose.SCREENSHOT, Purpose.RECORDING),
        FLAMESHOT("Flameshot", "flameshot-org/flameshot", Purpose.SCREENSHOT),
        OBS("OBS Studio", "obsproject/obs-studio", Purpose.RECORDING),
        NOTEPAD("Notepad++", "notepad-plus-plus/notepad-plus-plus", Purpose.EDITING),
        GEANY("Geany", "geany/geany", Purpose.EDITING),
        KEEPASS("KeePassXC", "keepassxreboot/keepassxc", Purpose.PASSWORDS),
        ;

        val project get() = FederatedSearch.Project(FederatedSearch.Source.GITHUB, repository, "")
    }

    fun forPurpose(purpose: Purpose): List<App> = App.entries.filter { purpose in it.purposes }

    fun search(
        query: String,
        purpose: Purpose?,
        labels: Map<Purpose, String>,
        reasons: Map<App, String>,
    ): List<App> {
        val terms = query.trim().lowercase().split(Regex("\\s+"))
        return App.entries.filter { app ->
            app.purposes.any { use ->
                val fields = listOf(app.title, app.repository, use.reference, labels[use], reasons[app])
                (purpose == null || use == purpose) && terms.all { term ->
                    fields.any { it?.contains(term, ignoreCase = true) == true }
                }
            }
        }
    }
}
