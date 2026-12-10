# OAuth callback system

GitHub Rock registers the exact Android deep link
`githubrock://oauth/callback` (`VIEW` + `DEFAULT` + `BROWSABLE`, scheme
`githubrock`, host `oauth`, path `/callback`). The legacy GitLab callback
`githubrock://oauth/gitlab/callback` remains registered so the existing
gitlab.com application keeps working.

## GitHub

- **Continue with GitHub** remains the normal quick login: Device
  Authorization Flow with a one-time code. It is separate from browser OAuth
  callbacks and is never blocked by browser-backend configuration.
- Optional browser sign-in uses authorization code + PKCE (S256), a
  cryptographically secure `state`, and GitHub's
  `prompt=select_account` parameter so GitHub shows its account chooser
  (Continue / Select another account / Use a different account) in the
  browser/Custom Tab before redirecting back to the app. The backend start
  endpoint must forward `prompt=select_account` to GitHub's authorize
  endpoint. The GitHub OAuth App callback terminates
  at the GitHub Rock backend, which redirects to
  `githubrock://oauth/callback`; the app validates state in constant time,
  checks the 10-minute pending window, and exchanges the code through the
  backend with the PKCE verifier. No client secret is stored in the app.
- Success loads the connected GitHub account and updates saved-account
  information. Cancellation (`access_denied`), expired/invalid codes, and
  malformed or unexpected callbacks show clear retry messages.

## GitLab

- Browser authorization uses OAuth 2.0 authorization code + PKCE (S256), an
  independently generated secure `state`, code exchange at
  `https://gitlab.com/oauth/token`, and `GET https://gitlab.com/api/v4/user`.
- The bundled gitlab.com application is registered for
  `githubrock://oauth/gitlab/callback`, so that remains the default.
- To use the shared `githubrock://oauth/callback` for GitLab, first add that
  exact URI to the GitLab application registration, then build with
  `GITLAB_REDIRECT_URI=githubrock://oauth/callback` (local.properties,
  environment, or `-PGITLAB_REDIRECT_URI=...`). Unsupported values fall back
  to the legacy callback. Shared callbacks are routed to GitHub or GitLab
  solely by which pending state matches.
- GitLab accounts and tokens are stored separately from GitHub sessions.

## Security

- State and PKCE verifiers use `SecureRandom`; state comparison is
  constant-time; pending callbacks expire after 10 minutes.
- Duplicate callback deliveries are ignored after the first validated
  delivery. Only a SHA-256 fingerprint is retained for duplicate detection;
  codes, states, and tokens are never logged.
- Strict callback parsing rejects duplicate parameters, fragments, and
  malformed percent-encoding.
- Tokens are stored in Android Keystore-backed encrypted storage
  (`EncryptedSharedPreferences` with an AES-256-GCM master key), with
  separate GitHub and GitLab stores. Multiple accounts, switching, logout,
  and reconnect remain supported.

## Remaining configuration

- GitHub browser sign-in requires the GitHub Rock backend to be connected
  and its GitHub OAuth App callback configured as documented in
  `docs/GITHUB_AUTH_AND_SIGNING.md`. Device quick login does not.
- GitLab shared-callback use requires the registration/build configuration
  described above; without it, the working legacy GitLab callback is used.

## Sayanth Rock Mobile GitHub App

Quick GitHub login now defaults to the public client ID of the
[Sayanth Rock Mobile GitHub App](https://github.com/apps/sayanth-rock-mobile)
(`sayanth-rock-mobile`). GitHub Apps do not use OAuth scopes for user access
tokens, so Device Flow requests only `offline_access` (expiring user token +
refresh token); access is limited to the app's fine-grained permissions and
to repositories where the app is installed. Enable **Device Flow** in the
GitHub App settings for this path. Browser authorization for the GitHub App
must register `githubrock://oauth/callback` as a Callback URL, and its code
exchange still requires the client secret, so that exchange must stay on the
trusted backend — never in the Android app. See
`docs/SAYANTH_ROCK_MOBILE_GITHUB_APP.md` for the full options audit.
