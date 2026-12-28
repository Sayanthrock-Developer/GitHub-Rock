# Komi Store open issues vs GitHub Rock — 2026-12-28

All 83 open issues in komi-store/komi-store were checked against GitHub Rock
main (v0.2.9). Behaviour only; no Komi code was copied.

- Already working in GitHub Rock: 35 (delete/unlink tracked app, mirror
  persistence, download-directory recreation, oversized-icon caps, no silent
  auto-link, export library, theme in setup, translation, Leanback, …)
- Already in open draft PRs: 3 (downgrade #559; scheduled/delayed updates #557)
- Fixed in this batch: private Forgejo/Gitea token on APK download (#1275),
  `market://details` + Play details handler (#1272), nightly/dev/canary/
  snapshot false downgrade (#1372), 0 B download fail-over + waiting-for-server
  state (#1479/#1453), start-tab preference (#1048), starred repositories
  paging past 100 + stale-load guard (#1210), Magisk/Zygisk/KernelSU module
  zips labelled as root modules, never installable APKs (#1403; name-token
  detection only — a module zip with no root-manager token stays plain ZIP)
- Large/new-source, not in this batch: 10 (F-Droid source, community forges,
  offline metadata DB, cross-device sync, gitworkshop, similar repos — no
  GitHub similar-repos API, topic search would be a new section needing its
  own design, custom version comparer, image zoom, Brave-specific, charts)
- Not applicable (Windows/Linux/desktop/their backend): 22
- Excluded by user decision / safety / paid: 5 (GitLab — removed at user
  order in #525 and not re-added; GFW bypass; certificate pinning; OIDC org
  catalogs; VirusTotal)
