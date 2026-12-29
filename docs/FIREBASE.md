# Firebase in GitHub-Rock

Audit date: 2026-12-29. Project: `github-rock-5c804` (free Spark plan).

## What Firebase is used for

Only Firebase Authentication with the GitHub provider (`github.com`).
The app exchanges the Firebase result for the GitHub OAuth access token,
signs out of Firebase immediately, and stores the GitHub token in the
app's encrypted Keystore-backed TokenStore. No Firestore, Realtime
Database, Storage, Cloud Functions, FCM, or Analytics code ships in the
app (`firebase-auth` only; Analytics is deliberately not included).

## Registered apps (`app/google-services.json`)

- `com.sayanthrock.githubrock` (release)
- `com.sayanthrock.githubrock.debug` (debug, own app ID/API key wired in
  `app/build.gradle.kts` so debug builds do not hit INVALID_APP_ID)

`google-services.json` wins over stale CI/local overrides at build time.
The GitHub OAuth client secret lives only in the Firebase Console,
never in this repository or in chat.

## Free Spark limits that matter

- Authentication (GitHub provider): free; no card required.
- Do not enable Blaze. Storage/Functions/FCM-sender features would need
  a paid plan and are not used.
- If a console screen asks for a card, stop — nothing in this app needs it.

## Owner console checklist (one-time, verify after changes)

1. Firebase Console > Authentication > Sign-in method: GitHub enabled,
   with the GitHub OAuth app client ID/secret saved there.
2. GitHub OAuth app callback URL:
   `https://github-rock-5c804.firebaseapp.com/__/auth/handler`
3. Project Settings > Your apps: release package
   `com.sayanthrock.githubrock` with the release signing SHA-1 (and
   SHA-256) registered; debug package with the debug SHA-1.
4. Authentication > Settings > Authorized domains includes
   `github-rock-5c804.firebaseapp.com`.
5. No other providers need enabling; email/password and anonymous stay off
   unless deliberately chosen.

## Failure behaviour in the app

`FirebaseGitHubAuth.kt` maps the common failures to honest messages
(invalid app ID/certificate, API key, provider not enabled, redirect,
cancelled, network) and always offers the one-time-code login fallback.
Placeholder or truncated config is rejected instead of showing a login
that can only fail.

## Phone test (pending)

Install the release APK, choose Firebase GitHub sign-in, complete the
browser flow, confirm the account appears and private repos load.
Repeat with a debug build. Until this passes on a real phone, Firebase
login is code-verified only, not phone-proven.
