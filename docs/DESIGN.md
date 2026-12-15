# Design — Flow

"Magic" is not a colour; it is how the app anticipates. The Flow language is ten rules and
a token set.

## Principles

1. **Anticipate, don't ask** — smart defaults, prefilled forms, next-best-action cards.
2. **One thumb, one decision** — bottom sheets, 48 dp targets, swipe actions, undo.
3. **Progressive disclosure** — summary first, detail on demand; no walls of fields.
4. **Immediate feedback** — optimistic updates, haptics, motion, skeletons, freshness stamps.
5. **Always informative** — KPIs in context; empty states explain and offer an action.
6. **Playful, not childish** — XP rings and streak chips; celebrate milestones only.
7. **Accessible by default** — TalkBack labels, dynamic type, ≥4.5:1 contrast, reduced motion.
8. **Automate with consent** — autopilot chips visible; the review queue is one tap away.
9. **Offline-first** — local reads never spin; network only for Marketplace and the model.
10. **No dark patterns** — no fake urgency, no hidden costs; destructive actions confirm.

## Tokens

| Token | Value |
|---|---|
| primary | `#C2410C` oxide |
| accent | `#0F766E` petrol |
| surface | `#FAF7F2` paper |
| ink | `#1C1917` stone |
| success / warning / danger | `#15803D` / `#B45309` / `#B91C1C` |
| spacing | 4 / 8 / 12 / 16 / 24 / 32 dp |
| shapes | 10 / 14 / 20 / 28 dp |
| type | system sans; tabular numbers for money |

Dark theme mirrors the same roles with warmed neutrals, not inverted pastels.

## Navigation

Bottom bar: **Today · Market · Jobs · Deals · More**.
Top bar: context title + Copilot sparkle.
Search field doubles as the future command palette entry point.

## Screen patterns

- **Today** — brief, KPI pair tiles, quick chips, "needs you", Sniper strip, recent stock,
  quests. It always answers "what next?".
- **Jobs** — list or stage board; each card shows a progress ring, stage chip and margin.
- **Job detail** — six tabs (Overview, Checklist, Parts, Labour, Photos, Listing) so a long
  workflow never becomes one long scroll.
- **Deals** — stage-grouped list with deposit pills; detail is an action stack
  (stock → deposit → handover → sale → money → follow-ups).
- **Copilot** — modal sheet with transcript, suggestion chips and proposal cards.

## Gamification

XP events are tied to real work (stock added, stage advanced, QA passed, sale completed).
Levels: Rookie → Tinkerer → Wheeler → Dealer → Operator → Magnate → Legend. Streaks count
consecutive working days. Quests are generated daily/weekly and progress from the same
events. Badges mark firsts. Everything is local and can be switched off.

## Accessibility

- Every icon has a content description; decorative icons are null.
- Touch targets are at least 48 dp.
- Text scales with the system font size; no fixed-height text containers.
- Colour is never the only signal: stages and statuses carry labels.
- Motion is short and non-essential; the reduced-motion system setting is respected by
  Compose's animation scale.
- The WebView keeps system font scaling and TalkBack pass-through.
