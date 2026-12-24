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
