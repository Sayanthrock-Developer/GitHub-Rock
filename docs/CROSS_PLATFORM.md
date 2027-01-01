# GitHub-Rock on Android, iPhone, Windows, Linux and Mac

GitHub-Rock is a native Android app (Kotlin + Compose) — the full app.
The same account options are available on every other platform through the
companion below. An APK cannot install on iPhone, Windows, Linux or Mac.

## What exists now

| Platform | Route | Cost |
| --- | --- | --- |
| Android | Native APK from GitHub releases (full app) | Free |
| iPhone/iPad | Installable PWA: Safari > Share > Add to Home Screen | Free |
| Windows laptop/PC | Native companion installer (msi/nsis), built by CI from `desktop/` | Free, unsigned |
| Linux laptop/PC | Native companion packages (AppImage/deb/rpm), built by CI | Free |
| Mac | Native companion app/dmg (Apple Silicon + Intel), built by CI | Free, unsigned |
| Any browser | Installable PWA (Chrome/Edge Install app, Mac Safari Add to Dock) | Free |

The companion (`desktop/`, Tauri 2) and the PWA (`web/`, shared frontend in
`site/`) really do: public search, sign-in with your own fine-grained token
(kept only in the tab/session, sent only to api.github.com), My repositories
(only yours), Public repositories (only other people's), People —
followers/following open their profile and repositories — readable file
browsing, notifications, my issues/PRs, repository issues/PRs, Actions
runs with re-run/cancel when your token allows, release downloads, and
repository compare. No placeholders, no fake sign-in.

Android-only options stay in the Android app: APK install/update tracking,
background downloads with pause/resume, Shizuku/Dhizuku, phone app scan.

## Honest limits

- **iPhone native app:** the Tauri shell can target iOS, and CI can build a
  signed IPA only when Apple signing secrets exist. Putting it on other
  people's iPhones (App Store/TestFlight) needs the paid Apple Developer
  Program (about US$99/year). Free personal sideload expires after 7 days.
  Under the free-only rule, the PWA install is the iPhone route.
- **Unsigned desktop builds:** Windows SmartScreen and macOS Gatekeeper
  warn on first open. Removing the warnings needs paid code signing /
  Apple notarization.
- **Sign-in:** GitHub Pages cannot hold an app secret, so companion/PWA
  sign-in uses a fine-grained personal access token you create on GitHub.
  Use only the repositories/permissions you need and a short expiry. Never
  paste a token into chat.

## Publish the PWA free with GitHub Pages

1. Merge the change.
2. Repository Settings > Pages > Build and deployment > Source:
   **GitHub Actions** (one-time, free).
3. Open `https://sayanthrock-developer.github.io/GitHub-Rock/web/` on the
   phone/computer and install as above.

Desktop installers are built by `.github/workflows/cross-platform-build.yml`
on pull requests touching `desktop/`/`site/` and as part of releases.
