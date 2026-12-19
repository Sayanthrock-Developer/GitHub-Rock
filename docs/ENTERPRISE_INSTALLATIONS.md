# Enterprise installations audit

Checked 2026-12-19 against GitHub's changelog
"Enterprise installations for GitHub Apps generally available"
(2026-10-23) and the official REST docs for managing organization
GitHub App installations.

## Warning: do not add this permission to Sayanth Rock Mobile

Do **not** request the **"Enterprise organization installations"**
enterprise permission for the public Sayanth Rock Mobile GitHub App.

- It is extremely powerful: with write access it can install and
  remove GitHub Apps across every organization in an enterprise, and
  change which repositories those installations can access.
- GitHub only allows an app requesting it to be installed on the
  enterprise that owns the app. Adding it would block other
  enterprises from installing Sayanth Rock Mobile at all.
- Enterprise automation should use a separate app owned by that
  enterprise, installed on the enterprise by an enterprise owner.

GitHub Rock therefore never asks for this permission, and no
`admin:*` or `delete_repo` OAuth scopes are requested for this work.

## Already present before this change

- `GET /user/installations` and
  `GET /user/installations/{installation_id}/repositories` were
  declared in `GitHubApi.kt` (PR #428) but had no UI.
- Settings → Security already had "Organization access" (Grant) and
  "Install app on organizations" rows opening GitHub (PR #453).
- Clear 403 Grant/SSO messaging for organization access.

## Added

Settings → Security → **Enterprise & app installations**:

- Lists the signed-in account's app installations from
  `GET /user/installations`: app slug, account, target type,
  repository selection, suspended state and granted permissions.
- Tap an installation to list its repositories from
  `GET /user/installations/{installation_id}/repositories`, with the
  real total count; "Manage on GitHub" opens the installation's own
  `html_url` from the API response.
- Read-only enterprise check with an enterprise slug and optional
  organization login, using only documented endpoints:
  - `GET /enterprises/{enterprise}/apps/installable_organizations`
    ("Enterprise organization installations" enterprise permission,
    read)
  - `GET /enterprises/{enterprise}/apps/organizations/{org}/installations`
    (same permission, read)
- Honest error states: 401 sign-in required, 403 explains the
  enterprise-installed-app requirement, 404 explains the slug may be
  wrong or hidden, 422 and 429 are named. No fake enterprise data is
  shown when GitHub refuses.
- Links to the official enterprise-installation docs, the
  organization-installations API reference and the changelog.

For Sayanth Rock Mobile the enterprise check will normally be
refused, because the app is not installed on the user's enterprise
with the enterprise permission. That refusal is the correct,
expected result and is shown as-is.

## Not added

- Installing, uninstalling or changing repository access for
  enterprise organization installations
  (`POST`/`DELETE`/`PATCH .../installations...`). These need the
  write permission above and belong in an enterprise-owned app, not
  a public mobile client.
- Enterprise governance/security/administration permissions from the
  changelog (policies, rulesets, two-factor, IP allowlist, domains,
  billing, people). Same reason: enterprise-owned app territory.
- Adding/removing repositories on the user's own installation
  (`PUT`/`DELETE /user/installations/{id}/repositories/{repo_id}`).
  Repository selection stays on GitHub via "Manage on GitHub", where
  the full confirmation UI lives.
- GHE.com subdomain or GitHub Enterprise Server hosts. GitHub Rock
  talks to github.com only.

## API version note

The enterprise docs show `X-GitHub-Api-Version: 2026-03-10`. The app
sends its configured API version on every GitHub request
(`AuthInterceptor`), so enterprise responses may differ until the
app's configured version is raised. Errors are surfaced honestly
either way.
