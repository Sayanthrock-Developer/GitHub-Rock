# GitHub Desktop audit (desktop/desktop vs GitHub-Rock)

Checked 2026-12-20. Original implementation only; no code or assets
copied from GitHub Desktop. GitHub-Rock has no local Git working
tree, so local-only Desktop features are not faked.

| Desktop feature | Status | Notes |
| --- | --- | --- |
| Clone / add repository | Partial | Copy real HTTPS/SSH/gh clone commands; recent/favourite repos already in app; no offline clone claim |
| Branch create / switch / delete | Added | API branch list, select branch, create from selected, delete non-default with confirmation |
| Commit history / diff | Added | Recent commits per branch, open commit/diff on GitHub |
| Compare branches | Added | Ahead/behind, commit/file counts, open comparison |
| Create PR from branch | Added | Selected head into base, confirmation |
| PR list / checkout / create | Present + Added | Native PR screens already; create-from-branch added |
| Fetch / pull / push / sync | Partial | Fork sync exists; local fetch/pull/push need a local clone (not present) |
| Commit local changes | Not possible mobile here | No working tree; file edit/commit via API already exists elsewhere |
| Stash | Not possible | Local Git only |
| Merge / rebase / conflicts | Partial | PR merge exists; local rebase/conflict editor not possible without clone |
| Co-authors | Partial | Commit trailers via API file commits; no local commit composer |
| Discard / revert | Partial | No direct REST revert-commit; revert merged PRs on GitHub; branch delete guarded |
| Open editor / terminal | Not possible | Phone app; clone commands are for the user's computer |

Added: repository-hub "Branches & commits" section with branch
switching, commit history, branch create/delete, compare, create PR
from branch, and clone-command copy. Guest mode read-only.
