# QM Updater audit for GitHub-Rock App updates

Reference: MCheng404/qm-updater (GPL-3.0), Android screenshots and README
features, checked 2026-12-20. No QM Updater code, assets, icons or text were
copied; the MIUI/HyperOS visual language (floating pill header, soft
translucent 24dp cards, rounded-square app icons, bold name over muted
package/version/signature lines, small stacked action icons) was
re-implemented with GitHub-Rock's own theme colours and components.

## Already in GitHub-Rock before this change (not claimed as new)

- App updates in Downloads: Add installed app, Check all, search, filters,
  sort, Update All, per-app check/download, installed-to-latest versions.
- Sources: GitHub, GitLab, Codeberg/Forgejo/Gitea releases (incl. self-hosted
  forge hosts), with prerelease channel and APK file filter per app.
- Ignore this version / ignore permanently with an Ignored updates screen,
  rebuilt-release detection, older-versions download, update history.
- SHA-256 asset digest verification, signing-certificate drift checks,
  trusted certificate history, Exodus tracker check link.
- Scheduled update checks, notifications, Download Mirror, shared-IP
  rate-limit fallback (manifest + Atom feed), Auto-Match Installed Apps
  using F-Droid/IzzyOnDroid indexes only to suggest upstream repositories.
- Shizuku/Sui installer path (still needs real-device testing) and the
  normal system installer. No silent install without that consent path.

## Added in this change

- MIUI/HyperOS-style App updates list and installed-app picker (see above),
  preserving every existing option and action.
- Per-app package name, installed-to-latest version and trusted signing
  certificate (truncated, tap to copy the full SHA-256) on each card.
- F-Droid source: paste an `https://f-droid.org/packages/<package>/` page.
  The latest/suggested build is read from the F-Droid repo index; the index
  SHA-256 is verified during download and the signer is checked before
  install. The package name is linked automatically.
- IzzyOnDroid source: paste an
  `https://apt.izzysoft.de/fdroid/index/apk/<package>` page, same checks.
- Direct APK source: paste a direct HTTPS `.apk` link (the provider existed
  but was not wired into add/check). Version is taken from the file name
  when it contains one; no update is claimed from a plain file name, and
  the signer is still checked before install.
- Repo indexes are cached in memory for 6 hours per repository so checking
  several F-Droid/IzzyOnDroid apps downloads the index once. No GitHub
  token is sent to these hosts (plain public client).

## Not added, and why

- Windows-only QM features (npm, winget, pip, OpenClaw): not relevant to
  the Android app; not faked.
- APKMirror, APKPure, Aptoide, Google Play, Tencent MyApp, vivo/Xiaomi
  stores and hand-tuned official-site adapters: these need scraping,
  region/account handling or anti-bot workarounds (e.g. Cloudflare
  Turnstile). No placeholder buttons were added for them.
- GitHub Actions artifact channel / nightly.link fallback: artifacts are
  expiring ZIPs without a reliable version; needs a separate design for
  extraction, versioning and expiry before it can be honest.
- Root / built-in ADB wireless-debugging silent install, fake Play
  installer source, split-package (xapk/apks) install: unsafe or untested
  without a real device; the existing Shizuku/system installer paths stay.
- Multi-segment (multi-threaded) downloads, APK cache size controls,
  dual Miuix/Liquid-Glass frontends, dynamic wallpapers, MCP service and
  cloud-drive link parsers: larger subsystems, out of scope for this PR.
- Declarative JSON extension sources: possible future work on top of the
  new source-provider wiring.

## Phone testing still needed

- App updates list and installed-app picker look and scrolling at the
  phone's font/DPI settings; tap-to-copy signature.
- Add one real F-Droid app and one IzzyOnDroid app, check, download and
  install an update; confirm the hash/signer checks pass.
- Add a direct HTTPS APK link and confirm download/install.
- Confirm existing GitHub/GitLab/Codeberg tracked apps still check,
  download, ignore and update exactly as before.
