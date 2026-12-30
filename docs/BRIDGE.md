# Tumbil Bridge (Xposed module)

A second APK (`:bridge`) that runs inside Messenger or Facebook, collects
Marketplace signals and serves them to the Tumbil agent over loopback MCP.

## What it does today

- Hooks every `NotificationManager.notify` overload in Messenger
  (`com.facebook.orca`) and the Facebook app (`com.facebook.katana`), and
  captures each ThreadKey the host constructs.
- Keeps only Marketplace-looking threads (`MarketplaceThreadRules`), as
  `BridgeCodec` events, in a 50-event buffer persisted in the host's private
  storage. Personal chats are dropped at the source.
- Serves them as MCP tools, one port per host - Messenger on
  `http://127.0.0.1:38571`, Facebook on `http://127.0.0.1:38572`:
  - `<host>.threads` - the buffered events
  - `<host>.diagnostics` - host and module version, hook state, seen/buffered,
    last ThreadKey
  - `orca.ack` - clears the buffer after Tumbil imported it
- Only the host's main process serves (one process owns the port).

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
- `-npa` signs with NPatch's built-in key. This NPatch build rejects our stable
  JKS keystore ("Wrong version of key store"), so keep using `-npa` until that
  is resolved - consistently, so updates install over each other.
- Keep the signature bypass enabled.
- **The patched app has a different signature, so the original must be
  uninstalled first** - that deletes the Messenger session and can trigger a
  Facebook checkpoint. Patch Messenger first, not Facebook, and confirm before
  installing.
- Every host update means repatching.

## Verify on device

```bash
adb install -r com.facebook.orca-npatched.apk
adb shell monkey -p com.facebook.orca -c android.intent.category.LAUNCHER 1
adb forward tcp:38571 tcp:38571
curl -s -X POST http://127.0.0.1:38571 -H 'Content-Type: application/json' \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"orca.diagnostics","arguments":{}}}'
```

- Check the device-side listener *without* any forward first:
  `adb shell "cat /proc/net/tcp /proc/net/tcp6" | grep -i 96AB` (`0x96AB` is
  38571). `adb forward` binds the port on the machine running adb, so a
  listener there proves nothing about the bridge.
- The module binds the IPv6 wildcard and serves only loopback peers: Android's
  JVM opens dual-stack sockets even for an IPv4 address, and an IPv4 connection
  to a `::ffff:127.0.0.1` bind never completes on the SM-X230. Both `127.0.0.1`
  and `::1` reach it.
- The loader logs to `/sdcard/Android/media/<host>/npatch/log/`; it proves the
  framework ran, not what the module did.

## Connect Tumbil

Settings -> Messenger bridge: `http://127.0.0.1:38571` (Messenger) or
`http://127.0.0.1:38572` (Facebook) - the chips switch between them.
Press **Sync now**; Tumbil calls `<host>.threads` and imports the events through
`BridgeImportRules` (Marketplace only, deduped) as `BRIDGE` messages, then
acknowledges them.

### Token (optional, backward compatible)

- Tumbil can send a bearer token (Settings -> bridge token). If set, it is sent on sync.
- The bridge enforces the token only when `bridge_token.txt` exists in the host app's private files dir (`files/bridge_token.txt`). If the file is missing/empty, requests are allowed (current default).
- Mismatch returns HTTP 401 / `Unauthorized: bridge token mismatch` and Tumbil shows a clear token-mismatch message.
- Diagnostics include `token=on|off` (never the token value).

## Limits

- Loopback only: the socket is dual-stack, but non-loopback peers are closed
  before a request is read.
- Notification-derived events have no real thread id yet (the thread title is
  the key) and no thread URL.
- Deeper hooks (thread list, messages, thread URL, reply draft) need on-device
  discovery against the exact Messenger build.

## Safety

No auto-send, no bulk messaging, no bypassing checkpoints. Mutating tools are
approval-gated in Tumbil's catalog.
