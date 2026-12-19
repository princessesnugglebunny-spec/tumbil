# Installing Tumbil

## Get the APK

Download `app-github-debug.apk` or `app-github-release.apk` from the rolling release:

**https://github.com/princessesnugglebunny-spec/tumbil/releases/tag/latest**

Do not install the Actions artifact ZIP: it contains the APKs (and the Play bundle) and must
be unzipped first. The `play` flavour is not installable from here - it is uploaded to
Google Play as an AAB (see [PLAY.md](PLAY.md)).

## First install

1. Open the APK on the phone (Files app or browser download).
2. Allow "install unknown apps" for the app you open it with when Android asks.
3. If Play Protect offers to scan it, continue ("Install anyway").
4. Requirements: Android 9 (API 28) or newer, ~150 MB free.

## Updating

Builds from 2026-12-15 onward share one signing key, so new APKs install over the old one.
Older builds were signed with per-run debug keys and cannot be updated in place.

### If the update says "App not installed" (signature mismatch)

1. Open the old Tumbil → **Settings → Backup → Export** and save the JSON.
2. Uninstall Tumbil.
3. Install the new APK.
4. Open it → **Settings → Backup → Import**, paste the JSON.

With adb, `adb shell pm uninstall -k com.tumbil.app` keeps app data and sometimes lets a
differently-signed build install over it, but that is not guaranteed.

## Other install failures

| Symptom | Cause | Fix |
|---|---|---|
| "App not installed" after an update | signing key changed | export, uninstall, install, import |
| "App not installed" on first install | free storage, or a leftover copy in a work profile | free ~150 MB; check Settings → Apps for a second copy |
| "Parse error" / "package appears to be invalid" | truncated or zipped download | re-download the APK itself from the release |
| "Blocked by Play Protect" | scanner prompt | "Install anyway" |
| "This app isn't compatible with your phone" | Android older than 9 | needs Android 9+ |
| adb: `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | signature mismatch | uninstall first (back up) |
| adb: `INSTALL_FAILED_OLDER_SDK` | Android below 9 | not supported |
| adb: `INSTALL_FAILED_INSUFFICIENT_STORAGE` | no space | free storage |

The APK ships all four ABIs (arm64-v8a, armeabi-v7a, x86, x86_64), so a 32- or 64-bit phone
is not the problem.
