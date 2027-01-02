# Downloads audit (2026-12-20)

Checked Downloads hub, Downloads list/actions, App updates (MIUI cards, F-Droid/IzzyOnDroid/direct APK from PR #510), Installed apps + package details, Update history, Ignored updates, DownloadWorker, DownloadRepository, installer (standard/Shizuku/Sui/third-party).

Working: pause/resume/retry/cancel/delete, bulk actions, search/sort/filter, real progress/speed/ETA, IST times, checksum + signing gates, install/update/open/inspect/share/save-to-Download, check-for-update, tracked-app check/download/ignore/prerelease/APK filter/older versions, installed-app details/permissions/export.

Fixed in this PR:
- Completed APK with unknown install state showed "Open" but tapped Install — label/icon now Install.
- Pause/Resume update checks was only in the card menu when an update was pending — now always available; Skip this version stays update-only.
- Check-for-update treated any different asset id as newer, so an older release could queue as a downgrade — asset-id change now counts only for the same version (rebuilt file).

Still needs phone test: real download/install/update, F-Droid/IzzyOnDroid/direct APK end-to-end, Shizuku install, mirror download. No placeholders added.

## 2027-01-02 download smoothness and correctness pass

- Progress publishing is time-throttled (about once per 750 ms) instead of
  every 256 KiB, preventing Room/notification/list recomposition churn on fast
  connections. Copy buffer is 64 KiB.
- Repository/gist `.json`, `.html` and other text files can download; HTML/JSON
  is rejected only when a package/archive/binary file is expected.
- Branch source archives, raw files and other stable URLs without an immutable
  asset id/digest/release name re-download current bytes instead of returning
  an old completed copy forever.
- Pause during verifying/finalizing no longer deletes the finished file; that
  short stage completes, then the file can be removed normally.
- Gist files expose a real Download file action using GitHub's `raw_url` and
  the existing Downloads queue. Packages still open on GitHub because GitHub
  Packages REST has no generic file-download route; no fake download is shown.
- Completed APK state parsing no longer restarts on every progress tick.
