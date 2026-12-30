# OAuth app auth + Metadata permission audit

Checked 2026-12-20 against GitHub's "Authenticating to the REST API with
an OAuth app" and "Permissions required for GitHub Apps" (repository
permissions for Metadata).

The pasted OAuth example is partly retired: tokens in URL query
parameters no longer work, and the client secret must never ship in a
native app. GitHub-Rock follows the current rules — Device Flow with
`offline_access` for the Sayanth Rock Mobile GitHub App, browser
authorization code + PKCE (S256) + `state` + `prompt=select_account`
with code exchange on the trusted backend, and codes/refresh tokens in
POST bodies (fixed in the user-to-server audit).

## Already correct

- Authorize URL is encoded (`client_id`, `redirect_uri`, `state`,
  `scope=offline_access`, PKCE challenge, `prompt=select_account`);
  callback parsing is strict, state is constant-time checked, pending
  callbacks expire after 10 minutes, duplicates are ignored.
- Classic OAuth fallback requests the full classic permission list at
  the owner's explicit request (2026-12-30): `repo`, `workflow`, `notifications`, `user`, `admin:org`, `gist`, `project`, `write:packages`, `delete:packages`, `delete_repo`, `admin:org_hook`, `admin:public_key`, `admin:ssh_signing_key`, `admin:gpg_key`, `admin:repo_hook`, `codespace`, `read:audit_log`, `copilot`, plus narrower `read:org`, `read:discussion`, `read:project`, `read:packages`.
  This includes dangerous `delete_repo`/`delete:packages`/`admin:*`
  scopes (including `project`, required for Projects board editing); the user approves or reduces them on GitHub's permission
  screen and can revoke them there. A saved account whose session expires or is revoked
  is kept for sign-in again; only explicit logout/remove deletes it.
- Expiring tokens refresh single-flight with rotation; a refresh is
  never retried on a second path, so there is no refresh loop.
  Sessions persist per account in Keystore-backed storage.
- PAT validation reads granted scopes from the `X-OAuth-Scopes` header
  on `GET /user`. Token validity checking
  (`POST /applications/{client_id}/token`) needs client authentication,
  so it belongs on the backend only; the app does not call it.
- Metadata (read) is the mandatory basic repository permission every
  GitHub App receives; it is listed in
  `GitHubAppConfig.requiredPermissions` and shown on the Enterprise &
  app installations screen from the installation's real permissions.

## Fixed in this audit

- `X-Accepted-GitHub-Permissions` was dropped. Permission/installation
  and hidden-resource errors now name the exact permission GitHub says
  the endpoint needs (comma = all required, semicolon = alternatives),
  e.g. "GitHub says this needs: issues: write". A metadata-only
  accepted set explains that Metadata is the mandatory basic read, so
  the likely cause is the app not being installed there.
- Granted scopes from token responses were parsed by the model but
  discarded, and `OAuthScopes.missingScopes` was never called, so a
  reduced grant was silent. Granted scopes (space-separated token
  response or comma-separated header) are now compared with the
  requested classic scopes, honouring normalized scopes (`user`
  covers `user:email`/`user:follow`, `repo` covers `public_repo`/
  `security_events`), and sign-in shows an honest note naming the
  missing scopes. GitHub App (`offline_access`-only) and fine-grained
  tokens report no classic scopes and are never flagged as reduced.
- An installation holding only `metadata: read` is now labelled on the
  installations screen: basic repository metadata only, other features
  need more permissions approved on that installation.

## Required vs optional permissions (Sayanth Rock Mobile)

Required for GitHub-Rock features: metadata read (mandatory);
contents, issues, pull requests, Actions, workflows, checks, commit
statuses, deployments and Pages write; discussions, packages and
repository/organization projects write (Projects board editing; registration must change from read to write and users approve again); members
read; profile, email addresses, followers, starring, watching, gists,
blocking write. Everything else on the current registration
(enterprise, SCIM, billing, Codespaces admin, etc.) is optional for
GitHub-Rock and should be trimmed in the app settings; installation
owners must re-approve permission changes. Never add "Enterprise
organization installations", `admin:*`, or `delete_repo`.

## User-only steps

- Trim the app registration permissions as above and re-approve on
  installations; keep Device Flow, callback, and expiring tokens on.
- If sign-in shows a reduced-grant note, sign in again and approve the
  full access, or review access at
  https://github.com/settings/connections/applications/<client_id>.
- Phone-test: classic OAuth/PAT sign-in with reduced scopes, a
  permission error naming the needed permission, and the
  metadata-only installation label.

## Third-party authorization screens

The Sayanth Rock Mobile GitHub App registration must never add
"Enterprise organization installations". Classic OAuth sign-in now
requests the full list above at the owner's explicit request. If an
authorization screen for another
app (for example a third-party GitHub client) asks for full control,
repository deletion, organization/keys/hooks/Codespaces/Copilot admin, or
similar broad access, tap **Cancel** unless that exact app and access are
intentionally trusted. Authorizing another app does not fix GitHub-Rock
login. Review/revoke unwanted access at
https://github.com/settings/applications .
