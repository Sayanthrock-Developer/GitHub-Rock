package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class PendingUpdatesBadgeViewModel @Inject constructor(
    trackedAppDao: TrackedAppDao,
    preferences: AppPreferences
) : ViewModel() {
    val pendingBadgeCount: StateFlow<Int> = combine(
        trackedAppDao.observeAll(),
        preferences.pendingUpdatesBadge
    ) { apps, badgeEnabled ->
        if (!badgeEnabled) 0 else apps.count(::hasPendingAppUpdate)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
