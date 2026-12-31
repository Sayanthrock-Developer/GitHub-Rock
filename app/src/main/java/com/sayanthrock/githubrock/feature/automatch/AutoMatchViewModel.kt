package com.sayanthrock.githubrock.feature.automatch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@HiltViewModel
class AutoMatchViewModel @Inject constructor(
    private val repository: AutoMatchRepository
) : ViewModel() {
    private val _candidates = MutableStateFlow<List<MatchCandidate>>(emptyList())
    val candidates = _candidates.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning = _scanning.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _scanned = MutableStateFlow(false)
    val scanned = _scanned.asStateFlow()
    private val _lookedAt = MutableStateFlow(0)
    val lookedAt = _lookedAt.asStateFlow()
    private val _phase = MutableStateFlow("Importing matches…")
    val phase = _phase.asStateFlow()
    private val _importing = MutableStateFlow(false)
    val importing = _importing.asStateFlow()
    private val _importProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val importProgress = _importProgress.asStateFlow()
    private var scanJob: Job? = null
    private var importJob: Job? = null

    init { scan() }

    fun scan() {
        if (_scanning.value) return
        _scanning.value = true
        _lookedAt.value = 0
        scanJob = viewModelScope.launch {
            runCatching { repository.scanAndMatch { count, phase ->
                _lookedAt.value = count; _phase.value = phase
            } }
                .onSuccess { result ->
                    _candidates.value = result.candidates; _scanned.value = true
                    val linked = if (result.autoLinked.isEmpty()) ""
                        else "Auto-linked ${result.autoLinked.size} certain match(es) " +
                            "(${result.autoLinked.joinToString(", ")}); updates are checked in App updates. "
                    _message.value = linked + when {
                        result.candidates.isEmpty() && result.autoLinked.isEmpty() ->
                            "No matches found among launcher-visible apps. Apps without a launcher icon cannot be scanned without broad package access, which GitHub Rock does not request."
                        result.candidates.isEmpty() -> "No other matches need review."
                        else -> "Found ${result.candidates.size} possible match(es) to review. Nothing else is added until you confirm."
                    }
                }
                .onFailure { _message.value = it.message ?: "Auto-Match scan failed." }
            _scanning.value = false
        }
    }

    fun confirm(candidate: MatchCandidate) {
        viewModelScope.launch {
            runCatching { repository.confirm(candidate) }
                .onSuccess { msg ->
                    _message.value = msg
                    // Remove all candidates for this package once one is confirmed.
                    _candidates.value = _candidates.value.filterNot {
                        it.installed.packageName == candidate.installed.packageName }
                }
                .onFailure { _message.value = it.message ?: "Could not add this app." }
        }
    }

    fun reject(candidate: MatchCandidate) {
        repository.reject(candidate)
        _candidates.value = _candidates.value.filterNot { it.key == candidate.key }
    }

    fun dismissMessage() { _message.value = null }
    /** Import every exact-package match, one by one, with real progress. */
    fun importAllExact() {
        if (_importing.value) return
        val exact = _candidates.value
            .filter { !it.alreadyTracked && it.entry.sourceRepoUrl != null &&
                it.installed.packageName.equals(it.entry.packageName, true) }
            .distinctBy { it.installed.packageName }
        if (exact.isEmpty()) { _message.value = "No exact matches to import. Confirm a possible match below, or link an app manually."; return }
        _importing.value = true
        importJob = viewModelScope.launch {
            var done = 0; var failed = 0
            exact.forEach { candidate ->
                _importProgress.value = (done + 1) to exact.size
                runCatching { repository.confirm(candidate) }
                    .onSuccess {
                        _candidates.value = _candidates.value.filterNot {
                            it.installed.packageName == candidate.installed.packageName }
                    }
                    .onFailure { failed++ }
                done++
            }
            _importProgress.value = null
            _importing.value = false
            _message.value = "Imported ${done - failed} of ${exact.size} exact matches." +
                if (failed > 0) " $failed failed — confirm those one by one below." else " Updates for them are checked in App updates."
        }
    }

    fun cancelImport() {
        importJob?.cancel(); _importing.value = false; _importProgress.value = null
        _message.value = "Import cancelled. Apps already imported stay in App updates."
    }
}
