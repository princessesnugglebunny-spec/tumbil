# Tumbil Bridge (Xposed module)

A second APK (`:bridge`) that runs inside Messenger or Facebook, collects
Marketplace signals and serves them to the Tumbil agent over loopback MCP.

## What it does today

- Hooks `NotificationManager.notify` in the host app.
- Keeps only Marketplace-looking threads (`MarketplaceThreadRules`), as
  `BridgeCodec` events, in memory (50 max). Nothing is persisted, and personal
  chats are dropped at the source.
- Serves them as MCP tools at `http://127.0.0.1:38571`:
  - `orca.threads` - the buffered events
  - `orca.diagnostics` - host version, hook state, buffer size

## Build

CI publishes `bridge-debug.apk` (signed with the stable key when the signing
secrets are set) with the release artifacts and in the `tumbil-apks` artifact.

## Patch the host app

NPatch is on the tablet (NPatch Manager). Locally the CLI is also available:

```bash
java -jar npatch.jar -m bridge-debug.apk -k tumbil.jks <storepass> tumbil <keypass> \
     --out com.facebook.orca-patched.apk com.facebook.orca.apk
```

- Local mode (`--manager`, the default) keeps modules in NPatch Manager; `-m`
  embeds them.
- Keep the signature bypass enabled.
- **The patched app has a different signature, so the original must be
  uninstalled first** - that deletes the Messenger session and can trigger a
  Facebook checkpoint. Patch Messenger first, not Facebook, and confirm before
  installing.
- Every host update means repatching.

## Connect Tumbil

Settings -> Messenger bridge: the URL is `http://127.0.0.1:38571` by default.
Press **Sync now**; Tumbil calls `orca.threads` and imports the events through
`BridgeImportRules` (Marketplace only, deduped) as `BRIDGE` messages.

## Limits

- Loopback only; the module binds 127.0.0.1.
- Notification-derived events have no real thread id yet (the thread title is
  the key) and no thread URL.
- Deeper hooks (thread list, messages, thread URL, reply draft) need on-device
  discovery against the exact Messenger build.

## Safety

No auto-send, no bulk messaging, no bypassing checkpoints. Mutating tools are
approval-gated in Tumbil's catalog.
