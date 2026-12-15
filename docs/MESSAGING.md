# Messaging

Tumbil keeps a local inbox and captures buyer messages from the messaging apps you already use. It never sends messages itself.

## How messages get in

| Source | How | Label |
|---|---|---|
| Notification capture | A notification listener reads Messenger, Facebook and WhatsApp notifications while access is granted and capture is on. | Notification |
| Web capture | "Sync chats" on the Marketplace tab reads the visible Messenger thread rows and stores the latest message per thread. | Web |
| Manual | "Log a buyer message" paste dialog in a conversation. | Manual |
| Outbound | Replies composed in Tumbil are stored locally. | Share |

Replies leave through the real app: **Send via Messenger** or **WhatsApp** hands the composed text to that app with an Android share intent, so the message goes out from your account.

## Setup

1. Settings → Messaging → **Open notification access** and allow Tumbil.
2. Leave **Capture messages** on (switch it off to pause without revoking access).
3. For chat sync, open your Messenger chats in the Marketplace tab and choose **Sync chats** from the overflow menu.

## What is captured

- Sender name and message text from notifications of `com.facebook.orca`, `com.facebook.katana`, `com.whatsapp` and `com.whatsapp.w4b`.
- Ongoing and group-summary notifications are ignored.
- "typing…", "sent a photo" and similar non-content previews are dropped.
- The same message repeated within two minutes is stored once.

## Privacy

- Everything stays on the phone; nothing is uploaded.
- Only the packages above are read.
- Captured messages are part of the local workspace, so they appear in backups you export.
- Revoke access at any time in Android settings; Tumbil stops reading immediately.

## Limitations

- Marketplace seller chats are personal Messenger messages; there is no public API, so there is no true two-way sync.
- Notification previews can be truncated by the sending app.
- Web capture only reads thread rows that are visible, not full history.
- WhatsApp Cloud API / Facebook Page API need a server and business accounts; they are not part of this build.
