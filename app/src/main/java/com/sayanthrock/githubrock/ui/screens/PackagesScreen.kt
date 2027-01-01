package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.RockSkeletonList
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.HttpException

/**
 * Native GitHub Packages browser (read-only), backed by the GitHub REST
 * Packages API. The existing Packages web link in the GitHub web tools is
 * kept as-is; this screen adds the in-app list, package detail, version
 * list and version detail.
 *
 * Download counts are shown only when the API response actually contains
 * one. The REST Packages API normally does not return a download count,
 * so the UI says that plainly instead of inventing a number.
 */

/** Package types the REST Packages API accepts for `package_type`. */
internal val githubPackageTypes = listOf(
    "container", "npm", "maven", "nuget", "rubygems", "docker"
)

data class GitHubPackageSummary(
    val id: Long,
    val name: String,
    val packageType: String,
    val ownerLogin: String,
    val ownerIsOrganization: Boolean,
    val versionCount: Long? = null,
    val visibility: String = "",
    val htmlUrl: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val repositoryFullName: String? = null,
    val downloadCount: Long? = null
)

data class GitHubPackageVersionSummary(
    val id: Long,
    val name: String,
    val htmlUrl: String = "",
    val packageHtmlUrl: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val tags: List<String> = emptyList(),
    val license: String? = null,
    val downloadCount: Long? = null
)

private fun JsonObject.stringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonObject.longOrNull(key: String): Long? =
    stringOrNull(key)?.toLongOrNull()

/**
 * A download count is read only from fields the API actually returned.
 * Returns null when the response carries no count, so callers can say so
 * honestly instead of showing a fake zero.
 */
internal fun parsePackageDownloadCount(json: JsonObject): Long? {
    val directKeys = listOf(
        "download_count", "downloads_count", "downloads_total_count",
        "total_downloads", "downloadCount", "downloadsTotalCount"
    )
    directKeys.firstNotNullOfOrNull { json.longOrNull(it) }?.let { return it }
    val statistics = json["statistics"] as? JsonObject ?: return null
    return directKeys.firstNotNullOfOrNull { statistics.longOrNull(it) }
}

internal fun parseGitHubPackage(json: JsonObject): GitHubPackageSummary? {
    val id = json.longOrNull("id") ?: return null
    val name = json.stringOrNull("name") ?: return null
    val packageType = json.stringOrNull("package_type") ?: return null
    val owner = json["owner"] as? JsonObject
    val repository = json["repository"] as? JsonObject
    return GitHubPackageSummary(
        id = id,
        name = name,
        packageType = packageType,
        ownerLogin = owner?.stringOrNull("login").orEmpty(),
        ownerIsOrganization = owner?.stringOrNull("type") == "Organization",
        versionCount = json.longOrNull("version_count"),
        visibility = json.stringOrNull("visibility").orEmpty(),
        htmlUrl = json.stringOrNull("html_url").orEmpty(),
        createdAt = json.stringOrNull("created_at").orEmpty(),
        updatedAt = json.stringOrNull("updated_at").orEmpty(),
        repositoryFullName = repository?.stringOrNull("full_name"),
        downloadCount = parsePackageDownloadCount(json)
    )
}

internal fun parseGitHubPackageVersion(json: JsonObject): GitHubPackageVersionSummary? {
    val id = json.longOrNull("id") ?: return null
    val name = json.stringOrNull("name") ?: return null
    val metadata = json["metadata"] as? JsonObject
    val container = metadata?.get("container") as? JsonObject
    val tags = (container?.get("tags") as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
    val license = json.stringOrNull("license")
        ?: (json["license"] as? JsonObject)?.let {
            it.stringOrNull("spdx_id") ?: it.stringOrNull("name")
        }
        ?: metadata?.stringOrNull("license")
    return GitHubPackageVersionSummary(
        id = id,
        name = name,
        htmlUrl = json.stringOrNull("html_url").orEmpty(),
        packageHtmlUrl = json.stringOrNull("package_html_url").orEmpty(),
        createdAt = json.stringOrNull("created_at").orEmpty(),
        updatedAt = json.stringOrNull("updated_at").orEmpty(),
        tags = tags,
        license = license,
        downloadCount = parsePackageDownloadCount(json)
    )
}

internal fun packagesFriendlyError(e: Throwable): String = when (e) {
    is HttpException -> when (e.code()) {
        401 -> "Sign in to GitHub to see packages."
        403 -> "GitHub refused this (403). Packages need the read:packages " +
            "permission (classic sign-in) or packages:read (GitHub App / " +
            "fine-grained token), and organization packages may also need " +
            "organization admin approval. Sign in again and allow package " +
            "access, or ask an organization admin to approve it."
        404 -> "Not found (404). The package may not exist, or this " +
            "account may not have package access to it."
        else -> "GitHub error ${e.code()}: ${e.message()}"
    }
    else -> e.message ?: "Something went wrong."
}

data class PackagesUiState(
    val loading: Boolean = true,
    val organizations: List<String> = emptyList(),
    /** Null means the signed-in user's own packages. */
    val selectedOrganization: String? = null,
    val packages: List<GitHubPackageSummary> = emptyList(),
    val detail: GitHubPackageSummary? = null,
    val versions: List<GitHubPackageVersionSummary> = emptyList(),
    val versionsLoading: Boolean = false,
    val versionsTruncated: Boolean = false,
    val versionDetail: GitHubPackageVersionSummary? = null,
    val versionDetailLoading: Boolean = false,
    val warning: String? = null,
    val error: String? = null
)

@HiltViewModel
class PackagesViewModel @Inject constructor(
    private val api: GitHubRestApi
) : ViewModel() {
    private val _state = MutableStateFlow(PackagesUiState())
    val state: StateFlow<PackagesUiState> = _state.asStateFlow()

    init {
        loadOrganizations()
        loadPackages()
    }

    private fun loadOrganizations() {
        viewModelScope.launch {
            runCatching { api.userOrganizations().map { it.login } }
                .onSuccess { orgs -> _state.update { it.copy(organizations = orgs) } }
            // Failing to list organizations only hides the organization
            // chips; the user's own packages still load below.
        }
    }

    fun selectOrganization(organization: String?) {
        if (_state.value.selectedOrganization == organization) return
        _state.update {
            it.copy(
                selectedOrganization = organization,
                detail = null,
                versions = emptyList(),
                versionDetail = null
            )
        }
        loadPackages()
    }

    fun load() = loadPackages()

    private fun loadPackages() {
        val organization = _state.value.selectedOrganization
        _state.update { it.copy(loading = true, error = null, warning = null) }
        viewModelScope.launch {
            val found = mutableListOf<GitHubPackageSummary>()
            var firstError: Throwable? = null
            var failedTypes = 0
            // package_type is required, so each registry type is asked
            // separately and the results are combined.
            for (type in githubPackageTypes) {
                val result = runCatching {
                    if (organization == null) {
                        api.userPackages(packageType = type)
                    } else {
                        api.organizationPackages(org = organization, packageType = type)
                    }
                }
                result
                    .onSuccess { page ->
                        found += page.mapNotNull(::parseGitHubPackage).map { pkg ->
                            // The list route already tells us the owner kind;
                            // keep it even if a response omits owner.type.
                            if (organization != null && !pkg.ownerIsOrganization) {
                                pkg.copy(
                                    ownerLogin = pkg.ownerLogin.ifBlank { organization },
                                    ownerIsOrganization = true
                                )
                            } else {
                                pkg
                            }
                        }
                    }
                    .onFailure { e ->
                        failedTypes++
                        if (firstError == null) firstError = e
                    }
            }
            val sorted = found
                .distinctBy { Triple(it.ownerLogin.lowercase(), it.packageType, it.name.lowercase()) }
                .sortedWith(compareBy({ it.packageType }, { it.name.lowercase() }))
            _state.update { current ->
                // A slower earlier request must not overwrite a newer
                // owner selection.
                if (current.selectedOrganization != organization) {
                    current
                } else when {
                    sorted.isEmpty() && firstError != null -> current.copy(
                        loading = false,
                        packages = emptyList(),
                        error = packagesFriendlyError(firstError!!)
                    )
                    failedTypes > 0 -> current.copy(
                        loading = false,
                        packages = sorted,
                        warning = "Some package types could not be loaded. " +
                            packagesFriendlyError(firstError!!)
                    )
                    else -> current.copy(loading = false, packages = sorted)
                }
            }
        }
    }

    fun openPackage(pkg: GitHubPackageSummary) {
        _state.update {
            it.copy(
                detail = pkg,
                versions = emptyList(),
                versionsLoading = true,
                versionsTruncated = false,
                versionDetail = null,
                error = null,
                warning = null
            )
        }
        viewModelScope.launch {
            val detailResult = runCatching {
                val json = if (pkg.ownerIsOrganization) {
                    api.organizationPackage(pkg.ownerLogin, pkg.packageType, pkg.name)
                } else {
                    api.userPackage(pkg.packageType, pkg.name)
                }
                parseGitHubPackage(json)
            }
            val versionsResult = runCatching {
                val page = if (pkg.ownerIsOrganization) {
                    api.organizationPackageVersions(pkg.ownerLogin, pkg.packageType, pkg.name)
                } else {
                    api.userPackageVersions(pkg.packageType, pkg.name)
                }
                page.mapNotNull(::parseGitHubPackageVersion)
            }
            _state.update { current ->
                if (current.detail?.id != pkg.id) {
                    current
                } else {
                    val refreshed = detailResult.getOrNull()?.let { fresh ->
                        // Keep the owner routing from the list entry.
                        fresh.copy(
                            ownerLogin = fresh.ownerLogin.ifBlank { pkg.ownerLogin },
                            ownerIsOrganization = pkg.ownerIsOrganization
                        )
                    }
                    current.copy(
                        detail = refreshed ?: pkg,
                        versionsLoading = false,
                        versions = versionsResult.getOrDefault(emptyList()),
                        versionsTruncated = (versionsResult.getOrNull()?.size ?: 0) >= 100,
                        error = versionsResult.exceptionOrNull()
                            ?.let(::packagesFriendlyError),
                        warning = if (versionsResult.isSuccess) {
                            detailResult.exceptionOrNull()?.let {
                                "Package details could not be refreshed. " +
                                    packagesFriendlyError(it)
                            }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    fun closePackage() = _state.update {
        it.copy(detail = null, versions = emptyList(), versionDetail = null, error = null)
    }

    fun openVersion(version: GitHubPackageVersionSummary) {
        val pkg = _state.value.detail ?: return
        _state.update {
            it.copy(versionDetail = version, versionDetailLoading = true, error = null)
        }
        viewModelScope.launch {
            val result = runCatching {
                val json = if (pkg.ownerIsOrganization) {
                    api.organizationPackageVersion(
                        pkg.ownerLogin, pkg.packageType, pkg.name, version.id
                    )
                } else {
                    api.userPackageVersion(pkg.packageType, pkg.name, version.id)
                }
                parseGitHubPackageVersion(json)
            }
            _state.update { current ->
                if (current.versionDetail?.id != version.id) {
                    current
                } else {
                    current.copy(
                        versionDetailLoading = false,
                        versionDetail = result.getOrNull() ?: version,
                        warning = result.exceptionOrNull()?.let {
                            "Version details could not be refreshed. " +
                                packagesFriendlyError(it)
                        }
                    )
                }
            }
        }
    }

    fun closeVersion() = _state.update { it.copy(versionDetail = null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackagesEntryCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.Inventory2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tr("Packages"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    tr("See your and your organizations' GitHub Packages, their versions and version details inside GitHub Rock."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackagesScreen(
    onOpenGitHubUrl: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: PackagesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(state.packages, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            state.packages
        } else {
            state.packages.filter { pkg ->
                pkg.name.lowercase().contains(q) ||
                    pkg.packageType.lowercase().contains(q) ||
                    pkg.ownerLogin.lowercase().contains(q) ||
                    pkg.repositoryFullName?.lowercase()?.contains(q) == true
            }
        }
    }
    val backAction: () -> Unit = when {
        state.versionDetail != null -> viewModel::closeVersion
        state.detail != null -> viewModel::closePackage
        else -> onBack
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(tr("Packages")) },
                navigationIcon = {
                    IconButton(onClick = backAction) {
                        Icon(Icons.Default.ArrowBack, contentDescription = tr("Back"))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = tr("Refresh packages")
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.warning?.let { warning ->
                item {
                    Text(
                        tr(warning),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            state.error?.let { error ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(tr(error), color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = viewModel::load) {
                                Text(tr("Retry"))
                            }
                        }
                    }
                }
            }

            val versionDetail = state.versionDetail
            val detail = state.detail
            when {
                versionDetail != null && detail != null -> {
                    item {
                        PackageVersionDetailContent(
                            pkg = detail,
                            version = versionDetail,
                            loading = state.versionDetailLoading,
                            onOpenGitHubUrl = onOpenGitHubUrl
                        )
                    }
                }
                detail != null -> {
                    item {
                        PackageDetailContent(
                            pkg = detail,
                            onOpenGitHubUrl = onOpenGitHubUrl
                        )
                    }
                    item {
                        Text(
                            tr("Versions"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (state.versionsLoading) {
                        item { RockSkeletonList(label = tr("Loading versions...")) }
                    } else if (state.versions.isEmpty() && state.error == null) {
                        item {
                            Text(
                                tr("No versions returned by GitHub for this package."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(state.versions, key = { it.id }) { version ->
                        Card(
                            onClick = { viewModel.openVersion(version) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(version.name, fontWeight = FontWeight.Bold)
                                val meta = listOfNotNull(
                                    version.tags.takeIf { it.isNotEmpty() }
                                        ?.joinToString(", ") { "tag: $it" },
                                    version.license?.let { "License $it" },
                                    version.downloadCount?.let { "$it downloads" },
                                    version.updatedAt.takeIf { it.isNotBlank() }
                                        ?.let { "Updated ${it.take(10)}" }
                                ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        meta,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                    if (state.versionsTruncated) {
                        item {
                            Text(
                                tr("Showing the first 100 versions returned by GitHub."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                else -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                tr("Packages published by your account and organizations, loaded from GitHub."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = state.selectedOrganization == null,
                                        onClick = { viewModel.selectOrganization(null) },
                                        label = { Text(tr("My packages")) }
                                    )
                                }
                                items(state.organizations, key = { it }) { org ->
                                    FilterChip(
                                        selected = state.selectedOrganization == org,
                                        onClick = { viewModel.selectOrganization(org) },
                                        label = { Text(org) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text(tr("Search packages")) }
                            )
                        }
                    }
                    if (state.loading) {
                        item { RockSkeletonList(label = tr("Loading packages...")) }
                    } else if (visible.isEmpty() && state.error == null) {
                        item {
                            Text(
                                if (query.isBlank()) {
                                    tr("No packages returned by GitHub for this owner. Packages appear here after they are published to GitHub Packages.")
                                } else {
                                    tr("No packages match your search.")
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(
                        visible,
                        key = { "${it.ownerLogin}/${it.packageType}/${it.name}" }
                    ) { pkg ->
                        Card(
                            onClick = { viewModel.openPackage(pkg) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(pkg.name, fontWeight = FontWeight.Bold)
                                val meta = listOfNotNull(
                                    pkg.packageType,
                                    pkg.visibility.takeIf { it.isNotBlank() },
                                    pkg.versionCount?.let { "$it versions" },
                                    pkg.downloadCount?.let { "$it downloads" },
                                    pkg.updatedAt.takeIf { it.isNotBlank() }
                                        ?.let { "Updated ${it.take(10)}" }
                                ).joinToString(" · ")
                                Text(
                                    meta,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                pkg.repositoryFullName?.let { repo ->
                                    Text(
                                        repo,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackageDetailContent(
    pkg: GitHubPackageSummary,
    onOpenGitHubUrl: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            pkg.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        val meta = listOfNotNull(
            pkg.packageType,
            pkg.visibility.takeIf { it.isNotBlank() },
            pkg.ownerLogin.takeIf { it.isNotBlank() }?.let { "Owner $it" },
            pkg.versionCount?.let { "$it versions" },
            pkg.createdAt.takeIf { it.isNotBlank() }?.let { "Created ${it.take(10)}" },
            pkg.updatedAt.takeIf { it.isNotBlank() }?.let { "Updated ${it.take(10)}" }
        ).joinToString(" · ")
        Text(meta, color = MaterialTheme.colorScheme.onSurfaceVariant)
        pkg.repositoryFullName?.let { repo ->
            Text(
                "Repository $repo",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        val downloads = pkg.downloadCount
        Text(
            if (downloads != null) {
                "$downloads downloads"
            } else {
                tr("GitHub's Packages API does not return a download count for this package, so none is shown.")
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        if (pkg.htmlUrl.isNotBlank()) {
            OutlinedButton(onClick = { onOpenGitHubUrl(pkg.htmlUrl) }) {
                Icon(Icons.Default.OpenInNew, contentDescription = null)
                Text(tr("Open on GitHub"))
            }
        }
    }
}

@Composable
private fun PackageVersionDetailContent(
    pkg: GitHubPackageSummary,
    version: GitHubPackageVersionSummary,
    loading: Boolean,
    onOpenGitHubUrl: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            version.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "${pkg.name} · ${pkg.packageType}",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (loading) AppLoadingIndicator(compact = true)
        val rows = listOfNotNull(
            "Version ID ${version.id}",
            version.tags.takeIf { it.isNotEmpty() }
                ?.joinToString(", ") { "tag: $it" },
            version.license?.let { "License $it" },
            version.createdAt.takeIf { it.isNotBlank() }
                ?.let { "Created ${it.take(10)}" },
            version.updatedAt.takeIf { it.isNotBlank() }
                ?.let { "Updated ${it.take(10)}" }
        )
        rows.forEach { row ->
            Text(
                row,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        val downloads = version.downloadCount
        Text(
            if (downloads != null) {
                "$downloads downloads"
            } else {
                tr("GitHub's Packages API does not return a download count for this version, so none is shown.")
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        val url = version.htmlUrl.ifBlank { version.packageHtmlUrl }
        if (url.isNotBlank()) {
            OutlinedButton(onClick = { onOpenGitHubUrl(url) }) {
                Icon(Icons.Default.OpenInNew, contentDescription = null)
                Text(tr("Open on GitHub"))
            }
        }
    }
}
