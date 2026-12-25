# Release alerts: fastest free path

Goal: when any tracked repository publishes a new release, GitHub-Rock shows
it as soon as possible, with a notification, Downloads badge/popup, and the
exact release time in IST. Updating stays inside the app (Download tap, then
Install tap in Downloads; nothing installs silently).

## Free paths compared

| Path | Speed | Cost | Limit |
|---|---|---|---|
| GitHub REST `releases/latest` + ETag conditional GET | Poll-bound | Free | Authenticated 304 does not count against primary rate limit; unauthenticated quota is small/shared |
| GitHub GraphQL `latestRelease` | Poll-bound | Free | Points quota, no push; no advantage over REST+ETag here |
| Releases Atom feed (`releases.atom`) | Poll-bound | Free | No APK asset data; already used as rate-limit fallback |
| WorkManager periodic check | 15 min minimum | Free | Android minimum interval; Doze/battery may delay |
| Foreground/launch check | Immediate on open | Free | Only while app process starts/opens |
| GitHub webhook `release` + server + FCM | Near-instant push | FCM sending is free | Needs a public server endpoint, webhook secret, device-token store, and a webhook installed on every tracked repository (owner/admin permission). Not possible for arbitrary other people's repositories from the phone alone |

## Implemented

- Default check interval 15 minutes (Android WorkManager minimum), with
  15/30/60 min and 12/24/48 h choices in Settings. Old hour settings migrate.
- Check on app launch, and periodic checks are no longer held while the app
  is in the foreground, so the badge/popup update live.
- Batch check reuses one release request per distinct source.
- OkHttp HTTP cache on the GitHub client: ETag revalidation
  (`If-None-Match` / 304) for unchanged releases.
- Notification shows the exact release time in IST (Asia/Kolkata) and keeps
  Download / Open tracked apps actions. Downloads badge and update popup
  already read the same database.

## Honest limit

Without a webhook+FCM server there is no true instant push: the fastest
free on-phone path is launch check + 15-minute WorkManager, and Android
Doze/battery optimisation can delay background runs. A future instant path
would need: FCM in the app, a free-tier public endpoint receiving GitHub
`release` webhooks (signature verified), device-token storage, and webhook
installation on repositories the user controls.

## Import, App updates and Downloads working flow

- **Import installed apps** starts scanning when opened, shows
  "Importing matches…" and the real "Looked at N apps" count, then lists
  exact-package and possible name-only matches. "Import all exact matches"
  imports exact matches one by one with progress and Cancel; possible
  matches still need per-app confirmation.
- **App updates** shows "Checked just now" (or the real elapsed time),
  the update count, up-to-date count, update detection scope, and
  **Manage all apps** / **Scan phone apps**.
- **Update all** checks every linked app, then downloads one update at a
  time: "Updating 1 of 2 · Currently: X · N%" with a real progress bar and
  Cancel. The next app starts only after the current download finishes,
  fails, is paused or is cancelled. Each app card shows the same download
  percentage and Cancel.
- The **Downloads page** shows the same inline update summary, progress
  and Cancel (no separate popup), because both screens read the same
  download rows.
- **Stable / Beta**: each app has a visible Stable/Beta channel chooser.
  Stable ignores prereleases; Beta includes them, and the card labels the
  latest release Stable or Beta. "All versions" lists every release with
  All / Stable / Beta filters; tapping one downloads that exact version.
- Installing still goes through Android's system installer confirmation;
  nothing installs silently.

## ETag + token: unchanged apps cost no quota

Cached GitHub 304 responses still count against the rate limit **without**
a token (verified 14 Dec: unchanged latest-release checks used quota even
on 304). So every conditional release check sends the signed-in user's
token together with the stored ETag:

- ETags are stored per repository + channel (`release-etags` prefs; only
  ETags are stored, never the token).
- `latestReleaseConditional` / `releasesConditional` send
  `If-None-Match: <stored ETag>` to `api.github.com`; the GitHub client's
  AuthInterceptor attaches `Authorization: Bearer …` for the signed-in
  user on that HTTPS host only (never Guest mode, never forge/mirror/
  download hosts, header redacted in logs).
- Unchanged release → authenticated **304**, which does not count against
  the primary rate limit; the tracked row's stored release is reused.
- Changed release → 200 with a new ETag, which replaces the stored one.
