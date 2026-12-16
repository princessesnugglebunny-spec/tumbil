# Design — Live Ledger

Tumbil looks like a workshop ledger that is still running: paper and ink for the record,
a stamp for state, mono numerals for anything countable, and an agent that is always one
tap away.

## Principles (Flow)

1. **Anticipate, don't ask** — smart defaults, prefilled forms, a next-best-action card.
2. **One thumb, one decision** — 48 dp targets, sheets, undo instead of dialogs.
3. **Progressive disclosure** — summary first, detail on demand.
4. **Immediate feedback** — optimistic updates, loading lines, motion at state changes.
5. **Always informative** — KPIs in context; empty states explain and offer an action.
6. **Playful, not childish** — tally marks, stamps and one level-up moment.
7. **Accessible by default** — TalkBack labels, dynamic type, ≥4.5:1 contrast, reduced motion.
8. **Automate with consent** — autopilot is per tool and visible.
9. **Offline-first** — local reads never spin.
10. **No dark patterns.**

## Materials

| Token | Light | Dark (oilcloth) |
|---|---|---|
| surface | Paper `#FAF7F2` | `#141210` |
| card | `#FFFFFF` | `#201D1A` |
| ink | Stone `#1C1917` | `#F5F0EA` |
| accent | Oxide `#C2410C` | `#FF9A6B` |
| info | Petrol `#0F766E` | `#5ED3C4` |
| success | `#15803D` | `#4ADE80` |
| warning | `#B45309` | `#FBBF24` |
| danger | `#B91C1C` | `#FCA5A5` |
| muted | `#6B6560` | `#A8A29E` |
| kraft | `#F1E9DC` | `#191614` |

Semantic colours come from `TumbilSemantics` via `MaterialTheme.tumbilColors()`, never from
the raw palette. A unit test asserts ≥4.5:1 for every pair in both themes.

## Type

- **Space Grotesk** for speech: titles, body, buttons.
- **IBM Plex Mono** for numbers and labels: money, serials, invoice numbers, stamps, tabs.

Scale 10–34 sp. Money always passes through `MoneyText`.

## Components

- **Paper card** (`TumbilCard`) — 1 dp rule, 14 dp radius, no shadow.
- **Ticket** (`TicketCard` + `TicketShape`) — notched top and bottom; only for deals and money.
- **Stamp** — outlined, rotated mono label for badges and state.
- **Tally** — XP and quest progress as marks, not popups.
- **Spark** — the agent dot in the bar: idle, thinking (one pulse), proposal (ring).
- **Agent bar** — global: wordmark, route title, pending count, Spark, back.
- **Bench rail** — three destinations: Today, Market, More.

## Navigation

- Bottom: **Today · Market · More**; Jobs and Deals live in More.
- Top: one global `AgentBar` on every route.
- Detail routes get a back arrow there; screens can set the bar title (`AgentBarTitle`).

## Motion

120 ms state, 220 ms transition, 400 ms hero. Enter is emphasized. The three dealt
moments: stock lands, stage stamps, sale tears. No looping animation; reduced motion
falls back to a crossfade.

## Do / don't

- Do let one accent mean one thing on a screen.
- Don't add gradients, glass or confetti.
- Do keep every list's empty state actionable.
- Don't put the top bar inside a scrolling column.
