package com.sayanthrock.githubrock.ui

import androidx.lifecycle.ViewModel
import com.sayanthrock.githubrock.data.auth.DeviceFlowAuthRepository
import com.sayanthrock.githubrock.data.settings.SetupPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class GitHubRockSetupViewModel @Inject constructor(
    private val setupPreferences: SetupPreferences,
    authRepository: DeviceFlowAuthRepository
) : ViewModel() {
    // Auto-login: a session saved before this cold start means setup was
    // already passed far enough to sign in, so reopening goes straight to
    // the home screen instead of asking to connect again when the app was
    // closed before the last setup step. A first-run sign-in during setup
    // does not flip this (it is read once, at startup), so the remaining
    // setup steps still show in that first session.
    private val _setupComplete = MutableStateFlow(
        setupPreferences.setupComplete.value || authRepository.hasSession
    )
    val setupComplete: StateFlow<Boolean> = _setupComplete.asStateFlow()

    fun completeSetup() {
        setupPreferences.markSetupComplete()
        _setupComplete.value = true
    }
}
