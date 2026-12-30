# Sayanth Rock Mobile GitHub App — options audit

Public app: <https://github.com/apps/sayanth-rock-mobile>
Public API: `GET https://api.github.com/apps/sayanth-rock-mobile`

Checked 2026-12-10 against GitHub-Rock `main`. Scope: GitHub only.

## Public identity (verified from the public API)

| Option | Value |
| --- | --- |
| Name | Sayanth Rock Mobile |
| Slug | `sayanth-rock-mobile` |
| App ID | `4284482` |
| Client ID (public) | `Iv23liBz9KwjI8S24igW` |
| Owner | `Sayanthrock-Developer` (organization) |
| Homepage / external URL | `https://github.com/SayanthRock/GitHub-Rock` — **does not match** this repository (`Sayanthrock-Developer/GitHub-Rock`); update it in the app settings |
| Subscribed webhook events | **none** (`events: []`) |

## What GitHub-Rock now uses

- Quick GitHub login (Continue with GitHub) defaults to this GitHub App's
  public client ID for Device Flow, requesting only `offline_access`
  (GitHub Apps ignore OAuth scopes; access comes from the app's fine-grained
  permissions plus the repositories where the app is installed).
- Expiring user tokens (8 hours) and refresh tokens (6 months) are stored in
  Keystore-backed encrypted storage and refreshed directly with the app
  client ID.
- If Device Flow is not enabled yet in the app settings, login falls back to
  the existing backend path instead of blocking; the error message names the
  exact setting to enable.
- `GitHubAppConfig` exposes the public page, install URL
  (`/apps/sayanth-rock-mobile/installations/new`), manage-installations URL,
  and a PKCE account-chooser authorize URL for
  `githubrock://oauth/callback`.
- Build overrides: `GITHUB_APP_CLIENT_ID`, `GITHUB_APP_SLUG`, `GITHUB_APP_ID`
  (local.properties, environment, or Gradle property). No client secret or
  private key is bundled.

## Permissions granted on the app (public API)

The app currently requests very broad write permissions, including:
Actions, Actions variables, Administration, Agent secrets/tasks/variables,
Artifact metadata, Attestations, Blocking, Checks, Codespaces (and lifecycle
admin, metadata read, secrets, user secrets), Code quality, Contents,
Copilot settings/context/messages, Custom properties, Dependabot secrets,
Deployments, Discussions, Email addresses, Enterprise (many), Environments,
Followers, Gists, Git signing SSH keys, GPG keys, Installation repositories,
Interaction limits, Issues, Issue fields/types, Deploy keys, License
compliance alerts, Members, Merge queues, Metadata (read), Organization
(many), Packages, Pages, Plan (read), Plugin gateway, Profile, Pull
requests, Repository advisories/creation/custom properties/hooks/projects,
Secret scanning, Secrets, Security events, Starring, Commit statuses, User
events (read), User issue fields/types, User models (read), Vulnerability
alerts, Watching, and Workflows.

Required for GitHub-Rock features and already granted on the public
registration (verified): metadata read; contents, issues, pull requests,
Actions, workflows, checks, commit statuses, deployments and
Pages write; discussions and packages read; repository/organization
projects write (Projects board editing; the app registration must be
changed from read to write and users must approve again); members read;
profile, email addresses,
followers, starring, watching, gists, and blocking write. In code these are
listed as `GitHubAppConfig.requiredPermissions` for in-app guidance. The
Android app cannot grant GitHub-side permissions itself; only the app owner
can allow/change them in the GitHub App settings, and installation owners
must re-approve permission increases.

Missing / notable:

- **No notifications permission exists for GitHub Apps.** A GitHub App user
  token cannot read the Notifications API the way the old OAuth `notifications`
  scope could. GitHub-Rock notifications need the backend/OAuth path or a
  different source when signed in only through this app.
- User tokens only reach repositories where the app is **installed** (and
  that the user can access). Private repositories without an installation
  will not appear. Install the app on the required accounts/repositories.
- Permissions are far broader than the app needs (for example enterprise,
  SCIM, billing, codespaces lifecycle admin). Trimming them in the app
  settings is recommended; users must re-approve permission changes.
- No webhook events are subscribed, so installation, authorization-revoked,
  push, issue, pull-request, workflow, and release events are not delivered
  anywhere. A webhook URL + secret on the trusted backend is required before
  subscribing.

## Settings only the app owner can change (GitHub website)

In the `Sayanthrock-Developer` organization → Settings → Developer settings →
GitHub Apps → Sayanth Rock Mobile:

1. **Identifying and authorizing users**
   - Enable **Device Flow** (required for quick login in the Android app).
   - Add Callback URL `githubrock://oauth/callback` (browser authorization;
     also keep the backend callback if browser sign-in through the backend is
     used).
   - Keep **Expire user authorization tokens** on.
   - Optionally enable **Request user authorization (OAuth) during
     installation** so installing also signs the user in.
2. **Post installation** — set a Setup URL only if a backend setup page
   exists; otherwise leave empty.
3. **Webhook** — set the backend webhook URL and secret, then subscribe to
   the needed events (installation, github_app_authorization is always sent,
   push, issues, pull_request, workflow_run, release, etc.). Keep the secret
   only on the backend.
4. **Permissions** — review and trim to what GitHub-Rock uses; save and
   re-approve on installations.
5. **Where can this GitHub App be installed?** — confirm the intended
   audience (only this account vs any account).
6. **Homepage URL** — change to
   `https://github.com/Sayanthrock-Developer/GitHub-Rock`.
7. **Client secrets / private keys** — generate only for the trusted backend;
   never put them in the Android app, repository, or chat.
8. Install the app on the required organization/user repositories, then test
   login in GitHub-Rock.

Until Device Flow is enabled and the app is installed on the target
repositories, end-to-end login through Sayanth Rock Mobile cannot be claimed
as verified; the existing backend/OAuth fallback, GitLab, Guest, and saved
accounts are preserved untouched.
