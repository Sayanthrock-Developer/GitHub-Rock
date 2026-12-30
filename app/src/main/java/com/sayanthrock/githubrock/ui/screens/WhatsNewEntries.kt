package com.sayanthrock.githubrock.ui.screens

/**
 * One release shown on the What's New screen.
 *
 * Entries are bundled with the app (newest first) so the screen works
 * offline and never shows an empty placeholder. Add a new entry at the
 * top of [whatsNewEntries] with every release.
 */
data class WhatsNewEntry(
    val version: String,
    val date: String,
    val title: String,
    val highlights: List<String>
)

val whatsNewEntries: List<WhatsNewEntry> = listOf(
    WhatsNewEntry(
        version = "v0.3.8",
        date = "30 Dec 2026",
        title = "Gists, installed apps and download progress",
        highlights = listOf(
            "Safer login: sign-in now asks for smaller, safer permissions.",
            "Native Gists: list, search, create and delete your Gists inside the app.",
            "Screens use smaller, neater layers, so pages look cleaner and easier to read.",
            "Downloads now show percent, speed and estimated time left while they run.",
            "Installed apps can be scanned on your phone, with a linked update list for apps that have a newer release."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.7",
        date = "29 Dec 2026",
        title = "Stable navigation",
        highlights = listOf(
            "Login no longer rebuilds the whole screen stack, so taps should not close or reset the app.",
            "Repository, navigation bar and top buttons use simple stable navigation with no screen animations.",
            "Multitask and side-swipe overlays are hidden in this test build; damaged saved data falls back safely."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.6",
        date = "29 Dec 2026",
        title = "Navigation self-heal",
        highlights = listOf(
            "After login the app now starts fresh at Home instead of restoring an old broken screen stack.",
            "Repository, navigation bar and top buttons self-heal if a tap fails, and the reason is recorded in Diagnostics.",
            "Whole-screen swipe and press gestures that could block taps were removed; damaged saved data falls back safely."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.5",
        date = "29 Dec 2026",
        title = "Crash fix",
        highlights = listOf(
            "Buttons and recent-screen tabs no longer break when they turn on or off.",
            "A damaged settings file now falls back to safe defaults instead of closing the app.",
            "Every tap navigation is guarded, and side swipe stays stable while switching screens."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.4",
        date = "29 Dec 2026",
        title = "Crash-on-tap fix",
        highlights = listOf(
            "Tapping anywhere no longer closes the app: tab switching no longer restores old saved screen state.",
            "Repository, profile and build taps are guarded, and theme or language changes no longer restart the app.",
            "If a crash still happens, Diagnostics now records the exact cause so it can be shared."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.3",
        date = "29 Dec 2026",
        title = "Dead navigation tap fix",
        highlights = listOf(
            "If a bottom navigation tap fails, the app now retries with a plain navigation instead of doing nothing.",
            "Explore, Downloads, Settings and recent-screen chips get the same fallback, and failures are recorded in Diagnostics.",
            "The app no longer waits forever on the settings store; it opens with default appearance if loading is slow."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.2",
        date = "29 Dec 2026",
        title = "Navigation crash fix, side sliding and repository compare",
        highlights = listOf(
            "Fixed the v0.3.1 crash where tapping Profile or other bottom navigation buttons closed the app.",
            "Side sliding is back: swipe from the screen edge to move between main tabs, without breaking scrolling or README screenshot swipe.",
            "Multitask recent-screen tabs, PiP floating window and split screen are kept; Settings is one tap from Home.",
            "Compare two repositories side by side from Explore with real stars, forks, issues, language, license and latest release.",
            "Access and permissions controls for reviewing app access, tokens and SSH/GPG keys are included."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.1",
        date = "29 Dec 2026",
        title = "Compact pages, swipeable screenshots and install fix",
        highlights = listOf(
            "Repository, README and Get the app pages are smaller and neater, with no overlapping or cut-off text on realme phones.",
            "README text is big and readable full screen; tap a screenshot and swipe to the next one, with pinch zoom and code Copy.",
            "Get the app now clearly shows Installed or Not installed, Open app, and Update when a newer release is available.",
            "Send feedback bottom sheet is included.",
            "Install fix: this APK is signed with v1, v2 and v3 schemes for Android 15 phones."
        )
    ),
    WhatsNewEntry(
        version = "v0.3.0",
        date = "29 Dec 2026",
        title = "Transparent navigation, offline mode and code editor",
        highlights = listOf(
            "The navigation bar is now a transparent floating capsule with no background band behind it; content scrolls underneath, the bar hides while the keyboard is open, and badges stay visible.",
            "Offline mode: repositories and issues you opened are saved on your phone, so you can keep reading them without internet with a clear saved-copy banner.",
            "A real code editor with syntax colours, line numbers and sideways scrolling; direct commit only on branches confirmed unprotected, otherwise the pull request flow is used.",
            "Search inside Actions workflow logs with match count, next and previous, and errors and warnings filters.",
            "Back up and restore your settings with a preview before applying, and publish releases and release drafts from inside the app.",
            "Notification permission is now honest: if Android blocks notifications, the app shows it and opens the right system settings page.",
            "Tracked-app update alerts check every 15 minutes with Stable and Beta channels, installed-app import and Update All progress.",
            "Also included: deliberate Downgrade for tracked apps, Copilot code-review settings, longer lists up to 100 items, Komi-audit download fixes, and build updates."
        )
    ),
    WhatsNewEntry(
        version = "v0.2.9",
        date = "28 Dec 2026",
        title = "Login, notifications and permissions fixed",
        highlights = listOf(
            "Your saved account is kept when a session expires, with a clear Sign in again option instead of deleting the account.",
            "Login now requests the full usable GitHub permissions, with real Access and permissions buttons for all repositories and organizations.",
            "Notifications mark-read and mark-all-read now work correctly.",
            "Download-complete notifications have Install, Open and Share buttons, and unsent issue and pull request comments are saved as drafts on your phone.",
            "Settings rows that did nothing now open the right screens, and the local network and Shizuku permission status is shown truthfully."
        )
    ),
    WhatsNewEntry(
        version = "v0.2.8",
        date = "26 Dec 2026",
        title = "What's New with real release entries",
        highlights = listOf(
            "What's New now shows real release entries for v0.2.4 to v0.2.7, and all of its content can be translated."
        )
    ),
    WhatsNewEntry(
        version = "v0.2.7",
        date = "26 Dec 2026",
        title = "Other apps download and update properly",
        highlights = listOf(
            "Tracked apps now auto-link to the installed app, so installed apps no longer show as \"not installed\" with 0 updates.",
            "New Install filter with a Download & install button for tracked apps that are not installed yet.",
            "Check all is honest: installed apps are checked first, repositories without a stable release are skipped instead of counted as failed, and checking stops when the rate limit is hit.",
            "Stuck downloads recover instead of silently doing nothing, slow connections no longer kill large APKs at 10 minutes, and APKs served as text/plain are accepted."
        )
    ),
    WhatsNewEntry(
        version = "v0.2.6",
        date = "26 Dec 2026",
        title = "17 app-update reliability fixes",
        highlights = listOf(
            "The right APK is picked for your phone's CPU (ABI-aware), and debug, unsigned or split APKs no longer win over the real release APK.",
            "Downloads from GitHub, Codeberg, GitLab and other forges can no longer collide and install another app's file.",
            "Rebuilt or stable-URL APKs are downloaded again instead of reusing a stale file.",
            "A release without an APK no longer erases a pending update, beta releases no longer leak into the stable channel, and version comparison handles beta10 vs beta2 and 1.2 vs 1.2.0 correctly.",
            "Fewer duplicate checks, so the GitHub rate limit lasts longer; notifications are no longer suppressed forever when permission is denied."
        )
    ),
    WhatsNewEntry(
        version = "v0.2.5",
        date = "25 Dec 2026",
        title = "Cleaner profile",
        highlights = listOf(
            "Removed the design and help cards for a simpler, cleaner profile screen."
        )
    ),
    WhatsNewEntry(
        version = "v0.2.4",
        date = "25 Dec 2026",
        title = "Self-update check and download",
        highlights = listOf(
            "GitHub Rock can now check for its own updates, download the signed APK, verify it, and prompt you to install.",
            "App updates for other people's apps live at the top of Downloads, with Update All, SHA-256 and signing-key verification before install."
        )
    )
)

/** Every user-visible What's New string, for one-tap translation. */
fun whatsNewTranslatableTexts(
    title: String,
    subtitle: String,
    entries: List<WhatsNewEntry> = whatsNewEntries
): List<String> = buildList {
    add(title)
    add(subtitle)
    entries.forEach { entry ->
        add(entry.title)
        addAll(entry.highlights)
    }
}
