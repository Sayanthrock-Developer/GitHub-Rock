# OAuth callback system

GitHub Rock registers the exact Android deep link
`githubrock://oauth/callback` (`VIEW` + `DEFAULT` + `BROWSABLE`, scheme
`githubrock`, host `oauth`, path `/callback`).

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

## Security

- State and PKCE verifiers use `SecureRandom`; state comparison is
  constant-time; pending callbacks expire after 10 minutes.
- Duplicate callback deliveries are ignored after the first validated
  delivery. Only a SHA-256 fingerprint is retained for duplicate detection;
  codes, states, and tokens are never logged.
- Strict callback parsing rejects duplicate parameters, fragments, and
  malformed percent-encoding.
- Tokens are stored in Android Keystore-backed encrypted storage
  (`EncryptedSharedPreferences` with an AES-256-GCM master key).
  Multiple accounts, switching, logout,
  and reconnect remain supported.

## Remaining configuration

- GitHub browser sign-in requires the GitHub Rock backend to be connected
  and its GitHub OAuth App callback configured as documented in
  `docs/GITHUB_AUTH_AND_SIGNING.md`. Device quick login does not.

## Official GitHub redirect — owner setup (exact steps)

The highlighted **Continue with GitHub** option on the login screen uses
the one-time-code Device Flow and returns to the app automatically by
polling after approval. The separate **Browser sign-in** option opens
GitHub's own authorize page in the browser/Custom Tab; when the browser
has no GitHub session, GitHub may ask for the account username/password
or a one-time password there (phone report 2027-01-01). The app cannot
bypass GitHub account authentication and never asks for a password or
code in chat. For the browser route to work, the owner must confirm both
routes below; the app cannot do these steps:

### Route A — Firebase GitHub provider (bundled config)

1. Firebase Console → project `github-rock-5c804` → Authentication →
   Sign-in method → **GitHub provider: ON**, with the GitHub OAuth App's
   client ID and client secret saved there (secret only in Firebase
   Console — never in the app, chat, or repository).
2. In that GitHub OAuth App (GitHub → Settings → Developer settings →
   OAuth Apps), set the Authorization callback URL to exactly:
   `https://github-rock-5c804.firebaseapp.com/__/auth/handler`
3. Firebase Console → Project settings → Android app
   `com.sayanthrock.githubrock`: register the **release signing SHA-1**
   (and the debug SHA-1 if testing a debug build), then re-download
   `google-services.json` if Firebase asks for it.
4. Returning from the Custom Tab is handled even when the activity is
   not recreated: the app re-checks Firebase's pending result on every
   resume, with duplicate deliveries ignored.

### Route B — Backend PKCE callback

- The backend route (`githubrock://oauth/callback` after the backend
  redirect) needs the GitHub OAuth client secret **on the backend
  only**. The secret must never be placed in the Android app; without a
  configured backend this route stays hidden and Route A / one-time
  code / token / guest remain available.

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

## OAuth documentation audit (2026-12-15)

Checked against GitHub's "Authorizing OAuth apps" documentation:

- Web flow sends `client_id`, `redirect_uri`, secure `state` (abort on
  mismatch), PKCE `code_challenge` with `code_challenge_method=S256`,
  `scope=offline_access`, and `prompt=select_account`. The temporary code
  is exchanged through the backend within its 10-minute lifetime with the
  PKCE verifier; the client secret never ships in the app.
- Expiring tokens: `offline_access` opts in to an 8-hour access token plus
  refresh token. Refresh uses `grant_type=refresh_token`; a
  `bad_refresh_token` response ends the session and the user signs in
  again instead of retrying the same token. From 2027-01-05 newly
  registered GitHub/OAuth apps only support expiring user tokens, which
  this flow already handles.
- Identity is revalidated after every sign-in by loading the connected
  account profile before showing account data, so account switching does
  not mix user data.
- Device flow polls at GitHub's `interval`, adds 5 seconds (or uses the
  larger server-provided interval) on `slow_down`, and handles
  `authorization_pending`, `expired_token`, `access_denied`,
  `device_flow_disabled`, `incorrect_client_credentials`,
  `incorrect_device_code`, and `unsupported_grant_type` with clear
  messages. Device codes expire after 15 minutes.
- `githubrock://oauth/callback` contains no URL fragment, so it stays
  valid when GitHub rejects fragment redirect URLs from 2027-02-01.
- Settings > Security > Review app access links to
  `https://github.com/settings/connections/applications/<client_id>` so
  users can review or revoke access.

## OAuth scopes audit (2026-12-15)

- Sayanth Rock Mobile (GitHub App) requests no OAuth scopes except
  `offline_access`; access comes from the app's fine-grained permissions
  and repository installation selection.
- Classic OAuth App fallback requests the full classic permission list
  at the owner's explicit request (2026-12-30): `repo`, `workflow`, `notifications`, `user`, `admin:org`, `gist`, `project`, `write:packages`, `delete:packages`, `delete_repo`, `admin:org_hook`, `admin:public_key`, `admin:ssh_signing_key`, `admin:gpg_key`, `admin:repo_hook`, `codespace`, `read:audit_log`, `copilot`, plus narrower `read:org`, `read:discussion`, `read:project`, `read:packages`.
  This includes dangerous scopes (`delete_repo`, `delete:packages`,
  `admin:*`) and paid-plan scopes such as `codespace`/`copilot`; a
  granted token can delete repositories/packages and administer
  organizations, keys and hooks. The user approves or reduces them on
  GitHub's permission screen and can revoke them there at any time. A
  saved account whose session expires or is revoked is kept for
  sign-in again; only explicit logout/remove deletes it.
- Granted scopes may be less than requested. `OAuthScopes` understands
  normalized scopes (`user` includes `user:email`/`user:follow`; `repo`
  includes `public_repo`/`security_events`) and reports missing scopes so
  reduced functionality can be explained and re-requested. PAT validation
  already reads the `X-OAuth-Scopes` header from `GET /user`.

### Behaviour notes (studied from other GitHub clients, own implementation)

- One clear primary option: **Continue with GitHub** opens GitHub's own
  authorize page; approval happens on github.com, never by typing a
  GitHub password into the app, and the result returns to the app
  automatically (redirect for the browser routes, automatic polling for
  the one-time-code route).
- Cancellation and errors are shown once, honestly, with a retry path;
  a cancelled browser sign-in must not loop or stick on resume.
- Account chooser: the backend PKCE route sends
  `prompt=select_account`, so GitHub shows its account chooser. The
  Firebase route cannot force that parameter (GitHub's authorize
  endpoint does not accept OIDC prompt parameters through Firebase);
  there GitHub shows the signed-in account and its own
  use-a-different-account option when available.
- A personal access token stays available for users who want to choose
  exactly which permissions the app receives, and organizations may
  still restrict third-party apps until an organization owner approves
  access. Tokens stay in encrypted on-device storage.

### Classic token route audit

- Classic OAuth scopes requested at login (full list, owner-approved
  2026-12-30): `repo workflow notifications user admin:org gist project
  write:packages delete:packages delete_repo admin:org_hook
  admin:public_key admin:ssh_signing_key admin:gpg_key admin:repo_hook
  codespace read:audit_log copilot read:org read:discussion
  read:project read:packages write:discussion`. GitHub shows these on
  its own permission screen; the user can approve fewer, and a reduced
  grant is reported in the app instead of failing silently. Dangerous
  scopes (`delete_repo`, `delete:packages`, `admin:*`) keep their
  warning; paid/eligibility scopes (`codespace`, `copilot`) only work
  when the account is eligible.
- Which route gives which token: Firebase GitHub provider and a classic
  OAuth App device flow return a classic OAuth token (`gho_…`) carrying
  the scopes above, including `notifications`, so the Notifications API
  works. The Sayanth Rock Mobile GitHub App route returns a GitHub App
  user token (`ghu_…`, `offline_access` only); GitHub Apps have no
  notifications permission, and the app says so honestly instead of
  claiming the user is signed out. A pasted classic personal access
  token (`ghp_…`) carries exactly the scopes the user selected.
- Token stage now offers **Create classic token on GitHub**, opening
  GitHub's own classic token page with all scopes above pre-selected
  and description `GitHub-Rock`. The user creates and pastes the token
  themselves; it is never asked for in chat.
- Storage verified: tokens live in `EncryptedSharedPreferences`
  (Android Keystore AES-256-GCM master key, AES256_SIV keys /
  AES256_GCM values) in `github_rock_secure_tokens`, with
  `allowBackup=false` and that file excluded from cloud backup and
  device transfer rules.
