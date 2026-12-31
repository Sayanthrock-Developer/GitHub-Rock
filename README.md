<div align="center">

# GitHub Rock

### Free, open-source GitHub client for Android.

GitHub Rock is a native Android app for GitHub: browse repositories, manage issues and pull requests, follow GitHub Actions, download release APKs, and check app updates — with real GitHub data, not simulated content.

**Kotlin · Jetpack Compose · Material 3 · Open source**

<p>
  <a href="https://github-rock-website.vercel.app/">Website</a> ·
  <a href="https://github.com/Sayanthrock-Developer/GitHub-Rock/releases/latest">Download latest APK</a> ·
  <a href="https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Sayanthrock-Developer/GitHub-Rock">Add to Obtainium</a> ·
  <a href="https://github.com/Sayanthrock-Developer/GitHub-Rock/issues">Report a problem</a> ·
  <a href="https://github.com/Sayanthrock-Developer/GitHub-Rock/actions">Build status</a> ·
  <a href="LICENSE">License</a>
</p>

<p>
  <img src="https://img.shields.io/github/v/release/Sayanthrock-Developer/GitHub-Rock?style=for-the-badge&label=Latest%20release" alt="Latest release" />
  <img src="https://img.shields.io/github/actions/workflow/status/Sayanthrock-Developer/GitHub-Rock/cross-platform-build.yml?style=for-the-badge&label=CI" alt="Continuous integration status" />
  <img src="https://img.shields.io/github/license/Sayanthrock-Developer/GitHub-Rock?style=for-the-badge" alt="License" />
  <img src="https://img.shields.io/github/downloads/Sayanthrock-Developer/GitHub-Rock/total?style=for-the-badge&label=Downloads" alt="Total downloads" />
  <img src="https://img.shields.io/github/stars/Sayanthrock-Developer/GitHub-Rock?style=for-the-badge" alt="GitHub stars" />
  <img src="https://img.shields.io/badge/Android-10%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 10 or newer" />
</p>

<p>
  <a href="https://trendshift.io/repositories/439747?utm_source=repository-badge&utm_medium=badge&utm_campaign=badge-repository-439747" target="_blank" rel="noopener noreferrer"><img src="https://trendshift.io/api/badge/repositories/439747" alt="Sayanthrock-Developer%2FGitHub-Rock | Trendshift" width="250" height="55" /></a>
</p>

**Made by Sayanth Rock**

<sub>GitHub is a trademark of GitHub, Inc. GitHub Rock is not affiliated with or endorsed by GitHub, Inc.</sub>

</div>

---

## About the project

GitHub Rock brings GitHub workflows into a native Android experience. It is built with Kotlin and Jetpack Compose, and connects to real GitHub data rather than presenting simulated activity.

The goal is straightforward: make everyday GitHub work easier to follow on a phone, while keeping the interface clear, responsive, and honest about what is supported.

## Contents

- [Highlights](#highlights)
- [Features](#features)
- [Sign-in and accounts](#sign-in-and-accounts)
- [Downloads and app updates](#downloads-and-app-updates)
- [Personalisation and languages](#personalisation-and-languages)
- [Navigation](#navigation)
- [Design and experience](#design-and-experience)
- [Translation](#translation)
- [Architecture and technology](#architecture-and-technology)
- [Security and reliability](#security-and-reliability)
- [Android requirements](#android-requirements)
- [Download and distribution](#download-and-distribution)
- [Build the project](#build-the-project)
- [Project documentation](#project-documentation)
- [Development approach](#development-approach)
- [Contributing](#contributing)
- [Project status](#project-status)
- [License](#license)

---

## Highlights

- **Real GitHub data** — repositories, issues, pull requests, Actions builds, releases, notifications, and profiles from the GitHub API, not simulated content.
- **Quick sign-in** — GitHub device-flow sign-in with a direct verification link and automatic polling, plus Guest mode; a saved session auto-logs in on reopen.
- **Downloads and app updates** — pause, resume, retry, and install release APKs in the app, with update checks for installed apps.
- **Make it yours** — many complete light/dark theme styles, design styles including Liquid Glass, navigation styles, fonts, and 106 interface languages.
- **More than GitHub** — Codeberg, Forgejo, and Gitea repository and app-update support.
- **At a glance** — notifications with an unread badge and a home-screen widget for notifications, downloads, and shortcuts.

---

## Features

GitHub Rock brings several GitHub areas together in one app.

| Area | What it is used for |
|---|---|
| **Home** | View account information, activity, recent repositories, issues, pull requests, builds, downloads, and releases. |
| **Repositories** | Browse repositories, files, README content, branches, commits, releases, issues, pull requests, and Actions. |
| **Issues** | Review issue details, labels, assignees, comments, and supported actions. |
| **Pull requests** | Inspect pull requests, changed files, diffs, reviews, comments, reactions, and supported actions. |
| **Actions and builds** | View workflows, runs, jobs, steps, logs, and artifacts; use supported dispatch, cancel, and rerun actions. |
| **Releases** | Explore releases and assets, with platform classification and supported download flows. |
| **Search** | Find repositories and use supported content, issue, and pull-request searches. |
| **Explore** | Trending, popular, and new repositories, with automatic loading as you scroll. |
| **Downloads** | Download release files with progress, pause/resume, retry, storage view, and install actions. |
| **App updates** | Check installed apps linked to GitHub or a forge, see installed → new version, then download and install. |
| **Notifications** | GitHub notifications with background sync, an unread badge, and deep-link opening. |
| **Profile** | View connected-account information, repositories, organizations, and supported profile data. |

**Important:** Feature availability can depend on GitHub permissions, API support, network access, and the current app implementation. See [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) for the implementation details.

## Navigation

The main app destinations are:

**Home · Repositories · Builds · Downloads · Profile**

The navigation is designed to keep common GitHub tasks easy to reach. Explore and Settings are separate from the primary bottom-navigation destinations.

---

## Sign-in and accounts

GitHub Rock supports several real sign-in paths; saved sessions are restored on launch and multiple accounts can be switched.

- **Continue with GitHub** — quick one-time-code device-flow sign-in: open the pre-filled verification link, approve, and the app signs you in automatically. The Sayanth Rock Mobile GitHub App is used for this flow when it is configured with Device Flow enabled; otherwise the existing backend fallback is used so sign-in is not blocked.
- **Browser sign-in** — where a backend callback is configured, GitHub's account chooser and Authorize page open in the browser and return to the app through `githubrock://oauth/callback` with PKCE and state validation.
- **Guest mode** — browse public content without signing in.
- **Personal access token** — paste a token as a last-resort sign-in option.

Tokens are stored with Android Keystore-backed encryption and are never written to logs; log in once and reopening the app restores the saved GitHub session automatically. See [docs/OAUTH_CALLBACK.md](docs/OAUTH_CALLBACK.md) and [docs/SAYANTH_ROCK_MOBILE_GITHUB_APP.md](docs/SAYANTH_ROCK_MOBILE_GITHUB_APP.md).

> Maintainers: for the GitHub App flow, enable **Device Flow** in the GitHub App settings, register the callback URL `githubrock://oauth/callback`, and install the app on the repositories it should access. Never put a client secret or private key in the Android app.

---

## Downloads and app updates

The **Downloads** tab is a full download manager, not just a list of files:

- Real progress with speed and ETA, plus progress notifications.
- Pause (the partial file is kept), resume with HTTP Range, retry, cancel, and bulk actions.
- Fallback URLs, checksum verification, and APK inspection where supported.
- Search, sort, storage usage, and an optional **Downloads on Wi-Fi only** setting (Settings → Tweaks → Network).

**App updates** lives at the top of Downloads. Add an installed app, link it to its GitHub, Codeberg, Forgejo, or Gitea repository, and GitHub Rock checks for new releases, shows installed → new version, downloads the correct-architecture APK, and opens the Android installer. **Update All**, ignore-version, and clear error states (for example signature mismatch or downgrade) are supported. Installation always goes through Android's installer — the app does not silently install anything.

---

## Personalisation and languages

Selecting a theme changes the whole app, not just an accent colour:

- Complete light/dark theme styles (including Emerald forest, Crimson noir, Arctic ice, Sunset dune, and Electric lime), true-black appearance, and design styles such as Liquid Glass and Liquid Glass (Beta) with blur, background-style, and animated-glow options.
- Navigation-bar styles, including the per-tab **Signature** style, plus downloadable font styles.
- Loading animations, refresh-rate options, and reduced-motion support.
- **106 interface languages** (including Malayalam) under Settings → Appearance → Language, with a searchable picker and right-to-left layout support. The first translation of a language needs a network connection; afterwards it works offline from cache.

---

## Design and experience

GitHub Rock is designed around a clean, modern interface that remains practical for everyday use.

- Dark and light themes, including true-black appearance.
- Material 3 components and consistent spacing.
- Clear typography and readable information hierarchy.
- Rounded surfaces and restrained transparency effects.
- Layouts designed for phones, tablets, and landscape screens.
- Accessible controls and contrast-aware colors.
- Reduced-motion behavior when Android animations are disabled or device resources are limited.

### Rock Flow motion

Rock Flow provides a consistent motion language across the app. Transitions are intended to help users understand navigation and state changes—not distract from the task.

Examples include repository-to-detail transitions, navigation changes, expanding search, build-detail movement, and download progress feedback. Motion is kept short and is reduced when appropriate.

### Launch and performance

The app aims for a predictable launch and responsive navigation. Theme-aware launch presentation, reduced duplicate transitions, and careful handling of returning sessions help avoid unnecessary visual delays.

---

## Translation

Interface text can be translated into 106 languages (see [Personalisation and languages](#personalisation-and-languages)). The native README and release-notes viewers also support translation, using on-device ML Kit where a model exists and network translation otherwise, with timeout, retry, and caching so a network problem shows a clear error instead of hanging.

- Choose from 106 supported languages, including Malayalam.
- Detect the source language automatically, with README-context fallback for short headings and labels.
- Translate supported headings, paragraphs, lists, task lists, quotes, and alerts.
- Keep code blocks, images, and tables unchanged.
- Preserve the original README; translated text does not replace it.
- Show model download, loading, error, and retry states.
- Switch back to **Original** to restore the source content.

Dynamic or template strings may remain in English. The app shows the actual translation state rather than displaying a pretend translation.

---

## Architecture and technology

[![Project architecture diagram](https://gitdiagram.com/sayanthrock-developer/github-rock/diagram.png)](https://gitdiagram.com/sayanthrock-developer/github-rock?utm_source=readme&utm_medium=picture)

### Technology stack

| Technology | Role |
|---|---|
| Kotlin | Main application language |
| Jetpack Compose | Native UI |
| Material 3 | UI components and design foundation |
| Retrofit | Network/API communication |
| Room | Local database |
| DataStore | Persistent app settings and data |
| WorkManager | Background work |
| Android Keystore | Protected authentication storage |
| GitHub REST API | GitHub data and operations |
| GitHub GraphQL API | Supported GitHub queries |
| GitHub Actions | Build and CI workflows |

The app should reuse its existing authenticated networking and data layers. New features should not introduce duplicate API clients or competing implementations of existing functionality.

---

## Security and reliability

Security and accurate status reporting are core project requirements.

- Store protected authentication data using Android Keystore-backed mechanisms.
- Show authentication and permission states clearly.
- Redact sensitive information from network logs.
- Verify downloaded files with SHA-256 where supported.
- Handle API rate limits, network failures, offline states, and recovery paths.
- Never report an operation as successful when it has not succeeded.
- Never include an OAuth client secret in the Android application.
- Keep tokens, signing keys, keystores, passwords, and `local.properties` out of source control.

Read [SECURITY.md](SECURITY.md) for security guidance and [BUILD.md](BUILD.md) for build and signing configuration.

---

## Android requirements

| Requirement | Version |
|---|---|
| Minimum Android version | Android 10 (API 29) |
| Current project API range | API 29–36 |
| Build JDK | 17 |
| Android SDK | 36 |
| Primary platform | Android |

Android 17 (API 37) compatibility work is included — for example the local-network permission option for self-hosted forge hosts, network-security/Certificate Transparency configuration, and large-screen resizability — while compile/target SDK remain at 36 until the build toolchain supports API 37. See [docs/ANDROID_17_SUPPORT.md](docs/ANDROID_17_SUPPORT.md).

The repository may also contain companion, web, or desktop-oriented components. Their availability and capabilities are separate from the native Android app.

---

## Download and distribution

Download the signed Android APK from the repository's [Releases](https://github.com/Sayanthrock-Developer/GitHub-Rock/releases) page — open the latest release and tap the `GitHub-Rock-<version>.apk` asset. The same release is what app stores that index GitHub releases (such as Komi Store) discover and install from, so no separate store submission is needed. Each release also includes a `.sha256` checksum file; verify it before installing if you downloaded the APK from anywhere else.

**Automatic updates with Obtainium:** tap [Add GitHub Rock to Obtainium](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Sayanthrock-Developer/GitHub-Rock), or paste this repository URL into Obtainium's Add App screen. Obtainium then checks the same signed GitHub Releases for new versions. If Obtainium is not installed yet, the link explains how to get it first.

**Website:** [github-rock-website.vercel.app](https://github-rock-website.vercel.app/) always shows the live latest release and APK download.

GitHub Rock follows one distribution rule:

> Only real, compatible, and verifiable artifacts should be presented as installable downloads.

Supported download flows may include GitHub release assets and GitHub Actions artifacts, depending on the current build.

Companion distribution repositories:

- [Scoop bucket](https://github.com/Sayanthrock-Developer/GitHub-Rock-scoop-bucket)
- [WinGet packages](https://github.com/Sayanthrock-Developer/winget-pkgs-GitHub-Rock-)
- [Homebrew tap](https://github.com/Sayanthrock-Developer/homebrew-github-rock)

A version, download URL, checksum, or platform package should never be guessed or shown as verified when it has not been verified.

---

## Build the project

### Prerequisites

- Android Studio
- JDK 17
- Android SDK 36
- Git

### 1. Clone the repository

```bash
git clone https://github.com/Sayanthrock-Developer/GitHub-Rock.git
cd GitHub-Rock
```

### 2. Configure your local environment

```bash
cp local.properties.example local.properties
```

Set the Android SDK path in `local.properties`. Follow [BUILD.md](BUILD.md) for the remaining configuration, authentication, and release-signing instructions.

### 3. Run verification tasks

```bash
./gradlew --version
./gradlew lint
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew assembleDebugAndroidTest
```

A debug APK is generated under:

```text
app/build/outputs/apk/debug/
```

---

## Project documentation

Use these documents for more detailed information.

| Document | What you will find |
|---|---|
| [BUILD.md](BUILD.md) | Build setup, configuration, signing, and release steps |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Project architecture and technical structure |
| [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) | Detailed implementation status |
| [PRIVACY.md](PRIVACY.md) | Privacy information |
| [SECURITY.md](SECURITY.md) | Security policy and reporting |
| [SUPPORT.md](SUPPORT.md) | Help and support |
| [TERMS.md](TERMS.md) | Terms |
| [docs/OAUTH_CALLBACK.md](docs/OAUTH_CALLBACK.md) | OAuth callback design and security |
| [docs/SAYANTH_ROCK_MOBILE_GITHUB_APP.md](docs/SAYANTH_ROCK_MOBILE_GITHUB_APP.md) | Sayanth Rock Mobile GitHub App setup |
| [docs/GITHUB_API_COVERAGE.md](docs/GITHUB_API_COVERAGE.md) | GitHub API coverage audit |
| [docs/ANDROID_17_SUPPORT.md](docs/ANDROID_17_SUPPORT.md) | Android 17 support notes |
| [docs/KOMI_STORE_AUDIT.md](docs/KOMI_STORE_AUDIT.md) | Komi Store feature audit |
| [docs/APPMARKET_AUDIT.md](docs/APPMARKET_AUDIT.md) | AppMarket feature audit |
| [docs/SEO.md](docs/SEO.md) | Search visibility: website, topics, and honest limits |

---

## Development approach

Changes should follow a repeatable process:

**Understand → Reproduce → Inspect → Find the root cause → Fix → Build and test → Verify → Commit → CI**

This applies to interface issues, navigation, authentication, GitHub API integration, search, Actions, downloads, releases, networking, permissions, accessibility, and documentation.

Every substantial change should preserve:

- Real GitHub integration and correct permission handling.
- Loading, success, empty, error, and recovery states.
- Existing working features.
- Accessibility and theme support.
- Security and privacy protections.
- Appropriate tests and CI checks.

A visible button, screen, route, API method, or roadmap item is not proof that the feature works. If an operation is blocked by permissions, API limits, platform restrictions, or missing support, the app should explain the limitation clearly.

---

## Contributing

Issues and pull requests are welcome. Please:

1. Check [existing issues](https://github.com/Sayanthrock-Developer/GitHub-Rock/issues) before opening a new one.
2. Keep changes focused, preserve existing options and behaviour, and add tests where practical.
3. Never commit tokens, signing keys, keystores, passwords, or `local.properties`.
4. Make sure the verification tasks above pass before requesting review.

---

## Project status

GitHub Rock is actively developed. This README introduces the project and its design goals; it does not claim that every listed workflow is available in every build or account.

For the most detailed implementation information, see [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md).

Useful links:

- [Source code](https://github.com/Sayanthrock-Developer/GitHub-Rock)
- [Releases](https://github.com/Sayanthrock-Developer/GitHub-Rock/releases)
- [Issues and bug reports](https://github.com/Sayanthrock-Developer/GitHub-Rock/issues)
- [Pull requests](https://github.com/Sayanthrock-Developer/GitHub-Rock/pulls)
- [GitHub Actions](https://github.com/Sayanthrock-Developer/GitHub-Rock/actions)

---

## License

Licensed under the Apache License 2.0. See [LICENSE](LICENSE).

---

<div align="center">

### GITHUB ROCK

**Your GitHub. Your style.**

Native Android · Real GitHub data · Built with Kotlin

Copyright © 2026 Sayanth Rock

Licensed under the Apache License 2.0.

</div>
