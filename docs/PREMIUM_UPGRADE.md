successfully downloaded text file (SHA: 01dfe7b31f363b3b032de5837c933bfd62e24d13)
# GitHub Rock — Premium Upgrade

Ten features, integrated against current `main` (including the merged
organization-access rows, dependency bumps, and rebuilt-release detection). Nothing here weakens the
existing app: every previous screen, option and install path keeps working,
and the standard Android installer remains the default.

## Features

1. **SHA-256 verification** — Release-asset digests and checksum files are
   parsed strictly, verified after download, and persisted with their source
   and verification time. A download is labelled "Verified ✓" only when a
   trusted digest actually matched; otherwise it is shown honestly as
   unverified. A failed verification deletes/blocks the file.
2. **Signing-key drift protection** — The APK signing certificate is compared
   with the trusted certificate (installed app / previously approved). A
   changed signer blocks installation until the user explicitly reviews and
   approves it in the download's security section; checksum failures can
   never be approved away.
3. **Scheduled update checks** — Opt-in (off by default) periodic checks for
   tracked apps with notifications. Tapping a notification opens Downloads →
   App updates; its Download action enqueues the update. Permanently ignored
   updates stay ignored.
4. **Installable Apps Only** — Explore → Installable Apps lists only apps
   with verified, installable release assets, with download/track/bookmark
   actions.
5. **Curated Collections** — Explore → Curated Collections groups apps into
   hand-picked collections with the same download/track actions.
6. **Download Mirror fallback** — One user-configured mirror prefix
   (Tweaks → Network) can serve downloads when the primary source fails. The
   actual source is shown on each download. Credentials are stripped on
   every non-GitHub redirect hop, so tokens never reach a mirror.
7. **Auto-Match Installed Apps** — Downloads → Auto-Match matches
   launcher-visible installed apps against a verified app index and suggests
   tracking them; nothing is tracked without explicit confirmation.
8. **Advanced Installer (Shizuku/Sui)** — Settings → Installation →
   Advanced Installer. Standard is the default; Shizuku/Sui are optional,
   inactive until selected *and* authorized, and every install still needs
   an explicit in-app confirmation. Any privileged failure falls back to the
   standard installer with the reason shown.
9. **Per-host forge authentication** — Settings → Forge Connections stores a
   separate encrypted personal access token per Codeberg/Gitea/Forgejo host
   (including self-hosted). A token is sent only to its exact host over
   HTTPS, is verified before saving, and is never mixed with the GitHub
   token. Search and update checks use the authenticated client, so private
   forge repositories work.
10. **Diagnostics export** — Settings → Developer & Diagnostics previews
    redacted logs (tokens, cookies, passwords, emails and sensitive URL parts
    are removed at write and export time) and shares them only through the
    system share sheet, only when the user taps share.

## Database

Room is at **version 11**. Main's rebuilt-release detection (#461) owns
v9 → v10 (`MIGRATION_9_10`: tracked-app asset-identity columns
`latestAssetId/Name/Size/UpdatedAt/Digest`, `rebuiltUpdateAvailable`,
`skippedAssetIdentity`). The Premium Upgrade adds exactly one further
migration, **v10 → v11** (`MIGRATION_10_11`, premium columns only: download
checksum-verification/signing-drift/`downloadSource` columns and tracked-app
trusted-certificate columns, with the honest legacy backfill). Both
migrations are registered in `AppModule`, so v9, v10 and fresh installs all
reach v11 with existing downloads and tracked apps preserved. Scheduled
update checks also surface a rebuilt same-version file (once per asset,
never for a skipped rebuild), matching the tracked-apps screen.

## Honest limitations

- **Curated Collections feed is published; Installable Apps backend still
  pending.** Curated Collections reads the GitHub Rock backend
  (`/v1/collections`) when configured, otherwise the published
  `cached-data/collections/collections.json` in this repository, otherwise
  the bundled snapshot in `app/src/main/assets/collections/` — see
  `docs/CURATED_COLLECTIONS_FEED.md`. Installable Apps still reads
  `/v1/feed` / the backend-data pipeline's
  `cached-data/installable/feed.json`; until that publishes it shows an
  honest empty/unavailable state. There is no fake or sample data.
- **Shizuku/Sui is device-unverified.** The privileged installer is coded
  against the Shizuku 13.1.5 API but has not yet been verified on real
  devices (Shizuku shell/root, Sui, denial, binder death). Every failure
  falls back to the standard installer with a stated reason, and Android/OEM
  may still show its own confirmation prompt — silent installation is never
  claimed.
- **Mirror is settings-only and off by default.** There is no mirror picker,
  no "fastest mirror" test and no community mirror list: only the single
  prefix the user types in Tweaks → Network, used as a fallback. The mirror
  interceptor also blocks non-HTTPS redirects on the download client, so a
  self-hosted forge served over plain HTTP/LAN cannot download through it.
- **Diagnostics are share-only.** Logs never leave the device automatically:
  no upload, no telemetry. The user must preview and explicitly share.
- **Auto-Match visibility.** Without broad package-visibility permission
  (deliberately not requested), Auto-Match sees launcher-visible non-system
  apps only. The F-Droid/Izzy index it matches against is unsigned, so
  matches are suggestions that require confirmation.
- **First-seen APKs are strict.** An APK with no verified checksum and no
  installed/trusted certificate match needs explicit approval before install
  (trust-on-first-use). Multi-signer comparison uses the first signer;
  signing lineage needs API 28+ v3 rotation proof, otherwise manual approval.
- **Forge asset digests.** Gitea/Forgejo release assets carry no reliable
  digest, so forge downloads are checksum-file/unverified only and are never
  labelled verified.
- **Scheduled checks** default to off. If notification permission is denied,
  that version is recorded as notified and will not re-notify after granting;
  the next newer version will.
