package com.sayanthrock.githubrock.feature.installer

import java.io.File

/** Feature 8: optional Shizuku/Sui installer. Standard is the default;
 *  privileged modes are opt-in, require explicit authorization, and are
 *  never used silently or without per-install user consent. */

enum class InstallerMode { STANDARD, SHIZUKU, SUI, THIRD_PARTY;
    companion object { fun fromStored(v: String?) = entries.firstOrNull { it.name == v } ?: STANDARD }
}

enum class PrivilegedAvailability {
    NOT_INSTALLED,      // Shizuku app absent and Sui not present
    INSTALLED_NOT_RUNNING, // app present, binder not alive
    RUNNING_NOT_AUTHORIZED,
    READY,
    UNKNOWN
}

data class InstallerStatus(
    val mode: InstallerMode,
    val availability: PrivilegedAvailability,
    /** UID of the privileged server: 0 = root, 2000 = shell/adb, null = unknown. */
    val serverUid: Int? = null,
    val detail: String = ""
)

data class InstallRequest(
    val apkFile: File,
    val expectedPackage: String? = null,
    /** Must be true: set only from an explicit user tap/confirmation. */
    val userConfirmed: Boolean = false
)

sealed interface InstallOutcome {
    data class Started(val mode: InstallerMode, val sessionId: Int? = null) : InstallOutcome
    data class NeedsAuthorization(val mode: InstallerMode, val message: String) : InstallOutcome
    data class FellBackToStandard(val reason: String) : InstallOutcome
    data class Failed(val message: String) : InstallOutcome
}

/** Pure selection/fallback logic (unit-tested). */
object InstallerSelection {
    fun effectiveMode(preferred: InstallerMode, status: InstallerStatus): InstallerMode =
        when (preferred) {
            InstallerMode.STANDARD -> InstallerMode.STANDARD
            InstallerMode.THIRD_PARTY -> InstallerMode.THIRD_PARTY
            InstallerMode.SHIZUKU, InstallerMode.SUI ->
                if (status.availability == PrivilegedAvailability.READY) preferred
                else InstallerMode.STANDARD
        }

    fun canUsePrivileged(preferred: InstallerMode, status: InstallerStatus,
                         userConfirmed: Boolean): Boolean =
        userConfirmed && (preferred == InstallerMode.SHIZUKU ||
            preferred == InstallerMode.SUI) &&
            status.availability == PrivilegedAvailability.READY

    /** Human explanation; never claims silent install. */
    fun explain(preferred: InstallerMode, status: InstallerStatus): String = when {
        preferred == InstallerMode.STANDARD ->
            "Android's standard installer will ask you to confirm each install."
        preferred == InstallerMode.THIRD_PARTY ->
            "The APK is handed to the installer app you chose (or Android asks " +
            "each time). That app asks you to confirm; if it is unavailable, " +
            "the standard installer is used."
        status.availability == PrivilegedAvailability.READY ->
            "${preferred.name} is authorized. Installs still need your confirmation in GitHub Rock; " +
            "Android may still show its own prompts depending on device and server identity."
        status.availability == PrivilegedAvailability.RUNNING_NOT_AUTHORIZED ->
            "${preferred.name} is running but GitHub Rock is not authorized yet. " +
            "Authorize it explicitly, or installs will use the standard installer."
        status.availability == PrivilegedAvailability.INSTALLED_NOT_RUNNING ->
            "${preferred.name} is installed but not running. Start it, or installs will use the standard installer."
        else -> "${preferred.name} was not detected. Installs will use the standard installer."
    }
}
