# Agent

## Two surfaces

| Surface | Input | Capability | Gate |
|---|---|---|---|
| Copilot | text/voice | CRM data and tools | approval queue |
| Assistant overlay | text/voice | control the phone | per-step confirmation |

Both use the same provider settings and the same safety rule: the agent proposes, the
operator disposes.

## Providers

| Provider | API | Notes |
|---|---|---|
| OpenAI | OpenAI-compatible | base URL + key + model |
| Groq | OpenAI-compatible | fast hosted models |
| OpenRouter | OpenAI-compatible | many models |
| Ollama | OpenAI-compatible | local/LAN server |
| Custom | OpenAI-compatible | any endpoint |
| Anthropic | Messages API | `x-api-key`, `anthropic-version` |
| Gemini | `generateContent` | key in query string |

Keys are stored with `EncryptedSharedPreferences` and never enter the workspace snapshot or
a backup. Without a configured provider, Copilot runs the deterministic rule agent.

## CRM tools

| Tool | Mutating | What it does |
|---|---|---|
| `stock.search` | no | find stock by name |
| `stock.price` | no | price of one stock item |
| `job.margin` | no | margin of a job |
| `invoice.bas` | no | GST total for BAS |
| `knowledge.search` | no | search manuals and notes |
| `sniper.matches` | no | current Sniper matches |
| `listing.copy` | no | generate listing copy |
| `followup.create` | yes | add a follow-up task |
| `deal.create` | yes | open a buyer deal |

Mutating tools become `ActionProposal`s: pending → approved → executed, or rejected.
Autopilot is opt-in per tool in Settings and off by default.

## Device control

The assistant parses a JSON action plan from the model and executes it through Android's
accessibility service:

`open_app`, `tap`, `tap_coords`, `long_press`, `type`, `swipe`, `scroll`, `press_back`,
`press_home`, `press_recents`, `wait_for`, `read_screen`.

- Risky actions (`tap`, `tap_coords`, `long_press`, `type`) ask for confirmation per step.
- The plan is validated; the executor stops at the first failure.
- The accessibility service is opt-in in Android settings, and the overlay shows while it
  is active.
- The service does nothing on its own: no background autonomy.

## Voice

Speech recognition (en-AU) fills the command field; text-to-speech reads results. Both are
optional and degrade to typing.

## Memory

Remembered facts (`AgentRepository.memory`), agent runs (`AgentRun`) and proposals are kept
in the workspace and included in backups. A full memory graph is a documented gap.
