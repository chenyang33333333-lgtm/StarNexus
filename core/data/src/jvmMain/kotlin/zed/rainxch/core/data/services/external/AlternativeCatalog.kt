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

    private val intents = mapOf(
        Purpose.SCREENSHOT to Regex("截图|截屏|螢幕擷取|擷圖|截圖|screenshot|screen capture|snagit", RegexOption.IGNORE_CASE),
        Purpose.RECORDING to Regex("录屏|录制屏幕|屏幕录像|錄影|錄製螢幕|錄屏|screen record|record (my |the )?screen|bandicam", RegexOption.IGNORE_CASE),
        Purpose.EDITING to Regex("代码编辑|文本编辑|文字編輯|程式碼編輯|记事本|記事本|text editor|code editor|sublime", RegexOption.IGNORE_CASE),
        Purpose.PASSWORDS to Regex("密码管理|密码保管|管理密码|密碼管理|管理密碼|password manager|manage passwords|1password", RegexOption.IGNORE_CASE),
    )

    fun byNeed(query: String, purpose: Purpose?): List<App> {
        val wanted = intents.filterValues { it.containsMatchIn(query) }.keys
        if (wanted.isEmpty()) return emptyList()
        return App.entries.filter { app ->
            (purpose == null || purpose in app.purposes) && wanted.all { it in app.purposes }
        }
    }

    fun recommendations(
        query: String,
        purpose: Purpose?,
        reasons: Map<App, String>,
    ): String = buildString {
        appendLine("need: " + query.trim().take(400).replace(Regex("\\s+"), " "))
        purpose?.let { appendLine("category: " + it.name) }
        App.entries.filter { purpose == null || purpose in it.purposes }.forEach {
            appendLine(it.title + " | " + it.repository + " | " + reasons.getValue(it))
        }
    }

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
