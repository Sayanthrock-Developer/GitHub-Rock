# GitHub API coverage in GitHub-Rock

Checked 2026-12-10, collaborators updated 2026-12-30. GitHub only.

## Already covered before this change

Auth (device flow, token refresh), current user, users, rate limit,
notifications (list/mark read), repositories (get, list, public list, search,
star/unstar, starred, fork, create user/org), search (repositories, users,
code, issues, commits), contributors, README/contents/file read and commit/
delete, branches (list, create, delete, rename, protection check, ref),
Git data (commits, blobs, trees, refs), pull requests (list, get, create,
files, reviews, submit review, merge, draft state, requested reviewers,
review comments, reactions), issues (list, get, create, update, comments,
reactions, lock/unlock, labels, milestones, assignees), Actions (workflows,
runs, jobs, artifacts per run, job logs, dispatch, cancel, rerun), releases
(list, latest, create, update, delete), security advisories, profile
(repos, org repos, orgs, followers/following, follow/unfollow), repository
creation helpers (gitignore templates, licenses list).

## Added in this change (GitHubRestApi)

- GitHub App connection: `GET /apps/{slug}`,
  `GET /user/installations`,
  `GET /user/installations/{id}/repositories` — installation/account
  connection state for Sayanth Rock Mobile.
- Account: emails, teams, watched repositories, gists list/create.
- Meta: `/meta`, emojis, single license, single gitignore template.
- Search: topics, labels.
- Organizations: get org, members, teams.
- Repositories: topics get/replace, languages, tags, commits list, compare,
  collaborators, forks list, stargazers, subscribers, watch/unwatch
  subscription, deployments, environments, Pages.
- Security: Dependabot, code-scanning, and secret-scanning alerts.
- Actions: artifacts list/delete, caches, secrets list (names only),
  variables list, rerun failed jobs.
- Releases: release assets list.
- Collaborators (repository screen, Collaborators section):
  `GET /repos/{owner}/{repo}/collaborators` (list, push access needed),
  `PUT /repos/{owner}/{repo}/collaborators/{username}` with
  `permission` pull/triage/push/maintain/admin (add, invite or change;
  201 = invitation sent, 204 = added/updated; admin access needed;
  personal-account repositories accept only pull/push/admin),
  `DELETE /repos/{owner}/{repo}/collaborators/{username}` (remove, after
  confirmation), `GET /repos/{owner}/{repo}/invitations` (pending list)
  and `DELETE /repos/{owner}/{repo}/invitations/{invitation_id}` (cancel,
  after confirmation). A GitHub refusal is shown plainly; nothing is
  reported as done unless GitHub confirmed it.
- Repository Insights: traffic views/clones (14 days), popular paths and
  popular referrers (`GET /repos/{owner}/{repo}/traffic/...`, push access
  required — refusal is shown honestly, never as invented zeroes), plus
  contributors.

These use the Sayanth Rock Mobile GitHub App permissions already granted on
the public registration where applicable. Responses are exposed as JSON at
the API layer so screens can adopt them without new model churn.

## Not added, with reason

- Notifications through a GitHub App user token: GitHub Apps have no
  notifications permission; existing notifications keep working through the
  previous OAuth/backend path.
- Installation access tokens, app JWTs, webhook handling, marketplace,
  billing, SCIM/enterprise administration: backend-only or not applicable to
  a mobile client; secrets/private keys must never ship in the app.
- Copilot, Codespaces lifecycle, and agent-task administration: permissions
  exist on the app registration, but there is no suitable mobile user flow in
  GitHub-Rock yet; adding raw unused endpoints was avoided.
- Discussions list: no REST endpoint (GraphQL only), so no broken REST call was added.
- Destructive administration (delete repository, transfer, archive toggles,
  secret values): secret values are never returned by GitHub; destructive
  repo administration is intentionally not exposed in the mobile UI.
