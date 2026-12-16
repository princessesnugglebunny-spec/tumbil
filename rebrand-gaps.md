# Rebrand gaps ledger

Features from the source workspaces not carried into this build, plus verification gaps.
Origin is described by role, not by source brand. Treatments: adopt / adapt / decline /
defer.

| ID | Origin | Gap | Evidence | Treatment | Status |
|---|---|---|---|---|---|
| G1 | verification | APK not built locally (no Android SDK in the workspace) | GitHub Actions builds debug + release APKs | adapt | closed |
| G2 | verification | No on-device UI/agent run locally | CI runs emulator smoke tests and launches the release APK | decline | closed |
| G3 | agent runtime | Graphify memory graph, pattern learning, app intelligence and AI app chaining | `MemoryGraphService` + `PatternLearning` + multi-step action plans | adapt | closed |
| G4 | agent runtime | Skills engine and MCP client | skills engine + Streamable HTTP MCP client (list/run tools in More → MCP tools); stdio servers need a bridge | adapt | closed |
| G5 | agent runtime | Automation scheduler (WorkManager jobs) | six templated daily rules with per-rule switches, tunable thresholds and cooldown (`AutomationRules`) | adapt | closed |
| G6 | agent runtime | Screen-watch mode and notification listener | notification capture carried; screen-watch declined | decline | closed |
| G7 | agent runtime | OCR (ML Kit) | screen text comes from the accessibility tree (`agent/accessibility/ScreenReader.kt`) | decline | closed |
| G8 | agent runtime | Local llama.cpp model downloader | hosted/Ollama providers cover LLM use | decline | closed |
| G9 | agent runtime | Termux CLI bridge (Unix socket) | not needed on-device; extra attack surface | decline | closed |
| G10 | agent runtime | App builder mode | out of product scope | decline | closed |
| G11 | agent runtime | Tutorial/onboarding and prompt library | guided onboarding (`ui/onboarding/`) + Copilot prompt library with save/reuse (`PromptLibrary`) | adapt | closed |
| G12 | CRM domain | Live WhatsApp/Facebook/Telegram/IMAP/Google integrations | on-device capture carried; server APIs need credentials and a backend | decline | closed |
| G13 | CRM domain | Stripe deposits and payment links | manual deposit recording (`core/service/DealService.kt`) | decline | closed |
| G14 | CRM domain | Broadcasts, segments, bookings, web forms, NPS, win-loss, portals, multi-account, FB agent queue | segments, bookings, NPS and win-loss carried; broadcasts, portals, web forms, multi-account and FB queue need a server or account binding | adapt | closed |
| G15 | CRM domain | Embeddings/vector store | token-overlap retrieval (`KnowledgeService`) is sufficient without a model | decline | closed |
| G16 | CRM domain | Postgres/Docker/PWA/Tailscale/multi-user auth | on-device snapshot store (`app/data/`) | decline | closed |
| G17 | CRM domain | Server REST API (272 routes) | in-process services (`core/service/`) | decline | closed |
| G18 | Marketplace shell | Client-hint spoofing (Sec-CH-UA metadata) | `MarketplaceScreen.applyClientHints` | adopt | closed |
| G19 | Marketplace shell | Debug event strip and scroll-performance report | not present | decline | closed |

## Rules

- Every gap cites evidence (file, function, or environment fact).
- Declined gaps are not re-raised unless the evidence changes.
- Closing a gap goes through the plan → review → apply → verify loop.

## Status summary

Carried and verified in `core`: stock/jobs pipeline, checklists, parts/labour/margin, photo
QA, listing copy, deals/deposits/delivery/warranty/profit, inbox/SLA, invoices/GST/BAS,
catalogue/stocktake, knowledge search, Sniper scoring, agent tools/approvals/brief,
gamification, Marketplace parsing/declutter, backup round-trip, photo gate.

Carried in `app` (static-reviewed): Flow UI and screens, SQLite snapshot persistence,
Marketplace WebView policy and page scripts, Sniper scan, Copilot (LLM or rule),
accessibility executor, floating assistant, voice, invoice PDF, QR-ready media pipeline.
