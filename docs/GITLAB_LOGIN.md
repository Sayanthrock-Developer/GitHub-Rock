# GitLab login

GitHub Rock supports GitLab OAuth 2.0 login with PKCE (S256) as a public
client. No client secret is embedded in the app.

## Registered GitLab application

GitLab login works out of the box. The gitlab.com application
**GitHub Rock** is registered with:

- Callback URL: `githubrock://oauth/gitlab/callback`
- Confidential: **No** (public client)
- Scopes: `read_api`, `read_user`

Its Application ID (the public OAuth `client_id` for PKCE) is bundled as
the default `GITLAB_CLIENT_ID` in `app/build.gradle.kts`. No client secret
is needed or embedded: the app uses PKCE (S256) as a public client.

### Overriding the client ID (forks / self-hosted)

Forks or self-hosted GitLab instances can register their own application
(**Settings → Applications**, same callback URL and scopes) and override
the bundled ID at build time with `GITLAB_CLIENT_ID`, using one of:

- `local.properties`: `GITLAB_CLIENT_ID=<application-id>`
- environment variable: `GITLAB_CLIENT_ID`
- Gradle property: `-PGITLAB_CLIENT_ID=<application-id>`

Never commit a client secret, access token, or password.

### Optional shared callback URI

The app also accepts the shared `githubrock://oauth/callback` deep link for
GitLab, routed by the independently generated OAuth `state`. Use it only
after adding that exact URI to the GitLab application registration, then
build with `GITLAB_REDIRECT_URI=githubrock://oauth/callback`. Without that
configuration the registered legacy callback above remains the default, so
existing GitLab login is not broken. See `docs/OAUTH_CALLBACK.md`.

## Flow

- **Continue with GitLab** on the login screen (or **Add GitLab account** in
  Accounts & organizations) opens `https://gitlab.com/oauth/authorize` in a
  browser Custom Tab with `code_challenge_method=S256` and a random `state`.
- After authorization, GitLab redirects to
  `githubrock://oauth/gitlab/callback`, which returns to GitHub Rock
  automatically.
- The app validates `state`, exchanges the code at
  `https://gitlab.com/oauth/token` with the PKCE `code_verifier`, loads
  `GET https://gitlab.com/api/v4/user`, and stores the account in encrypted
  storage, separate from GitHub sessions.
- Saved GitLab accounts can be switched and removed in
  **Accounts & organizations**. Removal revokes the token at
  `https://gitlab.com/oauth/revoke` when GitLab is reachable.
- Cancelling on GitLab (`access_denied`), state mismatch, network failure,
  and token-exchange errors return to the login/account screen with a clear
  message and retry.

Because the registered Application ID is bundled by default, tapping
**Continue with GitLab** opens GitLab authorization in the browser without
any setup.
