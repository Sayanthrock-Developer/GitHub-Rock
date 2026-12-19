# App Manager audit

Checked GitHub Rock's installed-apps and App information surfaces against the
App Manager v4.1.1 manual (https://muntashir.dev/AppManager/en/) and its
repository feature list (https://github.com/muntashirakon/appmanager).
No App Manager code or assets were copied.

## Already present

- Installed launcher-apps list with search, Show system apps toggle, app
  icons, Open, Uninstall (system dialog), and Link updates / Tracked state.
- Launcher-visibility only: no `QUERY_ALL_PACKAGES`, so non-launcher and
  hidden packages are not listed. This is kept for Play-policy honesty.
- App information screen for GitHub Rock itself (version, build, SDK,
  device, permissions count) with Android capabilities and system settings.
- Exodus Privacy tracker-check link (from the Aurora equivalents work).
- Signing-certificate SHA-256 checking for tracked/downloaded apps.

## Added in this change

- Sort installed apps by name, package, last updated, target SDK, APK size.
- Filter by All / User / System / Debuggable / With splits.
- Export the visible app list as Markdown, CSV, or JSON via the share sheet.
- Per-app Details sheet: version/type/debuggable, target/minimum SDK,
  installer source, first installed and last updated in IST, APK size
  (base + splits), split count, component counts
  (activities/services/receivers/providers), signing certificate SHA-256,
  and requested permissions with granted state.
- Details actions: Open, Android App settings, Copy package/version,
  Tracker check (Exodus), Share APK (base APK copied to cache and shared
  through FileProvider, with a splits warning when splits exist),
  Uninstall (system dialog).

## Out of scope (root/ADB/privileged or policy-restricted)

- Freeze/unfreeze, force-stop other apps, component/tracker blocking,
  app ops, net policies, SSAID changes, runtime optimisation.
- Backup/restore of app data, clearing other apps' data/cache directly
  (the Details sheet links to Android App settings, where the system
  offers it), batch operations on other apps.
- Listing every package including non-launcher/hidden apps would need
  `QUERY_ALL_PACKAGES`; not added.
- Usage stats (screen time, data usage, total size including data) need
  Usage Access; not added in this change, so no size/usage figures are
  faked — APK size shown is the real base + split file size.
