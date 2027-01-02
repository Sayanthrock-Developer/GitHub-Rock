package com.sayanthrock.githubrock.feature.installer

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
    @ApplicationContext private val context: Context,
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

    suspend fun install(request: InstallRequest): InstallOutcome {
        val preferred = preferences.mode
        // Capture fresh-vs-update BEFORE the install starts: afterwards the
        // package exists either way. Null when the package is unknown.
        val wasInstalled = request.expectedPackage?.let(::isInstalled)
        // Standard install does its own IO prepare + Main launch internally.
        if (preferred == InstallerMode.STANDARD)
            return withPermissionsNote(standard.install(request), wasInstalled)
        val outcome = withContext(Dispatchers.IO) {
                if (preferred == InstallerMode.THIRD_PARTY) {
                    return@withContext when (val outcome =
                        thirdParty.install(request, preferences.thirdPartyPackage)) {
                        is InstallOutcome.FellBackToStandard -> {
                            val fallback = standard.install(request)
                            if (fallback is InstallOutcome.Started)
                                InstallOutcome.FellBackToStandard(outcome.reason)
                            else fallback
                        }
                        else -> outcome
                    }
                }
                when (val outcome = privileged.install(request, preferred)) {
                    is InstallOutcome.FellBackToStandard -> {
                        val fallback = standard.install(request)
                        if (fallback is InstallOutcome.Started)
                            InstallOutcome.FellBackToStandard(outcome.reason)
                        else fallback
                    }
                    else -> outcome
                }
            }
        return withPermissionsNote(outcome, wasInstalled)
    }

    /** Attaches the fresh/update permissions note to a started install
     *  (or to the fallback reason, which is what the user reads then).
     *  Failures and authorization prompts are left unchanged. */
    private fun withPermissionsNote(
        outcome: InstallOutcome,
        wasInstalled: Boolean?
    ): InstallOutcome = when (outcome) {
        is InstallOutcome.Started ->
            outcome.copy(wasInstalledBeforeInstall = wasInstalled)
        is InstallOutcome.FellBackToStandard -> outcome.copy(
            reason = outcome.reason + " " +
                InstallPermissionsNote.forInstall(wasInstalled))
        else -> outcome
    }

    /** True/false when determinable, null on unexpected errors. */
    private fun isInstalled(packageName: String): Boolean? = try {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 33)
            context.packageManager.getPackageInfo(
                packageName, PackageManager.PackageInfoFlags.of(0))
        else
            context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    } catch (e: Exception) {
        null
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
