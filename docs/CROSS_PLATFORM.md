# GitHub-Rock on Windows, iPhone, Mac and every device

GitHub-Rock today is a native Android app (Kotlin + Compose). An APK cannot
install on Windows, iPhone or Mac. This document is the honest, free route
to every device, and what each route can and cannot do.

## The free route that works everywhere today: installable PWA

`web/` in this repository is a real, installable Progressive Web App
companion. Hosted over HTTPS (GitHub Pages is free), it installs like a
real app:

| Device | How to install | Cost |
| --- | --- | --- |
| Windows | Edge/Chrome: open the site, Install app button / address-bar install icon | Free |
| Mac | Chrome/Edge: Install app. Safari: File > Add to Dock | Free |
| iPhone/iPad | Safari: Share > Add to Home Screen | Free |
| Android | Chrome: Install app (the native APK stays the full app) | Free |
| Linux | Chrome/Edge: Install app | Free |

What the PWA companion really does (no placeholders): search public GitHub
repositories through the public GitHub API, paste a repository link or
`owner/repo` to open it directly, view stars/forks/language/description,
open the repository, and work offline for the app shell after first load.
It is a companion subset, not the full Android app: login, downloads,
installer, Actions and editing stay in the native Android app until a
shared cross-platform core exists. Nothing in the PWA asks for a password
or token.

### Publish it free with GitHub Pages

1. Merge this change.
2. Repository Settings > Pages > Build and deployment > Source:
   **GitHub Actions** (one-time, free). The Pages workflow publishes the
   SEO landing page at the site root and this PWA under `/web/`.
3. Open `https://sayanthrock-developer.github.io/GitHub-Rock/web/` on each
   device and install as above.

## Native apps per platform: honest limits

- **Windows / Mac / Linux desktop:** Compose Multiplatform (Desktop) can
  reuse Kotlin/Compose code and build free installers. Unsigned builds
  show SmartScreen (Windows) / Gatekeeper (Mac) warnings; removing those
  warnings needs paid code-signing / Apple notarization. This is a large
  migration from the Android-only modules, not a switch.
- **iPhone native:** Compose Multiplatform / Kotlin Multiplatform can
  target iOS, but building needs a Mac with Xcode, and putting the app on
  other people's iPhones through the App Store or TestFlight needs the
  paid Apple Developer Program (about US$99/year). Free personal sideload
  from Xcode expires after 7 days and only works on your own devices.
  Under the free-only rule, the PWA is the iPhone route.
- **One codebase for all:** the long-term path is extracting shared
  domain/data/UI into Kotlin Multiplatform modules, keeping Android-only
  features (APK install, Shizuku, downloads) behind platform interfaces.
  Until then, do not claim the full app exists on other platforms.

## Recommendation

Ship the PWA companion now for Windows/Mac/iPhone install, keep Android
native as the full app, and migrate to Compose Multiplatform in stages if
native desktop/iOS becomes worth the paid Apple/signing costs.
