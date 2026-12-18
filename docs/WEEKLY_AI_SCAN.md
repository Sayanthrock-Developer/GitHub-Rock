# Weekly AI Scan

Source: GitHub changelog 2026-12-16, "Code scanning: automatic
triggers for full-repository AI scans (public preview)", and GitHub
docs for AI Scan enablement.

- API: `GET`/`PATCH /repos/{owner}/{repo}/code-scanning/ai-scan`.
  Weekly scheduling is set with `scheduled_repository_scan` =
  `enabled`/`disabled` when updating AI Scan enablement.
- The Security section of a repository shows repository AI Scan and
  weekly schedule state from the API, with a switch for the weekly
  schedule. Enabling first shows a confirmation: public preview for
  GitHub Team and Enterprise Cloud, each scan consumes Code Security
  AI credits and GitHub Actions minutes, first scan within 7 days
  then weekly, repository admin or security manager access required.
  Enabling is never automatic.
- Honest unavailable states for HTTP 403 (plan/permissions), 404
  (not enabled/found) and 422 (policy, or repository AI Scan must be
  enabled first). No fake success.
- No documented API returns last/next scan times or starts an
  on-demand scan, so the card links to
  `https://github.com/{owner}/{repo}/security/code-scanning`, where
  GitHub shows those times and the manual Start scan control.
- Known limits: the REST reference may not echo
  `scheduled_repository_scan` yet (modelled nullable; the app re-reads
  after PATCH), and reading enablement may need the `security_events`
  scope on some repositories, which surfaces as the honest 403 state
  rather than a forced re-authentication.
