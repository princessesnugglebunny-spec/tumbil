# Privacy policy (draft)

Tumbil is a local-first app: your workspace lives on your phone. This draft
describes exactly what stays and what leaves, for the Play data-safety form.

## What is stored on your device

- Your workspace: stock, jobs and checklists, deals, deliveries, warranties,
  customers, conversations and messages you log or sync, invoices, parts,
  knowledge documents, memories and Sniper searches and matches.
- Photos and proof images you capture or pick.
- Backups you export, wherever you send them.
- AI provider API keys, stored with Android's encrypted preferences
  (Keystore-backed), never in the workspace or a backup.

Uninstalling the app or clearing its data removes all of it.

## What leaves the device, and only when

| Data | Destination | When | Why |
|---|---|---|---|
| Page text, prompts, and the workspace snapshot | Your chosen AI provider (OpenAI, Anthropic, Google, Groq, OpenRouter, Ollama or a custom endpoint) | Only when you use an AI feature with a provider configured | To answer, draft or extract |
| Centre-city coordinates | Open-Meteo (`api.open-meteo.com`) | Only when the live background is on | Current weather; no key, no account |
| Nothing but the app version | GitHub (`api.github.com`) | When you check for updates | To compare builds |
| Speech audio | The device's speech recogniser (usually Google) | When you use the microphone | To transcribe; Tumbil never stores the audio |

Tumbil has no analytics, ads, crash reporting or trackers, and no Tumbil server
or account. The AI provider you choose handles that data under its own policy;
if you do not configure one, nothing is sent.

## Permissions

- **Internet** for Marketplace, AI providers, weather and updates.
- **Microphone** only for voice input.
- **Notifications** for reminders and automations.
- **Photos/camera** only when you pick or capture an image.
- The sideloaded build may also use **accessibility** and **overlay** for the
  on-device assistant; the Play build does not.
- Facebook login happens on Facebook's own page. Tumbil never sees or stores
  your password; it only keeps the WebView session cookies Facebook sets.

## Backups

You choose where backups go: plain JSON, a Keystore-encrypted file that
restores on this install, or a passphrase-encrypted file that restores anywhere.
Tumbil does not upload them.

## Children

Tumbil is a business tool and is not directed at children under 13.

## Contact

Support: the repository's issue tracker.
