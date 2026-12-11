# AppMarket audit (CianLaw/AppMarket)

Checked AppMarket README/features against GitHub-Rock. No AppMarket code copied.

Already in GitHub-Rock: multi-source (GitHub/Codeberg/Forgejo/Gitea) search and
updates, deduplicated pagination, standard PackageInstaller, release history
browsing/downloads, search history, recently viewed, favourites/starred,
106-language localisation, widgets, notifications. Shizuku installer,
scheduled update checks, installable-apps feed and curated collections are in
the locally implemented premium upgrade (not yet pushed).

Added here: Clean results in Explore — Hide archived (on by default) and
Hide forks toggles using real GitHub search qualifiers (`archived:false`,
`fork:false`) plus local filtering for archived/disabled repositories.

Not added, with reasons:
- Xiaomi/vivo/OPPO/TapTap/Huawei/Honor/Samsung/Wandoujia store aggregation:
  unofficial store APIs, terms/region restrictions, not necessary for a
  GitHub/forge client.
- Incremental delta-patch updates: GitHub/forge releases do not publish
  delta patches; nothing real to apply.
- Device fingerprint / model simulation: spoofing store profiles is not
  appropriate or needed.
- Root silent install: privileged, unsafe default; standard installer and
  the premium Shizuku option cover installation with consent.
- Desktop (Windows/macOS/Linux) client: GitHub-Rock is an Android app.
- HyperOS Super Island/focus notifications: vendor-specific, not necessary.
