# Komi Store audit for GitHub Rock

Checked Komi Store's README, feature modules (apps, auth, details, dev-profile,
favourites, feed, home, profile, recently-viewed, repo-pages, reviews, search,
starred, tweaks), releases, UI/UX direction and working model against GitHub Rock.
No Komi Store code, branding or assets were copied.

## Already present in GitHub Rock

- Smart discovery, trending/popular/recent feeds, global repository auto-loading
- Recently released / release browser, one-tap APK download and install
- Rich repository details, README interaction, contributors
- App management: tracked apps, app updates, Update All, installed-version checks
- Downloads: WorkManager background downloads, pause/resume/retry, progress
  notifications, checksum and APK inspection, storage/search/sort
- Favourites, starred repositories, recently viewed repositories, search history
- Collections-style library sections (Stars, Favourites, Recently viewed)
- Tweaks: self-hosted Forgejo/Gitea hosts, refresh-rate control, themes,
  liquid glass/blur, fonts, navigation styles
- Localization: 106-language picker with app-wide translation
- Login: quick device login, browser Authorize account chooser, GitLab, Guest,
  saved accounts
- Codeberg/Forgejo/Gitea sources, home-screen widget, notifications

## Added from this audit (necessary and working)

- **Downloads on Wi-Fi only** (Settings > Tweaks > Network): when enabled,
  downloads wait for an unmetered network instead of using mobile data.
  Implemented through WorkManager network constraints, persisted, with unit tests.

## Can be added later

- Named collections (grouping favourites into lists)

## Not added, and why

- AI options: excluded by the user.
- Ratings/reviews/announcements: need a backend service GitHub Rock does not have.
- Silent/background install via Shizuku/Dhizuku/root: needs privileged helpers;
  Android installer confirmation is kept.
- Desktop (Windows/macOS/Linux) builds: GitHub Rock is an Android app.
- Proxy scopes and per-host token manager: not necessary for current sources and
  would add credential-handling risk without a clear need.

## Re-audit 2026-12-15

Checked Komi Store README/features again against current GitHub Rock main
(Premium Upgrade, scheduled update checks, curated collections, download
mirror presets, Shizuku installer, auto-match, loaders, scroll area, release
notes and App updates redesign all merged). No Komi code copied.

Added from this re-audit (genuinely missing, necessary and working):

- **Per-app prerelease/beta channel** (App updates card menu > Prerelease
  updates): when on for one tracked app, its update checks include
  prerelease releases from GitHub and Forgejo/Gitea/Codeberg sources.
  Stable-only remains the default for every app.
- **Preferred APK asset-pattern filter** (App updates card menu > Set APK
  file filter): substring or * wildcard matched against the APK file name;
  a non-matching file is never downloaded as a fallback.

Already covered since the first audit: background periodic update checks,
collections, download mirror (off by default), Shizuku installer.
Still not added: ratings/reviews/announcements and desktop builds (backend /
platform), AI options (excluded). GitLab tracked apps keep using the
provider's latest release; the prerelease channel applies to GitHub/forge
sources.
