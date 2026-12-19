# Organization visibility

An existing organization (for example Sayanthrock-Developer) can be
missing from Accounts & organizations even though the user belongs to
it and Sayanth Rock Mobile is installed there.

Why GitHub can hide it from `GET /user/orgs`:

- The organization has not granted the app/OAuth access (organization
  owners control third-party access; each member authorizes
  individually).
- The GitHub App user token lacks the organization Members permission
  on that installation, or the app is not installed on that
  organization (authorization is not installation).
- SAML SSO organizations need an active SSO session, then
  reauthorization.
- Classic OAuth needs the `read:org` scope; a reduced grant hides
  private memberships.
- Only the first page was read before this fix, and switching accounts
  kept the previous account's organization list.

Fix: organizations are loaded from `GET /user/orgs` (all pages,
private memberships the token may see) unioned with organizations
where the app is installed (`GET /user/installations`), deduplicated
by login. If one source fails and the other succeeds, the successful
list is shown; if both fail, the real error is shown instead of an
empty list. Switching accounts clears and reloads organizations.
The empty state offers Grant organization access, Install app on
organizations, and Retry. No new organization is created.

User steps if an organization still does not show: open Grant
organization access on GitHub and approve the organization, confirm
Sayanth Rock Mobile is installed on it with Members read, complete
SSO if required, then Retry in the app.
