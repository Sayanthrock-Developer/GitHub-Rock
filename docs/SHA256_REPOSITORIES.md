# SHA-256 repositories

SHA-256 Git repositories entered public preview on 2026-12-03 (github.com
and GitHub Enterprise Cloud with data residency).

Verified API:

- Create repository (`POST /user/repos`, `POST /orgs/{org}/repos`) accepts
  `hash_algorithm`: `sha1` (default) or `sha256`.
- `GET /repos/{owner}/{repo}/hash-algorithm` returns
  `{"hash_algorithm": "sha1" | "sha256"}`.

GitHub Rock:

- Create repository sheet offers SHA-1 (default, compatible) or SHA-256
  (public preview), with the permanent-choice and Git 2.30+ tooling notes.
  The chosen value is sent as `hash_algorithm`; if the preview is not
  available for the account, GitHub's error is shown honestly.
- Repository detail shows the real hash algorithm from the API, or
  "Unknown" when the API does not answer — never guessed from ID length.
- Audit for 40-character assumptions: no `{40}` validation regexes and no
  `take(40)` on object IDs were found (the only `take(40)` limits patch
  preview lines). Short-SHA display uses `take(7)`, correct for both
  40-char SHA-1 and 64-char SHA-256 IDs. `GitObjectId` validates both
  lengths and is unit-tested.
