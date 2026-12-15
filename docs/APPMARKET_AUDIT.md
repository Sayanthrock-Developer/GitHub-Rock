# AppMarket audit

Re-audited CianLaw/AppMarket against current GitHub Rock main. No AppMarket
code was copied.

Already present in GitHub Rock: multi-forge search and update checks
(GitHub, Codeberg, Forgejo, Gitea), clean results (hide archived/forks),
release history with older-version downloads, standard installer,
optional Shizuku/Sui installer, scheduled update checks, curated
collections, download mirror (off by default), favourites/starred/recent,
and localisation.

Added in this change: third-party installer handoff. Settings ->
Installation -> Advanced Installer -> Third-party installer app lets the
user hand downloaded APKs to another installer app already on the device,
or be asked every time. The receiving app asks for confirmation; if it is
unavailable, the standard installer is used with the reason shown.

Not added:
- Unofficial Xiaomi/vivo/OPPO/TapTap/Huawei/Honor/Samsung/Wandoujia store
  aggregation: unofficial APIs and terms risk.
- Delta-patch incremental updates: GitHub/forge releases provide no patch
  source to reconstruct from.
- Device fingerprint / model simulation: spoofing, not added.
- Root silent install: excluded; Shizuku/Sui remain the optional
  privileged path with explicit authorization.
- Xiaomi Super Island / Focus Notification & ColorOS Fluid Cloud:
  OEM-proprietary notification APIs requiring privileged whitelist bypasses.
- Desktop JVM target / miuix UI rewrite: GitHub Rock is native Android
  Material 3 + Jetpack Compose (with a separate Tauri companion).
