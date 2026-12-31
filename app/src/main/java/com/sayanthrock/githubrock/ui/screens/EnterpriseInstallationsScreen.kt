package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.theme.RockSpacing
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
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import retrofit2.HttpException

data class AppInstallationSummary(
    val id: Long,
    val appSlug: String?,
    val accountLogin: String?,
    val accountType: String?,
    val targetType: String?,
    val repositorySelection: String?,
    val htmlUrl: String?,
    val suspended: Boolean,
    val permissions: List<String>
)

data class EnterpriseInstallationsUiState(
    val loading: Boolean = true,
    val installations: List<AppInstallationSummary> = emptyList(),
    val error: String? = null,
    val expandedInstallationId: Long? = null,
    val repositoriesLoading: Boolean = false,
    val repositories: List<String> = emptyList(),
    val repositoriesTotal: Int? = null,
    val enterpriseChecking: Boolean = false,
    val enterpriseOrganizations: List<String> = emptyList(),
    val enterpriseInstallations: List<AppInstallationSummary> = emptyList(),
    val enterpriseMessage: String? = null,
    val enterpriseError: String? = null
)

internal fun parseInstallation(obj: JsonObject): AppInstallationSummary? {
    // Enterprise organization-installations list wraps each item in "value".
    val root = (obj["value"] as? JsonObject) ?: obj
    val id = root["id"]?.jsonPrimitive?.longOrNull ?: return null
    val account = root["account"] as? JsonObject
    val permissions = (root["permissions"] as? JsonObject)?.entries
        ?.map { (name, level) -> "$name: ${(level as? JsonPrimitive)?.contentOrNull ?: level}" }
        ?.sorted()
        .orEmpty()
    return AppInstallationSummary(
        id = id,
        appSlug = root["app_slug"]?.jsonPrimitive?.contentOrNull,
        accountLogin = account?.get("login")?.jsonPrimitive?.contentOrNull,
        accountType = account?.get("type")?.jsonPrimitive?.contentOrNull,
        targetType = root["target_type"]?.jsonPrimitive?.contentOrNull,
        repositorySelection = root["repository_selection"]?.jsonPrimitive?.contentOrNull,
        htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull,
        suspended = (root["suspended_at"] as? JsonPrimitive)?.contentOrNull != null,
        permissions = permissions
    )
}

internal fun parseUserInstallations(body: JsonObject): List<AppInstallationSummary> =
    (body["installations"] as? JsonArray)
        ?.mapNotNull { (it as? JsonObject)?.let(::parseInstallation) }
        .orEmpty()

internal fun parseInstallationRepositories(body: JsonObject): Pair<Int?, List<String>> {
    val total = body["total_count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
    val names = (body["repositories"] as? JsonArray)
        ?.mapNotNull { repo ->
            val obj = repo as? JsonObject ?: return@mapNotNull null
            val fullName = obj["full_name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val visibility = obj["visibility"]?.jsonPrimitive?.contentOrNull
                ?: if ((obj["private"] as? JsonPrimitive)?.contentOrNull == "true") "private" else "public"
            "$fullName · $visibility"
        }
        .orEmpty()
    return total to names
}

/**
 * True when an installation holds only the mandatory Metadata read
 * permission every GitHub App gets. Such an installation can see basic
 * repository metadata only; feature endpoints will honestly refuse.
 */
internal fun isMetadataOnlyInstallation(permissions: List<String>): Boolean =
    permissions == listOf("metadata: read")

internal fun isValidEnterpriseSlug(value: String): Boolean =
    value.trim().matches(Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?$"))

internal fun enterpriseErrorMessage(code: Int, enterprise: Boolean = false): String = when (code) {
    401 -> "Sign in to a GitHub account first. Guest mode cannot read installations."
    403 -> if (enterprise) {
        "GitHub refused this (403). Enterprise endpoints only work for a GitHub App installed on that enterprise with the \"Enterprise organization installations\" permission, used by an enterprise owner. Sayanth Rock Mobile does not request that permission."
    } else {
        "GitHub refused this (403). Your account may not have permission to read these installations, or the app authorization needs review on GitHub."
    }
    404 -> if (enterprise) {
        "Not found (404). The enterprise or organization slug may be wrong, or this app is not installed on that enterprise, so GitHub hides it."
    } else {
        "Not found (404). The installation may have been removed, or your account cannot see it."
    }
    422 -> "GitHub rejected the request (422). Check the enterprise and organization slugs."
    429 -> "GitHub rate limit reached (429). Wait for the reset, then try again."
    else -> "GitHub error $code."
}

@HiltViewModel
class EnterpriseInstallationsViewModel @Inject constructor(
    private val api: GitHubRestApi
) : ViewModel() {
    private val _state = MutableStateFlow(EnterpriseInstallationsUiState())
    val state: StateFlow<EnterpriseInstallationsUiState> = _state.asStateFlow()

    init { loadInstallations() }

    private fun friendly(error: Throwable, enterprise: Boolean = false): String = when (error) {
        is HttpException -> enterpriseErrorMessage(error.code(), enterprise)
        else -> error.message ?: "Something went wrong."
    }

    fun loadInstallations() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { parseUserInstallations(api.userInstallations()) }
                .onSuccess { installations ->
                    _state.update { it.copy(loading = false, installations = installations) }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = friendly(error)) }
                }
        }
    }

    fun toggleRepositories(installationId: Long) {
        if (_state.value.expandedInstallationId == installationId) {
            _state.update { it.copy(expandedInstallationId = null, repositories = emptyList(), repositoriesTotal = null) }
            return
        }
        _state.update {
            it.copy(
                expandedInstallationId = installationId,
                repositoriesLoading = true,
                repositories = emptyList(),
                repositoriesTotal = null,
                error = null
            )
        }
        viewModelScope.launch {
            runCatching { parseInstallationRepositories(api.installationRepositories(installationId)) }
                .onSuccess { (total, names) ->
                    _state.update {
                        it.copy(repositoriesLoading = false, repositories = names, repositoriesTotal = total)
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(repositoriesLoading = false, error = friendly(error)) }
                }
        }
    }

    fun checkEnterprise(enterpriseInput: String, orgInput: String) {
        val enterprise = enterpriseInput.trim().removePrefix("@")
        val org = orgInput.trim().removePrefix("@")
        if (!isValidEnterpriseSlug(enterprise)) {
            _state.update {
                it.copy(
                    enterpriseError = "Enter a valid enterprise slug, for example my-enterprise.",
                    enterpriseMessage = null
                )
            }
            return
        }
        if (org.isNotEmpty() && !isValidEnterpriseSlug(org)) {
            _state.update {
                it.copy(
                    enterpriseError = "Enter a valid organization login, or leave it empty.",
                    enterpriseMessage = null
                )
            }
            return
        }
        _state.update {
            it.copy(
                enterpriseChecking = true,
                enterpriseError = null,
                enterpriseMessage = null,
                enterpriseOrganizations = emptyList(),
                enterpriseInstallations = emptyList()
            )
        }
        viewModelScope.launch {
            val organizations = runCatching {
                val response = api.enterpriseInstallableOrganizations(enterprise)
                if (!response.isSuccessful) throw HttpException(response)
                response.body().orEmpty().mapNotNull { it["login"]?.jsonPrimitive?.contentOrNull }
            }
            val installations = if (org.isEmpty()) {
                Result.success(emptyList())
            } else {
                runCatching {
                    val response = api.enterpriseOrganizationInstallations(enterprise, org)
                    if (!response.isSuccessful) throw HttpException(response)
                    response.body().orEmpty().mapNotNull(::parseInstallation)
                }
            }
            _state.update {
                it.copy(
                    enterpriseChecking = false,
                    enterpriseOrganizations = organizations.getOrDefault(emptyList()),
                    enterpriseInstallations = installations.getOrDefault(emptyList()),
                    enterpriseMessage = when {
                        organizations.isSuccess && org.isEmpty() ->
                            "GitHub returned the organizations this app can manage in $enterprise."
                        organizations.isSuccess && installations.isSuccess ->
                            "GitHub returned enterprise organizations and the installations on $org."
                        else -> null
                    },
                    enterpriseError = organizations.exceptionOrNull()?.let { error -> friendly(error, enterprise = true) }
                        ?: installations.exceptionOrNull()?.let { error -> friendly(error, enterprise = true) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnterpriseInstallationsScreen(
    onBack: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    viewModel: EnterpriseInstallationsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var enterpriseSlug by remember { mutableStateOf("") }
    var orgLogin by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Enterprise & app installations", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = RockSpacing.screen, top = RockSpacing.screen, end = RockSpacing.screen, bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(
                        Modifier.padding(RockSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        Text(
                            "Do not add the \"Enterprise organization installations\" permission to Sayanth Rock Mobile",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            "That permission is extremely powerful: it can install and remove GitHub Apps across an enterprise's organizations. GitHub only allows it on an app owned by that enterprise, so adding it would also stop this public app being installed by other enterprises. Enterprise automation should use a separate enterprise-owned app.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                Text("Your app installations", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Installations of this GitHub App that your signed-in account can access, from GET /user/installations. Tap one to list its repositories.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (state.loading) {
                item { CircularProgressIndicator() }
            }
            state.error?.let { message ->
                item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::loadInstallations) { Text("Try again") }
                }
            }
            if (!state.loading && state.error == null && state.installations.isEmpty()) {
                item {
                    Text(
                        "No installations were returned for this account. Install Sayanth Rock Mobile on your account or an organization on GitHub, then refresh.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(state.installations, key = { it.id }) { installation ->
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(RockSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        Text(
                            installation.accountLogin ?: installation.appSlug ?: "Installation ${installation.id}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            listOfNotNull(
                                installation.appSlug?.let { "App: $it" },
                                installation.targetType?.let { "Target: $it" },
                                installation.accountType?.let { "Account type: $it" },
                                installation.repositorySelection?.let { "Repositories: $it" },
                                if (installation.suspended) "Suspended" else null
                            ).joinToString(" · "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (installation.permissions.isNotEmpty()) {
                            Text(
                                "Permissions: " + installation.permissions.joinToString(", "),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (isMetadataOnlyInstallation(installation.permissions)) {
                            Text(
                                "Only Metadata (read) — the basic repository read every " +
                                    "GitHub App gets. Other GitHub-Rock features need more " +
                                    "permissions approved on this installation.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton(onClick = { viewModel.toggleRepositories(installation.id) }) {
                                Text(
                                    if (state.expandedInstallationId == installation.id) {
                                        "Hide repositories"
                                    } else {
                                        "Show repositories"
                                    }
                                )
                            }
                            installation.htmlUrl?.takeIf(String::isNotBlank)?.let { url ->
                                OutlinedButton(onClick = { onOpenGitHubUrl(url) }) {
                                    Text("Manage on GitHub")
                                }
                            }
                        }
                        if (state.expandedInstallationId == installation.id) {
                            if (state.repositoriesLoading) {
                                CircularProgressIndicator()
                            } else if (state.repositories.isEmpty()) {
                                Text(
                                    "No repositories were returned for this installation.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.repositoriesTotal?.let { total ->
                                    Text(
                                        "Showing ${state.repositories.size} of $total repositories",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                state.repositories.forEach { name ->
                                    Text(name, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Enterprise check", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Read-only check using the documented enterprise endpoints. This only returns data when the signed-in app is installed on that enterprise with the enterprise permission — for Sayanth Rock Mobile, GitHub will normally refuse, and the exact reason is shown. Nothing is installed, removed, or changed here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    OutlinedTextField(
                        value = enterpriseSlug,
                        onValueChange = { enterpriseSlug = it },
                        label = { Text("Enterprise slug") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = orgLogin,
                        onValueChange = { orgLogin = it },
                        label = { Text("Organization login (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.checkEnterprise(enterpriseSlug, orgLogin) },
                        enabled = !state.enterpriseChecking
                    ) {
                        Text(if (state.enterpriseChecking) "Checking…" else "Check enterprise")
                    }
                }
            }
            state.enterpriseMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.primary) }
            }
            state.enterpriseError?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            if (state.enterpriseOrganizations.isNotEmpty()) {
                item {
                    Text("Installable organizations", fontWeight = FontWeight.Bold)
                    state.enterpriseOrganizations.forEach { login -> Text(login) }
                }
            }
            items(state.enterpriseInstallations, key = { "enterprise-${it.id}" }) { installation ->
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(RockSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        Text(
                            installation.appSlug ?: "Installation ${installation.id}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            listOfNotNull(
                                installation.repositorySelection?.let { "Repositories: $it" },
                                if (installation.suspended) "Suspended" else null
                            ).joinToString(" · "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        installation.htmlUrl?.takeIf(String::isNotBlank)?.let { url ->
                            OutlinedButton(onClick = { onOpenGitHubUrl(url) }) {
                                Text("Manage on GitHub")
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    Text("GitHub documentation", fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = {
                            onOpenGitHubUrl(
                                "https://docs.github.com/en/enterprise-cloud@latest/apps/using-github-apps/installing-a-github-app-on-your-enterprise"
                            )
                        }
                    ) { Text("Installing a GitHub App on your enterprise") }
                    OutlinedButton(
                        onClick = {
                            onOpenGitHubUrl(
                                "https://docs.github.com/en/enterprise-cloud@latest/rest/enterprise-admin/organization-installations"
                            )
                        }
                    ) { Text("Enterprise organization installations API") }
                    OutlinedButton(
                        onClick = {
                            onOpenGitHubUrl(
                                "https://blog.github.com/changelog/2026-10-23-enterprise-installations-for-github-apps-generally-available/"
                            )
                        }
                    ) { Text("Enterprise installations changelog") }
                }
            }
        }
    }
}
