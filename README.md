# Tumbil

**From browse to sold.** A Marketplace-first reseller CRM for Android with an on-device
agent.

Tumbil is one Kotlin app: browse Facebook Marketplace in a locked-down WebView, import a
listing as stock, refurbish it with a category checklist, pass photo QA, draft the listing,
sell it, and issue a GST invoice. A local copilot and Sniper watch the same data.

## Status

- `core` - domain, rules, services, agent tools, Sniper scoring, memory, skills, MCP.
  **508 JVM tests green** (JDK 21, Kotlin 2.1).
- `app` - Compose UI (Live Ledger), Marketplace WebView harness, SQLite snapshot
  persistence, Copilot, Sniper, accessibility executor, floating assistant, voice.
- Two distribution flavours: `github` (full harness, sideloaded) and `play` (no
  accessibility or overlay, Play Billing enabled).
- APKs and the Play bundle are built by GitHub Actions on every push: core tests, app
  unit tests, Android Lint, detekt, emulator tests, and a launched release APK.

## Why it is different

- **No server, no account** - the phone is the system of record.
- **Marketplace-native** - the harness browses the market, imports listings, scans for
  matches and pre-fills listing forms, all inside your own session.
- **Agent with consent** - reads are free; anything that changes data becomes a proposal
  you approve, with previews and an undo journal.
- **Built for the workshop** - AUD, GST/BAS, warranties, serials, parts, labour, photo QA,
  stocktake and QR labels.
- **It learns** - job learnings become knowledge, repeated patterns become suggestions,
  and the daily pass researches and proposes work.

## Stack

Kotlin · Jetpack Compose (Material 3) · SQLite snapshot store · kotlinx.serialization ·
kotlinx.datetime · OkHttp · zxing · AndroidX WebKit · Biometric · Play Billing.

## Layout

```
core/   pure Kotlin domain, rules and services (JVM-tested)
app/    Android UI, persistence, Marketplace WebView, agent runtime
docs/   architecture, design, features, agent, messaging, MCP, install, Play, roadmap
brand.json   single source of brand tokens
```

## Build and install

### From GitHub Actions (no setup)

Every push to `main` builds the GitHub and Play variants:

1. Open the latest green run under **Actions → Android**.
2. Download the **tumbil-apks** artifact (debug + release APKs and the Play AAB).
3. Install `app-github-debug.apk` or `app-github-release.apk` on Android 9+
   (allow "install unknown apps").

Or over USB:

```bash
adb install app-github-release.apk
```

### Locally

Requirements: JDK 17+ and the Android SDK with platform 35.

```bash
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew :core:test                       # JVM logic tests
./gradlew :app:assembleGithubDebug         # installable APK
./gradlew :app:bundlePlayRelease           # Play bundle (needs signing)
./gradlew :app:connectedGithubDebugAndroidTest  # device tests
```

## Locale

AUD (A$), en-AU. No analytics, no trackers, no account.
