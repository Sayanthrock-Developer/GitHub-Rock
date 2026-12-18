package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.DownloadDao
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class PendingUpdatesBadgeViewModel @Inject constructor(
    trackedAppDao: TrackedAppDao,
    downloadDao: DownloadDao,
    preferences: AppPreferences
) : ViewModel() {
    val pendingUpdateApps: StateFlow<List<TrackedAppEntity>> = trackedAppDao.observeAll()
        .map { apps -> apps.filter(::hasPendingAppUpdate) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingBadgeCount: StateFlow<Int> = combine(
        pendingUpdateApps,
        preferences.pendingUpdatesBadge
    ) { pending, badgeEnabled ->
        if (!badgeEnabled) 0 else pending.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val activeDownloadCount: StateFlow<Int> = downloadDao.observeAll()
        .map { items ->
            items.count { item ->
                item.status in setOf(
                    DownloadState.QUEUED.wireValue,
                    DownloadState.DOWNLOADING.wireValue,
                    DownloadState.RETRYING.wireValue,
                    DownloadState.VERIFYING.wireValue
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
