# Download Mirror

Settings > Tweaks > Network > Download Mirror. **Direct GitHub is the default.**

Used for downloading release assets only. GitHub API calls always go direct.
Selecting a mirror tries it first and falls back to the original GitHub URL
when the mirror fails. Pick fastest times Direct GitHub and every listed
mirror with a real ranged request for a small public file and persists the
fastest usable result; Test selected re-times the current selection. Times
shown are measured on the device; unreachable mirrors show "(down)".

## Mirrors

All community entries except jsDelivr are gh-proxy-style prefix proxies:
`<prefix>` followed by the full original GitHub URL, e.g.
`https://gh-proxy.com/https://github.com/owner/repo/releases/download/v1/app.apk`.

- ghfast.top, github.moeyy.xyz, gh-proxy.com, gh.api.99988866.xyz — prefix form
  documented/observed. gh.api.99988866.xyz is the hunshcn/gh-proxy public demo
  (heavy load; self-host for heavy use: https://github.com/hunshcn/gh-proxy).
- ghps.cc — listed as requested; probed honestly in prefix form and shown as
  down when it does not answer that way.
- fastly.jsdelivr.net — jsDelivr serves repository files
  (`/gh/<owner>/<repo>@<version>/<file>`), not release assets, so it is probed
  for reachability but never used to rewrite a release-asset download.
- Custom mirror — your own https prefix, or a prefix containing `{url}`.

gh-proxy supports GitHub release, archive, blob/raw and gist files; preset
mirrors here are therefore only applied to GitHub hosts.

## Safety

- Your GitHub token/cookies are never sent to a mirror (stripped per redirect
  hop); API calls stay direct.
- Signed URLs (query string) are never mirrored.
- Private assets cannot use a mirror (no auth is forwarded) and fall back to
  the authenticated Direct GitHub download.
- Mirror content is unverified unless a SHA-256 from the original release
  (asset digest or checksum file, fetched direct) matches; the download shows
  its mirror source and verification state.
- Unsafe redirects (http, credentials, private/loopback hosts) are blocked.

## Audit vs gh-proxy (2026-12-19)

Already correct: prefix + full URL format, demo preset, GitHub-host restriction,
token stripping, checksum labelling, https-only custom prefix validation.
Fixed: mirror is now actually selected/primary with original fallback (was
fallback-only with no picker); mirror built from the public browser download
URL instead of an api.github.com URL it could never accelerate;
percent-encoded file names no longer rejected; signed query URLs no longer
leaked to mirrors.
