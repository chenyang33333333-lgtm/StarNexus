package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.network.ForgejoClientRegistry
import zed.rainxch.core.data.services.external.SearchSession
import zed.rainxch.core.data.services.external.SearchSession.Page
import zed.rainxch.githubstore.core.presentation.res.zentra_search_next
import zed.rainxch.core.data.services.external.FederatedSearch
import zed.rainxch.core.data.services.external.FederatedSearch.Hit
import zed.rainxch.core.data.services.external.FederatedSearch.Source
import zed.rainxch.core.data.services.external.GitLabProjects
import zed.rainxch.core.data.services.external.PackageCatalogs
import zed.rainxch.core.data.services.external.WindowsSource
import zed.rainxch.core.data.services.external.SetupList
import zed.rainxch.core.domain.repository.TweaksRepository
import zed.rainxch.core.domain.model.repository.DiscoveryPlatform
import zed.rainxch.domain.model.ProgrammingLanguage
import zed.rainxch.domain.model.SortBy
import zed.rainxch.domain.model.SortOrder
import zed.rainxch.domain.repository.SearchRepository
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.zentra_list_add
import zed.rainxch.githubstore.core.presentation.res.zentra_list_category
import zed.rainxch.githubstore.core.presentation.res.zentra_list_changed
import zed.rainxch.githubstore.core.presentation.res.zentra_list_select
import zed.rainxch.githubstore.core.presentation.res.zentra_list_unsupported
import zed.rainxch.githubstore.core.presentation.res.zentra_list_known
import zed.rainxch.githubstore.core.presentation.res.zentra_list_preview
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_invalid
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_io
import zed.rainxch.githubstore.core.presentation.res.win_saved
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.zentra_search_busy
import zed.rainxch.githubstore.core.presentation.res.zentra_search_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_search_group
import zed.rainxch.githubstore.core.presentation.res.zentra_search_more
import zed.rainxch.githubstore.core.presentation.res.zentra_search_none
import zed.rainxch.githubstore.core.presentation.res.zentra_search_open
import zed.rainxch.githubstore.core.presentation.res.zentra_search_prompt
import zed.rainxch.githubstore.core.presentation.res.zentra_search_catalogs
import zed.rainxch.githubstore.core.presentation.res.zentra_search_missing
import zed.rainxch.githubstore.core.presentation.res.zentra_search_limit
import zed.rainxch.core.domain.system.Installer
import zed.rainxch.core.domain.model.system.SystemArchitecture
import zed.rainxch.githubstore.core.presentation.res.zentra_pre_unknown
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_check
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_select
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_none
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_empty
import zed.rainxch.githubstore.core.presentation.res.zentra_gitlab_hint
import zed.rainxch.githubstore.core.presentation.res.zentra_search_title
import java.awt.Desktop
import java.awt.Window
import java.net.URI
import javax.swing.Box
import javax.swing.JCheckBox
import javax.swing.JDialog
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JProgressBar
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.ListSelectionModel

private suspend fun lookupProjects(source: Source, term: String, page: Int): Page {
    val koin = GlobalContext.get()
    return when (source) {
        Source.GITHUB -> koin.get<SearchRepository>().searchRepositories(
            term, DiscoveryPlatform.All, ProgrammingLanguage.All, SortBy.BestMatch, SortOrder.Descending, page,
        ).last().let { response ->
            val hits = response.repos.filter { it.sourceHost == null || it.sourceHost.equals(source.host, true) }
                .map { Hit(it.fullName, it.description) }
            Page(hits, response.nextPageIndex.takeIf { response.hasMore && it > page })
        }
        Source.GITLAB -> GitLabProjects.search(term, page).let { Page(it, if (it.size == 30) page + 1 else null) }
        Source.WINGET -> Page(PackageCatalogs.winGet(term))
        Source.SCOOP -> Page(PackageCatalogs.scoop(term))
        else -> koin.get<ForgejoClientRegistry>().clientFor(source.host)
            .searchRepositories(term, page, 30).getOrThrow().data.map {
                Hit(it.fullName ?: (it.owner.login + "/" + it.name), it.description)
            }.let { Page(it, if (it.size == 30) page + 1 else null) }
    }
}

internal suspend fun Window.searchProjects() {
    val title = getString(Res.string.zentra_search_title)
    val hint = getString(Res.string.zentra_search_prompt)
    val query = JTextField(40)
    val hosts = try {
        GlobalContext.get().get<TweaksRepository>().getCustomForgeHosts().first()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptySet()
    }
    val toggles = Source.configured(hosts).associateWith { JCheckBox(it.host, it in Source.entries) }
    if (!withContext(Dispatchers.IO) { PackageCatalogs.hasWinGet() }) {
        val winget = toggles.getValue(Source.WINGET)
        winget.isEnabled = false
        winget.text = getString(Res.string.zentra_search_missing)
    }
    val box = Box.createVerticalBox()
    toggles.values.forEach { box.add(it) }
    val choices = JScrollPane(box).apply { preferredSize = java.awt.Dimension(420, 160) }
    while (true) {
        val prompt = arrayOf(hint, query, getString(Res.string.zentra_search_catalogs), choices)
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        val sources = toggles.filterValues { it.isSelected }.keys.toList()
        val term = query.text.trim()
        if (sources.size !in 1..12) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_search_limit))
            continue
        }
        if (term.length !in 1..120 || term.any { it.isISOControl() }) {
            JOptionPane.showMessageDialog(this, hint)
            continue
        }
        if (!browseSearchResults(title, SearchSession(term, sources, ::lookupProjects))) return
    }
}

private suspend fun Window.browseSearchResults(title: String, session: SearchSession): Boolean {
    while (true) {
        val busy = JDialog(this, getString(Res.string.zentra_search_busy)).apply {
            defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
            add(JProgressBar().apply { isIndeterminate = true })
            setSize(380, 90)
            setLocationRelativeTo(this@browseSearchResults)
            isVisible = true
        }
        try {
            val results = withContext(Dispatchers.IO) {
                session.load(SetupList.current())
            }
            if (!busy.isDisplayable) return false
            busy.dispose()
            val decision = showProjects(title, results, session.hasMore)
            if (decision != null) return decision
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            busy.dispose()
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_search_failed), title, JOptionPane.ERROR_MESSAGE)
            return true
        } finally {
            busy.dispose()
        }
    }
}

private suspend fun Window.showProjects(title: String, results: FederatedSearch.Results, more: Boolean): Boolean? {
    val failed = if (results.failed.isEmpty()) "" else {
        getString(Res.string.zentra_search_failed) + "  " + results.failed.joinToString { it.host }
    }
    if (results.groups.isEmpty() && !more) {
        JOptionPane.showMessageDialog(this, failed.ifEmpty { getString(Res.string.zentra_search_none) })
        return true
    }
    val labels = results.groups.map { group -> group.joinToString("  |  ") { it.source.host + "/" + it.path } }
    val list = JList(labels.toTypedArray()).apply { selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION }
    val description = JTextArea(5, 65).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }
    list.addListSelectionListener {
        description.text = results.groups.getOrNull(list.selectedIndex).orEmpty().joinToString("\n") {
            it.source.host + "  " + it.description
        }
        description.caretPosition = 0
    }
    if (labels.isNotEmpty()) list.selectedIndex = 0
    val options = mutableListOf(
        getString(Res.string.win_cancel), getString(Res.string.zentra_search_more),
        getString(Res.string.zentra_search_open), getString(Res.string.zentra_list_add),
        getString(Res.string.zentra_gitlab_check),
    )
    if (more) options.add(getString(Res.string.zentra_search_next))
    while (true) {
        val action = JOptionPane.showOptionDialog(
            this, arrayOf(failed, JScrollPane(list), JScrollPane(description)), title, JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, options.toTypedArray(), options.first(),
        )
        if (action == 5) return null
        if (action == 1) return true
        if (action == 4) {
            val project = list.selectedIndices.singleOrNull()?.let { index ->
                results.groups[index].singleOrNull { it.source == Source.GITLAB }
            }
            if (project == null || project.source != Source.GITLAB) {
                JOptionPane.showMessageDialog(this, getString(Res.string.zentra_gitlab_select))
            } else {
                inspectGitLabRelease(project)
            }
            continue
        }
        if (action == 3 && !list.isSelectionEmpty) {
            addSearchProjects(list.selectedIndices.flatMap { results.groups[it] })
            continue
        }
        if (action >= 2 && list.selectedIndices.size != 1) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_list_select))
            continue
        }
        if (action != 2) return false
        val group = results.groups.getOrNull(list.selectedIndex) ?: continue
        val urls = group.map { it.url }.toTypedArray()
        val url = group.singleOrNull()?.url ?: JOptionPane.showInputDialog(
            this, getString(Res.string.zentra_search_group), title, JOptionPane.PLAIN_MESSAGE, null, urls, urls.first(),
        ) as? String ?: continue
        if (url in urls) Desktop.getDesktop().browse(URI(url))
    }
}

private suspend fun Window.inspectGitLabRelease(project: FederatedSearch.Project) {
    val title = getString(Res.string.zentra_gitlab_check)
    val busy = JDialog(this, title).apply {
        defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE
        add(JProgressBar().apply { isIndeterminate = true })
        setSize(380, 90)
        setLocationRelativeTo(this@inspectGitLabRelease)
        isVisible = true
    }
    try {
        val arch = withContext(Dispatchers.IO) { GlobalContext.get().get<Installer>().detectSystemArchitecture() }
        val release = GitLabProjects.latest(project, arch)
        if (!busy.isDisplayable) return
        val status = when {
            release == null -> Res.string.zentra_gitlab_none
            arch == SystemArchitecture.UNKNOWN -> Res.string.zentra_pre_unknown
            release.candidates.isEmpty() -> Res.string.zentra_gitlab_empty
            else -> Res.string.zentra_gitlab_hint
        }
        val lines = listOfNotNull(project.path, release?.tag, getString(status)) + release?.candidates.orEmpty()
        val text = JTextArea(lines.joinToString("\n"), 12, 70).apply { isEditable = false }
        busy.isVisible = false
        JOptionPane.showMessageDialog(this, JScrollPane(text), title, JOptionPane.PLAIN_MESSAGE)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        if (busy.isDisplayable) JOptionPane.showMessageDialog(this, getString(Res.string.zentra_search_failed))
    } finally {
        busy.dispose()
    }
}

internal suspend fun Window.addSearchProjects(projects: List<FederatedSearch.Project>) {
    val title = getString(Res.string.zentra_list_add)
    if (projects.any { WindowsSource.parse(it.source.name + ":" + it.path) == null }) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_list_unsupported))
        return
    }
    try {
        val current = withContext(Dispatchers.IO) { SetupList.current() }
        val category = JOptionPane.showInputDialog(this, getString(Res.string.zentra_list_category)) ?: return
        val updated = current.addProjects(category, projects)
        val added = updated.rows.drop(current.rows.size)
        if (added.isEmpty()) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_list_known))
            return
        }
        val preview = JTextArea(added.joinToString("\n"), 10, 66).apply { isEditable = false }
        val prompt = arrayOf(getString(Res.string.zentra_list_preview), JScrollPane(preview))
        if (JOptionPane.showConfirmDialog(this, prompt, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return
        withContext(Dispatchers.IO) { updated.save(current.text) }
        JOptionPane.showMessageDialog(this, getString(Res.string.win_saved))
    } catch (_: java.util.ConcurrentModificationException) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_list_changed))
    } catch (_: IllegalArgumentException) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_setup_invalid))
    } catch (_: java.io.IOException) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_setup_io))
    }
}
