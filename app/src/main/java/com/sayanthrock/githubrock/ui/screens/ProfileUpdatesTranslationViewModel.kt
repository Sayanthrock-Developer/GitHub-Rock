package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUpdatesTranslationState(
    val targetLanguage: String? = null,
    /** Source English text -> translated text, for every What's New string. */
    val translations: Map<String, String> = emptyMap(),
    val loading: Boolean = false,
    val error: String? = null
) {
    fun translated(source: String): String = translations[source] ?: source
}

@HiltViewModel
class ProfileUpdatesTranslationViewModel @Inject constructor(
    private val translationService: GoogleTranslationService
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUpdatesTranslationState())
    val state: StateFlow<ProfileUpdatesTranslationState> = _state.asStateFlow()

    fun selectLanguage(targetLanguage: String) {
        if (targetLanguage.isBlank()) return
        _state.update {
            it.copy(
                targetLanguage = targetLanguage,
                translations = emptyMap(),
                loading = false,
                error = null
            )
        }
    }

    fun translate(texts: List<String>, targetLanguage: String) {
        if (targetLanguage.isBlank()) return
        val uniqueTexts = texts.filter { it.isNotBlank() }.distinct()
        if (uniqueTexts.isEmpty()) return
        _state.update {
            it.copy(
                targetLanguage = targetLanguage,
                loading = true,
                error = null
            )
        }
        viewModelScope.launch {
            runCatching {
                uniqueTexts
                    .map { text -> async { text to translationService.translate(text, targetLanguage, sourceLanguage = "en") } }
                    .awaitAll()
                    .toMap()
            }.onSuccess { translated ->
                _state.update {
                    if (it.targetLanguage != targetLanguage) it else it.copy(
                        translations = translated,
                        loading = false,
                        error = null
                    )
                }
            }.onFailure { failure ->
                _state.update {
                    if (it.targetLanguage != targetLanguage) it else it.copy(
                        loading = false,
                        error = failure.message ?: "Google translation is unavailable right now."
                    )
                }
            }
        }
    }

    fun clearTranslation() {
        _state.value = ProfileUpdatesTranslationState()
    }
}
