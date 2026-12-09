# 🔐 GitHub Rock authentication and APK signing

This guide matches the production architecture used by GitHub Rock.

GitHub Rock is a native Android application that uses **GitHub OAuth App Device Flow**. Device Flow needs only a public Client ID. GitHub Rock never embeds a Client Secret, private key, access token, signing key, or password.

The login screen offers three GitHub sign-in paths, in order:

1. **Continue with GitHub (normal quick login)** — GitHub OAuth App Device
   Flow with a one-time code, direct verification link and automatic
   polling. It needs only the public Client ID and is never blocked by the
   optional browser OAuth backend configuration.
2. **Browser sign-in (secondary, only when configured)** — web OAuth with
   PKCE (S256) and state validation. The browser opens the GitHub Rock
   backend start URL, GitHub authorizes the user, the backend callback
   redirects to `githubrock://oauth/callback`, and the app exchanges the
   code through the backend with the PKCE verifier. No client secret is
   stored in the app. A watchdog times the attempt out after 10 minutes.
   When the backend is not configured this option is hidden.
3. **Personal access token (last resort)** — the user pastes a token in the
   app; it is validated against GitHub's `/user` endpoint and stored in
   Android Keystore-backed encrypted storage. Tokens must never be sent in
   chat or committed to the repository.

## TL;DR

1. Create/manage the GitHub OAuth App **under the `Sayanthrock-Developer` organization**.
2. Enable Device Flow.
3. Use the public Client ID `Ov23lim8WhLjeUMqvuMj`.
4. Put it in `local.properties` for local builds, or override it with the `PUBLIC_GITHUB_OAUTH_CLIENT_ID` Actions variable.
5. Keep the organization policy **Third-party application access: Restricted**.
6. Because GitHub Rock is owned by `Sayanthrock-Developer`, it must be the organization-owned/approved OAuth application used by the app. Do not bypass GitHub's organization authorization controls in client code.
7. Sync and run the project.
8. Keep the Client Secret out of the Android app and repository.
9. Before publishing a release, verify the reviewed `.github/release-signing-cert.sha256` pin against the independently controlled release keystore.

---

## 🛡️ Organization third-party application access policy

GitHub Rock is designed to work with the organization's restricted third-party application policy:

| Policy | GitHub Rock behavior |
| --- | --- |
| Organization | `Sayanthrock-Developer` |
| Third-party application access | **Restricted** |
| Approved/organization-owned GitHub Rock application | **Allowed** |
| Unapproved third-party applications | **Denied by GitHub** |

The restriction is enforced by GitHub. **The Android application must never attempt to bypass, suppress, or work around an organization authorization denial.**

For GitHub Rock to retain access to organization-controlled resources while this policy is enabled, the OAuth application used by GitHub Rock must be owned/approved by `Sayanthrock-Developer` according to the organization's GitHub settings.

If GitHub reports that an organization has restricted the OAuth application, GitHub Rock should respect that response and direct the user/admin to GitHub's official organization authorization controls. The app must not request credentials outside GitHub, substitute another application's credentials, or proxy around the restriction.

> **Important:** Organization-level third-party application access is a GitHub server-side setting. The Android client cannot grant itself access. An organization owner/admin must configure the OAuth App ownership/approval in GitHub.

### Required GitHub organization setup

An organization owner should verify:

1. `Sayanthrock-Developer` has **Third-party application access** set to **Restricted**.
2. The OAuth App used by GitHub Rock is owned by, or explicitly approved for, `Sayanthrock-Developer`.
3. The OAuth App has **Device Flow** enabled.
4. The application's callback and homepage configuration match the values below.
5. No secret or organization authorization token is placed in the Android application.

GitHub remains the authority for determining whether an OAuth application can access organization resources.

---

## 🔑 GitHub OAuth configuration

<details>
<summary><strong>Show full setup guide</strong></summary>

### 1 — Create the OAuth App

Open the GitHub Developer settings for the **`Sayanthrock-Developer` organization** and create/manage the OAuth App there. If the application already exists under another owner, transfer/replace it through GitHub's official settings rather than trying to emulate organization ownership in application code.

Use:

| Field | Value |
| --- | --- |
| Application name | `Sayanth Rock Mobile Oauth` |
| Homepage URL | `https://github.com/Sayanthrock-Developer/GitHub-Rock` |
| Application description | `GitHub developer control centre for Android` |
| Authorization callback URL | `<BACKEND_PUBLIC_BASE_URL>/v1/auth/github/callback` |

GitHub requires a callback value when registering an OAuth App. Browser OAuth is terminated by the GitHub Rock backend at `/v1/auth/github/callback`, which validates the callback parameters and redirects to the Android deep link `githubrock://oauth/callback`. The Android app performs the PKCE token exchange through the backend; no GitHub client secret is stored in the app.

### 2 — Enable Device Flow

Inside the OAuth App settings:

1. Check **Enable Device Flow**.
2. Press **Update application**.
3. Copy the public Client ID.

Connected public Client ID:

```text
Ov23lim8WhLjeUMqvuMj
```

> Do not generate or add a Client Secret for the Android Device Flow implementation. A secret embedded in an APK can be extracted.

### 3 — Local configuration

Copy `local.properties.example` to `local.properties` in the repository root:

```properties
sdk.dir=/absolute/path/to/Android/Sdk
GITHUB_CLIENT_ID=Ov23lim8WhLjeUMqvuMj
```

`local.properties` is ignored by Git.

The app module exposes the value through:

```kotlin
BuildConfig.GITHUB_CLIENT_ID
```

The same Client ID is bundled as the official fallback for CI and release builds. Forks can override it under:

**Repository → Settings → Secrets and variables → Actions → Variables**

```text
Name: PUBLIC_GITHUB_OAUTH_CLIENT_ID
Value: YOUR_PUBLIC_OAUTH_APP_CLIENT_ID
```

A Client ID is public. Client Secrets and tokens are not.

### 4 — Requested OAuth scopes

GitHub Rock requests these scopes during Device Flow authorization:

| Scope | Purpose |
| --- | --- |
| `repo` | Public and private repository operations, issues, pull requests, releases, and Actions data |
| `workflow` | Create or update GitHub Actions workflow files |
| `read:user` | Read the connected account profile |
| `user:email` | Read account email addresses where required |
| `read:org` | Read organization membership needed for repository access and reviewer resolution |
| `notifications` | Read and manage GitHub notifications used by the app |
| `user:follow` | Follow/unfollow users where supported by the app |

Users see the requested access on GitHub's official authorization page before approving it. Organization restrictions are enforced by GitHub independently of these requested scopes.

### 5 — How sign-in works

1. GitHub Rock requests a device code using the OAuth App Client ID and scopes.
2. The app displays the verification code.
3. GitHub opens in an Android Custom Tab.
4. The user approves GitHub Rock on GitHub's official page.
5. GitHub polls only at GitHub's supplied interval.
6. The returned token is stored with Android Keystore-backed encryption.
7. GitHub remains responsible for organization-level third-party application authorization.

No embedded WebView password form is used. GitHub Rock never asks for or stores a GitHub password.

### 6 — Build and test

Use Android Studio with JDK 17 and Android SDK 36:

```bash
gradle wrapper --gradle-version 8.13
./gradlew testDebugUnitTest
./gradlew assembleDebugAndroidTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
```

The debug APK is generated under:

```text
app/build/outputs/apk/debug/
```

</details>

---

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
