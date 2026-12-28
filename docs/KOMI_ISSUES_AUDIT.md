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

## Double-check, 2026-12-28 night (main 4f45126, after #560 merged)

Arithmetic re-checked: 35 + 3 + 8 fixed + 10 + 22 + 5 = 83. Corrections and
re-examination of the 10 large items:

- Status stale above: downgrade #559 is merged into main (not a draft), and
  #557 is superseded by draft #561 (scheduled/delayed + Stable/Beta flow).
- Brave (#1254) had a feasible slice, fixed in the double-check PR: Brave
  concatenates architecture into the file name (`Bravearm64Universal.apk`,
  `BraveMonox64.apk`), which token-only matching read as "Architecture not
  specified" for every build, so an arm64 phone could be offered the x64
  APK. Glued markers are now detected with an app-name-prefix guard (words
  like `alarm`/`max64` stay unspecified), and glued debug/unsigned builds
  are deprioritised the same way. The other half of #1254 — a stable-only
  channel being offered a nightly when the publisher does not flag it as a
  prerelease — is release selection, which lives in the file draft #561 is
  changing, so it is not claimed here.
- Charts (#928) was mislabelled: it is Komi's Charts trending list not
  refilling space left by hidden repos, not graphs. GitHub Rock Explore
  already pages/loads more, and hidden repositories only filter Home, so
  there is no equivalent gap to fix.
- Custom version comparer (#913) is partly covered already: dotted versions
  are extracted from prefixed tags and channel labels (nightly/dev/…) parse.
  A user-written regex per tracked app would need storage + UI in the same
  files draft #561 is changing; deferred, not duplicated.
- Offline metadata DB (#977): tracked apps already live in the local Room
  database; caching browsed repository metadata for offline browsing is a
  real but larger slice (cache invalidation + stale-data labelling).
- Similar repos (#598): still no GitHub similar-repos API; a topic-search
  section is feasible but is a new design surface, not a fix.
- Image zoom (#724) stays excluded: the user stopped image-preview zoom on
  2026-12-21.
- Remaining large with no feasible free slice now: F-Droid source (#941),
  community forges (#962), cross-device sync backend (#1317), gitworkshop
  (#1250).
