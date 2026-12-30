# GitHub App user-to-server authentication audit

Checked 2026-12-19 against GitHub's "Authenticating with a GitHub App on
behalf of a user" and "Generating a user access token for a GitHub App".

Sayanth Rock Mobile acts on behalf of the signed-in user: API activity is
attributed to the user, with the app badge shown by GitHub. Access is the
overlap of three limits:

1. what the user can access,
2. what permissions the app was granted, and
3. the accounts/repositories where the app is installed.

Installing the app and authorizing it are separate. Each organization
member authorizes individually. If organization resources are missing
under SAML SSO, start an active SSO session for that organization, then
reauthorize the app.

## Already correct

- Quick login uses Device Flow with only `offline_access` for the GitHub
  App (no OAuth scopes); browser sign-in uses PKCE + state through the
  backend, which holds the client secret. No secret/private key in the app.
- User tokens are sent as `Authorization: Bearer …` only over HTTPS to
  GitHub hosts, and are stripped for mirrors/forges/redirect targets.
- Access/refresh tokens and expiries (`expires_in` 8 hours,
  `refresh_token_expires_in` about 6 months) are stored in
  Keystore-backed encrypted storage, per saved account. Logout removes
  only the selected account; other saved accounts stay.
- Revoke/review access and organization Grant links open GitHub's own
  connection page; only the user can grant or revoke there.
- Classic OAuth sign-in requests the full permission list at the
  owner's explicit request (2026-12-30), including `admin:*` and
  `delete_repo`: `repo`, `workflow`, `notifications`, `user`, `admin:org`, `gist`, `project`, `write:packages`, `delete:packages`, `delete_repo`, `admin:org_hook`, `admin:public_key`, `admin:ssh_signing_key`, `admin:gpg_key`, `admin:repo_hook`, `codespace`, `read:audit_log`, `copilot`, plus narrower `read:org`, `read:discussion`, `read:project`, `read:packages`.
  The GitHub App path still requests only `offline_access`, and
  "Enterprise organization installations" is never requested.

## Fixed in this audit

- Device/refresh codes were sent as URL query parameters. They now travel
  in the POST form body, so credentials cannot leak through URLs.
- Refresh is single-flight: concurrent callers share one refresh of the
  single-use, rotating refresh token, and the rotated pair is saved back
  to the same account even if the user switches accounts mid-refresh.
  A lost connection no longer retries the same refresh token on a second
  path, and transient refresh failures keep the saved session instead of
  signing the user out. Only `bad_refresh_token`/expired refresh ends it.
- Backend `bad_refresh_token` results are preserved instead of becoming a
  generic backend error.
- Notifications refresh an expiring token before use (including the
  background worker), and a GitHub App token (`ghu_…`) failing on the
  Notifications API now says honestly that GitHub Apps have no
  notifications permission, instead of claiming the user is signed out.
- Auth errors are classified honestly: expired/revoked (401), SAML SSO
  (403/404 with `X-GitHub-SSO`, surfacing only a github.com org SSO link),
  app permission/installation ("Resource not accessible by integration"),
  rate limit, and hidden-resource 404.
- The user token is no longer sent to signed download hosts
  (`objects`/`release-assets` githubusercontent.com) or arbitrary
  `*.github.com` subdomains; only API/authenticated-content hosts get it.
- Organization SSO links are built only from a valid organization login.

## User-only steps (GitHub website)

- Keep Device Flow enabled, callback `githubrock://oauth/callback`
  registered, and "Expire user authorization tokens" on.
- Install Sayanth Rock Mobile on each account/repository whose private
  resources the app must reach; authorization alone is not installation.
- Trim the app registration's very broad permissions (enterprise, SCIM,
  billing, Codespaces admin, etc.) to what GitHub-Rock uses; installation
  owners must re-approve permission changes. Do not add "Enterprise
  organization installations".
- For revocation webhooks (`github_app_authorization`), configure a
  webhook URL + secret on the trusted backend; until then the app learns
  of revocation from `401 Bad credentials` and asks for sign-in again.
- Phone-test: quick login, token refresh after 8 hours, account switch
  during refresh, notifications message, and an SSO organization if used.
