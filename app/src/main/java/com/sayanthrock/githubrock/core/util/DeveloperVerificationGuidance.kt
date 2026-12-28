package com.sayanthrock.githubrock.core.util

/**
 * Guidance for Android developer verification (global rollout from
 * January 2027, widening country by country over several months).
 *
 * Honesty rules: Android gives GitHub Rock no reliable signal that a
 * specific APK's developer is unregistered, and the standard install
 * flow hands off to the system installer UI, so a verification block
 * happens there without a result coming back here. This guidance is
 * therefore worded conditionally and never claims an app is
 * unregistered. It explains the system "advanced flow" only; it does
 * not bypass, disable or work around the check.
 */
object DeveloperVerificationGuidance {
    const val TITLE = "Android developer verification"
    const val SUBTITLE = "If Android blocks an install or update because the app's " +
        "developer is not verified"

    const val INTRO = "From January 2027 Android is rolling out developer " +
        "verification country by country over several months, so this may not " +
        "apply on your phone yet. If Android says an app's developer is not " +
        "verified, or blocks its install or update for that reason, GitHub Rock " +
        "cannot bypass it - only the system setting below can allow it. " +
        "GitHub Rock cannot tell whether a specific app is registered; " +
        "Android shows that during install."

    val STEPS: List<String> = listOf(
        "Turn on Developer options on your phone (usually Settings > About " +
            "phone, then tap Build number seven times).",
        "Open Settings > System > Developer options (wording may vary by " +
            "phone maker) and turn on \"Allow apps from unverified developers\".",
        "Confirm that nobody is coaching or pressuring you to do this.",
        "Restart your phone and unlock it again.",
        "Wait 24 hours. This wait is one-time, not for every app.",
        "Go back to the same setting, confirm with your PIN or biometrics, " +
            "and choose 7 days or indefinitely.",
        "Install or update the app again. A warning still appears each time; " +
            "tap \"Install anyway\". Updates need this unlock switched on too, " +
            "so if you chose 7 days, updates are blocked again after it expires."
    )

    const val ANTI_SCAM_WARNING = "Stop if someone on a call is guiding you " +
        "through these steps. The 24-hour wait exists to break exactly that " +
        "scam. Only continue if this was your own idea."

    const val TWO_PERMISSIONS_NOTE = "This is different from the " +
        "\"Install unknown apps\" permission for GitHub Rock. That permission " +
        "lets GitHub Rock start installs; the unverified-developers unlock " +
        "lets Android accept apps whose developer is not verified. Both may " +
        "be needed."

    /** Settings actions to try, in order: Developer options, then Settings. */
    val SETTINGS_ACTIONS: List<String> = listOf(
        "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
        "android.settings.SETTINGS"
    )

    /**
     * Conditional hint appended to install-failure messages, or null when
     * the failure already has a specific explanation (downgrade, signing
     * key, unknown-sources permission, missing/unparseable file, cancel)
     * or is not an install failure at all.
     */
    fun failureHint(message: String?): String? {
        val text = message?.lowercase().orEmpty()
        if (text.isBlank()) return null
        val alreadyExplained = listOf(
            "downgrad", "different key", "install unknown apps",
            "no longer available", "could not parse", "cancelled",
            "missing or invalid", "only apk"
        ).any { it in text }
        if (alreadyExplained) return null
        val installFailure = "install" in text && listOf(
            "fail", "blocked", "unavailable", "could not", "not allowed"
        ).any { it in text }
        if (!installFailure) return null
        return "If Android blocked this because the app's developer is not " +
            "verified, GitHub Rock cannot bypass that check. See " +
            "Settings > Installation > Android developer verification for " +
            "the system steps (they include a one-time 24-hour wait)."
    }
}
