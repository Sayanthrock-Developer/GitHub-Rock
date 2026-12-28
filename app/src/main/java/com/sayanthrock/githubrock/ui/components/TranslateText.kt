package com.sayanthrock.githubrock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.translation.TranslationException
import com.sayanthrock.githubrock.core.translation.TranslatorProvider
import com.sayanthrock.githubrock.core.translation.TranslatorService
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.translation.TranslatorSettings
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException

/**
 * Reusable translated-text block for content such as release notes or
 * descriptions.
 *
 * Shows the original text, with a Translate action, unless
 * [TranslatorSettings.autoTranslate] (or [autoTranslateOverride]) is on, in
 * which case translation starts automatically. Once translated, the user
 * can toggle between Original and Translated and copy the shown text.
 * Loading, error and retry states are handled here; on error the original
 * text stays visible. UI labels are English only.
 */
@Composable
fun TranslateText(
    text: String,
    settings: TranslatorSettings,
    service: TranslatorService,
    modifier: Modifier = Modifier,
    sourceLanguage: String? = null,
    autoTranslateOverride: Boolean? = null,
) {
    val autoTranslate = autoTranslateOverride ?: settings.autoTranslate
    val clipboard = LocalClipboardManager.current

    var translated by remember(text, settings, sourceLanguage) { mutableStateOf<String?>(null) }
    var providerUsed by remember(text, settings, sourceLanguage) {
        mutableStateOf<TranslatorProvider?>(null)
    }
    var loading by remember(text, settings, sourceLanguage) { mutableStateOf(false) }
    var error by remember(text, settings, sourceLanguage) { mutableStateOf<String?>(null) }
    var showingTranslated by remember(text, settings, sourceLanguage, autoTranslate) {
        mutableStateOf(autoTranslate)
    }
    var requested by remember(text, settings, sourceLanguage, autoTranslate) {
        mutableStateOf(autoTranslate)
    }
    var retryCount by remember(text, settings, sourceLanguage) { mutableIntStateOf(0) }

    LaunchedEffect(text, settings, sourceLanguage, requested, retryCount) {
        if (!requested || text.isBlank() || translated != null) return@LaunchedEffect
        loading = true
        error = null
        try {
            val result = service.translate(text, settings, sourceLanguage)
            translated = result.text
            providerUsed = result.providerUsed
            showingTranslated = true
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: TranslationException) {
            error = failure.message ?: "Translation failed. Please try again."
        } catch (failure: Exception) {
            error = "Translation failed. Please try again."
        } finally {
            loading = false
        }
    }

    val shownText = if (showingTranslated) translated ?: text else text
    val targetLabel = TranslatorSettings.targetLanguages
        .firstOrNull { it.code == settings.normalizedTargetLanguage }?.label
        ?: settings.normalizedTargetLanguage

    Column(modifier = modifier) {
        Text(text = shownText, style = MaterialTheme.typography.bodyMedium)

        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Translating to $targetLabel…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            when {
                loading -> Unit
                error != null -> TextButton(onClick = { retryCount++ }) {
                    Text("Retry")
                }
                translated == null -> TextButton(
                    onClick = {
                        requested = true
                        showingTranslated = true
                    },
                ) {
                    Text("Translate to $targetLabel")
                }
                else -> TextButton(onClick = { showingTranslated = !showingTranslated }) {
                    Text(if (showingTranslated) "Show original" else "Show translated")
                }
            }
            TextButton(onClick = { clipboard.setText(AnnotatedString(shownText)) }) {
                Text("Copy")
            }
        }

        providerUsed?.takeIf { showingTranslated && translated != null }?.let { provider ->
            Text(
                text = "Translated with ${provider.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Supplies the saved translator settings + service to content screens. */
@HiltViewModel
class ContentTranslateViewModel @Inject constructor(
    preferences: AppPreferences,
    val translatorService: TranslatorService,
) : ViewModel() {
    val settings: StateFlow<TranslatorSettings> = preferences.translatorSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranslatorSettings())
}

/**
 * [TranslateText] wired to the saved translator settings, for real content
 * such as issue bodies. Before this, the translator provider / target
 * language / auto-translate choices only affected the sample text on the
 * Translator settings screen itself; issue and pull-request text could not
 * be translated at all. Auto-translate starts only when the user turned it
 * on in Settings; otherwise a Translate button is shown.
 */
@Composable
fun ContentTranslateText(
    text: String,
    modifier: Modifier = Modifier,
    viewModel: ContentTranslateViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    TranslateText(
        text = text,
        settings = settings,
        service = viewModel.translatorService,
        modifier = modifier,
    )
}
