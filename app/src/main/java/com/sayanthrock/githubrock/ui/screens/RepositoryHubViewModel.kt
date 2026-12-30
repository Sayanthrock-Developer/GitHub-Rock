package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.Contributor
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import com.sayanthrock.githubrock.core.util.ForkOptions
import com.sayanthrock.githubrock.core.util.MarkdownBlock
import com.sayanthrock.githubrock.core.util.MarkdownRenderer
import com.sayanthrock.githubrock.core.util.MarkdownBlockKind
import com.sayanthrock.githubrock.core.util.RepositoryReadmePolicy
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.data.repository.OfflineRepositoryCache
import com.sayanthrock.githubrock.data.repository.isOfflineSnapshotFailure
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State for the single-screen repository experience. */
data class RepositoryHubState(
    val repository: GitHubRepositoryModel? = null,
    val releases: List<Release> = emptyList(),
    val readme: String? = null,
    val loading: Boolean = true,
    val releasesLoading: Boolean = true,
    val readmeLoading: Boolean = true,
    val error: String? = null,
    val releasesError: String? = null,
    val readmeError: String? = null,
    val translationTarget: String? = null,
    val translatedBlocks: Map<Int, String> = emptyMap(),
    val translationLoading: Boolean = false,
    val translationError: String? = null,
    val whatsNewTranslationTarget: String? = null,
    val translatedReleaseTitle: String? = null,
    val translatedReleaseBlocks: Map<Int, String> = emptyMap(),
    val whatsNewTranslationLoading: Boolean = false,
    val whatsNewTranslationError: String? = null,
    val contributors: List<Contributor> = emptyList(),
    val contributorsLoading: Boolean = true,
    val contributorsError: String? = null,
    val isFavourite: Boolean = false,
    val isStarred: Boolean? = null,
    val starBusy: Boolean = false,
    val linkedTrackedAppId: Long? = null,
    val actionMessage: String? = null,
    val forkOwners: List<String> = emptyList(),
    val forkOwnersLoading: Boolean = false,
    val forkBusy: Boolean = false,
    val forkError: String? = null,
    val createdFork: GitHubRepositoryModel? = null,
    /** Set when the screen shows a saved offline copy instead of live data. */
    val offlineSavedAtEpochMillis: Long? = null
)

@HiltViewModel
class RepositoryHubViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val githubRepository: GitHubRepository,
    private val translationService: GoogleTranslationService,
    private val appPreferences: AppPreferences,
    private val trackedAppDao: TrackedAppDao,
    private val tokenStore: TokenStore,
    private val offlineCache: OfflineRepositoryCache
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repoName: String = checkNotNull(savedStateHandle["repo"])

    private val _state = MutableStateFlow(RepositoryHubState())
    val state: StateFlow<RepositoryHubState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var currentRepositoryId: Long? = null
    private var translationJob: Job? = null
    private var whatsNewTranslationJob: Job? = null

    val contentScrollIndex: Int
        get() = savedStateHandle[CONTENT_SCROLL_INDEX_KEY] ?: 0

    val contentScrollOffset: Int
        get() = savedStateHandle[CONTENT_SCROLL_OFFSET_KEY] ?: 0

    fun saveContentScrollPosition(index: Int, offset: Int) {
        savedStateHandle[CONTENT_SCROLL_INDEX_KEY] = index.coerceAtLeast(0)
        savedStateHandle[CONTENT_SCROLL_OFFSET_KEY] = offset.coerceAtLeast(0)
    }

    fun start(initialRepository: GitHubRepositoryModel?) {
        if (initialRepository?.id == currentRepositoryId && currentRepositoryId != null) return
        currentRepositoryId = initialRepository?.id
        _state.update {
            it.copy(
                repository = initialRepository ?: it.repository,
                loading = initialRepository == null && it.repository == null
            )
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(initialRepository) }
    }

    fun retry() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(_state.value.repository) }
    }

    init {
        viewModelScope.launch {
            val savedLanguage = appPreferences.whatsNewTranslationLanguage.first()
            _state.update { it.copy(whatsNewTranslationTarget = savedLanguage) }
        }
        viewModelScope.launch {
            appPreferences.favoriteRepositories.collect { favourites ->
                _state.update { it.copy(isFavourite = favourites.any { key -> key.equals("$owner/$repoName", ignoreCase = true) }) }
            }
        }
        refreshStarAndLinkState()
    }

    fun refreshStarAndLinkState() {
        viewModelScope.launch {
            val starred = githubRepository.isRepositoryStarred(owner, repoName)
            val linked = runCatchingPreservingCancellation { trackedAppDao.findBySource(owner, repoName) }.getOrNull()
            _state.update { it.copy(isStarred = starred, linkedTrackedAppId = linked?.id) }
        }
    }

    fun toggleFavourite() {
        val adding = !_state.value.isFavourite
        viewModelScope.launch {
            appPreferences.toggleFavoriteRepository("$owner/$repoName")
            _state.update {
                it.copy(actionMessage = if (adding) "Added $owner/$repoName to favourites" else "Removed $owner/$repoName from favourites")
            }
        }
    }

    fun toggleStar() {
        if (_state.value.starBusy) return
        val target = _state.value.isStarred != true
        _state.update { it.copy(starBusy = true) }
        viewModelScope.launch {
            val ok = githubRepository.setRepositoryStarred(owner, repoName, target)
            _state.update {
                it.copy(
                    starBusy = false,
                    isStarred = if (ok) target else it.isStarred,
                    actionMessage = when {
                        ok && target -> "Starred $owner/$repoName"
                        ok -> "Removed star from $owner/$repoName"
                        else -> "Could not update star. Sign in to GitHub and try again."
                    }
                )
            }
        }
    }

    fun trackRepository(
        packageName: String? = null,
        installedVersionName: String? = null,
        latestVersionName: String? = null,
        latestReleaseUrl: String? = null
    ) {
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                val existing = trackedAppDao.findBySource(owner, repoName)
                if (existing != null) {
                    val updated = existing.copy(
                        enabled = true,
                        permanentlyIgnored = false,
                        packageName = existing.packageName ?: packageName?.takeIf(String::isNotBlank),
                        installedVersionName = existing.installedVersionName ?: installedVersionName?.takeIf(String::isNotBlank),
                        latestVersionName = latestVersionName?.takeIf(String::isNotBlank) ?: existing.latestVersionName,
                        latestReleaseUrl = latestReleaseUrl?.takeIf(String::isNotBlank) ?: existing.latestReleaseUrl
                    )
                    trackedAppDao.upsert(updated)
                    existing.id
                } else {
                    trackedAppDao.upsert(
                        TrackedAppEntity(
                            sourceUrl = "https://github.com/$owner/$repoName",
                            owner = owner,
                            repository = repoName,
                            packageName = packageName?.takeIf(String::isNotBlank),
                            installedVersionName = installedVersionName?.takeIf(String::isNotBlank),
                            latestVersionName = latestVersionName?.takeIf(String::isNotBlank),
                            latestReleaseUrl = latestReleaseUrl?.takeIf(String::isNotBlank),
                            enabled = true
                        )
                    )
                }
            }.onSuccess { id ->
                _state.update {
                    it.copy(
                        linkedTrackedAppId = id,
                        actionMessage = "Tracking $owner/$repoName updates inside GitHub Rock."
                    )
                }
            }.onFailure {
                _state.update { it.copy(actionMessage = "Could not track updates for this repository.") }
            }
        }
    }

    fun unlinkFromRepo() {
        val id = _state.value.linkedTrackedAppId ?: run {
            _state.update { it.copy(actionMessage = "This repository is not linked to a tracked app.") }
            return
        }
        viewModelScope.launch {
            runCatchingPreservingCancellation { trackedAppDao.delete(id) }
                .onSuccess { _state.update { it.copy(linkedTrackedAppId = null, actionMessage = "Unlinked from this repo.") } }
                .onFailure { _state.update { it.copy(actionMessage = "Could not unlink. Try again.") } }
        }
    }

    fun consumeActionMessage() { _state.update { it.copy(actionMessage = null) } }

    private fun forkSignedIn(): Boolean {
        val signedIn = !tokenStore.guestMode() && tokenStore.read() != null
        if (!signedIn) _state.update { it.copy(forkError = "Guest mode is read-only. Sign in with GitHub to fork or sync.") }
        return signedIn
    }

    fun loadForkOwners() {
        if (_state.value.forkOwners.isNotEmpty() || _state.value.forkOwnersLoading) return
        if (!forkSignedIn()) return
        _state.update { it.copy(forkOwnersLoading = true, forkError = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation { githubRepository.forkOwners() }
                .onSuccess { owners -> _state.update { it.copy(forkOwners = owners, forkOwnersLoading = false) } }
                .onFailure { e -> _state.update { it.copy(forkOwnersLoading = false, forkError = ForkOptions.friendlyError(e, "load your accounts")) } }
        }
    }

    fun createFork(organization: String?, name: String, description: String, defaultBranchOnly: Boolean) {
        if (_state.value.forkBusy || !forkSignedIn()) return
        if (!ForkOptions.isValidRepositoryName(name)) {
            _state.update { it.copy(forkError = "Use a valid repository name.") }; return
        }
        _state.update { it.copy(forkBusy = true, forkError = null, createdFork = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                githubRepository.forkRepository(owner, repoName, organization, name, description, defaultBranchOnly)
            }.onSuccess { fork ->
                _state.update { it.copy(forkBusy = false, createdFork = fork, actionMessage = "Fork created: ${fork.fullName}") }
            }.onFailure { e ->
                _state.update { it.copy(forkBusy = false, forkError = ForkOptions.friendlyError(e, "create the fork")) }
            }
        }
    }

    fun syncFork() {
        if (_state.value.forkBusy || !forkSignedIn()) return
        val branch = _state.value.repository?.defaultBranch ?: "main"
        _state.update { it.copy(forkBusy = true, forkError = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation { githubRepository.syncFork(owner, repoName, branch) }
                .onSuccess { message -> _state.update { it.copy(forkBusy = false, actionMessage = message) }; retry() }
                .onFailure { e -> _state.update { it.copy(forkBusy = false, forkError = ForkOptions.friendlyError(e, "sync the fork")) } }
        }
    }

    fun selectWhatsNewTranslationLanguage(targetLanguage: String) {
        if (targetLanguage.isBlank()) return
        _state.update {
            it.copy(
                whatsNewTranslationTarget = targetLanguage,
                translatedReleaseTitle = null,
                translatedReleaseBlocks = emptyMap(),
                whatsNewTranslationLoading = false,
                whatsNewTranslationError = null
            )
        }
        viewModelScope.launch { appPreferences.setWhatsNewTranslationLanguage(targetLanguage) }
        // Auto-translate release notes for the current release right away.
        _state.value.releases.firstOrNull { !it.draft }?.let { translateWhatsNew(it, targetLanguage) }
    }

    fun clearWhatsNewTranslation() {
        whatsNewTranslationJob?.cancel()
        _state.update {
            it.copy(
                whatsNewTranslationTarget = null,
                translatedReleaseTitle = null,
                translatedReleaseBlocks = emptyMap(),
                whatsNewTranslationLoading = false,
                whatsNewTranslationError = null
            )
        }
        viewModelScope.launch { appPreferences.setWhatsNewTranslationLanguage(null) }
    }

    fun translateWhatsNew(release: Release, targetLanguage: String) {
        if (targetLanguage.isBlank()) return
        whatsNewTranslationJob?.cancel()
        whatsNewTranslationJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    whatsNewTranslationTarget = targetLanguage,
                    whatsNewTranslationLoading = true,
                    whatsNewTranslationError = null,
                    translatedReleaseTitle = null,
                    translatedReleaseBlocks = emptyMap()
                )
            }
            appPreferences.setWhatsNewTranslationLanguage(targetLanguage)
            runCatchingPreservingCancellation {
                val sourceTitle = release.name?.takeIf(String::isNotBlank) ?: release.tagName
                val title = translationService.translate(
                    text = sourceTitle,
                    targetLanguage = targetLanguage,
                    sourceLanguage = translationService.detectLanguage(sourceTitle) ?: "en"
                )
                val blocks = release.body
                    ?.takeIf(String::isNotBlank)
                    ?.let(MarkdownRenderer::render)
                    .orEmpty()
                val translatable = blocks.mapIndexedNotNull { index, block ->
                    if (block.kind.isTranslatable() && block.text.isNotBlank()) index to block.text else null
                }
                val translated = buildMap {
                    translatable.forEach { (index, text) ->
                        val sourceLanguage = translationService.detectLanguage(text) ?: "en"
                        put(index, translationService.translate(text, targetLanguage, sourceLanguage))
                    }
                }
                title to translated
            }.onSuccess { (title, blocks) ->
                _state.update {
                    it.copy(
                        whatsNewTranslationLoading = false,
                        translatedReleaseTitle = title,
                        translatedReleaseBlocks = blocks,
                        whatsNewTranslationError = null
                    )
                }
            }.onFailure { failure ->
                _state.update {
                    it.copy(
                        whatsNewTranslationLoading = false,
                        translatedReleaseTitle = null,
                        translatedReleaseBlocks = emptyMap(),
                        whatsNewTranslationError = failure.message ?: "Google translation is unavailable right now."
                    )
                }
            }
        }
    }

    fun translateReadme(blocks: List<MarkdownBlock>, targetLanguage: String) {
        if (targetLanguage.isBlank()) return
        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    translationTarget = targetLanguage,
                    translationLoading = true,
                    translationError = null,
                    translatedBlocks = emptyMap()
                )
            }
            runCatchingPreservingCancellation {
                val translatable = blocks.mapIndexedNotNull { index, block ->
                    if (block.kind.isTranslatable()) index to block.text else null
                }.filter { it.second.isNotBlank() }
                val documentSource = translationService.detectLanguage(
                    translatable
                        .take(MAX_LANGUAGE_DETECTION_BLOCKS)
                        .joinToString("\n") { it.second }
                )

                buildMap {
                    translatable.forEach { (index, text) ->
                        val sourceLanguage = translationService.detectLanguage(text) ?: documentSource
                        put(
                            index,
                            translationService.translate(
                                text = text,
                                targetLanguage = targetLanguage,
                                sourceLanguage = sourceLanguage
                            )
                        )
                    }
                }
            }.onSuccess { translated ->
                _state.update { it.copy(translationLoading = false, translatedBlocks = translated, translationError = null) }
            }.onFailure { failure ->
                _state.update {
                    it.copy(
                        translationLoading = false,
                        translatedBlocks = emptyMap(),
                        translationError = failure.message ?: "Google translation is unavailable right now."
                    )
                }
            }
        }
    }

    fun clearTranslation() {
        translationJob?.cancel()
        _state.update { it.copy(translationTarget = null, translatedBlocks = emptyMap(), translationLoading = false, translationError = null) }
    }

    private suspend fun load(initialRepository: GitHubRepositoryModel?) {

        _state.update {
            it.copy(
                loading = true,
                releasesLoading = true,
                readmeLoading = true,
                contributorsLoading = true,
                contributorsError = null,
                error = null,
                releasesError = null,
                readmeError = null,
                offlineSavedAtEpochMillis = null
            )
        }

        val repositoryResult = if (initialRepository != null) {
            Result.success(initialRepository)
        } else {
            runCatchingPreservingCancellation {
                githubRepository.repository(owner, repoName)
            }
        }
        val resolvedRepository = repositoryResult.getOrNull()

        if (resolvedRepository == null) {
            // Offline fallback only when the network itself failed. An HTTP
            // answer (404/403) stays an error so revoked private access or a
            // deleted repository is never masked by a saved copy.
            val failure = repositoryResult.exceptionOrNull()
            val snapshot = if (failure?.isOfflineSnapshotFailure() == true) {
                offlineCache.hubSnapshot(owner, repoName)
            } else {
                null
            }
            if (snapshot != null) {
                currentRepositoryId = snapshot.repository.id
                _state.update {
                    it.copy(
                        repository = snapshot.repository,
                        releases = snapshot.releases,
                        readme = snapshot.readme,
                        loading = false,
                        releasesLoading = false,
                        readmeLoading = false,
                        contributors = emptyList(),
                        contributorsLoading = false,
                        contributorsError = "Contributors are not part of the saved offline copy.",
                        error = null,
                        releasesError = null,
                        readmeError = null,
                        offlineSavedAtEpochMillis = snapshot.savedAtEpochMillis
                    )
                }
                return
            }
            _state.update {
                it.copy(
                    loading = false,
                    releasesLoading = false,
                    readmeLoading = false,
                    contributorsLoading = false,
                    error = when (val failure = repositoryResult.exceptionOrNull()) {
                        is retrofit2.HttpException -> if (failure.code() == 404) {
                            "This repository does not exist or your GitHub account cannot access it."
                        } else {
                            "Repository information is temporarily unavailable. Retry when the connection is stable."
                        }
                        else -> "Repository information is temporarily unavailable. Retry when the connection is stable."
                    }
                )
            }
            return
        }

        currentRepositoryId = resolvedRepository.id
        _state.update { it.copy(repository = resolvedRepository, loading = false) }

        coroutineScope {
            val releasesDeferred = async {
                runCatchingPreservingCancellation {
                    githubRepository.releases(owner, repoName)
                }
            }
            val contributorsDeferred = async {
                runCatchingPreservingCancellation {
                    githubRepository.contributors(owner, repoName)
                }
            }
            val readmeDeferred = async {
                runCatchingPreservingCancellation {
                    githubRepository.readme(
                        owner = owner,
                        repo = repoName,
                        ref = resolvedRepository.defaultBranch
                    )
                }
            }

            var releasesResult = releasesDeferred.await()
            // An empty release list is checked on GitHub once more before the
            // repository is shown as having no releases.
            if (releasesResult.getOrNull()?.isEmpty() == true) {
                releasesResult = runCatchingPreservingCancellation {
                    githubRepository.releases(owner, repoName)
                }
            }
            val contributorsResult = contributorsDeferred.await()
            val readmeResult = readmeDeferred.await()
            var readme = readmeResult.getOrNull()?.takeIf(String::isNotBlank)
            var releases = releasesResult.getOrDefault(emptyList())
            var releasesError = releasesResult.exceptionOrNull()?.let {
                "Release information is temporarily unavailable."
            }
            var readmeError = RepositoryReadmePolicy.errorMessage(
                readme = readme,
                failure = readmeResult.exceptionOrNull(),
                branch = resolvedRepository.defaultBranch
            )
            var offlineSavedAt: Long? = null

            val readmeFailure = readmeResult.exceptionOrNull()
            val readmeKnown = readmeResult.isSuccess ||
                (readmeFailure != null && RepositoryReadmePolicy.isMissing(readmeFailure))
            if (releasesResult.isSuccess && readmeKnown &&
                resolvedRepository.fullName.equals("$owner/$repoName", ignoreCase = true)
            ) {
                // Successful hub load: keep repo + README + releases for
                // offline reading. A 404 README is a known "no README",
                // saved as null instead of blocking the snapshot.
                offlineCache.saveHub(resolvedRepository, readme, releases)
            } else if (
                releasesResult.exceptionOrNull()?.isOfflineSnapshotFailure() == true ||
                readmeFailure?.isOfflineSnapshotFailure() == true
            ) {
                // Transport failure only: fill the failed parts from the
                // saved copy. HTTP failures keep their error above.
                offlineCache.hubSnapshot(owner, repoName)?.let { snapshot ->
                    if (releasesResult.exceptionOrNull()?.isOfflineSnapshotFailure() == true) {
                        releases = snapshot.releases
                        releasesError = null
                    }
                    if (readmeFailure?.isOfflineSnapshotFailure() == true) {
                        readme = snapshot.readme
                        readmeError = RepositoryReadmePolicy.errorMessage(
                            readme = readme,
                            failure = null,
                            branch = resolvedRepository.defaultBranch
                        )
                    }
                    offlineSavedAt = snapshot.savedAtEpochMillis
                }
            }

            _state.update { current ->
                current.copy(
                    releases = releases,
                    releasesLoading = false,
                    releasesError = releasesError,
                    readme = readme,
                    readmeLoading = false,
                    contributors = contributorsResult.getOrDefault(emptyList()),
                    contributorsLoading = false,
                    contributorsError = contributorsResult.exceptionOrNull()?.let {
                        "Contributors are temporarily unavailable."
                    },
                    readmeError = readmeError,
                    offlineSavedAtEpochMillis = offlineSavedAt
                )
            }
            // Auto-translate release notes after loading, switching app/repository,
            // or retrying, when a translation language is already chosen.
            val target = _state.value.whatsNewTranslationTarget
            if (!target.isNullOrBlank() && offlineSavedAt == null) {
                _state.value.releases.firstOrNull { !it.draft }?.let { translateWhatsNew(it, target) }
            }
        }
    }

    private companion object {
        fun MarkdownBlockKind.isTranslatable(): Boolean = when (this) {
            MarkdownBlockKind.Heading,
            MarkdownBlockKind.Paragraph,
            MarkdownBlockKind.Bullet,
            MarkdownBlockKind.Task,
            MarkdownBlockKind.Quote,
            MarkdownBlockKind.Alert -> true
            else -> false
        }

        const val MAX_LANGUAGE_DETECTION_BLOCKS = 8
        const val CONTENT_SCROLL_INDEX_KEY = "repository_hub_content_scroll_index"
        const val CONTENT_SCROLL_OFFSET_KEY = "repository_hub_content_scroll_offset"
    }
}

