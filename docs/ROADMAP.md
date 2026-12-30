# Roadmap

Tumbil is a CRM / repair / reseller agent harness for a solo whiteware business on
Facebook Marketplace: less admin, faster turnarounds, better margin, and an app that
learns from use.

## Session leftovers

- [ ] Confirm Chats on the device (chooser: Marketplace inbox / Messenger desktop /
      buyer inbox) and send one Page log.
- [ ] Confirm the agent tool loop on device after budget-guard refactor (code done; CI queued).
- [ ] Messenger web inbox: blank at one check; the Marketplace inbox falls back to the
      selling page.
- [ ] Open audit findings: Facebook DOM drift, snapshot persistence at scale, the
      device-bound Keystore backup (a portable passphrase export exists).

## Themes

### A. Marketplace harness

- Ownership badges on listing cards (already in stock / matches a buyer want).
- Richer in-page panel: price it, log a thread to the CRM, watch a card in Sniper.
- Listing composer: category and condition pre-selection, publish assist.
- Sniper: scan reminders while browsing, price-history sparkline, demand view.
- Session health indicator and one-tap re-login.
- Page-log export/share.

### B. Agentic operations

- [x] Tool loop with approvals, resume after approval, plan cards.
- [x] Skills and MCP tools in the loop.
- [x] Undo journal and before/after approval previews.
- [x] Proactive proposals, golden scenarios, session trust ladder.
- [ ] Memory auto-extraction from approved actions and chats, with a review queue.
- [ ] Learned skills: promote a repeated action sequence into a skill.
- [ ] One-tap deterministic chains ("close the sale" = sale + warranty + invoice +
      handover record + follow-up).
- [ ] Nightly background agent: research, brief and nudge digest in one pass.

### C. CRM and repair depth

- Warranty claim resolution UI (the service exists).
- Labour timer (start/stop) beside manual minutes.
- Listing quality score (photos, copy, price position).
- Invoice line editing and BAS export.
- Delivery fee estimate from suburb distance.
- Price-drop engine for aging stock.
- Buyer reliability shown in the thread.
- Parts reorder suggestions with lead times.

### D. Click UI

- Swipe actions on lists (advance, delete) with undo.
- Long-press context menus.
- Haptics on the three dealt moments.
- Expandable cards and detail sheets over lists.
- Global quick-add.
- Search-term highlighting.
- Pull-to-refresh everywhere.

### E. Crossovers

- Listing ↔ stock ↔ job ↔ deal ↔ warranty ↔ invoice ↔ handover record.
- Sniper match → stock → buyer want → message draft.
- Chat → deal → deposit → booking → trade-in → knowledge learning.
- Research page → knowledge → job checklist → listing copy.
- QR label → scan → stocktake → listing.

### F. Self-improvement

- Pattern learning from agent history (done) → suggestion chips.
- Memory graph (done) → auto-linking from executed actions.
- Knowledge learnings from sold jobs (done) → pruning and curation.
- Skills from repeated flows (planned).
- Weekly digest (done) → an agent retro ("what improved this week").
- Local usage observations → "you always do X, automate it?" suggestions.

### G. Platform and reliability

- Snapshot paging and version-migration tests.
- Lint/detekt and screenshot tests in CI.
- Tablet and landscape layouts; 200% font and TalkBack pass.
- Local crash log and diagnostics export.
- More device tests; release notes and Obtainium updates.

### H. Blocked or declined

- Server-side WhatsApp/Meta sync and live Stripe: need a server and credentials.
- MCP stdio servers: need an external bridge.
- OCR, local model, Termux bridge, app builder: declined by the operator.

## Now / Next / Later

**Done since this roadmap was first written**
- Memory suggestions with a review queue.
- Swipe actions with haptics (jobs, inbox).
- Chat distillation UI (Coach) and the deterministic close-the-sale chain.
- Price-drop suggestions and a delivery dialog with a fee estimate.
- iFixit research links, knowledge uploads with similarity replacement, the research browser.
- Prompt-injection guard, proactive proposals, golden tests, session trust, undo journal.
- Play flavour and subscription scaffold.
- Copilot loop guard (budget/failure/repeat/cycle/invocation) replacing fixed step cap; tool results sanitized/capped.
- Bridge/MCP hardening: host-aware bridge sync/ack, read-only bridge tool classification, MCP isError on handler failure, bounded bridge connections.

**Now**
- Confirm CI green for latest main commits (bridge/screen-size refactor + loop guard).
- Chats and Import device log.
- Confirm the tool loop on the device.

**Next**
- Snipe sheet consolidation (the remaining Marketplace UX item).
- Learned-skill promotion UI.
- Listing quality score in the UI and BAS export.

**Later**
- Tablet layouts, screenshot tests, snapshot paging.
- Agent retro and usage-driven automations.

## Game changers (recommended order)

1. Chat distillation - the biggest time saver.
2. Deterministic chains and the undo journal - trust and speed.
3. Learned skills - the app gets faster with use.
4. Background research from saved searches - finds stock and parts while idle.
5. Price-drop engine - protects margin on aging stock.
