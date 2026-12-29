package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import zed.rainxch.githubstore.core.presentation.res.close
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
import zed.rainxch.githubstore.core.presentation.res.retry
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
    var query by mutableStateOf("")
    val hosts = try {
        GlobalContext.get().get<TweaksRepository>().getCustomForgeHosts().first()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptySet()
    }
    val configured = Source.configured(hosts).toList()
    val winget = withContext(Dispatchers.IO) { PackageCatalogs.hasWinGet() }
    val missing = getString(Res.string.zentra_search_missing)
    val labels = configured.map { if (it == Source.WINGET && !winget) missing else it.host }
    val catalogs = getString(Res.string.zentra_search_catalogs)
    val limit = getString(Res.string.zentra_search_limit)
    val actions = listOf(getString(Res.string.win_cancel), title)
    var checked by mutableStateOf(configured.filter { it in Source.entries && (it != Source.WINGET || winget) }.toSet())
    while (true) {
        val action = ToolSheets.show(title, actions, { it == 0 || (checked.size in 1..12 && query.isNotBlank()) }) {
            ToolNote(hint)
            ToolInput(title, query) { query = it.take(120) }
            ToolNote(catalogs)
            ToolChoices(labels, { configured[it] in checked }, { winget || configured[it] != Source.WINGET }) { index ->
                val source = configured[index]
                checked = if (source in checked) checked - source else checked + source
            }
            if (checked.size !in 1..12) ToolNote(limit)
        }
        if (action != 1) return
        val sources = configured.filter { it in checked }
        val term = query.trim()
        if (sources.size !in 1..12) {
            ToolSheets.notice(getString(Res.string.zentra_search_limit))
            continue
        }
        if (term.length !in 1..120 || term.any { it.isISOControl() }) {
            DesktopForms.note(hint)
            continue
        }
        if (!browseSearchResults(title, SearchSession(term, sources, ::lookupProjects))) return
    }
}

private enum class SearchAction { Close, Edit, More, Retry }

private suspend fun Window.browseSearchResults(title: String, session: SearchSession): Boolean {
    var retry = false
    var previousFailures = emptySet<Source>()
    while (true) {
        try {
            val results = ToolSheets.loading(getString(Res.string.zentra_search_busy), getString(Res.string.win_cancel)) {
                withContext(Dispatchers.IO) {
                    if (retry) session.retryFailed(SetupList.current()) else session.load(SetupList.current())
                }
            } ?: return false
            val failures = results.failed.toSet()
            if (failures.isNotEmpty() && (retry || failures != previousFailures)) {
                DesktopInbox.history.post(title, getString(Res.string.zentra_search_failed) + "  " + failures.joinToString { it.host }, true)
            }
            previousFailures = failures
            retry = when (showProjects(title, results, session.hasMore)) {
                SearchAction.Close -> return false
                SearchAction.Edit -> return true
                SearchAction.More -> false
                SearchAction.Retry -> true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            DesktopInbox.history.post(title, getString(Res.string.zentra_search_failed), true)
            return true
        }
    }
}

private suspend fun Window.showProjects(title: String, results: FederatedSearch.Results, more: Boolean): SearchAction {
    val failed = if (results.failed.isEmpty()) "" else {
        getString(Res.string.zentra_search_failed) + "  " + results.failed.joinToString { it.host }
    }
    if (results.groups.isEmpty() && !more && failed.isEmpty()) {
        ToolSheets.notice(getString(Res.string.zentra_search_none), title)
        return SearchAction.Edit
    }
    val labels = results.groups.map { group -> group.joinToString("  |  ") { it.source.host + "/" + it.path } }
    var selected by mutableStateOf(if (labels.isEmpty()) emptySet<Int>() else setOf(0))
    val options = mutableListOf(
        getString(Res.string.win_cancel), getString(Res.string.zentra_search_more),
        getString(Res.string.zentra_search_open), getString(Res.string.zentra_list_add),
        getString(Res.string.zentra_gitlab_check),
    )
    if (more) options.add(getString(Res.string.zentra_search_next))
    val retryIndex = options.size
    if (failed.isNotBlank()) options.add(getString(Res.string.retry))
    while (true) {
        val action = ToolSheets.show(title, options, { index ->
            when (index) {
                2, 4 -> selected.size == 1
                3 -> selected.isNotEmpty()
                else -> true
            }
        }) {
            if (failed.isNotBlank()) ToolNote(failed)
            ToolResults(labels, selected) { index ->
                selected = if (index in selected) selected - index else selected + index
            }
            selected.singleOrNull()?.let { index ->
                ToolPreview(results.groups[index].joinToString("\n") { it.source.host + "  " + it.description })
            }
        }
        if (action == retryIndex && failed.isNotBlank()) return SearchAction.Retry
        if (action == 5) return SearchAction.More
        if (action == 1) return SearchAction.Edit
        if (action == 4) {
            val project = selected.singleOrNull()?.let { index ->
                results.groups[index].singleOrNull { it.source == Source.GITLAB }
            }
            if (project == null || project.source != Source.GITLAB) {
                ToolSheets.notice(getString(Res.string.zentra_gitlab_select))
            } else {
                inspectGitLabRelease(project)
            }
            continue
        }
        if (action == 3 && selected.isNotEmpty()) {
            addSearchProjects(selected.sorted().flatMap { results.groups[it] })
            continue
        }
        if (action >= 2 && selected.size != 1) {
            ToolSheets.notice(getString(Res.string.zentra_list_select))
            continue
        }
        if (action != 2) return SearchAction.Close
        val group = selected.singleOrNull()?.let { results.groups.getOrNull(it) } ?: continue
        val urls = group.map { it.url }.toTypedArray()
        val url = group.singleOrNull()?.url ?: DesktopForms.pick(getString(Res.string.zentra_search_group), title, urls) ?: continue
        if (url in urls) Desktop.getDesktop().browse(URI(url))
    }
}

private suspend fun Window.inspectGitLabRelease(project: FederatedSearch.Project) {
    val title = getString(Res.string.zentra_gitlab_check)
    try {
        val (arch, release) = ToolSheets.loading(title, getString(Res.string.win_cancel)) {
            val architecture = withContext(Dispatchers.IO) { GlobalContext.get().get<Installer>().detectSystemArchitecture() }
            architecture to GitLabProjects.latest(project, architecture)
        } ?: return
        val status = when {
            release == null -> Res.string.zentra_gitlab_none
            arch == SystemArchitecture.UNKNOWN -> Res.string.zentra_pre_unknown
            release.candidates.isEmpty() -> Res.string.zentra_gitlab_empty
            else -> Res.string.zentra_gitlab_hint
        }
        val lines = listOfNotNull(project.path, release?.tag, getString(status)) + release?.candidates.orEmpty()
        ToolSheets.show(title, listOf(getString(Res.string.close))) { ToolPreview(lines.joinToString("\n")) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ToolSheets.notice(getString(Res.string.zentra_search_failed))
    }
}

internal suspend fun Window.addSearchProjects(projects: List<FederatedSearch.Project>) {
    val title = getString(Res.string.zentra_list_add)
    if (projects.any { WindowsSource.parse(it.source.name + ":" + it.path) == null }) {
        ToolSheets.notice(getString(Res.string.zentra_list_unsupported))
        return
    }
    try {
        val current = withContext(Dispatchers.IO) { SetupList.current() }
        val category = DesktopForms.input(getString(Res.string.zentra_list_category)) ?: return
        val updated = current.addProjects(category, projects)
        val added = updated.rows.drop(current.rows.size)
        if (added.isEmpty()) {
            ToolSheets.notice(getString(Res.string.zentra_list_known))
            return
        }
        val preview = getString(Res.string.zentra_list_preview) + "\n\n" + added.joinToString("\n")
        val options = listOf(getString(Res.string.win_cancel), title)
        if (ToolSheets.show(title, options) { ToolPreview(preview) } != 1) return
        withContext(Dispatchers.IO) { updated.save(current.text) }
        ToolSheets.notice(getString(Res.string.win_saved))
    } catch (_: java.util.ConcurrentModificationException) {
        ToolSheets.notice(getString(Res.string.zentra_list_changed))
    } catch (_: IllegalArgumentException) {
        ToolSheets.notice(getString(Res.string.zentra_setup_invalid))
    } catch (_: java.io.IOException) {
        ToolSheets.notice(getString(Res.string.zentra_setup_io))
    }
}
