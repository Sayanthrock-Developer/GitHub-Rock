package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import android.widget.Toast
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.Contributor
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import com.sayanthrock.githubrock.core.util.MarkdownBlock
import com.sayanthrock.githubrock.core.util.MarkdownBlockKind
import com.sayanthrock.githubrock.core.util.MarkdownRenderer
import com.sayanthrock.githubrock.core.util.ReleaseAssetClassifier
import com.sayanthrock.githubrock.core.util.ReleaseAssetInfo
import com.sayanthrock.githubrock.core.util.ReleaseNotes
import com.sayanthrock.githubrock.data.repository.offlineSavedCopyLabel
import com.sayanthrock.githubrock.core.util.ReleasePlatform
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockLazyScrollArea
import com.sayanthrock.githubrock.ui.components.RockScrollArea
import com.sayanthrock.githubrock.ui.components.RepositoryOperationLoader
import com.sayanthrock.githubrock.ui.components.RepositoryOperationSkeleton
import com.sayanthrock.githubrock.ui.components.RepositoryArtwork
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import java.util.Locale

internal enum class ReleaseFilter(val label: String) {
    Stable("Stable"),
    PreRelease("Pre-release"),
    All("All")
}

internal fun initialReleaseFilter(
    releases: List<Release>,
    initialTag: String?
): ReleaseFilter {
    val published = releases.filterNot(Release::draft)
    val linkedRelease = published.firstOrNull { it.tagName == initialTag }
    return when {
        linkedRelease?.prerelease == true -> ReleaseFilter.PreRelease
        linkedRelease != null -> ReleaseFilter.Stable
        published.any { !it.prerelease } -> ReleaseFilter.Stable
        published.any(Release::prerelease) -> ReleaseFilter.PreRelease
        else -> ReleaseFilter.All
    }
}

@Composable
fun RepositoryHubContent(
    repository: GitHubRepositoryModel?,
    releases: List<Release>,
    readme: String?,
    loading: Boolean,
    releasesLoading: Boolean,
    readmeLoading: Boolean,
    error: String?,
    releasesError: String?,
    readmeError: String?,
    initialTag: String? = null,
    translationTarget: String? = null,
    translatedBlocks: Map<Int, String> = emptyMap(),
    translationLoading: Boolean = false,
    translationError: String? = null,
    whatsNewTranslationTarget: String? = null,
    translatedReleaseTitle: String? = null,
    translatedReleaseBlocks: Map<Int, String> = emptyMap(),
    whatsNewTranslationLoading: Boolean = false,
    whatsNewTranslationError: String? = null,
    onSelectWhatsNewLanguage: (String) -> Unit = {},
    onTranslateWhatsNew: (Release, String) -> Unit = { _, _ -> },
    onClearWhatsNewTranslation: () -> Unit = {},
    onTranslate: (List<MarkdownBlock>, String) -> Unit = { _, _ -> },
    onClearTranslation: () -> Unit = {},
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDownload: (ReleaseAsset) -> Unit,
    onDownloadUrl: (String, String) -> Unit = { _, _ -> },
    contributors: List<Contributor> = emptyList(),
    contributorsLoading: Boolean = false,
    contributorsError: String? = null,
    contentListState: androidx.compose.foundation.lazy.LazyListState,
    installedStatus: InstalledRepoAppStatus? = null,
    offlineSavedAtEpochMillis: Long? = null,
    modifier: Modifier = Modifier
) {
    var showTranslationPicker by rememberSaveable { mutableStateOf(false) }
    var showWhatsNewTranslationPicker by rememberSaveable { mutableStateOf(false) }
    var showFullScreenReadme by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    // README / release-notes links: relative links resolve against this
    // repository and open natively; external links open in the browser
    // instead of being mistaken for native repository sections.
    val openReadmeLink: (String) -> Unit = { raw ->
        val resolved = resolveReadmeUrl(raw, repository)
        val repoPrefix = repository?.let { "https://github.com/${it.owner.login}/${it.name}" }
        val opened = when {
            resolved == null -> false
            // Download links stay inside the app: the file is fetched by the
            // in-app download queue and saved to Downloads, never handed to
            // a browser or a GitHub release page.
            com.sayanthrock.githubrock.core.util.InAppDownloadLinks.isDirectDownloadUrl(resolved) -> {
                onDownloadUrl(
                    resolved,
                    com.sayanthrock.githubrock.core.util.InAppDownloadLinks.fileNameFor(resolved)
                )
                true
            }
            raw.trim().startsWith("#") -> openReadmeExternalLink(context, resolved)
            repoPrefix != null && (resolved == repoPrefix || resolved.startsWith("$repoPrefix/")) -> {
                onOpenUrl(resolved); true
            }
            else -> openReadmeExternalLink(context, resolved)
        }
        if (!opened) {
            Toast.makeText(context, "This link cannot be opened", Toast.LENGTH_SHORT).show()
        }
    }
    LazyColumn(
        state = contentListState,
        modifier = modifier.fillMaxSize(),
        // Compact gutters use the full phone width; the bottom padding
        // reserves the floating navigation bar footprint so the last
        // README/stats content can scroll clear of it (no overlap).
        contentPadding = PaddingValues(
            start = RockSpacing.sm,
            top = RockSpacing.xs,
            end = RockSpacing.sm,
            bottom = LocalNavigationBottomInset.current + RockSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        if (loading && repository == null) {
            item(key = "loading") {
                RepositoryOperationSkeleton(
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        error?.let { message ->
            item(key = "error") { RepositoryErrorCard(message = message, onRetry = onRetry) }
        }

        offlineSavedAtEpochMillis?.let { savedAt ->
            item(key = "offline_saved_copy") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        offlineSavedCopyLabel(savedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        repository?.let { repo ->
            item(key = "hero") { RepositoryHubHero(repo, installedStatus) }
            item(key = "tools") { RepositoryQuickTools(repo, onOpenUrl) }
            item(key = "releases") {
                RepositoryReleasePanel(
                    releases = releases,
                    loading = releasesLoading,
                    error = releasesError,
                    initialTag = initialTag,
                    installedStatus = installedStatus,
                    onDownload = onDownload
                )
            }
            item(key = "stats") { RepositoryStats(repo, releases) }
            item(key = "actions") { RepositoryActionButtons(repo, onOpenUrl) }
            item(key = "pages") { RepositoryPagesSection(onOpenUrl) }
            item(key = "discussions") { RepositoryCommunitySection(onOpenUrl) }
            releases.firstOrNull { !it.draft }?.let { release ->
                item(key = "whats_new_${release.id}") {
                    WhatsNewCard(
                        release = release,
                        repository = repo,
                        onOpenUrl = openReadmeLink,
                        translationTarget = whatsNewTranslationTarget,
                        translatedTitle = translatedReleaseTitle,
                        translatedBlocks = translatedReleaseBlocks,
                        translationLoading = whatsNewTranslationLoading,
                        translationError = whatsNewTranslationError,
                        onTranslateClick = { showWhatsNewTranslationPicker = true }
                    )
                }
            }
        }

        item(key = "readme") {
            ReadmeTitle(
                translationTarget = translationTarget,
                translationLoading = translationLoading,
                readmeAvailable = readme != null,
                onTranslateClick = { showTranslationPicker = true },
                onCopyReadme = {
                    readme?.let { text ->
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("README", text))
                        Toast.makeText(context, "README copied", Toast.LENGTH_SHORT).show()
                    }
                },
                onFullScreenClick = { showFullScreenReadme = true }
            )
            if (translationLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            translationError?.let { message ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        Text(tr("Translation unavailable"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            when {
                readmeLoading -> {
                    RepositoryOperationLoader(
                        modifier = Modifier.fillMaxWidth(),
                        label = "Loading README",
                        compact = false
                    )
                }
                readme != null -> RepositoryMarkdownCard(readme, translatedBlocks, repository, openReadmeLink)
                readmeError != null -> {
                    GlassCard {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null)
                            Text(readmeError, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (contributorsLoading || contributorsError != null || contributors.isNotEmpty()) {
            item(key = "contributors") {
                ContributorsSection(contributors, contributorsLoading, contributorsError, onRetry)
            }
        }
    }
    if (showWhatsNewTranslationPicker) {
        WhatsNewTranslationPickerDialog(
            selectedLanguage = whatsNewTranslationTarget,
            loading = whatsNewTranslationLoading,
            error = whatsNewTranslationError,
            onDismiss = { showWhatsNewTranslationPicker = false },
            onClear = onClearWhatsNewTranslation,
            onSelect = onSelectWhatsNewLanguage,
            onTranslate = { language ->
                releases.firstOrNull { !it.draft }?.let { release ->
                    onTranslateWhatsNew(release, language)
                }
                showWhatsNewTranslationPicker = false
            }
        )
    }

    if (showTranslationPicker) {
        val blocks = readme?.let(MarkdownRenderer::render).orEmpty()
        TranslationPickerDialog(
            selectedLanguage = translationTarget,
            onDismiss = { showTranslationPicker = false },
            onSelect = { language ->
                if (language == null) onClearTranslation() else onTranslate(blocks, language)
                showTranslationPicker = false
            }
        )
    }

    if (showFullScreenReadme && readme != null) {
        FullScreenReadmeDialog(
            title = repository?.fullName ?: "README.md",
            markdown = readme,
            translatedBlocks = translatedBlocks,
            repository = repository,
            onCopy = {
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("README", readme))
                Toast.makeText(context, "README copied", Toast.LENGTH_SHORT).show()
            },
            onOpenUrl = openReadmeLink,
            onDismiss = { showFullScreenReadme = false }
        )
    }
}

@Composable
private fun TranslationPickerDialog(
    selectedLanguage: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Translate README")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Text(
                    tr("Google translation runs on-device after the language model is downloaded."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                RockLazyScrollArea(
                    modifier = Modifier.fillMaxWidth(),
                    maxHeight = 420.dp,
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    item {
                        TextButton(onClick = { onSelect(null) }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("Original"), modifier = Modifier.weight(1f))
                            if (selectedLanguage == null) Text(tr("✓"))
                        }
                    }
                    items(GoogleTranslationService.supportedLanguages, key = { it.code }) { language ->
                        TextButton(onClick = { onSelect(language.code) }, modifier = Modifier.fillMaxWidth()) {
                            Text(language.label, modifier = Modifier.weight(1f))
                            if (selectedLanguage == language.code) Text(tr("✓"))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } }
    )
}

@Composable
private fun RepositorySectionHeader(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RepositoryHubHero(repository: GitHubRepositoryModel, installedStatus: InstalledRepoAppStatus? = null) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
    ) {
        Column {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))) {
                RepositoryArtwork(repository = repository, compact = true)
            }
            Column(
                modifier = Modifier.padding(start = RockSpacing.sm, end = RockSpacing.sm, top = RockSpacing.xs, bottom = RockSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    RepositoryHubIcon(repository = repository)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tr("@") + repository.owner.login, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(repository.language ?: "Repository", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    RepositoryKindPill(repository)
                }
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        Box(Modifier.size(width = 28.dp, height = 6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                        Text(tr("REPOSITORY"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Text(repository.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 3)
                    Text(repository.fullName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                Text(
                    repository.description ?: "This repository does not have a description yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    installedStatus?.let { installed ->
                        val ver = installed.versionName?.let { " · v$it" }.orEmpty()
                        MiniPill(if (installed.installed) "Installed$ver" else "Not installed")
                    }
                    MiniPill(if (repository.private) "Private" else "Public")
                    repository.language?.let { MiniPill(it) }
                    if (repository.topics.any { it.equals("android", true) }) MiniPill("Android")
                    repository.topics.take(3).forEach { MiniPill(it) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    StatTile("Stars", compactCount(repository.stars), Modifier.weight(1f))
                    StatTile("Forks", compactCount(repository.forks), Modifier.weight(1f))
                    StatTile("Issues", compactCount(repository.openIssues), Modifier.weight(1f))
                }
                Text(
                    "Last updated ${repository.updatedAt.take(10).ifBlank { "Unknown" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RepositoryHubIcon(repository: GitHubRepositoryModel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.background)
    ) {
        when {
            !repository.previewImageUrl.isNullOrBlank() -> AsyncImage(
                model = repository.previewImageUrl,
                contentDescription = "${repository.name} application icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            repository.owner.avatarUrl.isNotBlank() -> AsyncImage(
                model = repository.owner.avatarUrl,
                contentDescription = "${repository.name} application icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = .28f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = .18f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Folder, contentDescription = "${repository.name} application icon")
            }
        }
    }
}

@Composable
private fun RepositoryKindPill(repository: GitHubRepositoryModel) {
    val isApp = repository.topics.any {
        it.equals("android", true) || it.equals("app", true) || it.endsWith("-app", true)
    }
    val label = when {
        repository.isTemplate -> "Template"
        isApp -> "Application"
        else -> "Repository"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = .14f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .32f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MiniPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .68f)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = RockSpacing.xxs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RepositoryQuickTools(repository: GitHubRepositoryModel, onOpenUrl: (String) -> Unit) {
    val base = repository.htmlUrl.trimEnd('/')
    val tools = listOf(
        Triple("Code", Icons.Default.Code, base),
        Triple("Issues", Icons.Default.Description, "$base/issues"),
        Triple("Pull requests", Icons.Default.Description, "$base/pulls"),
        Triple("Actions", Icons.Default.Build, "$base/actions"),
        Triple("Releases", Icons.Default.Download, "$base/releases")
    )
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        RepositorySectionHeader("Repository tools")
        tools.chunked(2).forEach { rowTools ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                rowTools.forEach { (label, icon, url) ->
                    Surface(
                        onClick = { onOpenUrl(url) },
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                    ) {
                        Row(Modifier.padding(RockSpacing.sm), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                            Surface(Modifier.size(32.dp), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)) {
                                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp)) }
                            }
                            Text(label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (rowTools.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RepositoryReleasePanel(
    releases: List<Release>,
    loading: Boolean,
    error: String?,
    initialTag: String?,
    installedStatus: InstalledRepoAppStatus? = null,
    onDownload: (ReleaseAsset) -> Unit
) {
    var filterName by rememberSaveable(initialTag, releases) {
        mutableStateOf(initialReleaseFilter(releases, initialTag).name)
    }
    val filter = ReleaseFilter.entries.firstOrNull { it.name == filterName } ?: ReleaseFilter.All
    val visibleReleases = releases.filterNot { it.draft }.filter { release ->
        when (filter) {
            ReleaseFilter.Stable -> !release.prerelease
            ReleaseFilter.PreRelease -> release.prerelease
            ReleaseFilter.All -> true
        }
    }
    var selectedTag by rememberSaveable(releases, filter, initialTag) {
        mutableStateOf(
            initialTag?.takeIf { tag -> visibleReleases.any { it.tagName == tag } }
                ?: visibleReleases.firstOrNull()?.tagName
        )
    }
    val selectedRelease = visibleReleases.firstOrNull { it.tagName == selectedTag }
        ?: visibleReleases.firstOrNull()
    val releaseAssets = selectedRelease?.assets.orEmpty()
    var selectedPlatformName by rememberSaveable(selectedRelease?.id) {
        mutableStateOf(ReleaseAssetClassifier.preferredPlatform(releaseAssets).name)
    }
    val selectedPlatform = ReleasePlatform.entries
        .firstOrNull { it.name == selectedPlatformName }
        ?: ReleasePlatform.Other
    val platformAssets = ReleaseAssetClassifier.assetsForPlatform(releaseAssets, selectedPlatform)
    var selectedAssetId by rememberSaveable(selectedRelease?.id, selectedPlatformName) {
        mutableStateOf(ReleaseAssetClassifier.preferredAsset(releaseAssets, selectedPlatform)?.id)
    }
    val selectedAsset = platformAssets.firstOrNull { it.id == selectedAssetId }
        ?: ReleaseAssetClassifier.preferredAsset(releaseAssets, selectedPlatform)
    val selectedAssetInfo = selectedAsset?.let { ReleaseAssetClassifier.classify(it.name) }

    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
            RepositorySectionHeader("Get the app")
            Text(
                tr("Choose a platform, version, and file from the publisher's GitHub Release."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(RockSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            ReleaseFilter.entries.forEach { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filterName = item.name },
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    label = {
                        Text(
                            item.label,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
        }
        }

        installedStatus?.let { installed ->
            val context = LocalContext.current
            val latestTag = visibleReleases.firstOrNull()?.tagName
            val updateAvailable = installed.installed && latestTag != null &&
                isNewerVersion(latestTag, installed.versionName)
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = .1f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = .3f))
            ) {
                Row(
                    Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (installed.installed) {
                                "Installed" + (installed.versionName?.let { " · v$it" } ?: "")
                            } else tr("Not installed"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            when {
                                updateAvailable -> "Update available · $latestTag"
                                installed.installed -> tr("You have the latest version shown here")
                                else -> tr("Download below to install")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (installed.installed) {
                        OutlinedButton(onClick = {
                            val intent = context.packageManager.getLaunchIntentForPackage(installed.packageName)
                            if (intent != null) context.startActivity(intent)
                            else Toast.makeText(context, "App cannot be opened", Toast.LENGTH_SHORT).show()
                        }) { Text(tr("Open app"), maxLines = 1, softWrap = false) }
                    }
                }
            }
        }

        when {
            loading -> GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    Text(tr("Loading releases…"))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            visibleReleases.isEmpty() -> GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    Text("No ${filter.label.lowercase(Locale.ROOT)} release found", fontWeight = FontWeight.Bold)
                    Text(
                        error ?: "This repository has no matching published release assets.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            selectedRelease == null -> GlassCard {
                Text(
                    tr("No matching release selected."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> GlassCard(contentPadding = PaddingValues(10.dp)) {
                val activeRelease = selectedRelease
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    ReleasePickerHeader(activeRelease)
                    ReleaseDropdown(
                        label = "Version",
                        value = activeRelease.tagName,
                        options = visibleReleases.map { it.tagName },
                        onSelected = { selectedTag = it }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReleasePlatformSelector(
                        assets = releaseAssets,
                        selected = selectedPlatform,
                        onSelected = { selectedPlatformName = it.name }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        ReleaseStepHeader(
                            number = 3,
                            title = tr("Choose a file"),
                            subtitle = tr("Tap a file to select it for download.")
                        )
                        if (platformAssets.isEmpty()) {
                            EmptyPlatformDownload(platform = selectedPlatform)
                        } else {
                            platformAssets.forEach { asset ->
                                ReleaseAssetOption(
                                    asset = asset,
                                    selected = asset.id == selectedAsset?.id,
                                    onSelected = { selectedAssetId = asset.id }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { selectedAsset?.let(onDownload) },
                        enabled = selectedAsset != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .semantics { contentDescription = "Download selected release asset" },
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(RockSpacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                selectedAsset?.let {
                                    if (installedStatus?.installed == true && isNewerVersion(activeRelease.tagName, installedStatus.versionName)) {
                                        "Update to ${activeRelease.tagName}"
                                    } else "Download for ${selectedPlatform.label}"
                                }
                                    ?: "No ${selectedPlatform.label} download",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                selectedAsset?.let { asset ->
                                    listOfNotNull(
                                        selectedAssetInfo?.format,
                                        selectedAssetInfo?.architecture,
                                        formatBytes(asset.size)
                                    ).joinToString(" · ")
                                } ?: "Try another platform or version",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2
                            )
                        }
                        Icon(Icons.Default.Lock, contentDescription = null)
                    }
                    ReleaseProtectionCard(
                        platform = selectedPlatform,
                        assetInfo = selectedAssetInfo
                    )
                    ReleasePermissionsCard(
                        platform = selectedPlatform,
                        assetInfo = selectedAssetInfo,
                        installedStatus = installedStatus
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseStepHeader(number: Int, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            modifier = Modifier.size(24.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    number.toString(),
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleasePickerHeader(release: Release) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))) {
    Box(Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .68f), MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .48f))))) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(RockSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(32.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Text(
                release.name?.takeIf(String::isNotBlank) ?: release.tagName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (release.prerelease) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = .13f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = .13f)
                    }
                ) {
                    Text(
                        if (release.prerelease) "Pre-release" else "Stable",
                        modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xxs),
                        color = if (release.prerelease) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    ReleaseNotes.formatPublishedIst(release.publishedAt)?.let { "Published $it" } ?: release.tagName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = RockSpacing.xxs)
                )
            }
        }
    }
    }
    }
}

@Composable
private fun ReleasePlatformSelector(
    assets: List<ReleaseAsset>,
    selected: ReleasePlatform,
    onSelected: (ReleasePlatform) -> Unit
) {
    val visiblePlatforms = ReleasePlatform.entries.filter { platform ->
        platform != ReleasePlatform.Other ||
            ReleaseAssetClassifier.assetsForPlatform(assets, ReleasePlatform.Other).isNotEmpty()
    }
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        ReleaseStepHeader(
            number = 2,
            title = tr("Choose your platform"),
            subtitle = tr("Available files are detected from the release asset names.")
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val columns = if (maxWidth < 360.dp || fontScale > 1.25f) 2 else 3
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                visiblePlatforms.chunked(columns).forEach { rowPlatforms ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        rowPlatforms.forEach { platform ->
                            val count = ReleaseAssetClassifier.assetsForPlatform(assets, platform).size
                            ReleasePlatformTile(
                                platform = platform,
                                count = count,
                                selected = selected == platform,
                                onClick = { onSelected(platform) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowPlatforms.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleasePlatformTile(
    platform: ReleasePlatform,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasFiles = count > 0
    val color = when {
        selected -> MaterialTheme.colorScheme.primary
        hasFiles -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .45f)
    }
    Surface(
        onClick = onClick,
        modifier = modifier
            .semantics { contentDescription = "Select ${platform.label} downloads" },
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = .13f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .46f)
        },
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = if (hasFiles) .42f else .22f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = RockSpacing.xs).heightIn(min = 62.dp),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(platformIcon(platform), contentDescription = null, tint = color)
                if (selected) {
                    Icon(
                        RockIcon.Check.vector(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(platform.label, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            Text(
                if (hasFiles) "$count ${if (count == 1) "file" else "files"}" else tr("No files"),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (hasFiles) 1f else .55f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (hasFiles) FontWeight.Normal else FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun EmptyPlatformDownload(platform: ReleasePlatform) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .36f))
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            Text("No ${platform.label} file in this release", fontWeight = FontWeight.Bold)
            Text(
                tr("Choose another platform or version. GitHub Rock only shows files the publisher actually uploaded."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleaseAssetOption(
    asset: ReleaseAsset,
    selected: Boolean,
    onSelected: () -> Unit
) {
    val info = ReleaseAssetClassifier.classify(asset.name)
    Surface(
        onClick = onSelected,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = .1f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .38f)
        },
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = .34f)
        )
    ) {
        Row(
            modifier = Modifier.padding(RockSpacing.sm).heightIn(min = 52.dp),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(Modifier.size(38.dp), shape = RoundedCornerShape(12.dp), color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .6f), border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .5f) else MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (selected) RockIcon.Check.vector() else Icons.Default.InsertDriveFile,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Text(
                    asset.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    if (selected) MiniPill(tr("Selected"))
                    MiniPill(info.format)
                    MiniPill(info.architecture)
                    MiniPill(formatBytes(asset.size))
                }
            }
        }
    }
}

@Composable
private fun ReleasePermissionsCard(
    platform: ReleasePlatform,
    assetInfo: ReleaseAssetInfo?,
    installedStatus: InstalledRepoAppStatus?
) {
    val isAndroidApk = platform == ReleasePlatform.Android && assetInfo?.format == "APK"
    val installed = installedStatus?.installed == true
    val permissions = if (installed) installedStatus?.requestedPermissions else null
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .36f))
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            Text(
                if (isAndroidApk && permissions != null) {
                    tr("App permissions") + " (${permissions.size})"
                } else {
                    tr("App permissions")
                },
                fontWeight = FontWeight.Bold
            )
            if (isAndroidApk && permissions != null) {
                if (permissions.isEmpty()) {
                    Text(
                        tr("The installed version requests no permissions."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    permissions.forEach { permission ->
                        Text(
                            permission.removePrefix("android.permission."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Text(
                tr(
                    releasePermissionsNote(
                        isAndroidApk = isAndroidApk,
                        installedOnPhone = installed,
                        installedPermissionCount = permissions?.size
                    )
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ReleaseProtectionCard(
    platform: ReleasePlatform,
    assetInfo: ReleaseAssetInfo?
) {
    val explanation = when {
        assetInfo?.isSupportFile == true ->
            "This publisher-supplied checksum or signature file is saved beside your other downloads."
        platform == ReleasePlatform.Android && assetInfo?.format == "APK" ->
            "A SHA-256 fingerprint is recorded after download. APK package details, permissions, SDK levels, and signing certificate are inspected before Android's installer opens."
        assetInfo?.format?.endsWith("module") == true ->
            "A SHA-256 fingerprint is recorded after download. This is a root module, not an app: install it from the Magisk, Zygisk or KernelSU app on a rooted device. GitHub Rock cannot flash it."
        platform == ReleasePlatform.Android && assetInfo?.format == "AAB" ->
            "A SHA-256 fingerprint is recorded after download. Android App Bundles are publishing artifacts and cannot be installed directly on a device."
        assetInfo != null ->
            "A SHA-256 fingerprint is recorded after download. ${platform.label} files are saved for sharing or transfer and cannot run on this Android device."
        else ->
            "Select a published file to enable the protected background download queue."
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = .08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = .24f))
    ) {
        Row(
            modifier = Modifier.padding(RockSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
            verticalAlignment = Alignment.Top
        ) {
            Surface(Modifier.size(36.dp), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiary.copy(alpha = .14f)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp)) }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                Text(tr("Standard download protection"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(
                    explanation,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    tr("A local fingerprint proves file consistency, not publisher identity, unless it is compared with a trusted checksum or signature."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private fun platformIcon(platform: ReleasePlatform): ImageVector = when (platform) {
    ReleasePlatform.Android -> Icons.Default.Android
    ReleasePlatform.Windows -> Icons.Default.DesktopWindows
    ReleasePlatform.Linux -> Icons.Default.Terminal
    ReleasePlatform.IOS -> Icons.Default.PhoneIphone
    ReleasePlatform.MacOS -> Icons.Default.LaptopMac
    ReleasePlatform.Other -> Icons.Default.InsertDriveFile
}

@Composable
private fun ReleaseDropdown(
    label: String,
    value: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        ReleaseStepHeader(
            number = 1,
            title = label,
            subtitle = tr("Pick the release version you want.")
        )
        Box {
            Surface(
                onClick = { if (options.isNotEmpty()) expanded = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .54f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        value.ifBlank { "Unavailable" },
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RepositoryStats(repository: GitHubRepositoryModel, releases: List<Release>) {
    val assetCount = releases.sumOf { it.assets.size }
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        RepositorySectionHeader("Stats")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            StatTile("Forks", compactCount(repository.forks), Modifier.weight(1f))
            StatTile("Stars", compactCount(repository.stars), Modifier.weight(1.25f))
            StatTile("Issues", compactCount(repository.openIssues), Modifier.weight(.85f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            StatTile("Release assets", assetCount.toString(), Modifier.weight(1f))
            StatTile("Language", repository.language ?: "Not detected", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .44f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .52f))
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RepositoryActionButtons(repository: GitHubRepositoryModel, onOpenUrl: (String) -> Unit) {
    val base = repository.htmlUrl.trimEnd('/')
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Button(
            onClick = { onOpenUrl("$base/issues") },
            modifier = Modifier.weight(1f).height(54.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Default.Description, contentDescription = null)
            Spacer(Modifier.width(RockSpacing.xs))
            Text(tr("Issues"))
        }
        OutlinedButton(
            onClick = { onOpenUrl("$base/security") },
            modifier = Modifier.weight(1f).height(54.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Default.Security, contentDescription = null)
            Spacer(Modifier.width(RockSpacing.xs))
            Text(tr("Security"))
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContributorsSection(
    contributors: List<Contributor>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        RepositorySectionHeader("Contributors")
        GlassCard {
            when {
                loading && contributors.isEmpty() -> LinearProgressIndicator(Modifier.fillMaxWidth())
                error != null && contributors.isEmpty() -> Column(
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onRetry) { Text(tr("Try again")) }
                }
                contributors.isEmpty() -> Text(
                    tr("No contributors yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
                ) {
                    contributors.forEach { contributor ->
                        ContributorAvatar(contributor)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContributorAvatar(contributor: Contributor) {
    val context = LocalContext.current
    var showMenu by remember(contributor.login) { mutableStateOf(false) }
    val profileUrl = contributor.htmlUrl.ifBlank { "https://github.com/${contributor.login}" }
    Box {
        Column(
            modifier = Modifier.width(76.dp)
                .combinedClickable(
                    onClick = {
                        if (!openReadmeExternalLink(context, profileUrl)) {
                            Toast.makeText(context, "This profile cannot be opened", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onLongClick = { showMenu = true }
                )
                .padding(vertical = RockSpacing.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            AsyncImage(
                model = contributor.avatarUrl,
                contentDescription = "${contributor.login} avatar",
                modifier = Modifier.size(56.dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Text(
                contributor.login,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${contributor.contributions} contributions",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text(tr("Open profile")) },
                onClick = { showMenu = false; openReadmeExternalLink(context, profileUrl) }
            )
            DropdownMenuItem(
                text = { Text(tr("Copy profile link")) },
                onClick = { showMenu = false; copyReadmeText(context, "Contributor profile", profileUrl) }
            )
            DropdownMenuItem(
                text = { Text(tr("Share profile")) },
                onClick = { showMenu = false; shareReadmeText(context, profileUrl) }
            )
        }
    }
}

@Composable
private fun WhatsNewCard(
    release: Release,
    repository: GitHubRepositoryModel?,
    onOpenUrl: (String) -> Unit,
    translationTarget: String?,
    translatedTitle: String?,
    translatedBlocks: Map<Int, String>,
    translationLoading: Boolean,
    translationError: String?,
    onTranslateClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RepositorySectionHeader("What’s New")
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)
            ) {
                TextButton(onClick = onTranslateClick, enabled = !translationLoading) {
                    Text(if (translationTarget == null) "Translate" else "Change language")
                }
            }
        }
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            translatedTitle ?: (release.name?.takeIf(String::isNotBlank) ?: release.tagName),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            release.tagName,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Text(
                        ReleaseNotes.formatPublishedIst(release.publishedAt) ?: "Unpublished",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (translationLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                translationError?.let {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Translation unavailable: $it",
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = onTranslateClick, enabled = !translationLoading) {
                            Text(tr("Retry"))
                        }
                    }
                }
                release.body?.takeIf(String::isNotBlank)?.let { body ->
                    val blocks = remember(body) {
                        MarkdownRenderer.render(body)
                    }
                    SelectionContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                        ) {
                            blocks.forEachIndexed { index, block ->
                                MarkdownBlockView(block, translatedBlocks[index] ?: block.text, repository, onOpenUrl)
                            }
                        }
                    }
                    ReleaseNotesActions(
                        title = release.name ?: release.tagName,
                        tag = release.tagName,
                        body = body,
                        url = release.htmlUrl
                    )
                } ?: Text(tr("No release notes were provided."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WhatsNewTranslationPickerDialog(
    selectedLanguage: String?,
    loading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onSelect: (String) -> Unit,
    onTranslate: (String) -> Unit
) {
    var selected by rememberSaveable(selectedLanguage) { mutableStateOf(selectedLanguage ?: "en") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Translate What’s New")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Text(
                    tr("Translate the release title and notes on-device. The original English source stays unchanged."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    tr("Target language"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RockLazyScrollArea(
                    modifier = Modifier.fillMaxWidth(),
                    maxHeight = 360.dp,
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    items(GoogleTranslationService.supportedLanguages, key = { it.code }) { language ->
                        TextButton(
                            onClick = { selected = language.code },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !loading
                        ) {
                            Text(language.label, modifier = Modifier.weight(1f))
                            if (selected == language.code) Text(tr("✓"))
                        }
                    }
                }
                error?.let {
                    Text(
                        "Translation unavailable: $it",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(selected)
                    onTranslate(selected)
                },
                enabled = !loading
            ) {
                Text(if (loading) "Translating…" else "Translate")
            }
        },
        dismissButton = {
            Row {
                if (selectedLanguage != null) {
                    TextButton(onClick = onClear, enabled = !loading) { Text(tr("Original")) }
                }
                TextButton(onClick = onDismiss, enabled = !loading) { Text(tr("Cancel")) }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadmeTitle(
    translationTarget: String?,
    translationLoading: Boolean,
    readmeAvailable: Boolean,
    onTranslateClick: () -> Unit,
    onCopyReadme: () -> Unit = {},
    onFullScreenClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.padding(RockSpacing.sm), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(RockSpacing.xs))
            Column {
                Text(tr("README.md"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(tr("Project documentation"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (readmeAvailable) {
                IconButton(onClick = onCopyReadme) {
                    Icon(Icons.Default.ContentCopy, contentDescription = tr("Copy README"))
                }
                IconButton(onClick = onFullScreenClick) {
                    Icon(Icons.Default.Fullscreen, contentDescription = tr("Full screen README"))
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)
            ) {
                TextButton(
                    onClick = onTranslateClick,
                    enabled = readmeAvailable && !translationLoading
                ) {
                    Text(if (translationTarget == null) "Translate" else "Change")
                }
            }
        }
    }
}

@Composable
private fun RepositoryMarkdownCard(
    markdown: String,
    translatedBlocks: Map<Int, String>,
    repository: GitHubRepositoryModel?,
    onOpenUrl: (String) -> Unit
) {
    val blocks = remember(markdown) { MarkdownRenderer.render(markdown) }
    val galleryImages = remember(blocks) { readmeGalleryImages(blocks) }
    var galleryIndex by remember(markdown) { mutableStateOf<Int?>(null) }
    // Small card padding: README text gets almost the full phone width
    // while staying large and readable.
    GlassCard(contentPadding = PaddingValues(10.dp)) {
        SelectionContainer {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalReadmeGallery provides ReadmeGalleryState(galleryImages) { galleryIndex = it }
                ) {
                    blocks.forEachIndexed { index, block -> MarkdownBlockView(block, translatedBlocks[index] ?: block.text, repository, onOpenUrl) }
                }
            }
            galleryIndex?.let { index ->
                ReadmeGalleryViewer(galleryImages, index, repository) { galleryIndex = null }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenReadmeDialog(
    title: String,
    markdown: String,
    translatedBlocks: Map<Int, String>,
    repository: GitHubRepositoryModel?,
    onCopy: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val blocks = remember(markdown) { MarkdownRenderer.render(markdown) }
    val galleryImages = remember(blocks) { readmeGalleryImages(blocks) }
    var galleryIndex by remember(markdown) { mutableStateOf<Int?>(null) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = tr("Close"))
                        }
                    },
                    actions = {
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Default.ContentCopy, contentDescription = tr("Copy README"))
                        }
                    }
                )
            }
        ) { padding ->
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = RockSpacing.sm, vertical = RockSpacing.sm)
                        .padding(bottom = RockSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalReadmeGallery provides ReadmeGalleryState(galleryImages) { galleryIndex = it }
                    ) {
                        blocks.forEachIndexed { index, block ->
                            MarkdownBlockView(block, translatedBlocks[index] ?: block.text, repository, onOpenUrl)
                        }
                    }
                }
            }
            galleryIndex?.let { index ->
                ReadmeGalleryViewer(galleryImages, index, repository) { galleryIndex = null }
            }
        }
    }
}

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    displayText: String = block.text,
    repository: GitHubRepositoryModel?,
    onOpenUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val linkResolver: (String) -> String? = { raw -> resolveReadmeUrl(raw, repository) }
    when (block.kind) {
        MarkdownBlockKind.Heading -> {
            val text = displayText
            val emojiRegex = remember { Regex("^([\\u2700-\\u27BF]|[\\uE000-\\uF8FF]|\\uD83C[\\uDC00-\\uDFFF]|\\uD83D[\\uDC00-\\uDFFF]|[\\u2011-\\u26FF]|\\uD83E[\\uDD10-\\uDDFF])\\s+(.*)") }
            val match = emojiRegex.find(text)
            val style = when (block.level) {
                1 -> MaterialTheme.typography.headlineLarge
                2 -> MaterialTheme.typography.headlineMedium
                3 -> MaterialTheme.typography.headlineSmall
                else -> MaterialTheme.typography.titleMedium
            }
            if (match != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = match.groupValues[1],
                            modifier = Modifier.padding(RockSpacing.sm),
                            style = style,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    InlineMarkdownText(
                        text.substringAfter(match.groupValues[1]).trim(),
                        style.copy(fontWeight = FontWeight.Bold),
                        onOpenUrl,
                        Modifier.weight(1f),
                        linkResolver
                    )
                }
            } else {
                InlineMarkdownText(text, style.copy(fontWeight = FontWeight.Bold), onOpenUrl, linkResolver = linkResolver)
            }
        }
        MarkdownBlockKind.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Text(tr("•"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyMedium, onOpenUrl, Modifier.weight(1f), linkResolver)
        }
        MarkdownBlockKind.Task -> Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.Top) {
            Text(if (block.checked) "☑" else "☐", color = MaterialTheme.colorScheme.primary)
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyMedium, onOpenUrl, Modifier.weight(1f), linkResolver)
        }
        MarkdownBlockKind.Alert -> Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = .08f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .22f))
        ) {
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyMedium, onOpenUrl, Modifier.padding(RockSpacing.sm), linkResolver)
        }
        MarkdownBlockKind.Quote -> Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = .08f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .22f))
        ) {
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant), onOpenUrl, Modifier.padding(RockSpacing.sm), linkResolver)
        }
        MarkdownBlockKind.Code -> {
            val scrollState = rememberSaveable(
                block.text,
                saver = androidx.compose.foundation.ScrollState.Saver
            ) { androidx.compose.foundation.ScrollState(0) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background.copy(alpha = .72f)
            ) {
              Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { copyReadmeText(context, "README code", block.text) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(RockSpacing.xxs))
                        Text(tr("Copy"))
                    }
                }
                Text(
                    block.text,
                    modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState).padding(RockSpacing.sm),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    softWrap = false
                )
              }
            }
        }
        MarkdownBlockKind.Divider -> HorizontalDivider()
        MarkdownBlockKind.Table -> block.table?.let { table ->
            val tableScrollKey = remember(table.headers, table.rows) {
                table.headers.joinToString("\u0000") + "\u0001" +
                    table.rows.joinToString("\u0002") { it.joinToString("\u0000") }
            }
            val scrollState = rememberSaveable(
                tableScrollKey,
                saver = androidx.compose.foundation.ScrollState.Saver
            ) { androidx.compose.foundation.ScrollState(0) }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .4f))
            ) {
                Column(Modifier.horizontalScroll(scrollState)) {
                    Row(Modifier.padding(RockSpacing.sm), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                        table.headers.forEach {
                            InlineMarkdownText(it, MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), onOpenUrl, Modifier.width(104.dp), linkResolver)
                        }
                    }
                    table.rows.forEach { row ->
                        HorizontalDivider()
                        Row(Modifier.padding(RockSpacing.sm), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                            row.forEach {
                                InlineMarkdownText(it, MaterialTheme.typography.bodySmall, onOpenUrl, Modifier.width(104.dp), linkResolver)
                            }
                        }
                    }
                }
            }
        }
        MarkdownBlockKind.Image -> MarkdownImage(block.image, repository, onOpenUrl)
        MarkdownBlockKind.ImageRow -> RenderMarkdownBlock(block, onOpenUrl, repository, displayText)
        MarkdownBlockKind.Details -> RenderMarkdownBlock(block, onOpenUrl, repository, displayText)
        MarkdownBlockKind.Paragraph -> InlineMarkdownText(displayText, MaterialTheme.typography.bodyLarge, onOpenUrl, linkResolver = linkResolver)
    }
}

@Composable
private fun RepositoryErrorCard(message: String, onRetry: () -> Unit) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text(message, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onRetry) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(RockSpacing.xs))
                Text(tr("Try again"))
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1_024 -> "%.1f KB".format(bytes / 1_024.0)
    else -> "$bytes B"
}

private fun compactCount(value: Int): String = when {
    value >= 1_000_000 -> {
        val whole = value / 1_000_000
        val decimal = (value % 1_000_000) / 100_000
        if (decimal == 0) "${whole}M" else "$whole.${decimal}M"
    }
    value >= 1_000 -> {
        val whole = value / 1_000
        val decimal = (value % 1_000) / 100
        if (decimal == 0) "${whole}k" else "$whole.${decimal}k"
    }
    else -> value.toString()
}


@Composable
internal fun ReleaseNotesActions(title: String?, tag: String?, body: String?, url: String?) {
    val context = LocalContext.current
    val text = remember(title, tag, body, url) { ReleaseNotes.shareText(title, tag, body, url) }
    Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        TextButton(onClick = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Release notes", text))
            Toast.makeText(context, "Release notes copied", Toast.LENGTH_SHORT).show()
        }) { Text(tr("Copy notes")) }
        TextButton(onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title ?: tag ?: "Release notes")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            if (runCatching { context.startActivity(Intent.createChooser(intent, "Share release notes")) }.isFailure) {
                Toast.makeText(context, "No app available to share", Toast.LENGTH_SHORT).show()
            }
        }) { Text(tr("Share notes")) }
    }
}


/** Numeric version compare for update detection; unknown versions are not newer. */
internal fun isNewerVersion(candidate: String?, installed: String?): Boolean {
    fun parts(v: String?): List<Int>? {
        val clean = v?.trim()?.removePrefix("v")?.removePrefix("V")?.substringBefore('-')?.substringBefore('+')
            ?: return null
        val nums = clean.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: return null }
        return nums.ifEmpty { null }
    }
    val a = parts(candidate) ?: return false
    val b = parts(installed) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
