# Production Plan

**Date:** 2026-12-30  
**Branch:** `main`  
**Status:** Phases 0-2 implemented/pushed; Phase 3 blocked on device/CI; Phase 4 partial.

## Confirmed scope

Production-readiness pass for Tumbil (CRM/repair/reseller agent harness for Facebook Marketplace). No auto-send, no bulk messaging, no checkpoint bypass. Mutating agent actions remain approval-gated. Marketplace-only capture filter remains mandatory. No OCR/local llama.cpp/Termux bridge/app builder/live Stripe/server-side WhatsApp/Meta sync. No visual rebrand.

## Verified (local)

- Core tests: 600 passed, 0 failures (`JAVA_HOME=/root/tools/jdk-21.0.13.1+2 ./gradlew :core:test`).
- File-size gate: no source `.kt` file > 666 lines.
- CI workflow includes file-size gate (`<=666`).

## Completed

### Phase 0 — Gate
- [x] File-size gate added to CI (`.github/workflows/android.yml`).
- [x] Audit/plan docs committed.

### Phase 1 — Copilot transparency & safety
- [x] `CopilotLoopGuard` added (budget/failure/repeat/cycle/invocation stops; no fixed step cap).
- [x] CopilotSheet wired to guard; tool results sanitized/capped; autopilot/approval results feed back into loop.
- [x] Structured transcript rows (`text/tool/status`) with backward-compatible persistence defaults; tool details collapsed by default/expandable.
- [x] Tests added (CopilotLoopGuard, CopilotLine compatibility).

### Phase 2 — Bridge trust & observability
- [x] Host-aware bridge sync/ack (`orca`/`katana`) via `BridgeHostRules`.
- [x] Read-only bridge MCP tools classified non-mutating (`ToolRouter` + `BridgeToolCatalog`).
- [x] `BridgeMcpServer` returns `isError=true` on handler failure.
- [x] MCP server bounded (4 concurrent connections, 64KB max body).
- [x] Optional bridge token auth (backward compatible): Tumbil sends token; bridge enforces only when `files/bridge_token.txt` exists; 401 mismatch surfaced clearly.
- [x] Bridge card shows token field, last sync time, diagnostics snapshot.
- [x] Bridge docs updated (`docs/BRIDGE.md`).

### Phase 4 (partial) — Docs
- [x] Roadmap updated.
- [x] Audit report committed.
- [x] This plan committed.

## Remaining

### Phase 0/CI gate (blocking)
- [ ] Confirm GitHub Actions green for latest `main` commits (CI was queued).
- [ ] Fix any CI compile/emulator/lint failures and rerun `:core:test`.

### Phase 3 — Device smoke (operator-confirmed)
Requires SM-X230 wireless adb connection. **Confirm before any install/uninstall/settings change.**

- [ ] Launch Tumbil; verify Copilot opens.
- [ ] Copilot loop: budget guard, tool rows/status rows, approval resume/autopilot feedback.
- [ ] Bridge sync ORCA (`com.facebook.orca`, 38571) and KATANA (`com.facebook.katana`, 38572) with host-aware tools/ack.
- [ ] Read-screen capture in split-screen; verify Marketplace-only filter (personal chats must not import).
- [ ] Update-check tap.
- [ ] Optional token check: set same token both sides; verify mismatch returns clear 401.

### Phase 4 — Release hardening
- [ ] Final gap ledger (`Gaps: none observed` or explicit list) after CI + device smoke.
- [ ] Release/repatch checklist (NPatch embedded mode, keystore constraint, Meta update = repatch).
- [ ] Play publishing checklist (`docs/PLAY.md`) when ready.

## Known constraints / risks

- GitHub Actions runners were queued during this session; CI green not yet observed for latest commits.
- No adb device connected during this session; device smoke not run.
- Android SDK platform not available locally for full app assemble; CI is authoritative for app/emulator build.
- NPatch keystore rejection (`Wrong version of key store`) — use `-npa` consistently until resolved.
- Meta app updates require repatching; patched install may require uninstall (session/checkpoint risk). Confirm before install/uninstall.

## Gaps

Gaps: CI green for latest commits not observed (queued); device smoke not run (no adb device connected).
