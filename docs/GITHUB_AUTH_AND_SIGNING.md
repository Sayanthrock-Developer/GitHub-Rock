# 🔐 GitHub Rock authentication and APK signing

This guide reflects the current authentication implementation on `main`.

GitHub Rock supports three GitHub sign-in methods:

1. **Continue with GitHub (primary)** — direct GitHub App Device Flow using the public client ID for **Sayanth Rock Mobile**. The app requests `offline_access` so GitHub can issue an expiring user token and refresh token. No client secret or private key is included in the Android app.
2. **Browser sign-in (optional)** — authorization code + PKCE (S256), a cryptographically random `state`, and the account chooser. The GitHub Rock backend handles the provider callback and exchanges the code; the Android app validates the returned state and receives tokens through the backend. This option is available only when the backend is configured.
3. **Personal access token (fallback)** — the user can paste a token, which is validated against GitHub's `/user` endpoint before being stored in encrypted local storage. Never send a token in chat or commit it to the repository.

GitLab authentication is separate and uses its own OAuth PKCE flow and token store. Guest mode and saved-account behavior remain independent.

## Quick setup

1. Open the [Sayanth Rock Mobile GitHub App](https://github.com/apps/sayanth-rock-mobile) settings under the `Sayanthrock-Developer` organization.
2. Under **Identifying and authorizing users**, enable **Device Flow**.
3. Add `githubrock://oauth/callback` as a Callback URL if browser authorization through this GitHub App is intended.
4. Keep the GitHub App client secret and private key only on a trusted backend. Never put them in `local.properties`, Gradle files, the APK, or chat.
5. Install Sayanth Rock Mobile on the GitHub user account or organization repositories that GitHub Rock must access.
6. Test a fresh sign-in, app restart, token refresh, account switch, and logout on a real Android device.

The public GitHub App identity and permissions audit is documented in [SAYANTH_ROCK_MOBILE_GITHUB_APP.md](SAYANTH_ROCK_MOBILE_GITHUB_APP.md). The callback routing and security contract is documented in [OAUTH_CALLBACK.md](OAUTH_CALLBACK.md).

## GitHub App Device Flow

The Android app uses the public GitHub App client ID configured as `GITHUB_APP_CLIENT_ID` (with the official app's public ID bundled as the release default). A GitHub App client ID is public; it is not a credential secret.

GitHub Apps do not accept the classic OAuth scope list for user access tokens. GitHub Rock therefore requests only `offline_access`. The resulting user token is limited by the GitHub App's fine-grained permissions and by the repositories on which the user has installed the app.

If Device Flow is not enabled in the GitHub App settings, the app attempts the configured backend Device Flow fallback. If neither route can start, the login screen reports the configuration problem. Enabling Device Flow is the required action for the direct quick-login path.

### Installation and access limitations

- A GitHub App user token can access only repositories available to the user and included in the app installation's repository access.
- Install the app on the required personal or organization account and grant access to the target repositories.
- GitHub Apps do not have a Notifications permission. The Notifications API is therefore not available through this GitHub App user-token path. Do not describe notifications as supported by this token type.
- GitHub-side permissions and installation access are controlled by GitHub. The Android app cannot grant itself additional permissions or bypass organization approval policies.
- Review the app's permissions periodically and remove permissions the app does not need. Permission increases may require installation owners to approve updated access.

## Optional browser OAuth

Browser sign-in uses authorization code + PKCE (S256). The app creates a random verifier and state, opens the configured GitHub Rock backend authorization URL, and waits for the registered callback `githubrock://oauth/callback`.

The backend must:
- use its own securely stored GitHub OAuth/GitHub App client secret where required;
- validate the provider callback and exchange the authorization code server-side;
- preserve the PKCE challenge/verifier contract;
- redirect to the exact Android callback URI only after successful validation;
- never log authorization codes, tokens, client secrets, or PKCE values.

The Android app validates state in constant time, rejects malformed, expired, or duplicate callbacks, and exchanges the code through the backend. Browser OAuth is hidden or unavailable when the backend is not configured. The direct Device Flow does not depend on browser OAuth being configured.

## Local build configuration

The official app identity is supplied by the project build configuration. Forks may override public identifiers with Gradle properties, environment variables, or `local.properties`:

```properties
GITHUB_APP_CLIENT_ID=your_public_github_app_client_id
GITHUB_APP_SLUG=your-github-app-slug
GITHUB_APP_ID=your_github_app_numeric_id
GITHUB_ROCK_BACKEND_URL=https://your-trusted-backend.example
```

Only public identifiers and a backend base URL belong in the Android build. Do not add `GITHUB_APP_CLIENT_SECRET`, a GitHub App private key, user access tokens, refresh tokens, or signing passwords to client configuration. Keep backend secrets in the backend's secret manager.

## Token lifecycle and account controls

- Access and refresh tokens are stored in Android Keystore-backed encrypted preferences.
- Expiring GitHub App user tokens are refreshed with the public app client ID; the backend refresh route remains a fallback where configured.
- Refresh tokens have their own expiry. When refresh is no longer possible, ask the user to sign in again rather than retrying indefinitely.
- Multiple accounts can be added, switched, and removed. Removing the active account selects another saved account when available.
- Logout removes the active saved account from local storage. It does not revoke the GitHub App installation or uninstall the app from GitHub.
- GitHub and GitLab tokens are stored separately.
- Authorization codes, state values, access tokens, and refresh tokens must never be written to logs or analytics.

## Authentication verification checklist

- [ ] Device Flow is enabled in the Sayanth Rock Mobile GitHub App settings.
- [ ] The app is installed on the account and repositories being tested.
- [ ] A new user can complete the one-time-code flow and return to GitHub Rock.
- [ ] Denial, expired device code, network interruption, and disabled Device Flow show actionable errors.
- [ ] A valid refresh token refreshes an expiring access token; an expired/revoked refresh token requests sign-in again.
- [ ] Browser OAuth works only when the backend and callback are correctly configured.
- [ ] Malformed, wrong-state, expired, and duplicate callbacks are rejected.
- [ ] Account switching changes the active account used by API requests.
- [ ] Logout removes the active account and clears authenticated UI state.
- [ ] No secrets, tokens, authorization codes, or state values appear in logs.


## 🔏 APK signing certificate

Official releases are signed in GitHub Actions. The release workflow verifies the APK with Android `apksigner`, compares the detected signer certificate with a reviewed trusted fingerprint, builds the required desktop companion packages, and only then publishes one release.

### Pin the trusted release certificate

Read the fingerprint from the intended release keystore before the first release:

```bash
keytool -list -v \
  -keystore release.jks \
  -alias your_key_alias
```

Store the normalized 64-character fingerprint in the reviewed repository file:

```text
.github/release-signing-cert.sha256
```

An optional public Actions variable named `EXPECTED_RELEASE_CERT_SHA256` may mirror the same value. If the variable exists, the workflow requires it to match the reviewed file. The release fails closed when either supplied value is malformed or when the APK signer does not match the reviewed pin.

### Required signing secrets

Create these under **Repository → Settings → Secrets and variables → Actions → Secrets**:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

The workflow decodes the keystore only inside the temporary Actions runner, validates it, signs the APK, verifies the signer against the reviewed certificate pin, and publishes the release assets.

### Assets published by the current release workflow

| Release asset | Meaning |
| --- | --- |
| `GitHub-Rock-<version>.apk` | Verified Android application |
| `GitHub-Rock-<version>.apk.sha256` | SHA-256 checksum of the APK file |
| `GitHub-Rock-<version>.apk.certificate.sha256` | SHA-256 fingerprint detected from the APK signing certificate |
| macOS, Windows, and Linux packages | Installable Tauri companion packages documented in [Cross-platform distribution](CROSS_PLATFORM_DISTRIBUTION.md) |
| `<package-name>.sha256` | SHA-256 checksum for each desktop or iOS package |

The certificate file is a convenience copy, not the root of trust. Compare it with a fingerprint previously published through an independently trusted project channel.

### Read the signer from an APK

```bash
apksigner verify --verbose --print-certs GitHub-Rock-<version>.apk
```

Look for:

```text
Signer #1 certificate SHA-256 digest: ...
```

Some `apksigner` versions report the equivalent line as:

```text
V2 Signer: certificate SHA-256 digest: ...
```

### Intentional key rotation

1. Generate and back up the new keystore offline.
2. Record its SHA-256 certificate fingerprint independently.
3. Obtain project-owner approval.
4. Publish the old and new fingerprints through a trusted channel.
5. Replace the signing secrets and update `.github/release-signing-cert.sha256` in a reviewed pull request. Update the optional `EXPECTED_RELEASE_CERT_SHA256` variable too when it is configured.
6. Verify the new release and explain upgrade impact in its release notes.

Never update the expected fingerprint only to make a failing release pass.

---

## Security checklist

- [x] Public OAuth Client ID only in the APK
- [x] No Client Secret in source, Gradle files, resources, or APK
- [x] Explicit OAuth scopes requested during Device Flow
- [x] `local.properties`, `keystore.properties`, `*.jks`, and `*.keystore` ignored by Git
- [x] GitHub authorization through official GitHub pages
- [x] Organization third-party application restrictions are respected server-side
- [x] GitHub Rock is intended to use the organization-owned/approved OAuth application
- [x] Unapproved third-party applications are not granted access by client code
- [x] Device Flow polling follows GitHub's supplied interval
- [x] Tokens stored with Android Keystore-backed encryption
- [x] Signed release APK verified with `apksigner`
- [x] APK signer compared with the reviewed certificate pin
- [x] APK checksum and certificate fingerprint published separately
