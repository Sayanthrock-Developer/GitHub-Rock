# Aurora Store audit (4.8.6)

Source: https://aurora-store.orionstore.io/ — Aurora Store is a FOSS
Google Play client. GitHub Rock is a GitHub/forge client, so only the
feasible equivalents for its app-update surface were considered. No
Aurora code was copied.

## Already present in GitHub Rock

- **Update blacklist** — "Ignore permanently" / "Restore updates" per
  tracked app (persisted `permanentlyIgnored`), plus "Ignore this
  version" for a single version.
- **Manual update selection** — update one app from its card, or
  "Update all"; check one, or "Check all apps".
- **Download manager controls** — Downloads hub with pause/resume/
  retry/clear, progress, checksum and APK inspection before install.
- **App detail information** — installed/latest version tiles, release
  date (IST), full "What's new" release notes, asset size and
  SHA-256 verification wording from real release data. No fake
  ratings or screenshots are shown.
- **Works without Google services** — GitHub Rock itself needs no
  Google account or Play services for forge app updates.

## Added in this change

- **Tracker check before install** — tracked-app cards with a linked
  package show "Tracker check (Exodus)", opening the latest Exodus
  Privacy report for that package
  (`https://reports.exodus-privacy.eu.org/en/reports/<package>/latest/`).
  If Exodus has no report, its page says so; GitHub Rock invents no
  tracker data.
- **Fetch an older version** — "Older versions" on a tracked-app card
  lists real GitHub releases with a matching APK (per-app APK filter
  honoured, drafts omitted), with release date, file size and a
  downgrade/same-as-installed flag. Downloading queues through the
  normal Downloads flow with checksum verification. The dialog warns
  that Android may refuse a downgrade and uninstalling first can
  delete app data. Non-GitHub sources get an honest message pointing
  at their releases page instead of a fake picker.
- **Deliberate downgrade** (Aurora v5.0.0 "go back to an older version",
  behaviour only, no Aurora code) — a separate "Downgrade…" entry on a
  tracked-app card (installed/linked apps only) lists only releases
  strictly older than the installed version, compared by release tag;
  the real version code is verified after download. Queueing needs an
  explicit confirmation warning that Android will not install it over
  the newer app, the newer app must be uninstalled first (data usually
  deleted), and the signing certificate must match. The deliberate
  intent is stored on the download (`deliberateDowngrade`, DB v13): a
  matching-certificate downgrade becomes reviewable in Security
  Verification instead of hard-blocked, package mismatch stays blocked,
  a changed certificate still needs certificate review, and the
  installer pre-check still refuses until the newer app is actually
  uninstalled. Non-deliberate downgrades stay hard-blocked. Downgrade
  is never part of Update/Update All and never automatic; GitHub Rock
  never uninstalls anything for the user, and no Shizuku
  install-over-downgrade is claimed.

## Out of scope, with reasons

- **Google Play anonymous/personal downloading and Play sign-in** —
  GitHub Rock is not a Play client; not added.
- **Device/region spoofing for Play** — not added.
- **Plexus-style "works without Google services" ratings** — no real
  data source is integrated; ratings are not invented.
- **Play descriptions/screenshots/ratings/reviews** — no Play data
  source; GitHub release notes are the honest equivalent already shown.
