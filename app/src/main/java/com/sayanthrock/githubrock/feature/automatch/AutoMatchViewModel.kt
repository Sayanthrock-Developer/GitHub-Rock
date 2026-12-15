package com.sayanthrock.githubrock.feature.automatch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    fun scan() {
        if (_scanning.value) return
        _scanning.value = true
        viewModelScope.launch {
            runCatching { repository.scanAndMatch() }
                .onSuccess { _candidates.value = it; _scanned.value = true
                    _message.value = if (it.isEmpty())
                        "No matches found among launcher-visible apps. Apps without a launcher icon cannot be scanned without broad package access, which GitHub Rock does not request."
                    else "Found ${it.size} possible match(es). Nothing is added until you confirm." }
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
}
