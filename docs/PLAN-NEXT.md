# PLAN-NEXT — the earning, learning Tumbil

> Brief: finish what is open, close the gaps that matter, and turn Tumbil into a
> Marketplace-first CRM/repair/reseller harness that gets faster and smarter with use.
> Audience: the solo whiteware operator, one thumb, one phone, a workshop bench.
> Evidence labels: **Done** (in code), **Open** (in the repo's own ledger), **New** (proposed here).
> Rev. 1 · 2026-12-18 · repo state `61d73ef`.

**Assumption, stated once:** chat history does not persist between sessions, so
"unfinished tasks from this session" is reconstructed from `docs/ROADMAP.md`,
`planning/`, `rebrand-gaps.md` and the git log. Nothing below is invented as already
done or already broken.

---

## 0. Thesis

Every screen should either **save a minute** or **find a dollar**.

Tumbil has two loops:

- **Money loop:** source → repair → list → sell → warranty → repeat.
- **Learning loop:** act → observe → distill → remember → skill → act better.

The existing build has the money loop's skeleton and the learning loop's organs
(memory graph, pattern learning, job→knowledge capture, research rules, skills).
This plan connects them, then makes the connection visible and reversible.

Order of work: **earn first, then trust, then learn, then polish.** A feature that
does not move money, minutes or trust is not in the plan.

---

## 1. Open tasks (the real ledger)

Nothing here is hypothetical; each line exists in a repo document or an audit.

| ID | Task | Source | State | Gate |
|---|---|---|---|---|
| O1 | Confirm Chats on the device (inbox chooser) and send one Page log | ROADMAP | Open | device run |
| O2 | Confirm the agent tool loop after the parser fix | ROADMAP | Open | device run |
| O3 | Messenger web inbox blank at one check; Marketplace inbox falls back to the selling page | ROADMAP | Open | device run |
| O4 | Facebook DOM drift | ROADMAP audit | Open | page-log fixture + JS test |
| O5 | Snapshot persistence at scale | ROADMAP audit | Open | paging + migration test |
| O6 | Device-bound Keystore backup (portable passphrase export exists) | ROADMAP audit | Open | restore on a second device |
| O7 | Memory auto-extraction from approved actions and chats | ROADMAP | Review queue landed (`1419fa4`); extraction from chats open | core tests |
| O8 | Learned skills (promote repeated flows) | ROADMAP | Open | golden chain test |
| O9 | One-tap deterministic chains | ROADMAP | Open | golden chain test |
| O10 | Nightly background agent | ROADMAP | Open | worker test + device |
| O11 | Warranty claim resolution UI | ROADMAP | Open (service exists) | UI test |
| O12 | Labour timer beside manual minutes | ROADMAP | Open | UI test |
| O13 | Listing quality score | ROADMAP | Open | core test |
| O14 | Invoice line editing + BAS export | ROADMAP | Open | core test |
| O15 | Delivery fee estimate from suburb distance | ROADMAP | Open | core test |
| O16 | Price-drop engine for aging stock | ROADMAP | Open | core test |
| O17 | Buyer reliability in the thread | ROADMAP | Open | core test |
| O18 | Parts reorder suggestions with lead times | ROADMAP | Open | core test |
| O19 | Click UI sweep (swipe, long-press, haptics, quick-add, …) | ROADMAP D | Open | UI review |
| O20 | Crossovers (entity web) | ROADMAP E | Open | navigation test |
| O21 | Platform hardening (CI, tablet, TalkBack, crash log, releases) | ROADMAP G | Open | CI green |
| O22 | Visual audit residuals: verify semantics, dates, money, loading, empty states on a device | VISUAL-AUDIT | Mostly landed in code | emulator screenshots |

The rebrand gap ledger is closed (`rebrand-gaps.md`). Declined gaps are not re-raised.
The one technical gap still worth naming is the **MCP stdio bridge** (G4): Tumbil speaks
Streamable HTTP; stdio servers need a bridge.

---

## 2. Gaps that are real, and how this plan treats them

| Gap | Why it stays | What the plan does instead |
|---|---|---|
| Marketplace scan cannot run in the background | The scan needs the logged-in WebView session | Background research is local + LLM; it prepares a **scan queue** for the next foreground browse |
| No server, no account | The phone is the system of record | Everything is local; exports are explicit files |
| Live Meta/WhatsApp/Stripe sync | Needs app review, a server, credentials | Notification capture, WebView import and share-back already cover the on-device half |
| Embeddings deferred | Token-overlap retrieval is enough at this corpus size | Revisit only when knowledge passes ~200 documents or hit quality drops |
| APK build and UI run are CI-only here | No Android SDK, no KVM | Core logic is JVM-tested; UI is reviewed statically and verified on the CI emulator |

---

## 3. Workstreams

Sizes: **S** ≈ a day, **M** ≈ a few days, **L** ≈ a week or more, for one developer.

### W1. Click UI — tap-first, one thumb

The rule: if a user can see it, they can act on it; if they can break it, they can undo it.

| ID | Feature | Where | Size | Notes |
|---|---|---|---|---|
| C1 | Swipe actions on lists (advance, snooze, archive, delete) with undo | app UI | M | Jobs, Deals, Stock, Inbox; destructive swipes confirm once |
| C2 | Long-press context menu on every entity card | app UI | M | Open, price, snipe, duplicate, share, link |
| C3 | Haptics at the three dealt moments | app UI | S | Stock added, stage advanced, sale |
| C4 | Expandable cards and detail sheets over lists | app UI | M | Summary first, detail in place |
| C5 | Global quick-add with a morphing FAB | app UI | M | Add stock, new deal, new job, note, ask |
| C6 | Search-term highlighting | app UI | S | Lists, inbox, knowledge |
| C7 | Pull-to-refresh everywhere | app UI | S | Lists and Marketplace |
| C8 | Omnibox verbs | app UI | M | `add stock`, `price fridge`, `invoice Sam`, `close sale 123` |
| C9 | Marketplace context rail chips | app WebView | M | Import, price, ask, snipe, sync chats, fill draft |
| C10 | Undo snackbar + one action runner for every write | app UI | S | `rememberActionRunner` already exists; finish the sweep |
| C11 | Inline approval tickets with before/after | app UI | M | Approve/reject in the transcript |
| C12 | Large-text, 48 dp and TalkBack sweep | app UI | M | Ties to O22 |

**Gate:** every destructive action is undoable; every list is refreshable; no screen
is a dead end; 200% font does not clip a control.

### W2. Crossovers — one entity web, not seven silos

Every entity gets a stable id, a deep link and a backlink list.

| ID | Feature | Size | Notes |
|---|---|---|---|
| X1 | Deep links and a real back stack (`tumbil://stock/{id}`, `/job`, `/deal`, `/invoice`) | M | One navigation table in `Routes.kt` |
| X2 | Link / unlink any two entities from a card | M | Stock ↔ job ↔ deal ↔ invoice ↔ warranty ↔ customer |
| X3 | One timeline per stock item, customer and deal | M | Every event, message, invoice, claim |
| X4 | Grouped cross-entity search | S | Results by type, not one flat list |
| X5 | Sniper match → stock draft → buyer want → message draft | M | The scouting loop |
| X6 | Chat → deal → deposit → booking → trade-in → knowledge | M | The selling loop |
| X7 | Research → knowledge → checklist → listing copy | S | The repair loop |
| X8 | QR label → stocktake → listing | S | Already partly built |
| X9 | Invoice ↔ warranty ↔ service reminder | S | Keeps the customer after the sale |
| X10 | Next-best-action engine | M | Graph walk over overdue deposits, due deliveries, QA passed, warranty ending, aging stock |

**Gate:** from any entity you can reach every related entity in one tap, and back.

### W3. Deterministic agent operations — Chains

A **Chain** is an ordered, typed sequence of steps over existing services and agent
tools. The model may write text inside a step; it never decides the steps.

**Contract**

- `Chain(id, name, version, steps, guards)` in `core`.
- Each step: `requires` (preconditions), `run` (idempotent service call), `undo` (journal entry).
- `ChainRunner` supports **dry run** (what would change, before/after per step),
  **run** (approval per chain, or autopilot per chain, opt-in), and **resume** (partial failure).
- Every run writes an audit record and undo entries; the existing undo journal is reused.
- Golden tests use a fake world, one test per chain.

**The first eight chains**

| Chain | Steps (summary) | Why it pays |
|---|---|---|
| `intake.listing` | stock draft → job + checklist → research lines → seller questions → inspection follow-up → asking-price suggestion | A listed item becomes a bench job in one tap |
| `close.sale` | deal won → stock sold → warranty → invoice draft → handover record → 30-day follow-up → capture job knowledge | The admin of a sale disappears |
| `quote.repair` | symptoms → checklist → parts estimate → labour estimate → quote → optional booking | Faster quotes, fewer missed costs |
| `list.item` | QA passed → copy → quality score → Marketplace composer prefill | Turns photos into a listing |
| `scout.match` | Sniper match → appraisal → stock draft → want match → message draft | Finds and answers stock |
| `reorder.parts` | low parts → order list → purchase task → supplier link | Keeps repairs moving |
| `morning.brief` | yesterday's money/chats → today's queue → nudges → one hero action | Starts the day decided |
| `warranty.claim` | claim → diagnosis job → resolution → credit/invoice → knowledge | Protects reputation and margin |

**Learned chains:** a repeated sequence of approved steps (≥3 times, same tool order,
same variable shape) is proposed as a skill with the observed variables. Accept, rename,
version, rollback.

**Gate:** each chain runs from a golden test; each step is individually undoable;
dry run shows exactly the same diff as the run.

### W4. The learning loop

| ID | Feature | Where | Size | Rules |
|---|---|---|---|---|
| L1 | Chat distillation | core rules + app review | L | Rules extract intent, item, budget, suburb, pickup, offer, scam signals; LLM optional. Writes to deal/customer/want **only after accept**. |
| L2 | Reply coach | core + UI | M | Classify the message, draft from templates + real facts. Never sends. |
| L3 | Memory auto-extraction | core agent | M | From approved actions and chats; each memory has source, confidence, expiry; review queue (landed) + decay/prune |
| L4 | Knowledge curation | core service | M | Dedupe, tag, prune, usage counts; sold-job capture already exists |
| L5 | Learned skills | core skills | L | Versioned, rollback, usage stats; a skill is a chain with variables |
| L6 | Background research pass | app worker | M | WorkManager: distill queued chats, build the brief, price positions, research lines, listing drafts, **scan queue**. No Marketplace browsing. |
| L7 | Weekly agent retro | core + UI | S | What improved, what to prune, what to automate |
| L8 | Usage-driven automation suggestions | core rules | S | "You priced 4 fridges by hand this week — automate it?" with a switch |
| L9 | Self-improvement ledger | app UI | M | One screen: memories, skills, knowledge, suggestions; accept/reject/undo |

**Rule:** nothing is learned silently. Every learned item has a source, a confidence
and an undo. Only low-risk facts auto-apply; everything else waits in the queue.

**Gate:** a fresh workspace produces no learned items; a used workspace's ledger
explains every item it shows.

### W5. Income engine — where the dollars come from

| ID | Feature | Size | Lever |
|---|---|---|---|
| E1 | Appraisal / buy box: expected resale, max offer, expected profit, flip score from a listing | M | Sourcing |
| E2 | Offer ladder (opening, target, walk-away) from days listed, price position, demand | S | Sourcing |
| E3 | Price-drop engine for aging stock (suggested new price, one tap) | M | Cash flow |
| E4 | Demand board from buyer wants (category/model, buyer count) | M | Sourcing |
| E5 | Scout queue: Sniper matches with appraisals, triaged | M | Sourcing |
| E6 | Listing quality score (photos, title, copy, price position) | S | Sell speed |
| E7 | Price position vs comparables with a confidence band | S | Pricing |
| E8 | Delivery fee estimate + pickup/delivery route grouping | M | Margin |
| E9 | Labour timer | S | Margin truth |
| E10 | Buyer reliability badge in the thread | S | Fewer no-shows |
| E11 | Response-time SLA + follow-up ladder | S | Close rate |
| E12 | Warranty reserve in the margin number | S | Honest profit |
| E13 | Weekly money review + GST set-aside | S | Tax, decisions |

**Gate:** each item shows either a dollar figure or a minute saved, and the number is
computed from real workspace data, not a placeholder.

### W6. Repair bench depth

| ID | Feature | Size |
|---|---|---|
| R1 | Repair intake wizard (appliance, symptoms, tests, safety) | M |
| R2 | Quote builder (parts + labour + travel) | M |
| R3 | Parts compatibility notes and reorder suggestions | M |
| R4 | Warranty claim resolution UI | M |
| R5 | Service reminder after warranty | S |
| R6 | Trade-in / removal flow with disposal cost | S |
| R7 | Pickup inspection checklist (test before buy) | S |
| R8 | Recall check note, with a browser hand-off | S |

### W7. Platform and trust

| ID | Item | Size |
|---|---|---|
| P1 | Snapshot paging + version-migration tests | M |
| P2 | Detekt/lint + screenshot tests in CI | M |
| P3 | Tablet/landscape, 200% font, TalkBack pass | M |
| P4 | Local crash log + diagnostics export | S |
| P5 | Release notes + Obtainium updates | S |
| P6 | Device verification checklist for O1–O3 | S |
| P7 | MCP stdio bridge (only if a real server needs it) | M |

---

## 4. Sequence

Each milestone is demoable on the device or the emulator, and each exits with a
written gate.

### M1 — Earn (first)
E1, E3, E6, E8, E9, L1, L2, C1–C5.
**Exit:** from a Marketplace listing, one tap gives an appraisal; from a chat, one tap
gives structured facts and a drafted reply; a job row advances by swipe with undo.

### M2 — Close
W3 chains `intake.listing`, `close.sale`, `morning.brief`; X1–X4; O11; O14.
**Exit:** a full sale (deal → warranty → invoice → handover → follow-up) runs as one
previewed chain, and every step can be undone individually.

### M3 — Learn
L3–L7, L9; O7; O8.
**Exit:** after a week of use, the ledger shows memories, one learned skill and one
retro, each with a source and an undo.

### M4 — Scout
E4, E5, E7, E10, E11, E12, E13; X5–X8; R3.
**Exit:** the demand board and scan queue turn a browsing session into sourced stock.

### M5 — Harden
P1–P6; C6–C12; O1–O6; O22.
**Exit:** CI green, TalkBack and 200% pass, release notes out.

### Now / Next / Later

**Now:** O7 finish, E1, E3, L1, L2, C1–C5.
**Next:** W3 chains, X1–X4, O11, O14, L5, L6.
**Later:** tablet, screenshot tests, MCP bridge, embeddings (only if earned).

---

## 5. Metrics

**Business** (computed from the workspace, shown in the weekly review)

| Metric | Why |
|---|---|
| Median first-reply time | The single biggest close-rate lever |
| Chats → deals | Is the inbox doing its job |
| Deal close rate | Sales quality |
| Days stock → listed, listed → sold | Throughput |
| Gross margin per sale (after parts, labour, delivery, warranty reserve) | Is it worth doing |
| 30-day sell-through, dead stock value | Cash flow |
| Warranty claim rate and cost | Reputation and reserve accuracy |
| Repeat customer rate | The long game |

**Agent**

| Metric | Why |
|---|---|
| Proposal approval rate | Is the agent proposing the right thing |
| Tool success rate | Is the loop reliable |
| Chains completed unattended | Time actually returned |
| Learned skills used | Is learning real |
| Memory acceptance / correction rate | Is memory accurate |
| Distillation correction rate | Is chat parsing honest |

---

## 6. Guardrails for self-improvement

1. **Local only.** No learning leaves the phone. Backups are explicit files.
2. **Reviewable.** Every learned item shows its source and confidence; the queue is one tap away.
3. **Reversible.** Memories, skills and knowledge entries can be edited, versioned or deleted.
4. **No silent autonomy.** Chains preview; device actions confirm; messages and listings are never sent by the agent.
5. **Learn from success, not from noise.** Declined proposals, failed runs and duplicates do not become memories or skills.
6. **Decay.** Unused memories expire; unused skills are demoted; duplicated knowledge is pruned.
7. **Explain.** "Tumbil learned this from: chat with Sam, 12 Dec" is always available.

---

## 7. Decisions needed

| # | Decision | Recommended |
|---|---|---|
| 1 | Is an LLM provider configured for chat distillation, or must rules-only be the baseline? | Rules-only baseline, LLM as an upgrade |
| 2 | May WorkManager run distillation and the brief while the app is closed? | Yes, on charging or once daily |
| 3 | Labour rate, warranty reserve and GST set-aside defaults | A$25/h, 5% of sale, 10% of GST |
| 4 | Does Tumbil handle in-home service calls (callout, travel, repair invoice) in v1? | Yes, it is the same customer and the same money |
| 5 | Do we want the demand board to notify buyers (share-back only) or just rank stock? | Just rank stock; no outbound messages |

---

## 8. Not doing

- Server-side Meta/WhatsApp sync, Stripe live payments, multi-user auth.
- OCR, local llama.cpp, Termux bridge, app builder (declined; evidence unchanged).
- Playwright scraping; Marketplace browsing stays in the logged-in WebView.
- Embeddings until the knowledge base earns them.
- A redesigned visual language; the Bench Ledger direction stands, this plan is behaviour.

---

## 9. First ten commits

1. `core`: `Chain`, `ChainStep`, `ChainRegistry`, `ChainRunner` + golden test on a fake world.
2. `core`: `AppraisalRules` (expected resale, max offer, profit, flip score) + test.
3. `core`: `PriceDropRules` (age bands, views/chats elasticity) + test.
4. `core`: `ChatDistillRules` (intent, item, budget, suburb, pickup, offer, scam) + test.
5. `app`: swipe actions with undo on the Jobs list.
6. `app`: morphing quick-add FAB.
7. `app`: chat distillation review queue.
8. `app`: price-drop card on the stock detail screen.
9. `app`: labour timer on the job parts/labour tab.
10. `docs`: tick ROADMAP items and record this plan's IDs against them.

---

## 10. Progress (2026-12-18)

- [x] W3 foundation: `Chain`, `ChainStep`, `ChainRunner` with dry run, blocking, idempotency and undo contexts (7 tests).
- [x] E1 `AppraisalRules`: profit, margin, max offer, headroom, flip score, verdict.
- [x] E3 `PriceDropRules`: age bands, interest, market cap, floor, urgency; wired into the aging-stock automation.
- [x] L1 `ChatDistillRules`: intent, item, offer, budget, suburb, pickup, scam signals, confidence; exposed through `InboxService.distill`.
- [x] E8 `DeliveryFeeRules`, E2 `OfferLadderRules`, E6 `ListingQualityRules`, E10 `BuyerReliabilityRules`.
- [x] E6 wired: `ListingService.quality`, and L2 reply coach with `InboxService.draftReply`.
- [x] L5 `SkillPromotionRules`: repeated tool sequences become proposals; wired into `AgentService.skillProposals`.
- [x] E7 `PricePositionRules`: market band and percentile, wired into `PricingService.positionFor`.
- [x] R3 `PartsReorderRules`: a purchase list with quantities and cost, wired into `CatalogService.reorderSuggestions`.
- [x] L7 `AgentRetroRules`: wins, prunes and next moves from history, wired into `AgentService.retro`.
- [x] E13 `MoneyReviewRules`: weekly profit, GST set-aside and dead stock, wired into `DashboardService.moneyReview`.
- [x] L9 `ImprovementLedgerRules`: pending, kept, rejected, ranked next review and weak-entry count, wired into `AgentService.improvementLedger`.
- [x] W3 execution layer: `ActionChain` and `ActionChainRunner` for side-effecting steps, with dry run, blocking, idempotency and undo.
- [x] Property and fuzz tests over appraisal arithmetic, price-drop bounds and arbitrary chat text.
- [ ] Next: the app-side chain registry and click UI.

All gates: `:core:test` green (501 tests; the count moves as the concurrent session edits tests).

## 11. Verification

Checked while writing this plan: current docs and ledger (`ROADMAP`, `FEATURES`, `AGENT`,
`ARCHITECTURE`, `SESSION`), planning set (`PLAN`, `BRAINSTORM`, `GLOW-UP`, `VISUAL-AUDIT`,
`ANALYSIS`, `PLAN-LIVE-MESSAGING`), git log to `61d73ef`, and the module tree.
Not verified here: device behaviour, rendered UI, real Marketplace DOM, and whether
each ROADMAP checkbox matches the code today. The device checklist (O1–O3, O22) is
where those get settled.
