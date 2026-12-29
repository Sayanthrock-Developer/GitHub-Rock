package com.sayanthrock.githubrock.data.settings

import android.content.Context
import com.sayanthrock.githubrock.core.settings.safeGetBoolean
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Persists first-run setup completion outside the Compose/UI layer. */
@Singleton
class SetupPreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _setupComplete = MutableStateFlow(
        preferences.safeGetBoolean(KEY_SETUP_COMPLETE, false)
    )

    val setupComplete: StateFlow<Boolean> = _setupComplete

    fun markSetupComplete() {
        // commit(), not apply(): apply() only schedules the disk write, so
        // closing/killing the app right after finishing setup could lose
        // the flag and show setup again on the next open.
        runCatching { preferences.edit().putBoolean(KEY_SETUP_COMPLETE, true).commit() }
        _setupComplete.value = true
    }

    private companion object {
        const val PREFERENCES_NAME = "github_rock_setup"
        const val KEY_SETUP_COMPLETE = "setup_complete"
    }
}
