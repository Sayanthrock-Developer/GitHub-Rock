# GitHub features audit (github.com/features vs GitHub-Rock)

Checked 2026-12-20. Status key: **Present** = native in app,
**Added** = this PR, **Link-only** = opens GitHub honestly (no fake
native clone), **Not possible** = no public API / licence / paid
service boundary.

| GitHub feature | Status | Notes |
| --- | --- | --- |
| Code hosting, branches, commits, search | Present | Repository hub, code browser, search |
| Pull requests, reviews, merge | Present | Native PR screens |
| Issues, labels, milestones | Present | Native issues; projects field in issues |
| Actions, runs, jobs, artifacts, dispatch/rerun/cancel | Present | Builds screens; write needs Actions permission |
| Releases, assets, downloads | Present | Native, with update checking |
| Copilot | Link-only | Opens official Copilot; no public API for in-app Copilot/Fusion, never faked |
| Codespaces | Added (list/open) | `GET /user/codespaces`; editor is GitHub's, needs codespace scope |
| Discussions | Added (list/open) | GraphQL discussions in repo hub; posting on GitHub |
| Projects | Added (board edit) | GraphQL projectsV2 in repository hub: list/open board by Status, move cards, add issue/PR, create draft item; table/roadmap and other fields on GitHub; write needs `project` scope / Projects write permission |
| Packages | Added (list/open) | REST user/org packages by type |
| Pages | Separate PR | Queued separately, not duplicated here |
| Security: Dependabot / code scanning / secret scanning | Added (summary) | Open-alert counts, honest 403/404; full triage on GitHub |
| Wiki | Link-only | No public Wiki write API |
| Sponsors | Link-only | Payments stay with GitHub |
| Organizations, teams, members | Present | Accounts & organizations, org context |
| Notifications | Present | Native inbox + background sync |
| Gists | Added (list/read/create/delete) | Native screen from Profile → All GitHub → Gists; see docs/BGM_AUDIT.md |
| Marketplace / Apps | Link-only | Opens GitHub Marketplace |
| Education, Enterprise, billing, plans | Link-only / Not possible | Account/paid services on GitHub only; no paid claims in app |
| Advanced Security / GHAS paid features | Not possible | Licence-bound; app only reads alerts the token may see |
| Mobile/desktop official clients | Not possible | GitHub-Rock is its own client |

Added in this PR: repository-hub "Discussions, Projects & more"
section with Discussions, Projects, Packages, Codespaces, and
Security tabs (real API data, honest empty/error/permission notes),
plus Wiki and Sponsors links. Capability registry updated from
Unsupported to Partial for Discussions/Projects, with Packages,
Codespaces, Wiki, Sponsors entries.
