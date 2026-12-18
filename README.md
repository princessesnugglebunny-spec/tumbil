# Tumbil

**From browse to sold.** A Marketplace-first reseller CRM for Android with an on-device
agent.

Tumbil is one Kotlin app: browse Facebook Marketplace in a locked-down WebView, import a
listing as stock, refurbish it with a category checklist, pass photo QA, draft the listing,
sell it, and issue a GST invoice. A local copilot and Sniper watch the same data.

## Status

- `core` — domain, rules, services, agent tools, Sniper scoring, memory, skills, MCP.
  **438 JVM tests green** (JDK 21, Kotlin 2.1).
- `app` — Compose UI (Flow design), Marketplace WebView, SQLite snapshot persistence,
  Copilot, Sniper scan, accessibility executor, floating assistant, voice in/out.
- APKs are built by GitHub Actions: a debug build and a minified release build (about
  4.6 MB). The release APK is launched on an emulator before publishing, and every
  push runs core tests, app unit tests, Android Lint, detekt and the emulator tests.

## Why it is different

- **No server, no account** — the phone is the system of record.
- **Marketplace only** — feed, reels, groups and notifications are locked out; the app
  bounces you back to the market.
- **Agent with consent** — anything that changes data is confirmed or approved first.
- **Built for the workshop** — AUD, GST/BAS, warranties, parts, labour, stocktake.

## Stack

Kotlin · Jetpack Compose (Material 3) · SQLite snapshot store · kotlinx.serialization ·
kotlinx.datetime · OkHttp · zxing.

## Layout

```
core/   pure Kotlin domain, rules and services (JVM-tested)
app/    Android UI, persistence, Marketplace WebView, agent runtime
docs/   architecture, features, agent, design
brand.json   single source of brand tokens
```

## Build and install

### From GitHub Actions (no setup)

Every push to `main` builds a debug APK:

1. Open the latest green run under **Actions → Android**.
2. Download the **tumbil-apks** artifact and unzip it.
3. Install `app-debug.apk` on Android 9+ (allow "install unknown apps" for the app you open it with).

Or over USB with adb:

```bash
adb install app-debug.apk
```

### Locally

Requirements: JDK 17+ and the Android SDK with platform 35.

```bash
export ANDROID_HOME=$HOME/Android/Sdk   # your SDK location
./gradlew :core:test                   # JVM logic tests
./gradlew :app:assembleDebug            # build the APK
# output: app/build/outputs/apk/debug/app-debug.apk
```

Device smoke tests need a running emulator or phone:

```bash
./gradlew :app:connectedDebugAndroidTest
```

The release variant is minified and needs a signing config; the debug APK is what CI publishes.


## Locale

AUD (A$), en-AU. No analytics, no trackers, no account.
