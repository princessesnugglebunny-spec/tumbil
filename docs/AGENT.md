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

## Context

Before an LLM answers, `AgentSnapshot` builds a compact text snapshot of the
workspace: KPIs, stock, active jobs with margin, deals, inbox threads, invoices,
low parts, Sniper matches, knowledge hits for the question, and the Marketplace
page currently open in the WebView (URL + visible text). It is capped at 3000
characters and is read-only.

## CRM tools

Read tools (no approval):

`stock.search`, `stock.price`, `stock.list`, `job.margin`, `job.list`,
`deal.list`, `invoice.bas`, `invoice.list`, `inbox.list`, `catalog.list`,
`knowledge.search`, `sniper.matches`, `dashboard.kpis`, `gamify.state`,
`listing.copy`.

Mutating tools (approval):

| Tool | What it does |
|---|---|
| `stock.setPrice` | set the asking price |
| `job.advance` | move a job one stage |
| `listing.generate` | create a listing draft (photo gate applies) |
| `inbox.template` | add a reply template |
| `followup.create` | add a follow-up task |
| `deal.create` | open a buyer deal |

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

Remembered facts (`AgentRepository.memory`) are editable in Settings, included in every
LLM question through `AgentSnapshot`, and kept in the workspace and its backups. Agent
runs and proposals are audited the same way. A full memory graph is a documented gap.

## Skills

`SkillEngine` matches a command against bundled trigger phrases (`call *`, `text * to *`,
`set alarm for *` …). A match fills variables from the wildcards. When no LLM is
configured, the matched skill's action template runs directly, with a confirmation per
risky step; when one is, the skill is appended to the prompt as a concrete plan.

## Research

`ResearchService` adds `[research]` checklist lines from category safety rules (electrical
tag, gas licence, recall check, rating label) and matching knowledge-base notes. It runs on
demand from a job and automatically for early-stage jobs in the daily worker.
