# Issue artifacts

Issue artifacts became generally available on 2026-12-10. GitHub Rock uses the
documented REST API:

- `GET /repos/{owner}/{repo}/issues/{issue_number}/artifacts`
- `POST /repos/{owner}/{repo}/issues/{issue_number}/artifacts`
- `PATCH /repos/{owner}/{repo}/issues/{issue_number}/artifacts/{artifact_number}`
- `DELETE /repos/{owner}/{repo}/issues/{issue_number}/artifacts/{artifact_number}`

Supported types: `generic` (Markdown), `plan`, `link`, `embedded_html`.

In issue details the Artifacts section lists real artifacts with creator and IST
updated time, and supports view, add, edit, delete (with permanent-delete
confirmation), share, and open on GitHub. Public-repository artifacts can be
read as guest; creating, editing and deleting require sign-in plus permission
to update the issue, and GitHub 403/404/410/422/429 responses are shown
honestly.

HTML artifacts are shown as source in the app. Rendering happens only through
GitHub's own sandboxed Preview ("Open on GitHub"), with a warning to preview
only trusted HTML — the app never runs artifact HTML itself.

Pull request artifacts are a separate feature and are not included here.
