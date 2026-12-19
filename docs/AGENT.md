# Agent

## Two surfaces

| Surface | Input | Capability | Gate |
|---|---|---|---|
| Copilot | text/voice | CRM data, skills, MCP tools | approval queue |
| Assistant overlay | text/voice | control the phone | per-step confirmation |

Both use the same provider settings and the same rule: the agent proposes, the operator
disposes.

## Providers

OpenAI, Groq, OpenRouter, Ollama and Custom (OpenAI-compatible), Anthropic (Messages) and
Gemini (`generateContent`). Keys live in encrypted preferences and never enter the
workspace or a backup. Without a provider the deterministic rule agent still answers and
runs skills.

## Context

Before an LLM answers, `AgentSnapshot` builds a capped text snapshot: KPIs, stock, active
jobs with margin, deals, inbox threads, invoices, low parts, Sniper matches, knowledge hits
for the question, remembered facts, memory-graph links, and the open Marketplace page
(sanitised by `PromptGuard` as untrusted data).

## Tool loop

The Copilot runs a bounded loop (three steps):

1. The model may answer, or call one step.
2. **Local CRM tools** run inline when read-only; mutating ones become approval tickets,
   and approving resumes the loop with the result.
3. **Skills** (`skill.<id>`) return a filled plan.
4. **MCP tools** (`mcp.<name>`) are discovered from the configured server and always ask in
   a dialog before running.

A plan card shows each step as waiting, done or failed, and every executed action can be
undone from the journal.

## Local tools

Read: `stock.search`, `stock.price`, `stock.list`, `job.margin`, `job.list`, `deal.list`,
`invoice.bas`, `invoice.list`, `inbox.list`, `catalog.list`, `knowledge.search`,
`sniper.matches`, `dashboard.kpis`, `price.suggest`, `listing.copy`.

Mutating (approval): `stock.add`, `stock.setPrice`, `job.advance`, `listing.generate`,
`inbox.template`, `followup.create`, `deal.create`.

## Memory

Facts (`AgentRepository.memory`), a memory graph of labelled links, and suggestions
extracted from your messages ("my labour rate is 30") that wait for Keep/Forget. All of it
is in the snapshot, so the agent sees it and backups keep it.

## Learning

- `PatternLearning` ranks the tools you approve and the intents you ask.
- `LearningService` turns sold jobs into knowledge documents.
- `SkillPromotionRules` proposes a skill when a tool sequence repeats.
- The daily worker researches early-stage jobs, curates learnings and queues
  `ProactiveRules` proposals (deduplicated).

## Safety

- Device actions that change the screen need confirmation; "Always" trusts that type for the
  session only.
- MCP calls are confirmed individually.
- Approvals never run silently outside autopilot, which is opt-in per tool.
- A failed tool marks its proposal failed instead of crashing the sheet.

## Voice

Speech recognition (en-AU) fills the command field; text-to-speech reads replies when
enabled. The overlay speaks the result when the command was spoken.
