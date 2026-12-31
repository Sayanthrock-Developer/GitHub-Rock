package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.translation.TranslatorProvider
import com.sayanthrock.githubrock.core.translation.TranslatorService
import com.sayanthrock.githubrock.core.translation.TranslatorSettings
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.ui.components.TranslateText
import com.sayanthrock.githubrock.ui.icons.RockIcon
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TranslatorSettingsViewModel @Inject constructor(
    private val preferences: AppPreferences,
    val translatorService: TranslatorService,
) : ViewModel() {
    val settings: StateFlow<TranslatorSettings> = preferences.translatorSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranslatorSettings())

    fun setProvider(provider: TranslatorProvider) =
        viewModelScope.launch { preferences.setTranslatorProvider(provider) }

    fun setTargetLanguage(language: String) =
        viewModelScope.launch { preferences.setTranslatorTargetLanguage(language) }

    fun setAutoTranslate(enabled: Boolean) =
        viewModelScope.launch { preferences.setTranslatorAutoTranslate(enabled) }
}

/**
 * Translator settings: selectable free provider/model, target language and
 * auto-translate toggle, all editable at any time and persisted immediately.
 * This controls content translation only; it does not change the app UI
 * language, and all labels here are English.
 *
 * Not yet wired into navigation — the parent task adds the route and the
 * settings entry point.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslatorSettingsScreen(
    onBack: () -> Unit,
    viewModel: TranslatorSettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var sampleInput by remember { mutableStateOf("Hello, how are you?") }
    var sampleToTranslate by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Translator") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.Top,
        ) {
            Text(
                text = "Translation provider",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Free providers only, no key needed. If the selected " +
                    "provider fails or does not support a language, the next " +
                    "provider is tried automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            TranslatorProvider.entries.forEach { provider ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setProvider(provider) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = settings.provider == provider,
                        onClick = { viewModel.setProvider(provider) },
                    )
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(provider.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            provider.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text(
                text = "Target language",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            TranslatorSettings.targetLanguages.forEach { language ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setTargetLanguage(language.code) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = settings.normalizedTargetLanguage == language.code,
                        onClick = { viewModel.setTargetLanguage(language.code) },
                    )
                    Text(
                        text = language.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-translate",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "Translate content automatically instead of " +
                            "waiting for a Translate tap. You can change this anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.autoTranslate,
                    onCheckedChange = { viewModel.setAutoTranslate(it) },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text(
                text = "Try it",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = sampleInput,
                onValueChange = { sampleInput = it },
                label = { Text("Text to translate") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { sampleToTranslate = sampleInput },
                enabled = sampleInput.isNotBlank(),
            ) {
                Text("Translate")
            }
            sampleToTranslate?.takeIf { it.isNotBlank() }?.let { sample ->
                Spacer(Modifier.height(12.dp))
                // Keyed by the sample/settings inside TranslateText, so
                // changing provider or language re-translates; loading,
                // error and retry states are shown by the component.
                TranslateText(
                    text = sample,
                    settings = settings,
                    service = viewModel.translatorService,
                    autoTranslateOverride = true,
                )
            }
        }
    }
}
