# Tumbil

Marketplace-first reseller CRM for Android: browse Marketplace, import stock, refurbish,
list, sell, invoice — with an on-device AI copilot.

## Status

Architecture and planning. The implementation lands in phases; this repository is the
project home.

## Shape

- Kotlin + Jetpack Compose Android app
- On-device agent runtime (voice, memory, skills, approvals)
- Local-first data (SQLite/Room) — no server account required
- Marketplace-only WebView shell for browsing and listing
- Resale workflow: stock → refurb job → photo QA → listing → deal → warranty → GST invoice
- Sniper: saved searches matched against Marketplace pages, with price history, alerts,
  and a buy-log that creates stock
- Gamified progress and a "Flow" UI built for one-thumb use

## Locale

AUD (A$), en-AU.
