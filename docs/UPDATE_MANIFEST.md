# Shared-IP update-check fallback and update manifest

Anonymous GitHub REST API quota is shared per public IP. Behind a
shared IP (office, campus, carrier NAT) an update check can fail with
403/429 "rate limit exceeded" even though the user did nothing.

## What GitHub Rock does

1. Normal tracked-app checks use the GitHub REST API.
2. If that fails with real rate-limit evidence (429, or 403 naming the
   rate limit / `x-ratelimit-remaining: 0`), GitHub Rock falls back to
   routes that do not spend anonymous REST quota:
   - a predictable update manifest in the latest release, fetched via
     `https://github.com/<owner>/<repo>/releases/latest/download/<name>`;
   - otherwise the releases Atom feed
     `https://github.com/<owner>/<repo>/releases.atom` for the latest tag.
3. If both fail, the check is reported as **failed** (with the
   rate-limit reset time in IST when GitHub provides it). A failed
   check never shows as "up to date".

Fallback requests use a plain client with no auth interceptor, so no
GitHub token is sent to download hosts. Redirects are followed manually
and restricted to permitted HTTPS GitHub hosts (`github.com`,
`objects.githubusercontent.com`, `release-assets.githubusercontent.com`).
ETag/Last-Modified conditional requests are cached in memory.

## Manifest convention for release publishers

Attach one small JSON file to each release, named either
`github-rock-update.json` or `<repository>-update.json`:

```json
{"version": "v1.2.3", "asset": "app-1.2.3.apk", "size": 12345678, "sha256": "<64 hex chars>"}
```

GitHub Rock validates the version, asset name (plain `.apk` file name,
no paths), positive size and full SHA-256 before trusting it; the
download then goes through the normal Downloads flow, which verifies
size and SHA-256 before install. A truncated or mismatched digest is
rejected. Note the honest limit: anyone who can replace both the APK
and its manifest can publish matching values; publisher authentication
still needs the signing-certificate trust GitHub Rock already checks.
