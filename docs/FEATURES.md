# Features

## Dashboard

- One global agent bar with the section title, a centred command search, a pending-approval
  count and the Spark (Copilot).
- Two-tab rail: **Dashboard** and **Market**.
- Grouped tool chips: Workshop (jobs, parts, stocktake), Buyers (deals, inbox, customers,
  bookings), Money (invoices), Market and setup (research, Sniper, knowledge, MCP, settings).
- Next-action ticket, last-7-days strip (sold, profit, active jobs), stage pipeline chart,
  KPI tiles, money in play (balance on deals, unpaid invoices), a combined "What needs you"
  card (agent proposals, nudges, brief) and the Sniper/recent-stock strips.
- Optional live weather background (Open-Meteo, keyless) that follows the real time of day.

## Marketplace harness

- Marketplace-only WebView: allowlist for Marketplace, search/photo, login/checkpoint/2FA,
  consent pages and listing chats; everything else bounces home. External links open in the
  system browser.
- Login repair: skips the app-handoff interstitial and unclips Facebook's login blocks.
- Mobile site by default; desktop user agent for chats and for an unsupported-browser page.
- Optional page clean-up (off by default) and ad/sponsored hiding that works independently.
- Chats chooser: Marketplace inbox, Messenger desktop, Messages mobile, or the local buyer
  inbox. Personal-chat notifications are never captured.
- Import listing: extracts the title (h1, og:title or page title), price and city, refuses
  generic pages, cannot import the same listing twice, and opens a review sheet where the
  agent can pre-normalise the fields before you save.
- Sniper scan reads visible result cards and stores scored matches with price history;
  matches can be opened, imported, marked bought or dismissed. Saved searches have
  include/exclude keywords and can be deleted.
- Listing autofill: from a QA-passed draft, fills title, price and description on the
  create-listing page and hands the job's QA photos to Facebook's uploader. Never publishes.
- In-page T panel (import, scan, sync) with a confirmation bridge, page log with repeat
  collapsing, self-test, and desktop/mobile toggle.

## Stock, jobs and repair

- Stock items with category, condition, serial, location, asking price and source URL.
- A refurb job opens with the category checklist; eight guarded stages.
- Category checklists (fridge, washer, oven, dishwasher, dryer, freezer, generic).
- Parts needs (manual or catalogue-backed with stock decrement), labour, margin.
- Advisory compliance flags (electrical tag, gas licence, recall).
- Photo QA: five required slots, camera or gallery, 1600 px compression, blur/brightness
  analysis, contrast optimise, listing drafts blocked until the gate passes.
- Listing copy generation, Facebook preview, copy, and price intelligence (median, range,
  confidence) with price-drop suggestions for aging stock.
- QR labels for stock and scan-to-count in the stocktake.
- Stock, customer and deal editing/deleting with confirmation.

## Deals, sales and handover

- Buyer deals with stages, stock links, deposits, deliveries, warranties and follow-ups.
- Handover dialog: pickup or delivery, address, time, cost with a distance-based estimate,
  upstairs and remove-old-unit flags.
- Proof photos, route summary by day, and old-unit trade-in captured automatically on
  delivery completion.
- One-tap close-the-sale chain: sell, warranty, GST invoice and a check-in follow-up.
- Wants matching, buyer reliability and no-show counting, segments, NPS and bookings.

## Money

- GST invoices with ex/inc split, issue/paid states, ABN and a PDF share.
- BAS summary and export.
- Deal profit breakdown.

## Inbox and knowledge

- Local conversations, messages, templates, SLA clocks, quiet hours and lead capture.
- Coach: distils a thread into facts (intent, item, offer, budget, suburb, pickup, scam
  signals, confidence) and drafts a reply with Copy and Use.
- Knowledge: text and markdown uploads with title/size checks, 50% similarity replacement,
  search, and a research browser (iFixit, manuals, any web page) that saves pages into it.
- Memory: facts and a memory graph, with suggestions queued for Keep/Forget review.

## Agent

See [AGENT.md](AGENT.md).

## Progress and personality

- Onboarding tour, quick setup ("whiteware in Traralgon, fridges and washers" fills the
  centre city and Sniper searches), nudges and a weekly review digest.
- No gamification: no XP, levels or badges.

## Updates, backup and security

- In-app update check against the rolling GitHub release.
- Backup export/import: plain JSON, Keystore-encrypted (this install), or passphrase (any
  phone). App lock with biometrics/device PIN and re-lock after five minutes.
