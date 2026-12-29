package zed.rainxch.details.presentation.whatsnew

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import zed.rainxch.core.presentation.components.cards.summaryLanguage
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.domain.model.account.github.GithubRelease
import zed.rainxch.core.presentation.utils.formatIsoDateOrRaw
import zed.rainxch.details.domain.repository.DetailsRepository
import zed.rainxch.details.domain.repository.TranslationRepository
import zed.rainxch.details.presentation.model.SupportedLanguages
import zed.rainxch.details.presentation.model.TranslationState
import zed.rainxch.details.presentation.model.WhatsNewReleaseUi
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.failed_to_load
import zed.rainxch.githubstore.core.presentation.res.no_release_notes
import zed.rainxch.githubstore.core.presentation.res.translation_failed
import zed.rainxch.githubstore.core.presentation.res.sn_partial_translation

class DetailsWhatsNewViewModel(
    private val repositoryId: Long,
    private val owner: String,
    private val repo: String,
    private val sourceHost: String?,
    private val detailsRepository: DetailsRepository,
    private val translationRepository: TranslationRepository,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            DetailsWhatsNewState(deviceLanguageCode = summaryLanguage(translationRepository.getDeviceLanguageCode())),
        )
    val state = _state.asStateFlow()

    private var rawReleases: List<GithubRelease> = emptyList()
    private var noReleaseNotes: String = ""

    init {
        load()
    }

    fun retry() {
        load()
    }

    private val historySlots = Semaphore(2)

    suspend fun translateHistory(id: Long, target: String): String? {
        val release = rawReleases.firstOrNull { it.id == id } ?: return null
        val body = release.description?.takeIf { it.isNotBlank() } ?: return null
        return try {
            historySlots.withPermit { translationRepository.translate(body, target).translatedText }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private var translationJob: Job? = null

    fun translate(targetLanguageCode: String) {
        translationJob?.cancel()
        val body = rawReleases.firstOrNull { !it.description.isNullOrBlank() }?.description.orEmpty()
        if (body.isBlank()) return
        val retry = _state.value.translation.error != null
        val displayName = SupportedLanguages.all.firstOrNull { it.code == targetLanguageCode }?.displayName
        _state.update {
            it.copy(
                translation =
                    it.translation.copy(
                        isTranslating = true,
                        targetLanguageCode = targetLanguageCode,
                        targetLanguageDisplayName = displayName,
                        error = null,
                    ),
            )
        }
        translationJob = viewModelScope.launch {
            runCatching {
                translationRepository.translate(body, targetLanguageCode, retry = retry)
            }.onSuccess { result ->
                ensureActive()
                _state.update {
                    it.copy(
                        translation =
                            it.translation.copy(
                                isTranslating = false,
                                translatedText = result.translatedText,
                                isShowingTranslation = true,
                                detectedSourceLanguage = result.detectedSourceLanguage,
                                error = if (result.failedChunks > 0) getString(Res.string.sn_partial_translation) else null,
                            ),
                    )
                }
                rebuild()
            }.onFailure { failure ->
                if (failure is CancellationException) throw failure
                ensureActive()
                _state.update {
                    it.copy(
                        translation =
                            it.translation.copy(
                                isTranslating = false,
                                error = getString(Res.string.translation_failed),
                            ),
                    )
                }
            }
        }
    }

    fun toggleTranslation() {
        _state.update {
            it.copy(
                translation =
                    it.translation.copy(
                        isShowingTranslation = !it.translation.isShowingTranslation,
                    ),
            )
        }
        rebuild()
    }

    fun clearTranslation() {
        translationJob?.cancel()
        _state.update { it.copy(translation = TranslationState()) }
        rebuild()
    }

    fun showLanguagePicker() {
        _state.update {
            it.copy(
                isLanguagePickerVisible = true,
                languagePickerQuery = "",
                filteredLanguages = SupportedLanguages.all.toImmutableList(),
            )
        }
    }

    fun dismissLanguagePicker() {
        _state.update { it.copy(isLanguagePickerVisible = false) }
    }

    fun onLanguageQueryChange(query: String) {
        val filtered =
            if (query.isBlank()) {
                SupportedLanguages.all
            } else {
                SupportedLanguages.all.filter {
                    it.displayName.contains(query, ignoreCase = true) ||
                        it.code.contains(query, ignoreCase = true)
                }
            }
        _state.update { it.copy(languagePickerQuery = query, filteredLanguages = filtered.toImmutableList()) }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            if (noReleaseNotes.isBlank()) noReleaseNotes = getString(Res.string.no_release_notes)
            runCatching {
                val resolved =
                    if (owner.isNotBlank() && repo.isNotBlank()) {
                        detailsRepository.getRepositoryByOwnerAndName(owner, repo, sourceHost)
                    } else {
                        detailsRepository.getRepositoryById(repositoryId)
                    }
                val releases =
                    detailsRepository.getAllReleases(
                        owner = resolved.owner.login,
                        repo = resolved.name,
                        defaultBranch = resolved.defaultBranch,
                        sourceHost = sourceHost,
                    )
                resolved to releases
            }.onSuccess { (resolved, releases) ->
                rawReleases = releases
                _state.update { it.copy(isLoading = false, repoName = resolved.name) }
                rebuild()
            }.onFailure { _ ->
                _state.update { it.copy(isLoading = false, errorMessage = getString(Res.string.failed_to_load)) }
            }
        }
    }

    private fun rebuild() {
        val translation = _state.value.translation
        val primary = rawReleases.indexOfFirst { !it.description.isNullOrBlank() }
        val releases =
            rawReleases
                .mapIndexed { index, release ->
                    val isLatest = index == primary
                    val translated =
                        translation.translatedText
                            ?.takeIf { isLatest && translation.isShowingTranslation }
                    val body =
                        translated
                            ?: release.description?.takeIf { it.isNotBlank() }
                            ?: noReleaseNotes
                    WhatsNewReleaseUi(
                        id = release.id,
                        tagName = release.tagName,
                        publishedDate = formatIsoDateOrRaw(release.publishedAt),
                        body = body,
                        isHistory = index > primary && !release.description.isNullOrBlank(),
                    )
                }.toImmutableList()
        _state.update { it.copy(releases = releases) }
    }
}
