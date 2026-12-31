package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.navigation.MarketLink
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Landing screen for `market://details?id=…` / Play details links handed to
 * GitHub Rock (Komi #1272). Shows what is actually known on this device —
 * installed version, tracked update source — and offers a real GitHub search
 * for the package. It never invents a repository for the package id.
 */
@HiltViewModel
class MarketLinkViewModel @Inject constructor(
    private val trackedApps: TrackedAppDao
) : ViewModel() {
    private val _tracked = MutableStateFlow<TrackedAppEntity?>(null)
    val tracked: StateFlow<TrackedAppEntity?> = _tracked.asStateFlow()
    private val _checked = MutableStateFlow(false)
    val checked: StateFlow<Boolean> = _checked.asStateFlow()

    fun load(packageId: String) {
        viewModelScope.launch {
            _tracked.value = withContext(Dispatchers.IO) {
                runCatching { trackedApps.findByPackageName(packageId) }.getOrNull()
            }
            _checked.value = true
        }
    }
}

@Composable
fun MarketLinkScreen(
    packageId: String,
    onBack: () -> Unit,
    onOpenRepository: (owner: String, repo: String) -> Unit,
    onSearchPackage: (packageId: String) -> Unit,
    onOpenDownloads: () -> Unit,
    viewModel: MarketLinkViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val valid = MarketLink.isValidPackageId(packageId)
    var installedVersion by remember(packageId) { mutableStateOf<String?>(null) }
    var installedChecked by remember(packageId) { mutableStateOf(false) }
    val tracked by viewModel.tracked.collectAsStateWithLifecycle()
    val trackedChecked by viewModel.checked.collectAsStateWithLifecycle()

    LaunchedEffect(packageId) {
        if (valid) {
            viewModel.load(packageId)
            installedVersion = withContext(Dispatchers.IO) {
                runCatching {
                    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.packageManager.getPackageInfo(
                            packageId,
                            PackageManager.PackageInfoFlags.of(0)
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(packageId, 0)
                    }
                    info.versionName ?: "installed"
                }.getOrNull()
            }
        }
        installedChecked = true
    }

    Column(
        Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            TextButton(onClick = onBack) { Text(tr("Back")) }
            Text(tr("App link"), style = MaterialTheme.typography.headlineSmall)
        }
        if (!valid) {
            Text(
                tr("This store link does not contain a valid app package id, so GitHub Rock cannot open it."),
                style = MaterialTheme.typography.bodyMedium
            )
            return@Column
        }
        Text(packageId, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            when {
                !installedChecked -> tr("Checking this device…")
                installedVersion != null -> tr("Installed on this device") + " · " + installedVersion
                else -> tr("Not installed on this device")
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val trackedApp = tracked
        when {
            !trackedChecked -> Text(tr("Checking tracked apps…"))
            trackedApp != null -> {
                Text(
                    tr("Tracked for updates from") + " ${trackedApp.owner}/${trackedApp.repository}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = { onOpenRepository(trackedApp.owner, trackedApp.repository) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Open update source")) }
                OutlinedButton(onClick = onOpenDownloads, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Open Downloads / App updates"))
                }
            }
            else -> Text(
                tr("This package is not tracked in GitHub Rock yet. Search GitHub for it, then track the real repository from its page."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = { onSearchPackage(packageId) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(tr("Search GitHub for this package")) }
    }
}
