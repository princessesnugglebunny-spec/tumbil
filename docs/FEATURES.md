# Features

## Marketplace

- Marketplace-only WebView: allowlist for Marketplace, search/photo, login/checkpoint/2FA,
  consent pages and listing chats; everything else bounces home.
- Login repair: skip the app-handoff interstitial, unclip Facebook's fixed-height login blocks.
- Page clean-up: hide feed/reels/groups navigation, ads, sponsored cards and suggested sections.
- Photo viewing: one photo per swipe with snapping.
- Pull-to-refresh, home shortcut, external links in the system browser, listing-photo upload.
- Page log for diagnosing blocked or broken pages, desktop-site escape hatch, and an in-browser fallback.
- Import the open listing into stock (title, price, URL) with AU/NZ price/city parsing.
- List an item: pick a QA-passed draft and Tumbil pre-fills the Marketplace create form
  (title, price, description) in the WebView. It stops before Publish; photos are still
  added by hand.
- Sniper scan of visible result cards against saved searches, with price history.

## Stock and refurbishment

- Stock items with category, condition, serial, location, purchase cost and asking price.
- A refurb job opens automatically with the category checklist.
- Eight-stage pipeline (Received → Sold) with guarded one-step advancement.
- Category checklists: fridge, washer, oven, dishwasher, dryer, freezer, generic.
- Parts needs (manual or catalogue-backed, with stock decrement and low-stock flags).
- Labour logging and live margin (sale − purchase − parts − labour at A$25/h).
- Advisory compliance flags (electrical tag, gas licence, recall check) that never block listing.
- Jobs list, stage board, and a six-tab job detail.
- Price it: median suggestion with range and confidence from sold deals and Sniper prices, one tap to apply.

## Photos and listing

- Five-slot QA gate: front, label, interior, controls, damage.
- Camera or gallery capture, 1600 px compression, blur/brightness analysis, contrast optimise.
- Listing draft generation is blocked until the gate passes.
- Marketplace copy, phone-frame preview, copy to clipboard, exported marker.

## Deals and sales

- Buyer deals with wanted category/model/serial, stages, stock linking.
- Deposits (amount, method, date), pickup/delivery scheduling, status and proof.
- Sale completion creates the warranty (90 days whiteware, 60 days cooking) and marks stock sold.
- Per-deal profit breakdown, follow-up tasks, and matching stock to buyers.

## Inbox and customers

- Local conversations and messages, reply templates, SLA clocks (staff reply / buyer nudge),
  quiet hours, pause, lead capture, and a Today queue.
- Message capture from Messenger/Facebook/WhatsApp notifications and visible Messenger threads, with source labels, dedupe and a pause switch.
- Reply handoff to Messenger/WhatsApp (Tumbil never sends by itself).
- Customer records with wants, channel and lifetime spend.

## Money

- GST invoices with ex/inc split, issue/paid states, ABN, PDF share.
- BAS summary over issued/paid invoices.

## Workshop operations

- Parts catalogue with restock and low-stock views.
- Stocktake counts with a pass summary (counted, missing, uncounted, value).
- Knowledge base with chunking and token-overlap search.
- JSON backup export/import and CSV-ready data.

## Automations

- Six built-in rules checked once a day: deposit waiting pickup (also creates a follow-up),
  warranty ending, buyer waiting, low parts, aging stock, delivery due.
- Each rule is switchable in Settings and stays quiet for a day per item.
- Notifications use the same permission as reminders; results are recorded in the workspace.

## Agent

See [AGENT.md](AGENT.md).

## Progress

- XP for real actions, levels with titles, streaks, badges, daily/weekly quests and a recap.
- Fully disableable in Progress or Settings.

## Copilot

- Bottom-sheet Copilot on every screen: ask about stock, deals, margin, next actions.
- Uses the configured LLM when present, otherwise the deterministic rule agent with the same
  CRM tools and approval queue.
