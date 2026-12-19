# Obtainium 1.7.6 audit for GitHub Rock

Source: Obtainium 1.7.6 release notes (18 December 2026), via
https://freedom.tech/posts/2026-12-18-obtainium-1-7-6/

No Obtainium code was copied. Each item was checked against GitHub Rock's
GitHub/GitLab/Codeberg/Forgejo/Gitea app-update surface.

## Already present

- **Skip this version** — tracked apps already had ignore-version plus
  skip-rebuilt-file; the card action is now labelled "Skip this version".
- **Manual check for a disabled/paused app** — the per-app check always
  worked; this PR makes pausing reachable from the card menu.
- **Install errors from the apps list** — install outcomes (failed,
  needs authorization, fallback reason) are already surfaced as messages
  from Downloads install actions.
- **Refresh installed package info** — installed version name/code are
  re-read from PackageManager on screen open, before manual checks, and
  before background checks.
- **Real APK inspection** — downloaded APKs are parsed with the platform
  package parser (package, version name/code, signing certificate).

## Added in this PR

- **Architecture filter fix** — architecture now comes from whole name
  tokens; an app whose name starts with "universal" (or contains "fat"
  inside a word) is no longer treated as a universal build.
- **Channel-labelled tags** — version parsing matches tags such as
  `stable-1.2.3`, `beta_v3`, `release-2026.1`, and real APK versionName
  suffixes such as `1.2.3 (45)` / `1.2.3+45`.
- **Update health** — App updates shows a health summary computed from
  stored records: not-installed apps, installed apps without a trusted
  certificate hash, and several tracked sources for one package. The
  persisted "Hide non-installed apps" option filters the list.
- **Monochrome colour scheme** — new whole-app Monochrome design style
  (greyscale surfaces, primary, secondary, tertiary and error tokens in
  light and dark), selectable under Appearance > Design style.
- **Reuse requests in an update batch** — check-all, update-all and the
  silent Downloads check now reuse one release request per source within
  the batch, including reusing a failure so a rate-limited source is hit
  once.
- **Hold background updates while the app is in use** — periodic
  background checks retry later while GitHub Rock is in the foreground;
  manual checks always run.
- **Pause/resume update checks per app** — card menu action backed by the
  existing `enabled` flag; paused apps are skipped by check-all,
  update-all and background checks, and manual check still works.

## Not added, with reasons

- **Minimum update age for apps with no release yet** — GitHub Rock has
  no minimum-update-age setting, so there is nothing to apply.
- **F-Droid package URL normalisation / ABI preference, Aptoide API** —
  GitHub Rock has no F-Droid or Aptoide app source; adding new sources
  was out of scope for this audit.
- **TV installation note, translation updates** — no TV surface or
  matching string catalogue in GitHub Rock.
- **Share to Verified Apps, share certificate hash by tapping, remove
  dialog default choices, group collapse/selection fixes, in-app webpage
  theming** — Obtainium-specific UI surfaces with no GitHub Rock
  equivalent; not invented here.
- **Deterministic version codes / reproducible-build metadata** — build
  pipeline concerns outside the app-update surface; workflow files are
  not edited by this integration.
