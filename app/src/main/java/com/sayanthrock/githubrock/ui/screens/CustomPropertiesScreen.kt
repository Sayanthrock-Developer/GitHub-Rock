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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.sayanthrock.githubrock.core.network.CustomPropertiesApi
import com.sayanthrock.githubrock.core.network.CustomPropertySchema
import com.sayanthrock.githubrock.core.network.CustomPropertyValidation
import com.sayanthrock.githubrock.core.network.CustomPropertyValue
import com.sayanthrock.githubrock.core.network.CustomPropertyValuesRequest
import com.sayanthrock.githubrock.core.network.GitHubProfileApi
import com.sayanthrock.githubrock.core.network.OrgRepositoryPropertyValues
import com.sayanthrock.githubrock.core.network.RepositoryPropertyValuesRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class CustomPropertiesUiState(
    val loading: Boolean = true,
    val organizations: List<String> = emptyList(),
    val org: String = "",
    val schema: List<CustomPropertySchema> = emptyList(),
    val values: List<OrgRepositoryPropertyValues> = emptyList(),
    val searchResults: List<String> = emptyList(),
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class CustomPropertiesViewModel @Inject constructor(
    private val api: CustomPropertiesApi,
    private val profileApi: GitHubProfileApi
) : ViewModel() {
    private val _state = MutableStateFlow(CustomPropertiesUiState())
    val state: StateFlow<CustomPropertiesUiState> = _state.asStateFlow()

    init { loadOrganizations() }

    private fun friendly(e: Throwable): String = when (e) {
        is HttpException -> when (e.code()) {
            401 -> "Sign in to a GitHub account to manage custom properties."
            403 -> "GitHub refused this (403). Organization admin or custom-properties permission is needed, and some value scopes need an enterprise organization."
            404 -> "Not found (404). The organization may not have custom properties, or your account cannot see them."
            422 -> "GitHub rejected the values (422). Check the name, type and allowed values."
            else -> "GitHub error ${e.code()}: ${e.message()}"
        }
        else -> e.message ?: "Something went wrong."
    }

    private fun loadOrganizations() {
        viewModelScope.launch {
            runCatching { profileApi.organizations().map { it.login } }
                .onSuccess { orgs ->
                    _state.update { it.copy(organizations = orgs, org = orgs.firstOrNull().orEmpty()) }
                    if (orgs.isEmpty()) {
                        _state.update { it.copy(loading = false, error = "No organization memberships were returned. Sign in, or type an organization name below.") }
                    } else load()
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = friendly(e)) } }
        }
    }

    fun setOrg(org: String) { _state.update { it.copy(org = org.trim()) }; load() }

    fun load() {
        val org = _state.value.org
        if (org.isBlank()) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val schema = runCatching { api.schema(org) }
            val values = runCatching { api.organizationValues(org) }
            _state.update {
                it.copy(
                    loading = false,
                    schema = schema.getOrDefault(emptyList()),
                    values = values.getOrDefault(emptyList()),
                    error = schema.exceptionOrNull()?.let(::friendly)
                        ?: values.exceptionOrNull()?.let(::friendly)
                )
            }
        }
    }

    fun saveProperty(schema: CustomPropertySchema) {
        val org = _state.value.org
        viewModelScope.launch {
            runCatching {
                val r = api.createOrUpdateProperty(org, schema.propertyName, schema)
                if (!r.isSuccessful) throw HttpException(r)
            }.onSuccess { _state.update { it.copy(message = "Property '${schema.propertyName}' saved.") }; load() }
                .onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }

    fun deleteProperty(name: String) {
        val org = _state.value.org
        viewModelScope.launch {
            runCatching {
                val r = api.deleteProperty(org, name)
                if (!r.isSuccessful) throw HttpException(r)
            }.onSuccess { _state.update { it.copy(message = "Property '$name' deleted.") }; load() }
                .onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }

    /** Bulk: set one property value on several repositories at once. */
    fun setValuesBulk(repositoryNames: List<String>, property: CustomPropertySchema, rawValue: String) {
        val org = _state.value.org
        if (repositoryNames.isEmpty()) {
            _state.update { it.copy(error = "Select at least one repository first.") }; return
        }
        viewModelScope.launch {
            runCatching {
                val body = CustomPropertyValuesRequest(
                    repositoryNames = repositoryNames,
                    properties = listOf(
                        CustomPropertyValue(
                            property.propertyName,
                            CustomPropertyValidation.valueElement(property.valueType, rawValue)
                        )
                    )
                )
                val r = api.setOrganizationValues(org, body)
                if (!r.isSuccessful) throw HttpException(r)
            }.onSuccess {
                _state.update { it.copy(message = "Value set on ${repositoryNames.size} repositories.") }; load()
            }.onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }

    /** Single repository values (view + set), owner is the organization. */
    fun setRepositoryValue(repo: String, property: CustomPropertySchema, rawValue: String) {
        val org = _state.value.org
        viewModelScope.launch {
            runCatching {
                val body = RepositoryPropertyValuesRequest(
                    listOf(
                        CustomPropertyValue(
                            property.propertyName,
                            CustomPropertyValidation.valueElement(property.valueType, rawValue)
                        )
                    )
                )
                val r = api.setRepositoryValues(org, repo, body)
                if (!r.isSuccessful) throw HttpException(r)
            }.onSuccess { _state.update { it.copy(message = "Value saved for $repo.") }; load() }
                .onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }

    fun search(propertyName: String, value: String) {
        val org = _state.value.org
        viewModelScope.launch {
            runCatching {
                api.searchRepositories(
                    CustomPropertyValidation.searchQuery(org, propertyName, value)
                ).items.map { it.fullName }
            }.onSuccess { results ->
                _state.update {
                    it.copy(
                        searchResults = results,
                        message = if (results.isEmpty()) "No repositories match prop:$propertyName:$value." else null
                    )
                }
            }.onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }

    fun clearMessage() { _state.update { it.copy(message = null, error = null) } }
}

private enum class CustomPropsTab { Properties, SetValues, Search }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomPropertiesScreen(onBack: () -> Unit, viewModel: CustomPropertiesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(CustomPropsTab.Properties) }
    var orgText by remember(state.org) { mutableStateOf(state.org) }
    var editing by remember { mutableStateOf<CustomPropertySchema?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CustomPropertySchema?>(null) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Custom properties", fontWeight = FontWeight.Bold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
        )
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Organization repository metadata. Definitions need organization admin; " +
                        "values need org edit permission, or repository actors when allowed. " +
                        "Copilot value suggestions are not faked here — type allowed values yourself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = orgText, onValueChange = { orgText = it },
                        label = { Text("Organization") }, singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { viewModel.setOrg(orgText) }) { Text("Load") }
                }
            }
            if (state.organizations.size > 1) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.organizations.take(4).forEach { org ->
                            FilterChip(
                                selected = org == state.org,
                                onClick = { orgText = org; viewModel.setOrg(org) },
                                label = { Text(org) }
                            )
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(tab == CustomPropsTab.Properties, { tab = CustomPropsTab.Properties }, { Text("Properties") })
                    FilterChip(tab == CustomPropsTab.SetValues, { tab = CustomPropsTab.SetValues }, { Text("Set values") })
                    FilterChip(tab == CustomPropsTab.Search, { tab = CustomPropsTab.Search }, { Text("Search") })
                }
            }
            state.message?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.primary) }
            }
            state.error?.let { err ->
                item { Text(err, color = MaterialTheme.colorScheme.error) }
            }
            if (state.loading) {
                item { CircularProgressIndicator() }
            }
            when (tab) {
                CustomPropsTab.Properties -> {
                    item { Button(onClick = { creating = true }) { Text("New property") } }
                    if (!state.loading && state.schema.isEmpty()) {
                        item { Text("No custom properties defined for this organization yet.") }
                    }
                    items(state.schema, key = { it.propertyName }) { property ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(property.propertyName, fontWeight = FontWeight.Bold)
                                property.description?.takeIf { it.isNotBlank() }?.let { Text(it) }
                                Text(
                                    "${CustomPropertyValidation.typeLabel(property.valueType)}" +
                                        (if (property.required) " · Required" else "") +
                                        (property.sourceType?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                property.allowedValues?.takeIf { it.isNotEmpty() }?.let {
                                    Text("Allowed: ${it.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    "Default: ${CustomPropertyValidation.displayValue(property.defaultValue)} · " +
                                        "Editable by: ${if (property.valuesEditableBy == "org_and_repo_actors") "organization + repository actors" else "organization actors"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { editing = property }) { Text("Edit") }
                                    OutlinedButton(onClick = { deleting = property }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
                CustomPropsTab.SetValues -> {
                    item { SetValuesSection(state, viewModel) }
                    item { Text("Repository values", fontWeight = FontWeight.Bold) }
                    if (!state.loading && state.values.isEmpty()) {
                        item { Text("No repository values returned for this organization.") }
                    }
                    items(state.values, key = { it.repositoryFullName.ifBlank { it.repositoryName } }) { repo ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(repo.repositoryFullName.ifBlank { repo.repositoryName }, fontWeight = FontWeight.SemiBold)
                                if (repo.properties.isEmpty()) Text("No values set.", style = MaterialTheme.typography.bodySmall)
                                repo.properties.forEach { value ->
                                    Text(
                                        "${value.propertyName}: ${CustomPropertyValidation.displayValue(value.value)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
                CustomPropsTab.Search -> {
                    item { SearchSection(state, viewModel) }
                    items(state.searchResults) { fullName ->
                        Card(Modifier.fillMaxWidth()) {
                            Text(fullName, Modifier.padding(16.dp), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        PropertyEditorDialog(
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { schema ->
                viewModel.saveProperty(schema); creating = false; editing = null
            }
        )
    }
    deleting?.let { property ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete '${property.propertyName}'?") },
            text = { Text("The property definition and its values are removed from the organization.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteProperty(property.propertyName); deleting = null }) {
                    Text("Delete")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SetValuesSection(state: CustomPropertiesUiState, viewModel: CustomPropertiesViewModel) {
    var propertyName by remember(state.schema) { mutableStateOf(state.schema.firstOrNull()?.propertyName.orEmpty()) }
    var value by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val property = state.schema.firstOrNull { it.propertyName == propertyName }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Set a value on repositories (bulk)", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.schema.take(4).forEach { p ->
                FilterChip(propertyName == p.propertyName, { propertyName = p.propertyName }, { Text(p.propertyName) })
            }
        }
        OutlinedTextField(
            value = propertyName, onValueChange = { propertyName = it },
            label = { Text("Property name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        property?.allowedValues?.takeIf { it.isNotEmpty() }?.let { allowed ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                allowed.take(4).forEach { option ->
                    FilterChip(value == option, { value = option }, { Text(option) })
                }
            }
        }
        OutlinedTextField(
            value = value, onValueChange = { value = it },
            label = { Text("Value (empty clears; comma list for multi select)") },
            modifier = Modifier.fillMaxWidth()
        )
        state.values.take(30).forEach { repo ->
            val name = repo.repositoryName.ifBlank { repo.repositoryFullName.substringAfter('/') }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = name in selected,
                    onCheckedChange = { checked ->
                        selected = if (checked) selected + name else selected - name
                    }
                )
                Text(repo.repositoryFullName.ifBlank { name })
            }
        }
        Button(
            onClick = {
                property?.let { viewModel.setValuesBulk(selected.toList(), it, value) }
            },
            enabled = property != null
        ) { Text("Save to ${selected.size} repositories") }
        if (property == null) {
            Text("Create a property first, then set its values.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SearchSection(state: CustomPropertiesUiState, viewModel: CustomPropertiesViewModel) {
    var propertyName by remember(state.schema) { mutableStateOf(state.schema.firstOrNull()?.propertyName.orEmpty()) }
    var value by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Search repositories by property", fontWeight = FontWeight.Bold)
        Text(
            "Uses GitHub search: org:${state.org} prop:<name>:<value>",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = propertyName, onValueChange = { propertyName = it },
            label = { Text("Property name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = value, onValueChange = { value = it },
            label = { Text("Value") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { viewModel.search(propertyName.trim(), value) },
            enabled = propertyName.isNotBlank() && value.isNotBlank()
        ) { Text("Search") }
    }
}

@Composable
private fun PropertyEditorDialog(
    initial: CustomPropertySchema?,
    onDismiss: () -> Unit,
    onSave: (CustomPropertySchema) -> Unit
) {
    var name by remember { mutableStateOf(initial?.propertyName.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var type by remember { mutableStateOf(initial?.valueType ?: "string") }
    var allowed by remember { mutableStateOf(initial?.allowedValues?.joinToString(", ").orEmpty()) }
    var defaultValue by remember {
        mutableStateOf(
            initial?.defaultValue?.let { CustomPropertyValidation.displayValue(it) }
                ?.takeIf { it != "—" }.orEmpty()
        )
    }
    var required by remember { mutableStateOf(initial?.required ?: false) }
    var requireExplicit by remember { mutableStateOf(initial?.requireExplicitValues ?: false) }
    var repoActors by remember { mutableStateOf(initial?.valuesEditableBy == "org_and_repo_actors") }
    val nameValid = CustomPropertyValidation.isValidName(name)
    val allowedList = CustomPropertyValidation.parseAllowedValues(allowed)
    val needsAllowed = type == "single_select" || type == "multi_select"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New property" else "Edit property") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("Name (a-z, 0-9, _ - $ #, max 75)") },
                        singleLine = true, enabled = initial == null,
                        isError = name.isNotEmpty() && !nameValid,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = description, onValueChange = { description = it },
                        label = { Text("Description") }, modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("string" to "Text", "single_select" to "Single", "multi_select" to "Multi", "true_false" to "True/false")
                            .forEach { (value, label) ->
                                FilterChip(type == value, { type = value }, { Text(label) })
                            }
                    }
                }
                if (needsAllowed) {
                    item {
                        OutlinedTextField(
                            value = allowed, onValueChange = { allowed = it },
                            label = { Text("Allowed values (comma separated, max 200)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = defaultValue, onValueChange = { defaultValue = it },
                        label = { Text("Default value") }, modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(required, { required = it }); Text(" Required for all repositories")
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(requireExplicit, { requireExplicit = it }); Text(" Require explicit values")
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(repoActors, { repoActors = it }); Text(" Allow repository actors to set")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nameValid && (!needsAllowed || allowedList.isNotEmpty()),
                onClick = {
                    onSave(
                        CustomPropertySchema(
                            propertyName = name.trim(),
                            valueType = type,
                            required = required,
                            defaultValue = CustomPropertyValidation.valueElement(type, defaultValue),
                            description = description.trim().ifBlank { null },
                            allowedValues = if (needsAllowed) allowedList else null,
                            valuesEditableBy = if (repoActors) "org_and_repo_actors" else "org_actors",
                            requireExplicitValues = requireExplicit
                        )
                    )
                }
            ) { Text("Save property") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
