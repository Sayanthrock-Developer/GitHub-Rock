# Distribution and discoverability

How GitHub Rock reaches people, using only free, honest channels. No paid
promotion, no spam, no fake stars/downloads/reviews, and no ranking guarantee:
search engines and GitHub decide ordering from relevance, activity and real
usage. The items below remove avoidable obstacles so the app can be found.

## Live channels (working now)

- **GitHub Releases** — the signed APK and `.sha256` checksum on every release:
  https://github.com/Sayanthrock-Developer/GitHub-Rock/releases/latest
- **Website** — live latest version, APK download, QR and update banner:
  https://github-rock-website.vercel.app/
  (mirror: https://sayanthrock-developer.github.io/GitHub-Rock-Website/)
- **Obtainium** — users can add this repository and get automatic update
  checks from the same signed releases:
  https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Sayanthrock-Developer/GitHub-Rock
- **App stores that index GitHub releases** (for example Komi Store) discover
  the same release asset; no separate submission is needed for those.

## Repository settings only the owner can change

These cannot be changed from a pull request. In the repository
**Settings → General** (and the gear icon next to "About" on the repo home):

- **Description** (short, searchable, no repetition):
  `Free open-source native Android GitHub client — repositories, issues, pull requests, Actions, APK downloads and app updates.`
- **Website:** `https://github-rock-website.vercel.app/`
- **Topics:** `android`, `github`, `github-client`, `github-android`,
  `kotlin`, `jetpack-compose`, `material3`, `open-source`, `apk-downloader`,
  `app-updates`, `github-actions`, `github-api`, `codeberg`, `forgejo`,
  `gitea`, `android-app`, `github-rock`, `obtainium`
  - Remove `gitlab`: GitLab login was removed from the app, so the topic is
    misleading in search results.
  - Do not add `fdroid` until the app is actually listed there.
- **Social preview image** (Settings → General → Social preview): upload a
  1280×640 PNG with the logo, app name and one line
  "Free open-source GitHub client for Android". This is the image shown when
  the repo link is shared.

Apply the same idea to the website repository: description
`Official website for GitHub Rock — free open-source Android GitHub client`,
website `https://github-rock-website.vercel.app/`, topics `android`,
`github`, `github-client`, `github-rock`, `website`, `apk-download`.

## F-Droid and IzzyOnDroid — honest status

Not submitted, and not eligible as-is today:

- **IzzyOnDroid** mirrors developer-signed release APKs, but its inclusion
  policy caps each APK file at **30 MB**; the current release APK is about
  **77 MB**. It also rejects proprietary components/trackers, and this app
  currently bundles Firebase (Google services). Submitting now would be
  rejected. Path to eligibility: a much smaller APK (per-ABI splits or size
  reduction) and a build flavour without Firebase/proprietary SDKs.
  Policy: https://izzyondroid.org/docs/general/AppInclusionPolicy/
- **F-Droid (main repo)** builds apps from source and requires fully free
  dependencies; the Firebase dependency must be removed or made optional in a
  free flavour first, and a build recipe submitted to `fdroiddata`.
- **Fastlane metadata** already has title/short/full descriptions in English
  and Malayalam. Still missing for any F-Droid-style listing:
  `fastlane/metadata/android/en-US/images/icon.png` (512×512),
  `images/phoneScreenshots/` (at least 2 clean, current screenshots), and
  `changelogs/<versionCode>.txt` (≤500 characters) for each release.
  Screenshots must be fresh captures of the current app — old or broken-layout
  captures hurt more than having none.

## Search visibility (no guarantee)

What actually helps, in order:

1. One clear title/description everywhere (done in README and website).
2. Real, current screenshots in the README and Fastlane metadata.
3. Regular releases with clear release notes (already happening).
4. Links from places the maintainer legitimately controls: the website, the
   organisation profile README, and other project READMEs.
5. Owner-only: verify the website in Google Search Console and Bing Webmaster
   Tools and submit `sitemap.xml`. This helps indexing; it does not buy rank.
6. Real users starring/downloading because the app works. Never buy or fake
   stars, downloads or reviews — that risks the repository and does not last.

## Checklist before each release

- [ ] Release notes say what changed, in plain words.
- [ ] APK asset named `GitHub-Rock-<version>.apk` plus `.sha256` attached.
- [ ] `fastlane/.../changelogs/<versionCode>.txt` added.
- [ ] Website shows the new version automatically (it reads the GitHub API).
- [ ] Screenshots refreshed when the UI changed visibly.
