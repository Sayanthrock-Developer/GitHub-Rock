# Better GitHub Mobile (Kuucheen/BGM) behaviour audit

Behaviour reference only. No BGM code, design assets, or text were copied;
GitHub-Rock keeps its own implementation and look. Checked 2026-12-29
against the public BGM README feature list and the GitHub-Rock main branch.

## Already in GitHub-Rock

- Home dashboard/activity, GitHub-wide search, Explore, Trending, Topics.
- Notifications inbox with mark-read actions and background checks.
- Code browsing and editing, syntax highlighting, branch comparison.
- Rendered READMEs with images, tables, code copy and links.
- Pull request reviews, checks, merge, stacked-PR navigation.
- Issues and discussions with labels, milestones and comments.
- Actions runs, jobs, logs, manual runs, artifacts, caches, deployments.
- Projects list/open, releases, packages list/open, security summaries.
- Profiles, organizations, teams, stars, multiple accounts, Enterprise
  installation views, themes, home-screen widget support.
- Codespaces list/open (editor stays on GitHub; plan/quota controlled).

## Gaps found

| BGM behaviour | GitHub-Rock before this change | Notes |
| --- | --- | --- |
| Gists browser/editor | Link-only; API methods existed but no screen used them | **Fixed in this PR** |
| Pinned issues | Not present | Needs GraphQL pinned-issue wiring |
| Sub-issues | Not present | Needs sub-issue API wiring in issue detail |
| Issue forms | Not present | Template parsing is a larger change |
| Discussion polls / accepted answers | Not present | GraphQL discussion detail work |
| Merge queue / auto-merge controls | Not present as controls | Needs branch-protection aware GraphQL mutations |
| Actions job graph, runners | Runs/jobs/logs and job graph timeline present; runners not | Larger Actions screen work |
| Projects table/board/roadmap editing | List/open only | Board editing stays on GitHub for now |
| Repository insights, wiki | Not native | Wiki has no public write API |
| Blame view | Not present | Needs blame data in the file viewer |
| 14 Primer themes, tablet layouts, iOS app | Own themes; Android only | Not copied; own design direction |

## This PR

Native Gists, reachable from Profile → All GitHub → Gists:

- List the signed-in account's gists from `GET /user/gists`, with search.
- Open a gist (`GET /gists/{id}`) and read its files in the app; large
  files are shown partly with an honest note and an Open on GitHub button.
- Create a public or secret gist (`POST /gists`) with filename,
  description and content.
- Delete your own gist (`DELETE /gists/{id}`) after confirmation.
- Honest errors: sign-in needed (401), missing gist permission (403),
  not found (404), rejected input (422). No fake success states.

The existing sign-in already requests the `gist` scope / `gists:write`
app permission, so no broader permission is asked for. Do not authorize
unrelated third-party apps that request full account control.

## Actions caches update

BGM behaviour reference only; no code or assets copied. GitHub-Rock now wires
the previously unused repository Actions cache endpoints in Builds: real cache
list, active count/size usage, refresh, and confirmed delete of one cache via
GitHub REST. Variables, secret names, environments, deployments and runners
remain separate later options and are not claimed here.
