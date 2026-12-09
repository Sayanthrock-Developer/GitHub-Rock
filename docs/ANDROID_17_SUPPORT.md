# Android 17 support

Android 17 is API level 37. This document records the audit against the
official behaviour-change lists (all apps, and apps targeting Android 17)
and what GitHub Rock does about each item that applies.

## Toolchain limitation

The project currently uses AGP 8.13, Gradle 8.13 and CI SDK platform 36, so
it compiles and targets API 36. Building against API 37 requires AGP 9.1.1+
with Gradle 9.3.1+ and the API 37 SDK platform in CI. Raising
compileSdk/targetSdk to 37 is therefore a separate toolchain upgrade; the
compatibility work below is written so it already behaves correctly on
Android 17 devices and when the target SDK is raised.

## Checked items

| Android 17 change | GitHub Rock status |
| --- | --- |
| Local network permission (`ACCESS_LOCAL_NETWORK`) for apps targeting API 37 | Permission declared; Profile → About → Android capabilities shows an "Android 17 local network" option and requests approval on API 37+ devices. Needed only for self-hosted Forgejo/Gitea hosts on the LAN. |
| `usesCleartextTraffic` deprecation plan | Replaced with `res/xml/network_security_config.xml`; cleartext remains blocked. |
| Certificate Transparency on by default when targeting API 37 | Opted in for github.com, githubusercontent.com, gitlab.com and codeberg.org. Self-hosted forges keep the base config so private-CA certificates keep working. |
| Encrypted Client Hello (ECH) for apps targeting API 37 | No code change: ECH depends on the networking library and server; OkHttp connections negotiate automatically where supported. |
| Large-screen orientation/resizability opt-out removed (sw ≥ 600dp) | No orientation or aspect-ratio restrictions in the manifest; `resizeableActivity` is explicitly true and layouts already adapt (navigation rail, DPI/curved-edge fit). |
| Fewer activity restarts for configuration changes | No `configChanges` handling depends on recreation; Compose state is saveable where needed. |
| App memory limits | No change; downloads stream to disk via WorkManager instead of holding files in memory. |
| SMS OTP protection | Not applicable: sign-in uses GitHub device/browser OAuth, never SMS codes. |
| Background audio hardening | Not applicable: the app plays no audio. |
| Per-app keystore key limits | Not applicable: a small fixed number of keys backs encrypted token storage. |
| Implicit URI grant restriction (Android 18) | File share/install intents already add `FLAG_GRANT_READ_URI_PERMISSION` explicitly. |
| Widget RemoteViews memory limit, Bluetooth RFCOMM, contacts CP2, native DCL, static-final reflection | Not applicable: no widgets, Bluetooth, contacts access, dynamic native loading, or reflective field mutation. |
| IME visibility after rotation | Login/search fields use standard Compose text fields; keyboard is re-requested by focus where needed. |

## When raising targetSdk to 37

1. Upgrade AGP to 9.1.1+ and Gradle to 9.3.1+ (check Hilt/Room kapt and
   Compose BOM compatibility), install SDK platform 37 in CI.
2. Set compileSdk/targetSdk to 37 and update the BuildConfig SDK constants
   and CI build metadata.
3. Test on an Android 17 device/emulator: local-network self-hosted forge,
   large-screen landscape/resizable windows, notifications, downloads and
   background work, predictive back, and login flows.
