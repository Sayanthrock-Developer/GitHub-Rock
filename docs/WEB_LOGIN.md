# GitHub-Rock website sign-in

The installable website (`web/`, GitHub Pages) now supports account sync:
my repositories, notifications (mark all read), my issues, my pull requests,
repository search, two-repository compare, release downloads, and Actions
runs (re-run / cancel with a token that has Actions write permission).
Public search and compare still work without sign-in.

## Why a token, not device login

- GitHub Pages is static hosting: it cannot hold an OAuth client secret, so
  the normal web OAuth flow cannot run there safely.
- GitHub's device-flow endpoints (`github.com/login/device/code` and the
  token endpoint) do not send CORS headers, so a browser page on
  `github.io` cannot call them. Verified 2026-12-29: the device-code
  response has no `Access-Control-Allow-Origin`, while `api.github.com`
  sends `Access-Control-Allow-Origin: *`.
- Therefore the website asks for a **fine-grained personal access token**
  created by the user on GitHub.

## Token safety rules in the website

- The token is kept only in `sessionStorage` (this browser tab). It is
  removed when the tab closes or on Sign out. It is never written to
  `localStorage`, cookies, the repository, or any GitHub-Rock server
  (there is no server).
- It is sent only to `https://api.github.com` as a Bearer token.
- The service worker never caches cross-origin API responses.
- Users are told to use a fine-grained token, only the repositories and
  permissions they need, with a short expiry, and never to share it.

## Honest limits

- Android-only options (APK install/update, background downloads,
  installer checks) stay in the Android app. The website downloads release
  files through the browser.
- What the website can do is limited by the token's permissions; GitHub
  errors are shown as-is.
- A future backend (for example a free serverless function holding the
  OAuth secret) could enable one-tap OAuth/device login. That needs an
  owner decision and secret setup outside chat; it is not faked here.
