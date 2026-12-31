# Live options audit (2026-12-31)

User order: every option must work live in-app; fix dead/placeholder/
website-only where the GitHub API allows; state honest limits.

## Checked on main (d0b414c, after #652)

- No "coming soon" options found in app code.
- The only `onClick = {}` occurrences are disabled label chips (issue
  labels, advisory severity) and a disabled "Downloading…" progress
  button — display states, not dead actions.
- Notifications, follower profile opening, bottom content behind the
  navigation bar, and blue file names opening a readable in-app file
  page are fixed in draft PR #651 (not duplicated here).
- Skip-this-version from the update notification merged in #652;
  starred picker is draft PR #653.
- Material 3 Expressive whole-app tokens are PR #654; no option removed.

## Honest limits (cannot be made free-real in-app)

- Paid billing, Codespaces beyond free quota, Copilot paid features and
  private Advanced Security scanning need GitHub payment/eligibility.
- Security centre was declined by the user; not built.
- GitHub App tokens cannot read the Notifications API; classic OAuth
  with the notifications scope is required (handled in #651).
- Some GitHub settings (account security, billing, marketplace) have no
  public API and remain website-only; the app must say so, not fake it.

## Next live fixes, one by one

Issue dependencies, star lists, community health, issue forms,
label/milestone CRUD, Actions cache/variables/environments, organisation
teams, download resume + SHA-256, home widgets, trending/topics.
Each as its own draft PR with tests; phone test is the verdict.
