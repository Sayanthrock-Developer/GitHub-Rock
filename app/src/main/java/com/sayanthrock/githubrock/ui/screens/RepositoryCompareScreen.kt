package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Parses `owner/repo`, a GitHub link, an SSH clone address or a `.git` link. */
object RepositoryCompareInput {
    data class RepoRef(val owner: String, val repo: String) {
        val fullName: String get() = "$owner/$repo"
    }

    private val segment = Regex("[A-Za-z0-9_.-]+")

    fun parse(raw: String): RepoRef? {
        var value = raw.trim().trim('"', '\'', '<', '>')
        if (value.isEmpty()) return null
        value = value.substringBefore('?').substringBefore('#').trim()
        value = when {
            value.startsWith("git@github.com:", ignoreCase = true) ->
                value.substringAfter(':')
            value.startsWith("ssh://git@github.com/", ignoreCase = true) ->
                value.substringAfter("github.com/")
            value.contains("github.com/", ignoreCase = true) ->
                value.substringAfter("github.com/")
            else -> value
        }
        value = value.trim('/').removeSuffix(".git").trim('/')
        val parts = value.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        if (!segment.matches(owner) || !segment.matches(repo)) return null
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        return RepoRef(owner, repo)
    }
}

enum class CompareWinner { Left, Right, Tie, None }

object RepositoryCompareLogic {
    fun higher(left: Long, right: Long): CompareWinner = when {
        left > right -> CompareWinner.Left
        right > left -> CompareWinner.Right
        else -> CompareWinner.Tie
    }

    fun lower(left: Long, right: Long): CompareWinner = higher(right, left)

    fun newer(leftIso: String?, rightIso: String?): CompareWinner {
        val left = leftIso?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val right = rightIso?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (left == null || right == null) return CompareWinner.None
        return when {
            left.isAfter(right) -> CompareWinner.Left
            right.isAfter(left) -> CompareWinner.Right
            else -> CompareWinner.Tie
        }
    }
}

data class ComparedRepository(
    val repository: GitHubRepositoryModel,
    val latestRelease: Release? = null,
    val releaseUnavailable: Boolean = false,
)

@HiltViewModel
class RepositoryCompareViewModel @Inject constructor(
    private val api: GitHubRestApi,
) : ViewModel() {
    data class State(
        val loading: Boolean = false,
        val error: String? = null,
        val left: ComparedRepository? = null,
        val right: ComparedRepository? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun compare(leftInput: String, rightInput: String) {
        val leftRef = RepositoryCompareInput.parse(leftInput)
        val rightRef = RepositoryCompareInput.parse(rightInput)
        when {
            leftRef == null -> {
                _state.update { it.copy(error = "Enter the first repository as owner/repo or paste its GitHub link.") }
                return
            }
            rightRef == null -> {
                _state.update { it.copy(error = "Enter the second repository as owner/repo or paste its GitHub link.") }
                return
            }
            leftRef.fullName.equals(rightRef.fullName, ignoreCase = true) -> {
                _state.update { it.copy(error = "Choose two different repositories to compare.") }
                return
            }
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val leftDeferred = async { fetch(leftRef) }
                val rightDeferred = async { fetch(rightRef) }
                val left = leftDeferred.await()
                val right = rightDeferred.await()
                _state.update { it.copy(loading = false, error = null, left = left, right = right) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = friendlyError(error)) }
            }
        }
    }

    private suspend fun fetch(ref: RepositoryCompareInput.RepoRef): ComparedRepository {
        val repository = try {
            api.repository(ref.owner, ref.repo)
        } catch (error: HttpException) {
            throw CompareFetchException(ref, error)
        } catch (error: IOException) {
            throw CompareFetchException(ref, error)
        }
        var release: Release? = null
        var unavailable = false
        try {
            release = api.latestRelease(ref.owner, ref.repo)
        } catch (error: HttpException) {
            // 404 is GitHub's real answer for "no latest release yet".
            if (error.code() != 404) unavailable = true
        } catch (error: IOException) {
            unavailable = true
        }
        return ComparedRepository(repository, release, unavailable)
    }

    private class CompareFetchException(
        val ref: RepositoryCompareInput.RepoRef,
        cause: Exception,
    ) : Exception(cause)

    private fun friendlyError(error: Exception): String {
        val fetchError = error as? CompareFetchException
        val ref = fetchError?.ref?.fullName
        val cause = fetchError?.cause ?: error
        return when (cause) {
            is HttpException -> when (cause.code()) {
                401 -> "Sign in again, then compare."
                403, 429 -> "GitHub rate limit reached. Wait a little, or sign in for a higher limit, then try again."
                404 -> "${ref ?: "Repository"} was not found, or it is private without access for this account."
                else -> "GitHub could not load ${ref ?: "the repository"} (error ${cause.code()}). Try again."
            }
            is IOException -> "No connection. Check the internet and try again."
            else -> "Could not compare the repositories. Try again."
        }
    }
}

@Composable
fun RepositoryCompareScreen(
    onBack: () -> Unit,
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    viewModel: RepositoryCompareViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var leftInput by rememberSaveable { mutableStateOf("") }
    var rightInput by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = StandardScreenPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            RockScreenHeroHeader(
                title = tr("Compare repositories"),
                eyebrow = tr("EXPLORE"),
                subtitle = tr("Two repositories, side by side, with real GitHub numbers"),
                onBack = onBack,
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompareInputField(
                        label = tr("First repository"),
                        value = leftInput,
                        onValueChange = { leftInput = it },
                        onPaste = { clipboard.getText()?.text?.let { leftInput = it } },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                val held = leftInput
                                leftInput = rightInput
                                rightInput = held
                            },
                            enabled = !state.loading,
                        ) { Text(tr("Swap")) }
                    }
                    CompareInputField(
                        label = tr("Second repository"),
                        value = rightInput,
                        onValueChange = { rightInput = it },
                        onPaste = { clipboard.getText()?.text?.let { rightInput = it } },
                    )
                    Button(
                        onClick = { viewModel.compare(leftInput, rightInput) },
                        enabled = !state.loading && leftInput.isNotBlank() && rightInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(if (state.loading) tr("Comparing…") else tr("Compare"))
                    }
                    Text(
                        tr("Paste owner/repo or a GitHub link. Private repositories need sign-in with access."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        state.error?.let { error ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        val left = state.left
        val right = state.right
        if (left != null && right != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ComparedHeader(left, Modifier.weight(1f)) { onOpenRepo(left.repository) }
                    ComparedHeader(right, Modifier.weight(1f)) { onOpenRepo(right.repository) }
                }
            }
            item { CompareRows(left, right) }
            item {
                Text(
                    tr("Highlighted rows only show the higher, lower or newer real value. That alone does not prove which project is better."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompareInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onPaste: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { Text("owner/repo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onPaste) { Text(tr("Paste link")) }
        }
    }
}

@Composable
private fun ComparedHeader(
    compared: ComparedRepository,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val repo = compared.repository
    GlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (repo.owner.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = repo.owner.avatarUrl,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(CircleShape),
                )
            }
            Text(
                repo.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                repo.fullName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                repo.description?.takeIf { it.isNotBlank() } ?: tr("No description"),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Open"))
            }
        }
    }
}

private data class CompareRow(
    val label: String,
    val left: String,
    val right: String,
    val winner: CompareWinner = CompareWinner.None,
    val winnerNote: String? = null,
)

@Composable
private fun CompareRows(left: ComparedRepository, right: ComparedRepository) {
    val a = left.repository
    val b = right.repository
    val rows = listOf(
        CompareRow("Stars", formatCount(a.stars), formatCount(b.stars),
            RepositoryCompareLogic.higher(a.stars.toLong(), b.stars.toLong()), "Higher"),
        CompareRow("Forks", formatCount(a.forks), formatCount(b.forks),
            RepositoryCompareLogic.higher(a.forks.toLong(), b.forks.toLong()), "Higher"),
        CompareRow("Watchers", formatCount(a.watchers), formatCount(b.watchers),
            RepositoryCompareLogic.higher(a.watchers.toLong(), b.watchers.toLong()), "Higher"),
        CompareRow("Open issues", formatCount(a.openIssues), formatCount(b.openIssues),
            RepositoryCompareLogic.lower(a.openIssues.toLong(), b.openIssues.toLong()), "Fewer"),
        CompareRow("Language", a.language ?: "—", b.language ?: "—"),
        CompareRow("Size", formatSizeKb(a.sizeKb), formatSizeKb(b.sizeKb)),
        CompareRow("License", a.license?.spdxId?.takeIf { it.isNotBlank() && it != "NOASSERTION" }
            ?: a.license?.name ?: "—",
            b.license?.spdxId?.takeIf { it.isNotBlank() && it != "NOASSERTION" }
                ?: b.license?.name ?: "—"),
        CompareRow("Created", formatDate(a.createdAt), formatDate(b.createdAt)),
        CompareRow("Updated", formatDate(a.updatedAt), formatDate(b.updatedAt),
            RepositoryCompareLogic.newer(a.updatedAt, b.updatedAt), "Newer"),
        CompareRow("Last push", formatDate(a.pushedAt), formatDate(b.pushedAt),
            RepositoryCompareLogic.newer(a.pushedAt, b.pushedAt), "Newer"),
        CompareRow("Latest release", releaseText(left), releaseText(right),
            RepositoryCompareLogic.newer(left.latestRelease?.publishedAt, right.latestRelease?.publishedAt), "Newer"),
        CompareRow("Topics", topicsText(a), topicsText(b),
            RepositoryCompareLogic.higher(a.topics.size.toLong(), b.topics.size.toLong()), "More"),
        CompareRow("Visibility", if (a.private) "Private" else "Public",
            if (b.private) "Private" else "Public"),
        CompareRow("Default branch", a.defaultBranch, b.defaultBranch),
    )
    val leftWins = rows.count { it.winner == CompareWinner.Left }
    val rightWins = rows.count { it.winner == CompareWinner.Right }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                when {
                    leftWins > rightWins -> "${a.name} leads in $leftWins compared rows"
                    rightWins > leftWins -> "${b.name} leads in $rightWins compared rows"
                    else -> "Equal in the compared rows"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            rows.forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        tr(row.label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CompareCell(
                            text = row.left,
                            note = row.winnerNote?.takeIf { row.winner == CompareWinner.Left },
                            highlighted = row.winner == CompareWinner.Left,
                            modifier = Modifier.weight(1f),
                        )
                        CompareCell(
                            text = row.right,
                            note = row.winnerNote?.takeIf { row.winner == CompareWinner.Right },
                            highlighted = row.winner == CompareWinner.Right,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareCell(
    text: String,
    note: String?,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(RockRadius.md))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column {
            Text(
                text,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
            )
            if (note != null) {
                Text(
                    tr(note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

private fun releaseText(compared: ComparedRepository): String = when {
    compared.latestRelease != null -> {
        val release = compared.latestRelease
        val date = formatDate(release.publishedAt)
        if (date == "—") release.tagName else "${release.tagName}\n$date"
    }
    compared.releaseUnavailable -> "Unavailable"
    else -> "No release"
}

private fun topicsText(repo: GitHubRepositoryModel): String =
    if (repo.topics.isEmpty()) "—" else repo.topics.joinToString(", ")

private fun formatCount(value: Int): String = String.format(Locale.US, "%,d", value)

private fun formatSizeKb(sizeKb: Long): String = when {
    sizeKb <= 0L -> "—"
    sizeKb < 1024L -> "$sizeKb KB"
    sizeKb < 1024L * 1024L -> String.format(Locale.US, "%.1f MB", sizeKb / 1024.0)
    else -> String.format(Locale.US, "%.2f GB", sizeKb / (1024.0 * 1024.0))
}

private fun formatDate(iso: String?): String =
    iso?.takeIf { it.length >= 10 }?.take(10) ?: "—"
