package com.sayanthrock.githubrock.feature.installer

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Persisted installer preference. Default STANDARD (privileged off).
 *  Coordinator may migrate this into AppPreferences/DataStore; keys are stable. */
@Singleton
class InstallerPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs get() = context.getSharedPreferences("installer", Context.MODE_PRIVATE)
    var mode: InstallerMode
        get() = InstallerMode.fromStored(prefs.getString(KEY_MODE, null))
        set(value) { prefs.edit().putString(KEY_MODE, value.name).apply() }
    /** Chosen third-party installer package; null = ask every time. */
    var thirdPartyPackage: String?
        get() = prefs.getString(KEY_THIRD_PARTY, null)?.takeIf { it.isNotBlank() }
        set(value) {
            val editor = prefs.edit()
            if (value.isNullOrBlank()) editor.remove(KEY_THIRD_PARTY)
            else editor.putString(KEY_THIRD_PARTY, value)
            editor.apply()
        }
    private companion object {
        const val KEY_MODE = "advanced_installer_mode"
        const val KEY_THIRD_PARTY = "third_party_installer_package"
    }
}

/**
 * Single entry point Downloads/Tracked Apps should call instead of launching
 * the installer directly. Handles selection, authorization state, fallback,
 * and batch (sequential; each item needs its own userConfirmed=true).
 */
@Singleton
class InstallerService @Inject constructor(
    @ApplicationContext context: Context,
    private val preferences: InstallerPreferences
) {
    private val standard = StandardPackageInstaller(context)
    private val privileged = ShizukuInstaller(context)
    private val thirdParty = ThirdPartyInstaller(context)

    fun thirdPartyInstallers(): List<ThirdPartyInstallerApp> =
        thirdParty.availableInstallers()
    fun thirdPartyPackage(): String? = preferences.thirdPartyPackage
    fun selectThirdPartyPackage(packageName: String?) {
        preferences.thirdPartyPackage = packageName
    }

    fun status(): InstallerStatus = privileged.status(preferences.mode)
    fun requestAuthorization(onResult: (Boolean) -> Unit) =
        privileged.requestAuthorization(onResult)

    suspend fun install(request: InstallRequest): InstallOutcome =
        withContext(Dispatchers.Main.immediate) {
            val preferred = preferences.mode
            if (preferred == InstallerMode.STANDARD) return@withContext standard.install(request)
            withContext(Dispatchers.IO) {
                if (preferred == InstallerMode.THIRD_PARTY) {
                    return@withContext when (val outcome =
                        thirdParty.install(request, preferences.thirdPartyPackage)) {
                        is InstallOutcome.FellBackToStandard -> {
                            val fallback = withContext(Dispatchers.Main.immediate) { standard.install(request) }
                            if (fallback is InstallOutcome.Started)
                                InstallOutcome.FellBackToStandard(outcome.reason)
                            else fallback
                        }
                        else -> outcome
                    }
                }
                when (val outcome = privileged.install(request, preferred)) {
                    is InstallOutcome.FellBackToStandard -> {
                        val fallback = withContext(Dispatchers.Main.immediate) { standard.install(request) }
                        if (fallback is InstallOutcome.Started)
                            InstallOutcome.FellBackToStandard(outcome.reason)
                        else fallback
                    }
                    else -> outcome
                }
            }
        }

    /** Batch where permitted: privileged sessions run sequentially; standard
     *  mode also runs sequentially so system prompts never stack. Stops at
     *  first NeedsAuthorization; individual failures are reported per item. */
    suspend fun installBatch(requests: List<InstallRequest>): List<InstallOutcome> {
        val results = mutableListOf<InstallOutcome>()
        for (request in requests) {
            val outcome = install(request)
            results += outcome
            if (outcome is InstallOutcome.NeedsAuthorization) break
        }
        return results
    }
}
