# Roadmap

Tumbil is a CRM / repair / reseller agent harness for a solo whiteware business on
Facebook Marketplace. The goal is less admin, faster turnarounds and more margin, with
the app learning from use.

## Done

Three-way merge; Live Ledger design with a dynamic sky; Dashboard with grouped tools;
global agent bar and command palette; bench sheet; Marketplace WebView (login repair,
page rules, import, Sniper scan, in-page panel, listing autofill with photos); CRM core
(stock, jobs, checklists, parts, labour, margin, photo QA, listings, deals, deposits,
deliveries, warranties, claims, invoices/GST/BAS, customers, segments, NPS, bookings,
parts catalogue, stocktake, knowledge); local inbox with templates and share-back;
agent (rule + LLM, tool loop with approvals, resume after approval, plan cards,
proactive proposals, skills, MCP tools, memory facts and graph, pattern learning);
automations, reminders and weekly digest; encrypted backups (Keystore and passphrase);
biometric lock with re-lock; onboarding; CRUD for stock, customers, deals, parts,
knowledge, prompts and draft invoices; QR labels and scan-to-count; research browser.

## Phase 1 - Confirm and harden operations

- [ ] One device Page log after **Import listing** on a single listing and opening
      **Chats**; fix each failure with a test.
- [ ] In-page ownership badges (already in stock / matches a buyer want).
- [ ] Marketplace inbox: confirm the URL; keep the selling-page fallback.

## Phase 2 - Agent trust

- [ ] Undo journal: every executed proposal reversible for the session.
- [ ] Approval previews: show what a tool will change before approving.
- [ ] Memory auto-extraction from approved actions and chats, with a review queue.
- [ ] Learned skills: promote a repeated action sequence into a skill.
- [ ] Expand the golden scenario suite.

## Phase 3 - Money

- [ ] Delivery fee estimate from suburb distance (city tables are bundled).
- [ ] Price-drop engine: aging stock plus no interest suggests a new price.
- [ ] BAS period report with CSV/PDF export.
- [ ] Listing quality score (photos, copy, price position).
- [ ] Editable invoice lines.

## Phase 4 - Chat distillation

- [ ] Turn a thread into structured deal fields (item, offer, deposit, pickup,
      address) with a review sheet.
- [ ] Per-buyer memory and reliability shown in the thread.
- [ ] Reply drafts grounded in knowledge and the unit's history.

## Phase 5 - Background research

- [ ] Daily research of saved Sniper searches into knowledge.
- [ ] Knowledge curation: prune stale notes (similarity replace already exists).
- [ ] Parts cross-reference from job learnings.

## Phase 6 - Platform polish

- [ ] Tablet and landscape layouts; 200% font and TalkBack pass.
- [ ] Lint/detekt and screenshot tests in CI.
- [ ] Snapshot paging and version-migration tests.
- [ ] Local crash log and diagnostics export.

## Declined or blocked

- Server-side WhatsApp/Meta sync and live Stripe: need a server and credentials.
- OCR, local model, Termux bridge, app builder: declined by the operator.
- MCP stdio servers: need an external bridge.

## Game changers (recommended order)

1. Chat distillation - the biggest time saver.
2. Undo journal and approval previews - makes trusting the agent easy.
3. Learned skills - the app gets faster the more it is used.
4. Background research from saved searches - finds stock and parts while idle.
5. Price-drop engine - protects margin on aging stock.
