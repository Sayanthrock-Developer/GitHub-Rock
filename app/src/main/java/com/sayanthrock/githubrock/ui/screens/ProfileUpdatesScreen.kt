package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.htmlUrl
import com.sayanthrock.githubrock.core.model.target
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.icons.RockIcon

enum class ProfileUpdateSection(val route: String, val title: String, val subtitle: String) {
    WhatsNew("whats-new", "What's New", "Recent GitHub Rock improvements"),
    Announcements("announcements", "Notifications", "Your GitHub notifications");
    companion object { fun fromRoute(value: String?) = entries.firstOrNull { it.route.equals(value, true) } ?: WhatsNew }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileUpdatesScreen(
    section: ProfileUpdateSection,
    onBack: () -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    onOpenNotificationTarget: (String, String, String, String?) -> Unit = { owner, repo, _, _ -> onOpenRepository(owner, repo) },
    translationViewModel: ProfileUpdatesTranslationViewModel = hiltViewModel()
) {
    if (section == ProfileUpdateSection.Announcements) {
        GitHubNotificationsScreen(onBack = onBack, onOpenRepository = onOpenRepository, onOpenNotificationTarget = onOpenNotificationTarget)
        return
    }

    val translationState by translationViewModel.state.collectAsState()
    val sourceTitle = "What's new"
    val sourceSubtitle = "Recent GitHub Rock improvements"
    val selectedLanguage = translationState.targetLanguage ?: "en"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            translationState.translated(sourceTitle),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            translationState.translated(sourceSubtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(RockIcon.Back.vector(), contentDescription = "Back")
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
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                WhatsNewTranslationCard(
                    selectedLanguage = selectedLanguage,
                    loading = translationState.loading,
                    error = translationState.error,
                    onSelectLanguage = translationViewModel::selectLanguage,
                    onTranslate = {
                        translationViewModel.translate(
                            whatsNewTranslatableTexts(sourceTitle, sourceSubtitle),
                            selectedLanguage
                        )
                    }
                )
            }

            items(whatsNewEntries, key = { it.version }) { entry ->
                WhatsNewEntryCard(
                    entry = entry,
                    translatedTitle = translationState.translated(entry.title),
                    translatedHighlights = entry.highlights.map { translationState.translated(it) }
                )
            }
        }
    }
}

@Composable
private fun WhatsNewEntryCard(
    entry: WhatsNewEntry,
    translatedTitle: String,
    translatedHighlights: List<String>
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    RockIcon.AutoAwesome.vector(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "GitHub Rock " + entry.version,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        entry.date,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                translatedTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            translatedHighlights.forEach { highlight ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(
                        highlight,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatsNewTranslationCard(
    selectedLanguage: String,
    loading: Boolean,
    error: String?,
    onSelectLanguage: (String) -> Unit,
    onTranslate: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val language = GoogleTranslationService.supportedLanguages.firstOrNull { it.code == selectedLanguage }
        ?: GoogleTranslationService.supportedLanguages.first()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        RockIcon.Public.vector(),
                        contentDescription = "Translate",
                        modifier = Modifier.padding(12.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column {
                    Text(tr("Translate"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Translate the What's New content without changing the original English source."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                tr("Target language"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box {
                Surface(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(RockIcon.Public.vector(), contentDescription = null)
                        Text(
                            language.label,
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(RockIcon.ArrowDropDown.vector(), contentDescription = "Choose language")
                    }
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    GoogleTranslationService.supportedLanguages.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                expanded = false
                                onSelectLanguage(option.code)
                            }
                        )
                    }
                }
            }

            Button(
                onClick = onTranslate,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(RockIcon.Public.vector(), contentDescription = null)
                }
                Text(
                    if (loading) "Translating…" else "Translate to " + language.label,
                    modifier = Modifier.padding(start = 10.dp),
                    fontWeight = FontWeight.Bold
                )
            }

            error?.let {
                Text(
                    tr("Translation unavailable: ") + it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GitHubNotificationsScreen(
    onBack: () -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    onOpenNotificationTarget: (String, String, String, String?) -> Unit = { owner, repo, _, _ -> onOpenRepository(owner, repo) },
    viewModel: GitHubNotificationsViewModel = hiltViewModel(),
    manageViewModel: ManageNotificationsViewModel = hiltViewModel()
) {
    var manageTab by rememberSaveable { mutableStateOf(0) } // 0 inbox, 1 subscriptions, 2 watched
    var selectedNotification by remember { mutableStateOf<GitHubNotification?>(null) }
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    // True only when a system notification would really be shown (runtime
    // permission plus the app-level system toggle).
    var notificationPermissionGranted by remember {
        mutableStateOf(NotificationPermission.canPost(context))
    }
    var notificationDeniedInSession by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notificationDeniedInSession = true
        notificationPermissionGranted = NotificationPermission.canPost(context)
    }
    val notificationAction = NotificationPermission.decideAction(
        state = NotificationPermission.state(context),
        deniedInSession = notificationDeniedInSession,
        showRationale = NotificationPermission.showRationale(context)
    )
    // Returning to the screen (or from a system notification) reloads the
    // list so unread state and the badge never go stale.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationPermissionGranted = NotificationPermission.canPost(context)
        viewModel.refresh()
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Column { Text(tr("Notifications"), fontWeight = FontWeight.Bold); Text(if (state.unreadCount == 0) "All caught up" else "${state.unreadCount} unread", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), contentDescription = "Back") } },
                actions = { IconButton(onClick = viewModel::refresh) { Icon(RockIcon.Refresh.vector(), contentDescription = "Refresh") } },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = state.filter is NotificationsFilter.All, onClick = { viewModel.setFilter(NotificationsFilter.All) }, label = { Text(tr("All")) })
                FilterChip(selected = state.filter is NotificationsFilter.Unread, onClick = { viewModel.setFilter(NotificationsFilter.Unread) }, label = { Text("Unread ${state.unreadCount}") })
                if (state.unreadCount > 0) AssistChip(onClick = viewModel::markAllRead, label = { Text(tr("Mark all read")) })
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Manage notifications"), fontWeight = FontWeight.Bold)
                FilterChip(selected = manageTab == 0, onClick = { manageTab = 0 }, label = { Text(tr("Inbox")) })
                FilterChip(selected = manageTab == 1, onClick = { manageTab = 1; manageViewModel.load() }, label = { Text(tr("Subscriptions")) })
                FilterChip(selected = manageTab == 2, onClick = { manageTab = 2; manageViewModel.load() }, label = { Text(tr("Watched repositories")) })
            }
            if (manageTab != 0) {
                ManageNotificationsPanel(manageTab, manageViewModel, onOpenRepository)
            } else {
            if (!notificationPermissionGranted) {
                Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tr("App notifications are off"), fontWeight = FontWeight.Bold)
                            Text(tr("Allow notifications so new GitHub activity reaches this device."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AssistChip(onClick = {
                            when (notificationAction) {
                                NotificationPermission.Action.REQUEST_PERMISSION ->
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                NotificationPermission.Action.OPEN_SETTINGS ->
                                    NotificationPermission.openSettings(context)
                                NotificationPermission.Action.NONE ->
                                    notificationPermissionGranted = NotificationPermission.canPost(context)
                            }
                        }, label = {
                            Text(
                                tr(
                                    if (notificationAction == NotificationPermission.Action.OPEN_SETTINGS) {
                                        "Open notification settings"
                                    } else {
                                        "Enable notifications"
                                    }
                                )
                            )
                        })
                    }
                }
            }
            state.error?.let { message -> Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) { Text(message, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer) } }
            state.actionError?.let { message -> Text(message, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
            if (state.loading) {
                AppLoadingIndicator(Modifier.padding(32.dp))
            } else if (state.visibleItems.isEmpty()) {
                Surface(Modifier.fillMaxWidth().padding(16.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(tr("No notifications"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(tr("GitHub has nothing matching this filter."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.visibleItems, key = { it.id }) { notification ->
                        NotificationCard(notification, onRead = { viewModel.markRead(notification.id) }, onOpen = {
                            viewModel.markRead(notification.id)
                            val owner = notification.repository.owner.login
                            val repoName = notification.repository.name
                            val target = notification.target()
                            if (owner.isNotBlank() && repoName.isNotBlank()) {
                                onOpenNotificationTarget(owner, repoName, target.section, target.targetId)
                            } else {
                                selectedNotification = notification
                            }
                        })
                    }
                    if (state.hasMore) item { LoadMoreRow(state.loadingMore, viewModel::loadMore) }
                }
            }
            }
        }
    }

    selectedNotification?.let { notification ->
        val fullName = notification.repository.fullName
        val owner = fullName.substringBefore('/', "").trim()
        val repoName = fullName.substringAfter('/', "").trim()
        val detailText = buildString {
            appendLine(notification.subject.title)
            appendLine("Repository: $fullName")
            appendLine("Type: ${notification.subject.type.replace('_', ' ')}")
            appendLine("Reason: ${notification.reason.replace('_', ' ')}")
            appendLine("Updated: ${notification.updatedAt.take(19).replace('T', ' ')}")
            append("Status: ${if (notification.unread) "Unread" else "Read"}")
        }
        AlertDialog(
            onDismissRequest = { selectedNotification = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        notification.subject.type.replace('_', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(notification.subject.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Reason: ${notification.reason.replace('_', ' ')}\n" +
                                "Updated: ${notification.updatedAt.take(19).replace('T', ' ')}\n" +
                                "State: ${if (notification.unread) "Unread" else "Read"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedNotification = null
                        if (owner.isNotBlank() && repoName.isNotBlank()) {
                            onOpenRepository(owner, repoName)
                        } else {
                            GitHubExternalLinkLauncher.open(context, notification.htmlUrl())
                        }
                    }
                ) { Text(tr("Open repository")) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { clipboardManager.setText(AnnotatedString(detailText)) }
                    ) { Text(tr("Copy")) }
                    TextButton(
                        onClick = {
                            selectedNotification = null
                            GitHubExternalLinkLauncher.open(context, notification.htmlUrl())
                        }
                    ) { Text(tr("Browser")) }
                    TextButton(onClick = { selectedNotification = null }) { Text(tr("Close")) }
                }
            }
        )
    }
}

@Composable
private fun ManageDropdown(label: String, options: List<Pair<String?, String>>, selected: String?, onSelect: (String?) -> Unit) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    Box { AssistChip(onClick = { expanded = true }, label = { Text(label + ": " + (options.firstOrNull { it.first == selected }?.second ?: "All")) })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { options.forEach { (value, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { expanded = false; onSelect(value) }) } } }
}

@Composable
private fun ManageNotificationsPanel(
    tab: Int,
    viewModel: ManageNotificationsViewModel,
    onOpenRepository: (String, String) -> Unit = { _, _ -> }
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    if (state.loading && !state.loaded) { AppLoadingIndicator(Modifier.padding(32.dp)); return }
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.error?.let { message -> item { Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) { Text(message, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer) } } }
        if (tab == 1) {
            item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Manual subscriptions"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("Threads you manually subscribed to, plus threads from repositories you watch. Participation and mentions stay in your inbox."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ManageDropdown("Reason", listOf(null to "All reasons", "manual" to "Manual", "subscribed" to "Watching repository"), state.reasonFilter, viewModel::setReason)
                    ManageDropdown("Repository", listOf(null to "All repositories") + state.repositories.map { it to it }, state.repositoryFilter, viewModel::setRepository)
                    ManageDropdown("Sort", listOf("least" to "Least recently updated", "most" to "Most recently updated"), if (state.sort == SubscriptionSort.LeastRecent) "least" else "most") { viewModel.setSort(if (it == "most") SubscriptionSort.MostRecent else SubscriptionSort.LeastRecent) }
                }
            } }
            if (state.visibleSubscriptions.isEmpty() && state.error == null) item { Text(tr("No subscriptions match these filters."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(state.visibleSubscriptions, key = { it.id }) { item ->
                GlassCard(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.subject.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.repository.fullName + " · " + if (item.reason == "manual") "Manual" else "Watching repository", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item.updatedAt.take(10), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {
                            val owner = item.repository.fullName.substringBefore('/', "").trim()
                            val repoName = item.repository.fullName.substringAfter('/', "").trim()
                            if (owner.isNotBlank() && repoName.isNotBlank()) onOpenRepository(owner, repoName)
                            else GitHubExternalLinkLauncher.open(context, item.htmlUrl())
                        }, label = { Text(tr("Open")) })
                        AssistChip(onClick = { viewModel.unsubscribe(item) }, label = { Text(if (item.reason == "manual") tr("Unsubscribe") else tr("Unwatch repository")) })
                    }
                } }
            }
        } else {
            item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Watched repositories"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("All activity and Ignore work here. Custom event types (issues, pull requests, releases, security alerts, discussions) are not available in GitHub's public API, so set those on GitHub."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AssistChip(onClick = { GitHubExternalLinkLauncher.open(context, "https://github.com/watching") }, label = { Text(tr("Custom watch options on GitHub")) })
            } }
            if (state.watched.isEmpty() && state.error == null) item { Text(tr("You are not watching any repositories."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(state.watched, key = { it.id }) { repo ->
                GlassCard(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(repo.fullName, fontWeight = FontWeight.SemiBold)
                    repo.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {
                            val owner = repo.fullName.substringBefore('/', "").trim()
                            val repoName = repo.fullName.substringAfter('/', "").trim()
                            if (owner.isNotBlank() && repoName.isNotBlank()) onOpenRepository(owner, repoName)
                            else GitHubExternalLinkLauncher.open(context, repo.htmlUrl.ifBlank { "https://github.com/" + repo.fullName })
                        }, label = { Text(tr("Open")) })
                        AssistChip(onClick = { viewModel.setWatchMode(repo, false) }, label = { Text(tr("All activity")) })
                        AssistChip(onClick = { viewModel.setWatchMode(repo, true) }, label = { Text(tr("Ignore")) })
                        AssistChip(onClick = { viewModel.unwatch(repo) }, label = { Text(tr("Unwatch")) })
                    }
                } }
            }
        }
    }
}

@Composable
private fun NotificationCard(notification: GitHubNotification, onRead: () -> Unit, onOpen: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(Modifier.size(10.dp), shape = MaterialTheme.shapes.small, color = if (notification.unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant) {}
                Column(Modifier.weight(1f)) {
                    Text(notification.subject.type.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(notification.subject.title, style = MaterialTheme.typography.titleMedium, fontWeight = if (notification.unread) FontWeight.Bold else FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (notification.unread) IconButton(onClick = onRead) { Icon(RockIcon.Check.vector(), contentDescription = "Mark as read") }
            }
            Text(notification.repository.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(notification.reason.replace('_', ' '), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LoadMoreRow(loading: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
        if (loading) AppLoadingIndicator(compact = true) else AssistChip(onClick = onClick, label = { Text(tr("Load more")) })
    }
}
