# Downloads audit (2026-12-20)

Checked Downloads hub, Downloads list/actions, App updates (MIUI cards, F-Droid/IzzyOnDroid/direct APK from PR #510), Installed apps + package details, Update history, Ignored updates, DownloadWorker, DownloadRepository, installer (standard/Shizuku/Sui/third-party).

Working: pause/resume/retry/cancel/delete, bulk actions, search/sort/filter, real progress/speed/ETA, IST times, checksum + signing gates, install/update/open/inspect/share/save-to-Download, check-for-update, tracked-app check/download/ignore/prerelease/APK filter/older versions, installed-app details/permissions/export.

Fixed in this PR:
- Completed APK with unknown install state showed "Open" but tapped Install — label/icon now Install.
- Pause/Resume update checks was only in the card menu when an update was pending — now always available; Skip this version stays update-only.
- Check-for-update treated any different asset id as newer, so an older release could queue as a downgrade — asset-id change now counts only for the same version (rebuilt file).

Still needs phone test: real download/install/update, F-Droid/IzzyOnDroid/direct APK end-to-end, Shizuku install, mirror download. No placeholders added.
