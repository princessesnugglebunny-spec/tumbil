# Architecture

## Shape

One Gradle project, two modules:

| Module | Responsibility | Depends on |
|---|---|---|
| `core` | Pure Kotlin domain: models, rules, services, agent planning, Sniper scoring, gamification. No Android imports. | kotlinx-serialization, kotlinx-datetime |
| `app` | Android adapters: SQLite persistence, Compose UI, Marketplace WebView, agent runtime, accessibility, overlay, voice, media, PDF. | `core` + AndroidX |

The dependency rule is one-way: `app` knows `core`; `core` never knows Android. That keeps
all business decisions testable on the JVM.

## Data flow

```
Compose screen ──reads──▶ LocalRepositories.data (StateFlow<BackupBundle>)
      │                              ▲
      └──calls──▶ core service ──writes──┘
                       │
                       └── persistence callback ──▶ SnapshotStore ──▶ SQLite (one row)
```

- `WorkspaceState` holds one immutable `BackupBundle`.
- Every write swaps in a new bundle and hands it to `SnapshotStore`.
- `SnapshotStore` coalesces writes on a single background thread; `flush()` writes
  synchronously when the app stops.
- The UI observes the same state, so every screen updates after any service call.

## Persistence choice

Tumbil stores the workspace as one JSON snapshot row rather than a table per aggregate.
Phone-sized data, in-memory reads, atomic writes, and backup/restore reuse the exact same
payload. A corrupt snapshot is copied to `corrupt-snapshot-<millis>.json` before the app
starts fresh, so nothing is silently lost. `BackupBundle.version` is the migration hook.

## Agent runtime

```
voice/text ─▶ Copilot (CRM tools)           ─▶ approval queue ─▶ core tools
           └▶ Assistant overlay (device)    ─▶ confirmation  ─▶ accessibility actions
```

- LLM providers: OpenAI-compatible (OpenAI, Groq, OpenRouter, Ollama, custom),
  Anthropic, Gemini. Keys live in encrypted preferences, never in the workspace.
- Without a provider, Copilot falls back to the deterministic rule agent.
- Device actions are parsed from a JSON action plan, validated, and executed through the
  accessibility service. Risky steps ask first; the service never acts on its own.
- CRM mutations are `ActionProposal`s: pending → approved → executed (or rejected).
  Autopilot is opt-in per tool and off by default.

## Marketplace WebView

The WebView is the only network surface for browsing:

- allowlist: Marketplace, search/photo, login/checkpoint/2FA, consent, Messenger for
  listing chats; everything else bounces home;
- external sites open in the system browser;
- page scripts are bundled assets: login unclip, chrome hiding, photo snapping,
  declutter (text rules), extraction for import/Sniper;
- login is Facebook's own; Tumbil only reads the `c_user` cookie to know you're signed in.

## Distribution flavours

`app` builds two flavours:

- **github** - the full harness (accessibility assistant, floating overlay) for sideloading.
- **play** - the accessibility service, the overlay and its permission are removed from the
  manifest; Play Billing (`Subscription`) is enabled instead.

CI builds the GitHub APKs and the Play bundle (`:app:bundlePlayRelease`) on every push.

## Safety model

1. No password handling.
2. Accessibility is opt-in, visible, and driven by explicit commands.
3. Risky device actions require per-step confirmation.
4. CRM writes require approval unless autopilot is enabled for that tool.
5. Destructive UI actions confirm; data backups are explicit.
