# GitHub Rock permissions audit

Last audited against the code on 2027-01-01. This document says what each
declared permission is really for, what happens when the user allows or denies
it, and how to check it on a phone. Nothing here claims a capability that the
code does not implement.

GitHub Rock declares **no storage permission** (no
`READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` / media permissions).
Downloads and exports use app-specific storage and the system file picker
(SAF), which need no permission.

## Android manifest permissions

| Permission | Why it is declared | If allowed / enabled | If denied / not enabled |
| --- | --- | --- | --- |
| `INTERNET` | All GitHub API, download and update traffic. | Normal network use. | Not user-revocable at runtime; without network the app simply cannot load or download. |
| `ACCESS_NETWORK_STATE` | Knowing whether the device is online (for example before starting or resuming downloads). | Connectivity-aware behaviour. | Not user-revocable at runtime. |
| `POST_NOTIFICATIONS` | Download progress, GitHub activity, app-update and build-result notifications. Checked honestly as runtime permission **and** the app-level system toggle (`NotificationPermission.canPost`): either one off means no notification can be delivered. | Notifications are shown. | No notifications are shown; downloads and updates still work in the app. The capability centre shows "Approval needed" and offers the runtime request or the system notification settings. |
| `WAKE_LOCK` | Used internally by WorkManager while scheduled/background work runs. GitHub Rock code does not take a wake lock directly. | Background jobs can finish while the screen is off. | Not user-revocable at runtime. |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` | Foreground data-sync service for downloads (`DownloadWorker` / system foreground service), so large downloads keep running with a visible notification. | Downloads continue in the background with progress shown. | Not user-revocable at runtime; Android may still stop background work under battery restrictions (see battery row). |
| `RECEIVE_BOOT_COMPLETED` | Used internally by WorkManager to reschedule pending work after a reboot. GitHub Rock code does not register its own boot receiver for this. | Scheduled checks/downloads resume after reboot. | Not user-revocable at runtime. |
| `REQUEST_INSTALL_PACKAGES` | Installing downloaded APKs through Android's package installer. Checked with `canRequestPackageInstalls()`; the capability centre opens the system "install unknown apps" settings for GitHub Rock. | The system installer can be opened for a downloaded APK. Android still asks for confirmation for every installation. | APK installs cannot start from GitHub Rock; the downloaded file stays in Downloads. Browsing/downloading still work. |
| `REQUEST_DELETE_PACKAGES` | Uninstalling apps from the installed-apps screens through the system `ACTION_DELETE` flow. | The system uninstall confirmation can be opened. Android still asks the user to confirm every uninstall. | Uninstall cannot be started from GitHub Rock; use Android Settings instead. Nothing is deleted silently either way. |
| `QUERY_ALL_PACKAGES` | Listing installed apps (`InstalledAppScanner`) to match them with tracked GitHub releases, show update availability and offer install/update/uninstall actions. | Installed-app scan and update detection work for all apps. | Not a runtime prompt; it is declared in the manifest. Without it Android package-visibility rules would hide most installed apps and update detection would miss them. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Optional unrestricted battery usage for very large downloads/background activity. Checked with `isIgnoringBatteryOptimizations()`; the capability centre sends the system request intent. | Android is less likely to defer background downloads; may use more battery. | "System managed": Android balances reliability and battery. This is a working state, not a failure — the capability centre counts it as core-ready and unrestricted usage is only an optional extra. |
| `moe.shizuku.manager.permission.API_V23` | Optional Shizuku/Sui advanced installer. Real state comes from the Shizuku binder (installed / running / authorized); authorization is approved in Shizuku's own dialog, not an Android runtime prompt. | The Shizuku install route can be used. | Standard installer route is used. Shizuku is optional and counted separately from core readiness. |
| `com.rosan.dhizuku.permission.API` | Optional Dhizuku (Device Owner) grant test, separate from Shizuku. A grant is only reported when a Dhizuku provider (`com.rosan.dhizuku` or Shizuku/Shizuku-Next `moe.shizuku.privileged.api`) is the active Device Owner **and** GitHub Rock holds this permission. Shizuku authorization alone never counts. | With a Device Owner provider, the grant test can pass ("Dhizuku grant verified"). Dhizuku is not an install route in GitHub Rock. | "Dhizuku not granted / not available" with the exact reason. If no installed app defines this permission (for example only Shizuku/Shizuku-Next is present — the standalone Dhizuku app is what defines it), Android would deny a runtime request immediately with no dialog, so the capability centre hides the "Allow Dhizuku" button and says so instead of showing a dead button. If a request is made and denied, the card shows a denied message. |

Not declared: `ACCESS_LOCAL_NETWORK`. Local-network approval only exists for
Android 17 with targetSdk 37; declaring it earlier shows as an unknown
permission that cannot be granted. On current Android versions the capability
centre says "Not required on this Android version" and counts it as
core-ready; it will be declared with the Android 17 update.

## Capability centre readiness count

The header count matches the cards:

- **Core (5):** downloads & background work, notifications, install
  downloaded APKs, battery (system-managed **or** unrestricted — both are
  ready), Android 17 local network (not-required **or** allowed).
- **Optional advanced (2):** Shizuku/Sui and Dhizuku (Device Owner), counted
  separately. A phone without them can still be fully core-ready.

## GitHub sign-in permissions (not Android permissions)

- The GitHub App sign-in route requests only `offline_access`. A GitHub App
  user token cannot use the Notifications API, so notification features that
  need it require a route that supports it.
- The classic OAuth routes request their own OAuth scopes, separately from
  the GitHub App route. Dangerous scopes are warned about in the app.
- Denying GitHub authorization means no signed-in GitHub data; guest/public
  browsing remains available where the app offers it.

## Phone test checklist

1. Capability centre on a phone **without** Shizuku/Dhizuku: header can reach
   "5 of 5 core ready" (with notifications + APK installs allowed) while
   optional shows "0 of 2". Battery "System managed" and local network
   "Not required on this Android version" do not reduce the core count.
2. Deny notifications (runtime prompt and/or app toggle): card shows
   "Approval needed", core count drops by one, no notifications arrive;
   allow again and notifications return.
3. Turn off "install unknown apps" for GitHub Rock: install card shows
   "Approval needed" and a downloaded APK cannot start installing; allow it
   and the system installer opens (still confirming each install).
4. Battery: leave system-managed — downloads still work and the card is
   ready; optionally allow unrestricted and confirm the status changes.
5. Shizuku only (no standalone Dhizuku app): Dhizuku card shows not
   granted/not available with the "permission is not defined" explanation
   and **no** "Allow Dhizuku" button. Authorizing Shizuku does not change
   the Dhizuku result.
6. With the Dhizuku app installed (permission defined) but not approved:
   "Allow Dhizuku" appears; deny it and the card shows the denied message;
   approve it in the provider with a Device Owner active and the grant test
   shows "Dhizuku grant verified".
7. Installed apps: scan lists installed apps and matches updates; uninstall
   opens the system confirmation and deletes nothing without it.
8. Reboot with a scheduled check/download pending: work resumes afterwards
   (WorkManager), and a large download keeps its foreground progress
   notification while running.
