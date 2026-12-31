package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.copilot.CopilotModelChoice
import com.sayanthrock.githubrock.core.copilot.OFFICIAL_COPILOT_URL
import com.sayanthrock.githubrock.core.copilot.copilotChoiceSummary
import com.sayanthrock.githubrock.core.copilot.copilotPromptForClipboard
import com.sayanthrock.githubrock.core.files.OfficeCopilotPrompts
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.ui.components.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class CopilotFusionViewModel @Inject constructor(
    private val preferences: AppPreferences
) : ViewModel() {
    val choice: StateFlow<CopilotModelChoice> = preferences.copilotModelChoice
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CopilotModelChoice.FusionStandard)

    fun select(choice: CopilotModelChoice) {
        viewModelScope.launch { preferences.setCopilotModelChoice(choice) }
    }
}

@Composable
fun CopilotFusionEntryCard(onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Copilot Fusion"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    tr("Select Fusion from the model picker and let Copilot handle model selection."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Icon(Icons.Default.OpenInNew, contentDescription = tr("Open Copilot Fusion"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopilotFusionScreen(
    login: String?,
    onOpenGitHubUrl: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: CopilotFusionViewModel = hiltViewModel()
) {
    val choice by viewModel.choice.collectAsStateWithLifecycle()
    var prompt by rememberSaveable { mutableStateOf("") }
    var copied by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val promptForClipboard = copilotPromptForClipboard(prompt)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(tr("Copilot Fusion")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = tr("Back"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(18.dp, 18.dp, 18.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RockRadius.xl),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            tr("Let Copilot handle model selection"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            tr("Copilot Fusion automatically routes each task to suitable models and, when needed, an execution pattern such as single, cascade or critique."),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            if (login.isNullOrBlank()) {
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tr("Sign in required"), fontWeight = FontWeight.Bold)
                            Text(
                                tr("You are browsing as Guest. Sign in with a GitHub account that has Copilot access before using Copilot Fusion in official Copilot."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Model picker"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Your choice is saved in GitHub Rock. Model availability is controlled by your Copilot plan and organisation policies."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(CopilotModelChoice.entries, key = { it.storedValue }) { option ->
                val selected = option == choice
                GlassCard(
                    onClick = { viewModel.select(option) },
                    modifier = Modifier.semantics {
                        contentDescription = if (selected) "${option.label}, selected" else option.label
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(option.label, fontWeight = FontWeight.Bold)
                            Text(option.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(tr("Tell Copilot what you need"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = {
                                prompt = it
                                copied = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 4,
                            label = { Text(tr("Your request")) },
                            placeholder = { Text(tr("Example: Explain this error and suggest a fix")) }
                        )
                        Text(
                            copilotChoiceSummary(choice),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(promptForClipboard))
                                    copied = true
                                },
                                enabled = promptForClipboard.isNotEmpty()
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text(if (copied) "Copied" else "Copy request")
                            }
                            Button(onClick = { onOpenGitHubUrl(OFFICIAL_COPILOT_URL) }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text(tr("Open Copilot"))
                            }
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Office files with Copilot"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            tr("Creating and editing Word, Excel and PowerPoint files happens in the official Copilot app with a Microsoft 365 Copilot licence. Pick a shortcut to fill the request above, copy it, then open Copilot."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OfficeCopilotPrompts.shortcuts.forEach { shortcut ->
                            OutlinedButton(
                                onClick = {
                                    prompt = OfficeCopilotPrompts.promptFor(shortcut, null)
                                    copied = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr(shortcut.title)) }
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("How this works"), fontWeight = FontWeight.Bold)
                        Text(
                            tr("GitHub does not provide a supported Android API for running Copilot Fusion inside a third-party app, and GitHub Models has been retired. GitHub Rock therefore saves your Fusion preference and opens official Copilot, where Fusion runs with your account, plan and policies. It does not fake Copilot responses in-app."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            tr("Copy your request here, open Copilot, select your saved Fusion effort in its model picker, then paste and send."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
