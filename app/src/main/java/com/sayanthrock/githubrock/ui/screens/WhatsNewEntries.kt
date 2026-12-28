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
