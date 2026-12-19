# GitHub Pages support

The repository hub now has a GitHub Pages section using the official
REST endpoints:

- `GET /repos/{owner}/{repo}/pages` — site status, URL, build type
  (legacy branch/path or workflow), custom domain, HTTPS enforced and
  certificate state.
- `GET /repos/{owner}/{repo}/pages/builds` — latest builds with status,
  IST time, and real error message.
- `POST /repos/{owner}/{repo}/pages/builds` — request a build (legacy).
- `POST /repos/{owner}/{repo}/pages` — enable Pages from a branch
  (`/` or `/docs`) or with GitHub Actions build type.
- `PUT /repos/{owner}/{repo}/pages` — update custom domain (empty
  removes it) and HTTPS enforcement.
- `DELETE /repos/{owner}/{repo}/pages` — disable Pages.

Every write needs an in-app confirmation first. Guest mode is
read-only; public sites still show. A 404 is shown honestly as no
site returned / not enabled / hidden, never as a fake status.

Permissions: reading needs Pages read (public repositories work
without a token). Writes need Pages write; enabling or changing the
source also needs Administration write for a GitHub App, approved on
the installation for that repository. Classic OAuth/PAT needs the
`repo` scope and repository admin/maintainer access. If GitHub
refuses, the app shows the permission reason instead of pretending.
