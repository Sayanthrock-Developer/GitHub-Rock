package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.diagnostics.BugReportHelper
import com.sayanthrock.githubrock.core.diagnostics.FeedbackCategory
import com.sayanthrock.githubrock.core.diagnostics.FeedbackTopic
import com.sayanthrock.githubrock.core.model.AppInformation
import com.sayanthrock.githubrock.core.model.CreateIssueRequest
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.util.AppCacheManager
import com.sayanthrock.githubrock.core.util.AppInformationProvider
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardSettingsDivider
import com.sayanthrock.githubrock.ui.components.StandardSettingsGroup
import com.sayanthrock.githubrock.ui.components.StandardSettingsRow
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DEVELOPER_GITHUB_URL = "https://github.com/SayanthRock"

@HiltViewModel
class BugReportViewModel @Inject constructor(
    private val api: GitHubRestApi
) : ViewModel() {
    var submitting by mutableStateOf(false); private set
    var errorMessage by mutableStateOf<String?>(null); private set
    var resultMessage by mutableStateOf<String?>(null); private set
    var submittedIssueNumber by mutableStateOf<Int?>(null); private set

    fun submitToGitHub(title: String, body: String, onSuccess: () -> Unit = {}) {
        if (title.isBlank()) {
            errorMessage = "Enter a short title for your feedback."
            return
        }
        viewModelScope.launch {
            submitting = true
            errorMessage = null
            runCatching {
                withContext(Dispatchers.IO) {
                    api.createIssue(
                        BugReportHelper.REPOSITORY_OWNER,
                        BugReportHelper.REPOSITORY_NAME,
                        CreateIssueRequest(title = title.trim(), body = body)
                    )
                }
            }.onSuccess { issue ->
                submittedIssueNumber = issue.number
                resultMessage = "Submitted GitHub issue #${issue.number}. Thank you!"
                onSuccess()
            }.onFailure { error ->
                errorMessage = error.message ?: "Could not submit the issue directly. Try opening in browser."
            }
            submitting = false
        }
    }

    fun clearError() {
        errorMessage = null
    }

    fun dismissResult() {
        resultMessage = null
        submittedIssueNumber = null
    }
}

@Composable
fun AppInformationScreen(
    onBack: () -> Unit,
    profile: GitHubUser? = null,
    onOpenDiagnostics: () -> Unit = {},
    onOpenGitHubUrl: (String) -> Unit = {},
    bugReportViewModel: BugReportViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val information = remember(context) { AppInformationProvider.read(context) }
    var showCapabilities by rememberSaveable { mutableStateOf(false) }
    var showCacheDialog by remember { mutableStateOf(false) }
    var cacheSizeBytes by remember { mutableStateOf(0L) }
    var cacheFeedback by remember { mutableStateOf<String?>(null) }
    var showFeedbackSheet by rememberSaveable { mutableStateOf(false) }
    var feedbackTitle by rememberSaveable { mutableStateOf("") }
    var feedbackDescription by rememberSaveable { mutableStateOf("") }
    // Saved by name, not as the enum itself: restoring an enum constant
    // that was renamed/removed in an update crashes saved-state restore.
    var feedbackCategoryName by rememberSaveable { mutableStateOf(FeedbackCategory.Bug.name) }
    val feedbackCategory = FeedbackCategory.entries.firstOrNull { it.name == feedbackCategoryName } ?: FeedbackCategory.Bug
    var feedbackTopicName by rememberSaveable { mutableStateOf(FeedbackTopic.Other.name) }
    val feedbackTopic = FeedbackTopic.entries.firstOrNull { it.name == feedbackTopicName } ?: FeedbackTopic.Other
    var includeDeviceInfo by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        cacheSizeBytes = withContext(Dispatchers.IO) { AppCacheManager.measure(context).totalBytes }
    }

    if (showCapabilities) {
        AndroidCapabilityCenterScreen(onBack = { showCapabilities = false })
        return
    }

    AppInformationContent(
        information = information,
        cacheSizeBytes = cacheSizeBytes,
        onBack = onBack,
        onOpenCapabilities = { showCapabilities = true },
        onOpenSystemSettings = {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                )
            }
        },
        onFollowDeveloper = {
            GitHubExternalLinkLauncher.open(context, DEVELOPER_GITHUB_URL)
        },
        onClearCacheClick = {
            scope.launch {
                cacheSizeBytes = withContext(Dispatchers.IO) { AppCacheManager.measure(context).totalBytes }
                showCacheDialog = true
            }
        },
        onShareLogsClick = onOpenDiagnostics,
        onReportBugClick = {
            bugReportViewModel.clearError()
            showFeedbackSheet = true
        },
        selfUpdateCard = { SelfUpdateCard(currentVersion = information.versionName) }
    )

    if (showCacheDialog) {
        AlertDialog(
            onDismissRequest = { showCacheDialog = false },
            title = { Text(tr("Clear app cache")) },
            text = {
                Text(
                    "Current cache size is ${AppCacheManager.formatBytes(cacheSizeBytes)}. " +
                        "Clearing cache removes temporary images and cached files without signing you out or deleting downloaded APKs."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCacheDialog = false
                        scope.launch {
                            val cleared = withContext(Dispatchers.IO) { AppCacheManager.clearCache(context) }
                            cacheSizeBytes = withContext(Dispatchers.IO) { AppCacheManager.measure(context).totalBytes }
                            cacheFeedback = "Cleared ${AppCacheManager.formatBytes(cleared.totalBytes)} of cached data."
                        }
                    }
                ) { Text(tr("Clear cache")) }
            },
            dismissButton = {
                TextButton(onClick = { showCacheDialog = false }) { Text(tr("Cancel")) }
            }
        )
    }

    cacheFeedback?.let { msg ->
        AlertDialog(
            onDismissRequest = { cacheFeedback = null },
            title = { Text(tr("Cache cleared")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { cacheFeedback = null }) { Text(tr("OK")) } }
        )
    }

    if (showFeedbackSheet) {
        val buildFormattedTitle = {
            BugReportHelper.formatIssueTitle(feedbackTitle, feedbackCategory)
        }
        val buildFormattedBody = {
            BugReportHelper.buildIssueBody(
                description = feedbackDescription,
                includeDeviceInfo = includeDeviceInfo,
                category = feedbackCategory,
                topic = feedbackTopic
            )
        }
        val openInBrowser = {
            onOpenGitHubUrl(
                BugReportHelper.newIssueBrowserUrl(
                    title = buildFormattedTitle(),
                    body = buildFormattedBody(),
                    labels = listOfNotNull(feedbackCategory.githubLabel)
                )
            )
            bugReportViewModel.clearError()
            showFeedbackSheet = false
        }

        SendFeedbackSheet(
            title = feedbackTitle,
            onTitleChange = {
                feedbackTitle = it
                if (bugReportViewModel.errorMessage != null) bugReportViewModel.clearError()
            },
            description = feedbackDescription,
            onDescriptionChange = {
                feedbackDescription = it
                if (bugReportViewModel.errorMessage != null) bugReportViewModel.clearError()
            },
            selectedCategory = feedbackCategory,
            onCategoryChange = { feedbackCategoryName = it.name },
            selectedTopic = feedbackTopic,
            onTopicChange = { feedbackTopicName = it.name },
            includeDeviceInfo = includeDeviceInfo,
            onIncludeDeviceInfoChange = { includeDeviceInfo = it },
            canSubmitDirectly = profile != null,
            submitting = bugReportViewModel.submitting,
            errorMessage = bugReportViewModel.errorMessage,
            onSubmit = {
                bugReportViewModel.submitToGitHub(
                    title = buildFormattedTitle(),
                    body = buildFormattedBody(),
                    onSuccess = {
                        showFeedbackSheet = false
                        feedbackTitle = ""
                        feedbackDescription = ""
                        feedbackCategoryName = FeedbackCategory.Bug.name
                        feedbackTopicName = FeedbackTopic.Other.name
                        includeDeviceInfo = true
                    }
                )
            },
            onOpenInBrowser = openInBrowser,
            onDismiss = {
                bugReportViewModel.clearError()
                showFeedbackSheet = false
            }
        )
    }

    bugReportViewModel.resultMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = bugReportViewModel::dismissResult,
            title = { Text(tr("Feedback sent")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = bugReportViewModel::dismissResult) { Text(tr("OK")) } },
            dismissButton = {
                bugReportViewModel.submittedIssueNumber?.let { issueNumber ->
                    TextButton(
                        onClick = {
                            onOpenGitHubUrl(BugReportHelper.issueBrowserUrl(issueNumber))
                            bugReportViewModel.dismissResult()
                        }
                    ) { Text(tr("View on GitHub")) }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppInformationContent(
    information: AppInformation,
    cacheSizeBytes: Long = 0L,
    onBack: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onFollowDeveloper: () -> Unit = {},
    onClearCacheClick: () -> Unit = {},
    onShareLogsClick: () -> Unit = {},
    onReportBugClick: () -> Unit = {},
    selfUpdateCard: (@Composable () -> Unit)? = null
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("App information"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), contentDescription = tr("Back")) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    tr("App info"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                )
            }
            item { AppHero(information, onFollowDeveloper) }
            if (selfUpdateCard != null) item { selfUpdateCard() }
            item { SectionTitle(tr("Application")) }
            item {
                InformationCard(
                    listOf(
                        "Version" to "${information.versionName} (${information.versionCode})",
                        "Application ID" to information.applicationId,
                        "Build type" to information.buildType,
                        "Requested permissions" to information.requestedPermissions.toString(),
                        "First installed" to information.firstInstalled,
                        "Last updated" to information.lastUpdated
                    )
                )
            }
            item { SectionTitle(tr("Current build")) }
            item {
                InformationCard(
                    listOf(
                        "Git commit" to information.gitCommit.take(12),
                        "Git ref" to information.gitRef,
                        "Built (UTC)" to information.buildTimestampUtc
                    )
                )
            }
            item { SectionTitle(tr("SDK information")) }
            item {
                InformationCard(
                    listOf(
                        "Minimum Android" to "API ${information.minimumSdk}",
                        "Compile Android" to "API ${information.compileSdk}",
                        "Target Android" to "API ${information.targetSdk}",
                        "Current device" to "Android ${information.androidVersion} · API ${information.deviceSdk}",
                        "Security patch" to information.securityPatch
                    )
                )
            }
            item { SectionTitle(tr("Device")) }
            item {
                InformationCard(
                    listOf(
                        "Model" to information.device,
                        "Supported ABIs" to information.supportedAbis.joinToString().ifBlank { "Not reported" }
                    )
                )
            }
            item { SectionTitle(tr("Support, Storage & Logs")) }
            item {
                StandardSettingsGroup {
                    StandardSettingsRow(
                        icon = RockIcon.Storage.vector(),
                        title = "Clear cache",
                        subtitle = "Current cache: ${AppCacheManager.formatBytes(cacheSizeBytes)} (keeps login & APKs)",
                        onClick = onClearCacheClick
                    )
                    StandardSettingsDivider()
                    StandardSettingsRow(
                        icon = RockIcon.Security.vector(),
                        title = "Share log file",
                        subtitle = "Preview and share redacted diagnostic logs",
                        onClick = onShareLogsClick
                    )
                    StandardSettingsDivider()
                    StandardSettingsRow(
                        icon = RockIcon.Chat.vector(),
                        title = tr("Send feedback"),
                        subtitle = tr("We read every report."),
                        onClick = onReportBugClick
                    )
                }
            }
            item {
                FilledTonalButton(
                    onClick = onOpenCapabilities,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(RockRadius.lg)
                ) {
                    Icon(RockIcon.Security.vector(), contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Android capabilities & permissions"), fontWeight = FontWeight.Bold)
                }
            }
            item {
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(RockRadius.lg)
                ) {
                    Icon(RockIcon.OpenInNew.vector(), contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Open Android app settings"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AppHero(information: AppInformation, onFollowDeveloper: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.xl),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_rock_logo),
                    contentDescription = tr("GitHub Rock application logo"),
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(RockRadius.lg))
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        information.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        information.versionName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        tr("Native GitHub client for repositories, issues, pull requests, builds, and app updates."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onFollowDeveloper,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .semantics { contentDescription = "Follow @SayanthRock on GitHub" },
                shape = RoundedCornerShape(RockRadius.lg),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_github_mark),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.inverseOnSurface
                )
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(tr("Follow @SayanthRock on GitHub"), fontWeight = FontWeight.ExtraBold)
                    Text(
                        tr("Opens the developer profile on GitHub"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(width = 5.dp, height = 22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun InformationCard(rows: List<Pair<String, String>>) {
    GlassCard {
        Column {
            rows.forEachIndexed { index, (label, value) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(RockRadius.md))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(RockIcon.Info.vector(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}
