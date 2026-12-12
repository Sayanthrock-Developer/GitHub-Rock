# AppMarket audit for GitHub Rock

Audited `CianLaw/AppMarket` (fork of `HSSkyBoy/AppMarket`, Kotlin Multiplatform + miuix) — its README, architecture, settings, installer options, open-source discovery, installed apps, update history, ignored updates, and theme modules — against GitHub Rock.
No AppMarket code, branding, or assets were copied.

## Already present in GitHub Rock

- **GitHub open-source app discovery & APK install**: covered by Explore, Unified Search, Repositories, Repository Detail, and `RepositoryAppInstallPanel`.
- **App updates & Update All**: `TrackedAppsScreen` already checks linked GitHub, GitLab, Codeberg, Forgejo, and Gitea releases, supports Update All, and ignores individual versions.
- **Downloads manager**: pause/resume/retry, active/completed/app/file filters, search/sort, APK inspection, storage usage, and Downloads on Wi-Fi only.
- **Favorites, browsing history & search history**: covered by Profile Library (`Stars`, `Favorites`, `Recently viewed`) and persisted search history.
- **Theme, glass/blur, interface scale & navigation customization**: covered by `AppearanceScreen` and `MoreOptionsScreen`.
- **Self-update channel**: GitHub Rock releases are published on GitHub Releases.

## Added from this audit (working Android + GitHub options)

- **Installed Apps browser** (`InstalledAppsScreen` in Downloads): lists launcher-visible apps offline via `PackageManager` (targeting `ACTION_MAIN`/`CATEGORY_LAUNCHER` without `QUERY_ALL_PACKAGES`), with search by name/package, **Show system apps** toggle, **Open**, **Uninstall**, and **Link updates** shortcut into App updates.
- **Update History log** (`UpdateHistoryScreen` + Room `update_history` table): automatically records completed APK installs and updates with version transitions, timestamps, optional release notes, date grouping (`Today`, `Yesterday`, date), and **Clear history**.
- **Ignored Updates manager + Ignore permanently** (`IgnoredAppsScreen` + `permanentlyIgnored` flag on `TrackedAppEntity`): separates **Ignore this version** from **Ignore permanently**, and provides a dedicated screen to view and restore both.
- **Delete APK after install** (Settings > Appearance > Tweaks & More options): persisted toggle that removes the app-internal APK file once Android confirms the install/update succeeded.
- **Save APKs to Download folder** (Settings > Appearance > Tweaks, More options, and Download actions sheet): scoped-storage `MediaStore.Downloads` export (`Download/GitHubRock`) automatically on APK completion when enabled, or on demand per downloaded file.
- **Pending updates badge on Downloads tab** (Settings > Appearance > Navigation & More options): persisted toggle showing the count of unignored pending app updates on the Downloads navigation tab.

## Not added, and why

- **Third-party Chinese store sources** (Xiaomi, vivo, OPPO, TapTap, Huawei, Honor, Samsung, Wandoujia), **store ad/quick-app/pre-order/subtitle filters**, **device fingerprint spoofing (`MarketProfile`)**, **store comments/promotions/same-developer**, **OEM delta patches**, and **4K Wallpaper gallery**: specific to external OEM app markets and non-GitHub APIs; GitHub Rock uses GitHub and supported open-source forges only.
- **Shizuku / Root silent install & third-party installer handoff**: requires privileged helpers or external installer delegation; Android's standard system installer confirmation is kept (consistent with `KOMI_STORE_AUDIT.md`).
- **Xiaomi Super Island / Focus Notification & ColorOS Fluid Cloud**: OEM-proprietary notification APIs requiring privileged whitelist bypasses.
- **Desktop JVM target / miuix UI rewrite**: GitHub Rock is native Android Material 3 + Jetpack Compose (with a separate Tauri companion).
