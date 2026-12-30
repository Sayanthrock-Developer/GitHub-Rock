package com.sayanthrock.githubrock.ui.screens

/**
 * Honest install-confirmation wording for the Downloads update pop-up.
 *
 * Android 12 (API 31) and newer let an installer skip the confirm dialog
 * only for updates to apps that same installer installed; a first install
 * still asks once. GitHub Rock's standard installer deliberately delegates
 * to Android's installer UI, so it does not claim a silent/one-tap install:
 * Update all downloads first, then the user taps Install on each download.
 * (The separate, user-authorised Shizuku/Sui mode is unchanged.)
 */
internal fun updateConfirmLimitNote(sdkInt: Int): String =
    if (sdkInt >= 31) {
        "One-tap update limit: Android 12+ only lets an installer skip the " +
            "confirm dialog for updates to apps that same installer installed. " +
            "A first install still asks once. With GitHub Rock's standard " +
            "installer, Android asks you to confirm each install, so Update " +
            "all downloads the updates first — then tap Install on each " +
            "finished download."
    } else {
        "One-tap update limit: skipping the install confirm dialog needs " +
            "Android 12 (API 31) or newer, and even then only for updates to " +
            "apps the same installer installed. A first install still asks " +
            "once. With GitHub Rock's standard installer, Android asks you " +
            "to confirm each install, so Update all downloads the updates " +
            "first — then tap Install on each finished download."
    }

/**
 * Honest release-page permissions wording. GitHub's release listing carries
 * no Android manifest data, so permissions of a not-yet-downloaded APK
 * cannot be known or shown; they are read from the downloaded APK itself
 * before install. When the app is already on the phone, its installed
 * version's real requested permissions can be shown, labelled as such.
 */
internal fun releasePermissionsNote(
    isAndroidApk: Boolean,
    installedOnPhone: Boolean,
    installedPermissionCount: Int?
): String = when {
    !isAndroidApk ->
        "App permissions apply to Android APK files. Select an Android APK " +
            "to see what is known about its permissions."
    installedOnPhone && installedPermissionCount != null ->
        "These are the permissions of the version installed on this phone. " +
            "The new release may request different permissions; GitHub's " +
            "release listing does not include them, so the exact list is " +
            "read from the downloaded APK before install " +
            "(Downloads, then Inspect APK on the finished download)."
    installedOnPhone ->
        "This app is installed on this phone, but Android did not report " +
            "its permissions. GitHub's release listing does not include " +
            "permissions either; the exact list is read from the downloaded " +
            "APK before install (Downloads, then Inspect APK)."
    else ->
        "GitHub's release listing does not include app permissions, so " +
            "they cannot be shown before download. After download, GitHub " +
            "Rock reads the exact list from the APK itself before install " +
            "(Downloads, then Inspect APK on the finished download)."
}
