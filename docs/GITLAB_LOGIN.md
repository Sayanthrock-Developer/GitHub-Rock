# GitLab login

GitHub Rock supports GitLab OAuth 2.0 login with PKCE (S256) as a public
client. No client secret is embedded in the app.

## One-time GitLab application setup

1. On gitlab.com, open **Settings → Applications** (or your group's
   applications) and add a new application, for example named `GitHub Rock`.
2. Set the redirect URI exactly to:

   ```text
   githubrock://oauth/gitlab/callback
   ```

3. Enable the scopes:

   ```text
   read_user read_api
   ```

4. Save the application and copy its **Application ID** (the OAuth
   `client_id`). The secret is not used by the Android app.
5. Provide the Application ID to the build as `GITLAB_CLIENT_ID`, using one
   of:
   - `local.properties`: `GITLAB_CLIENT_ID=<application-id>`
   - environment variable: `GITLAB_CLIENT_ID`
   - Gradle property: `-PGITLAB_CLIENT_ID=<application-id>`

   CI/release builds should inject `GITLAB_CLIENT_ID` the same way other
   build configuration is injected. Never commit a client secret, access
   token, or password.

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

If `GITLAB_CLIENT_ID` is not configured, tapping **Continue with GitLab**
shows a setup error instead of starting a broken login.
